package com.interview.rag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * RAG 相关配置：切片大小、召回条数等。
 * 对应 application.yml 里的 interview.rag.*
 */
@ConfigurationProperties(prefix="interview.rag")
public class RagProperties {


    /** 向量召回条数 */
    private int topK = 5;

    /**
     * 向量召回最低相似度（0~1，越大越严格）。
     * 不设阈值时向量检索会无脑返回 topK，跨方向/无关问题也会召回无关片段，
     * 导致 RAG 误把无关资料当依据、面试把无关片段当标准答案。
     */
    private double similarityThreshold = 0.55;

    /** 切片 token 大小 */
    private int chunkSize = 500;

    /** 切片重叠 token 数 */
    private int chunkOverlap = 50;

    /** 会话记忆保留的轮数上限（1轮=user+assistant）*/
    private int maxMemoryTurns = 10;

    /** 会话记忆时间*/
    private Duration memoryTtl = Duration.ofMinutes(30);

    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }

    public double getSimilarityThreshold() { return similarityThreshold; }
    public void setSimilarityThreshold(double similarityThreshold) { this.similarityThreshold = similarityThreshold; }

    public int getChunkSize() { return chunkSize; }
    public void setChunkSize(int chunkSize) { this.chunkSize = chunkSize; }

    public int getChunkOverlap() { return chunkOverlap; }
    public void setChunkOverlap(int chunkOverlap) { this.chunkOverlap = chunkOverlap; }

    public int getMaxMemoryTurns() { return maxMemoryTurns; }
    public void setMaxMemoryTurns(int maxMemoryTurns) { this.maxMemoryTurns = maxMemoryTurns; }

    public Duration getMemoryTtl() { return memoryTtl; }
    public void setMemoryTtl(Duration memoryTtl) { this.memoryTtl = memoryTtl; }

    /** 混合检索配置 */
    private Hybrid hybrid = new Hybrid();

    public Hybrid getHybrid() { return hybrid; }
    public void setHybrid(Hybrid hybrid) { this.hybrid = hybrid; }

    public static class Hybrid{


        /** 总开关：关掉即退化为纯向量检索 */
        private boolean enabled = false;

        /** 单路召回条数 */
        private int recallTopK = 20;

        /** 融合后返回条数 */
        private int finalTopK = 10;

        /** RRF 平滑常数，论文推荐 60 */
        private int rrfK = 60;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }

        public int getRecallTopK() { return recallTopK; }
        public void setRecallTopK(int recallTopK) { this.recallTopK = recallTopK; }

        public int getFinalTopK() { return finalTopK; }
        public void setFinalTopK(int finalTopK) { this.finalTopK = finalTopK; }

        public int getRrfK() { return rrfK; }
        public void setRrfK(int rrfK) { this.rrfK = rrfK; }


    }
    /** 切片策略：markdown（按标题语义切）/ token（固定长度） */
    private String splitter = "markdown";

    /** Markdown 单个小节最大字符数，超过则按段落二次切分 */
    private int maxSectionChars = 500;

    public String getSplitter() { return splitter; }
    public void setSplitter(String splitter) { this.splitter = splitter; }

    public int getMaxSectionChars() { return maxSectionChars; }
    public void setMaxSectionChars(int maxSectionChars) { this.maxSectionChars = maxSectionChars; }


}
