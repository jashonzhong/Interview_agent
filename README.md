# Interview Copilot · 智能面试助手平台

基于 Spring Boot 3 构建的企业级智能面试助手平台，融合 **RAG 混合检索**、**状态机驱动的多 Agent 协作**、**MCP 协议对外服务** 三大能力，支持 Java 后端方向的模拟面试与知识库问答，并可通过 Docker Compose 一键拉起全套中间件与服务。

---

## 一、核心功能演示

> 以下命令均可在服务启动后直接执行；建议后续在 `docs/images/` 下补充真实运行截图或录屏 GIF（当前以可直接复现的 curl 示例代替）。

### 1. 流式 RAG 问答（SSE）

```bash
curl -N -X POST http://localhost:8080/api/ask \
  -H "Content-Type: application/json" \
  -d '{"question":"Redis 缓存穿透怎么解决？","sessionId":"demo-1"}'
```

返回 `text/event-stream`，逐块推送答案；多轮追问自动复用 Redis 中的会话记忆，响应头 `X-Session-Id` 回传会话 ID。

### 2. 状态机驱动的模拟面试

```bash
# 启动面试：返回 sessionId 与第一题
curl -X POST http://localhost:8080/api/interview/start \
  -H "Content-Type: application/json" \
  -d '{"topic":"Redis","totalQuestions":3}'

# 提交回答：自动走「追问决策 -> 评分 -> 下一题/结束」
curl -X POST http://localhost:8080/api/interview/answer \
  -H "Content-Type: application/json" \
  -d '{"sessionId":"<上一步返回的sessionId>","answer":"布隆过滤器 + 空值缓存..."}'

# 查询当前进度与累计得分
curl http://localhost:8080/api/interview/<sessionId>/status
```

### 3. Claude / MCP Client 调用 MCP 工具

```bash
# 1. 建立 SSE 长连接，拿到 endpoint 事件中的 sessionId
curl -N -H "Accept: text/event-stream" http://localhost:8080/mcp/sse

# 2. 另开终端提交 JSON-RPC 请求（返回 202，结果通过 SSE 推回）
curl -X POST "http://localhost:8080/mcp/message?sessionId=<sessionId>" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}'
```

SSE 通道会收到 `interview_start`、`interview_submit_answer`、`knowledge_search` 三个工具的 schema，以及 `tools/call` 的执行结果。

---

## 二、整体架构图

```mermaid
flowchart TB
    subgraph Client["接入层"]
        SW["Swagger / Knife4j UI"]
        MCPC["Claude Desktop / MCP Client"]
        API["curl / 前端"]
    end

    subgraph Web["启动模块 · interview-web"]
        REST["REST Controller<br/>/api/ask · /api/interview · /api/documents"]
        MCPT["MCP Server 传输层<br/>HTTP+SSE /mcp/sse · STDIO"]
        CFG["application.yaml · 全局异常 · Swagger"]
    end

    subgraph A["A 层 · interview-rag（知识检索）"]
        INGEST["文档摄取<br/>Markdown 分节切片 · MD5 去重 · MQ 异步"]
        HYB["HybridRetriever<br/>向量 + 词法双路召回 + RRF 融合"]
        ASK["RagService<br/>Prompt 组装 · 多轮记忆 · SSE 流式"]
    end

    subgraph B["B 层 · interview-agent（Multi-Agent 编排）"]
        ORC["InterviewOrchestrator<br/>无状态：load → restore → handle → save"]
        SM["Spring StateMachine<br/>7 状态 · 6 事件"]
        AG["QuestionAgent · RetrievalAgent<br/>FollowUpAgent · ScoringAgent"]
        TOOLS["ToolRegistry<br/>Tool 抽象与注册"]
    end

    subgraph C["C 层 · interview-mcp（协议适配）"]
        PROTO["McpProtocolHandler<br/>JSON-RPC 2.0 · initialize / tools/list / tools/call"]
        SESSION["McpSseSessionManager<br/>会话管理 · 虚拟线程 · 心跳保活"]
    end

    subgraph Support["支撑模块"]
        DAO["interview-dao<br/>JPA · PGVector · 词法检索 · Redis 记忆"]
        MODEL["interview-model / interview-common<br/>实体枚举 · Result · BizException"]
    end

    subgraph Infra["中间件与外部服务"]
        MySQL[("MySQL 8<br/>业务库")]
        PG[("PostgreSQL 16<br/>pgvector + HNSW")]
        Redis[("Redis 7<br/>会话记忆 / 状态机")]
        MQ[["RabbitMQ 3.12<br/>异步摄取"]]
        Ollama["Ollama<br/>bge-m3 Embedding"]
        DS["DeepSeek API<br/>deepseek-chat Chat"]
    end

    API --> REST
    SW --> REST
    MCPC --> MCPT
    REST --> ASK
    REST --> ORC
    REST --> INGEST
    MCPT --> PROTO
    PROTO --> SESSION
    PROTO --> TOOLS
    TOOLS --> ORC
    TOOLS --> ASK

    ASK --> HYB
    HYB --> PG
    HYB --> DAO
    INGEST --> MQ
    MQ --> INGEST
    INGEST --> Ollama
    INGEST --> PG

    ORC --> SM
    ORC --> AG
    AG --> HYB
    SM --> Redis
    ORC --> DAO

    DAO --> MySQL
    DAO --> PG
    DAO --> Redis
    ASK --> DS
```

---

## 三、多 Agent 状态机流转图

面试流程由 **Spring Statemachine** 驱动，每次请求都从 Redis 恢复状态机，流转后持久化，服务无本地会话内存，可水平扩展。

```mermaid
stateDiagram-v2
    [*] --> INIT
    INIT --> QUESTION_GENERATING: START
    QUESTION_GENERATING --> ANSWER_WAITING: NEXT_QUESTION（出题完成）
    ANSWER_WAITING --> KNOWLEDGE_RETRIEVING: ANSWER_SUBMITTED
    KNOWLEDGE_RETRIEVING --> FOLLOW_UP_DECISION: NEED_FOLLOW_UP（未达追问上限）
    KNOWLEDGE_RETRIEVING --> SCORING: NO_FOLLOW_UP
    FOLLOW_UP_DECISION --> KNOWLEDGE_RETRIEVING: ANSWER_SUBMITTED（补充回答）
    FOLLOW_UP_DECISION --> SCORING: NO_FOLLOW_UP（追问已达上限）
    SCORING --> QUESTION_GENERATING: NEXT_QUESTION（还有剩余题目）
    SCORING --> FINISHED: FINISH（达到总题数）
    FINISHED --> [*]
```

| 状态 | 含义 | 对应 Agent |
|---|---|---|
| `QUESTION_GENERATING` | 生成题目与参考答案 | `QuestionAgent` + `RetrievalAgent` |
| `ANSWER_WAITING` | 等待候选人作答 | — |
| `KNOWLEDGE_RETRIEVING` | 混合检索面经、拼装上下文 | `RetrievalAgent` / RAG |
| `FOLLOW_UP_DECISION` | 决定是否追问（每题最多 2 次） | `FollowUpAgent` |
| `SCORING` | 对整轮回答评分、写回上下文 | `ScoringAgent` |
| `FINISHED` | 汇总总分并结束 | — |

---

## 四、MCP 工具调用时序图

主服务启动后自动挂载 MCP 端点，外部 AI 客户端（如 Claude Desktop）通过 SSE 接入：

```mermaid
sequenceDiagram
    autonumber
    participant C as Claude / MCP Client
    participant S as McpSseController
    participant M as McpSseSessionManager
    participant H as McpProtocolHandler
    participant R as ToolRegistry
    participant T as 业务 Tool
    participant O as InterviewOrchestrator
    participant RAG as HybridRetriever
    participant DS as 外部模型

    C->>S: GET /mcp/sse (Accept: text/event-stream)
    S->>M: openSession()
    M-->>C: event: endpoint<br/>data: /mcp/message?sessionId=xxx
    loop 每 15s 心跳保活
        M-->>C: :keep-alive
    end

    C->>S: POST /mcp/message?sessionId=xxx<br/>{"method":"initialize"}
    S->>M: submit(sessionId, body)
    S-->>C: 202 Accepted
    M->>H: handle(jsonRpc)
    H-->>M: protocolVersion / capabilities / serverInfo
    M-->>C: event: message (JSON-RPC response)

    C->>S: POST /mcp/message?sessionId=xxx<br/>{"method":"tools/list"}
    S->>M: submit()
    M->>H: handle()
    H->>R: list()
    R-->>H: interview_start / interview_submit_answer / knowledge_search
    M-->>C: event: message (tools schema)

    C->>S: POST /mcp/message?sessionId=xxx<br/>{"method":"tools/call","name":"interview_start",...}
    S->>M: submit()
    M->>H: handle()
    H->>R: get("interview_start")
    R->>T: execute(arguments)
    T->>O: start(direction, questionCount)
    O->>RAG: 检索参考面经（RAG）
    RAG-->>O: referenceAnswer
    O->>DS: QuestionAgent 生成第一题
    DS-->>O: question
    O-->>T: InterviewContext(sessionId, 第一题)
    T-->>H: 工具返回内容
    H-->>M: JSON-RPC result
    M-->>C: event: message (第一题 + sessionId)
```

协议细节：支持 JSON-RPC 2.0 的 `initialize` / `ping` / `tools/list` / `tools/call`，兼容协议版本 `2024-11-05`、`2025-03-26`、`2025-06-18`；业务工具执行失败以 `isError: true` 返回，不中断 SSE 会话。

---

## 五、技术栈清单

| 分类 | 选型 |
|---|---|
| 后端框架 | Spring Boot 3.5.16、Java 21、Spring MVC、Spring Data JPA、Maven 多模块 |
| AI 编排 | Spring AI 1.0.0、Spring Statemachine 4.0.0、自定义 Multi-Agent（出题/检索/追问/评分） |
| 大模型 | DeepSeek `deepseek-chat`（Chat，OpenAI 兼容）、Ollama `bge-m3`（Embedding，1024 维，OpenAI 兼容） |
| 存储 | MySQL 8（业务数据）、PostgreSQL 16 + pgvector（向量检索，HNSW / COSINE）、Redis 7（会话记忆、状态机持久化） |
| 中间件 | RabbitMQ 3.12（文档异步摄取，手动重试 3 次） |
| 协议与文档 | MCP（JSON-RPC 2.0，HTTP+SSE 与 STDIO 双传输）、Knife4j 4.5 / SpringDoc 2.8 |
| 部署运维 | Docker、Docker Compose、多阶段构建、健康检查、环境变量注入 |
| 可观测性 | SLF4J 日志、Micrometer 指标、`/health` 健康端点 |

---

## 六、核心技术亮点

1. **RAG 混合检索（向量 + 词法 + RRF）**
   - 做了什么：PGVector 向量召回与 PostgreSQL 词法召回各取 Top20，经 RRF（k=60）融合后取 Top10；Embedding 前按 Markdown 标题分节切片，并将标题路径作为前缀参与向量化。
   - 解决什么问题：纯向量检索对专有名词、代码标识符不敏感，纯关键词检索又缺乏语义泛化；RRF 无阈值调参难题，能同时保证语义相关性与精确匹配。
   - 用了什么技术：Spring AI VectorStore + pgvector HNSW、自研 `MarkdownSectionSplitter`、`HybridRetriever`、`RrfFusion`、MD5 内容指纹去重、RabbitMQ 异步摄取。

2. **状态机驱动的多 Agent 协作**
   - 做了什么：将面试拆为 7 个状态 / 6 个事件，出题、检索、追问决策、评分各由独立 Agent 承担；`InterviewOrchestrator` 每次请求都从 Redis `restore` 状态机与上下文，处理后再 `save`。
   - 解决什么问题：避免大模型自由发挥导致流程跑偏与追问死循环；编排器无状态化后支持多实例部署与故障恢复；每次事件流转都校验结果状态，防止上下文与状态机不一致。
   - 用了什么技术：Spring Statemachine 4.0、`StateMachinePersister`、Redis 持久化、`ConcurrentHashMap` 本地兜底存储、每题追问上限控制。

3. **MCP 协议对外服务（让 Claude 直接调用业务能力）**
   - 做了什么：基于 JSON-RPC 2.0 实现 MCP 核心子集，将内部 `ToolRegistry` 的三个业务工具通过 HTTP+SSE（`/mcp/sse`、`/mcp/message`）与 STDIO 两种传输暴露出去。
   - 解决什么问题：把面试与知识检索能力标准化输出给任意 MCP 客户端，无需为每个 AI 客户端重复写适配；工具层只做参数校验，业务逻辑完全复用 Orchestrator / RagService，避免双份实现。
   - 用了什么技术：Spring MVC `SseEmitter`、`ConcurrentHashMap` 会话表、Java 虚拟线程执行请求、15s 心跳保活、`Tool` 统一接口与参数 Schema。

4. **Chat 与 Embedding 模型解耦**
   - 做了什么：Chat 走 DeepSeek OpenAI 兼容接口，Embedding 走本地 Ollama `bge-m3`，独立手动装配 `OpenAiEmbeddingModel` Bean。
   - 解决什么问题：不同厂商协议入口不同，解耦后可独立替换任意一端模型而不影响业务代码；本地 Embedding 降低向量化成本与数据外泄风险。
   - 用了什么技术：Spring AI `OpenAiApi` / `OpenAiEmbeddingModel`、`@ConfigurationProperties` 配置绑定。

5. **容器化一键部署**
   - 做了什么：多阶段 `Dockerfile` 构建可执行 jar；`docker-compose.yml` 编排 MySQL、PostgreSQL(PGVector)、Redis、RabbitMQ、Ollama、应用，并内置健康检查与启动依赖顺序。
   - 解决什么问题：新机器无需手工安装中间件、建库建表、灌演示数据与拉取 Embedding 模型，`docker compose up -d --build` 一条命令即可跑通全部功能。
   - 用了什么技术：Docker 多阶段构建、Compose `depends_on: condition: service_healthy`、自动拉取 `bge-m3`、`.env` 注入敏感配置、Spring Boot 自动建表与 demo 面经灌库。

---

## 七、快速启动指南

### 环境要求

- Docker 20.10+ 与 Docker Compose v2（`docker compose version` 可用）
- 建议内存 ≥ 8GB（Ollama `bge-m3` 约占 1.2GB 模型文件）
- 可访问 Docker Hub 与 DeepSeek API 的网络

### 启动步骤

```bash
# 1. 准备环境变量（填入真实的 DeepSeek API Key）
cp .env.example .env
#    编辑 .env，至少设置 DEEPSEEK_API_KEY=sk-xxxx

# 2. 一键构建并启动全部服务
docker compose up -d --build

# 3. 等待健康检查通过（首次启动需拉取 bge-m3 模型，约 1-3 分钟）
docker compose ps
curl http://localhost:8080/health
```

首次启动会自动完成：MySQL 建库与业务表初始化（JPA `ddl-auto: update`）、PGVector 向量表与 HNSW 索引创建、`knowledge/demo.md` 演示面经灌库、Ollama 拉取 `bge-m3` 模型。

### 服务地址

| 服务 | 地址 | 说明 |
|---|---|---|
| 主服务 | http://localhost:8080 | Spring Boot 应用 |
| 接口文档 | http://localhost:8080/doc.html | Knife4j UI（原始 OpenAPI：`/v3/api-docs`） |
| 健康检查 | http://localhost:8080/health | 容器健康探针 |
| MCP SSE | `GET /mcp/sse`、`POST /mcp/message` | 与主服务同端口 |
| MySQL | `localhost:3306` | 库 `interview_copilot` |
| PostgreSQL | `localhost:5432` | 库 `interview_copilot`（pgvector） |
| Redis | `localhost:6379` | 会话记忆 |
| RabbitMQ | `localhost:5672` | 管理台 http://localhost:15672 |
| Ollama | `localhost:11434` | Embedding 模型服务 |

### 默认账号

- 应用本身无登录与鉴权，调用接口无需账号。
- 中间件默认账号（可在 `.env` 中覆盖）：
  - MySQL：`ic / ic123`（root：`root123`）
  - PostgreSQL：`ic / ic123`
  - RabbitMQ：`ic / ic123`

### 常用运维命令

```bash
docker compose logs -f app      # 查看应用日志
docker compose down             # 停止并移除容器（保留数据卷）
docker compose down -v          # 连同数据卷一起清理
```

### 本地开发（不使用容器启动应用）

```bash
mvn -DskipTests package
# 需要本机已启动中间件，并导出 DEEPSEEK_API_KEY
java -jar interview-web/target/interview-web-0.0.1-SNAPSHOT.jar

# 独立运行 MCP STDIO Server（默认 stdio，设置 MCP_TRANSPORT=sse 时监听 8081）
java -jar interview-mcp/target/interview-mcp-0.0.1-SNAPSHOT-exec.jar
```

---

## 八、目录结构说明

```text
hello-agent/
├── docker/
│   └── maven-settings.xml        # 容器构建时使用的 Maven 镜像配置
├── Dockerfile                    # 多阶段构建：Maven 编译 -> JRE 运行
├── docker-compose.yml            # 一键编排 MySQL / PG / Redis / RabbitMQ / Ollama / App
├── .env.example                  # 环境变量示例（API Key、中间件账号）
├── pom.xml                       # 父 POM：统一依赖版本与模块管理
├── interview-common/             # 通用返回体 Result、BizException、Tool 抽象，不依赖内部模块
├── interview-model/              # 实体、枚举、DTO（依赖 common）
├── interview-dao/                # 数据访问：JPA 文档记录、PGVector Store、词法检索、Redis 会话记忆
├── interview-rag/                # A 层：文档切片、Embedding、混合检索、RAG 问答（SSE）
├── interview-agent/              # B 层：状态机 + 多 Agent 编排（出题/检索/追问/评分）+ Tool 注册
├── interview-mcp/                # C 层：MCP Server（JSON-RPC 2.0，SSE + STDIO 双传输）
└── interview-web/                # 启动模块：REST Controller、配置、Swagger、demo 数据初始化
```

模块依赖方向：`web → mcp → agent → rag → dao → model → common`，依赖单向无环。

---

## 九、后续规划

- 增加前端页面：流式聊天窗口、面试对话面板、知识库上传管理。
- 面试流程流式化：将 Agent 的检索、追问、评分过程通过 SSE 实时推给前端。
- 用户体系与鉴权：面试记录落库、按用户维度统计历史得分与薄弱知识点。
- 检索增强：引入 Rerank 模型与评测集，量化召回率 / 准确率提升。
- 可观测性：接入 Micrometer + Prometheus + Grafana，补齐链路追踪。
- 部署演进：K8s 编排、配置中心、MCP 工具权限治理。
