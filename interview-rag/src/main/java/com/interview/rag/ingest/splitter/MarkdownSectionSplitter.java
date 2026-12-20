package com.interview.rag.ingest.splitter;

import com.interview.rag.config.RagProperties;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Markdown 语义切片：按 # / ## / ### 标题层级把文档切成"一个小节 = 一个知识点"。
 *
 * 三条规则：
 * 1. 进入新的同级或更高级标题时，收尾上一节；
 * 2. 单个小节超过 maxSectionChars 时，先按空行分段合并，仍超长再硬切；
 * 3. 标题路径（Redis 面试 > 缓存穿透）写入元数据，并作为切片正文前缀，
 *    让 Embedding 和词法检索都能"看到"标题，等价于给标题加权。
 *
 * 代码块（``` / ~~~）内部的 # 不会被识别为标题。
 */
@Component
public class MarkdownSectionSplitter implements ChunkSplitter{

    private static final Pattern HEADING = Pattern.compile("^(#{1,6})\\s+(.+?)\\s*$");
    private static final Pattern FENCE = Pattern.compile("^\\s*(```|~~~)");
    private static final int MAX_LEVEL = 6;

    private final RagProperties props;

    public MarkdownSectionSplitter(RagProperties props){
        this.props=props;
    }


    @Override
    public String name() {
        return "markdown";
    }

    @Override
    public List<Document> split(String text, Map<String, Object> baseMetadata) {
        List<Document> chunks=new ArrayList<>();
        for(Section section:parseSections(text)){
            for(String part: splitLongSection(section.body())){
                if(!part.isBlank()){
                    chunks.add(toDocument(section,part,baseMetadata));
                }
            }
        }
        return chunks;
    }

    private Document toDocument(Section section, String body, Map<String, Object> baseMetadata) {
        Map<String, Object> metadata = new HashMap<>(baseMetadata);
        metadata.put("headingPath", section.path());
        metadata.put("sectionTitle", section.title());
        metadata.put("headingLevel", section.level());
        metadata.put("charCount", body.length());

        // 标题作为正文前缀：Embedding 会把它算进语义，等价于标题加权
        String prefix = section.path().isBlank() ? "" : "【章节：" + section.path() + "】\n";
        return new Document(prefix + body, metadata);
    }

    /**超长小节二次切分：先按空行分段贪心合并，单段仍超长则硬切*/
    private List<String> splitLongSection(String body) {
        int max = props.getMaxSectionChars();
        if(body.length()<=max){
            return List.of(body);
        }

        List<String> result = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();

        for(String paragraph : body.split("\\n{2,}")){
            String p = paragraph.strip();
            if(p.isEmpty()){
                continue;
            }
            if(!buffer.isEmpty()&&buffer.length()+p.length()+2>max){
                result.add(buffer.toString().strip());
                buffer.setLength(0);
            }
            if(p.length()>max){
                if(!buffer.isEmpty()){
                    result.add(buffer.toString().strip());
                    buffer.setLength(0);
                }
                for(int i =0;i<p.length();i+=max){
                    result.add(p.substring(i, Math.min(p.length(), i + max)));
                }
            }else{
                if(!buffer.isEmpty()){
                    buffer.append("\n\n");
                }
                buffer.append(p);
            }
        }
        if(!buffer.isEmpty()){
            result.add(buffer.toString().strip());
        }
        return result;
    }

    //按标题切出小节,TODO 了解Matcher
    private List<Section> parseSections(String text) {
        List<Section> sections = new ArrayList<>();
        String[] stack = new String[MAX_LEVEL+1];
        StringBuilder body = new StringBuilder();

        int currenlevel = 0;
        String currentTitle = "";
        String currentPath = "";
        boolean inFence = false;

        for(String rawLine : text.split("\\R",-1)){
            String line =rawLine.stripTrailing();

            if(FENCE.matcher(line).find()){
                inFence = !inFence;
                continue;
            }

            Matcher m = inFence?null : HEADING.matcher(line);
            if(m != null && m.matches()){
                //收尾上一节
                sections.add(new Section(currenlevel,currentTitle,currentPath,body.toString().strip()));
                body.setLength(0);

                int level = m.group(1).length();
                stack[level] = m.group(2).trim();
                for (int i = level + 1; i <= MAX_LEVEL; i++) {
                    stack[i] = null;                    // 清空更深层，防止路径残留
                }
                currenlevel = level;
                currentTitle = stack[level];
                currentPath = buildPath(stack,level);
            }else{
                body.append(line).append("\n");
            }
        }
        sections.add(new Section(currenlevel,currentTitle,currentPath,body.toString().strip()));
        
        return sections.stream()
                .filter(s->!s.body().isBlank())
                .toList();
    }

    private String buildPath(String[] stack, int level) {
        List<String> parts = new ArrayList<>();
        for(int i= 0;i<=level;i++){
            if(stack[i]!=null){
                parts.add(stack[i]);
            }
        }
        return String.join(" > ",parts);
    }


    private record Section(int level, String title, String path, String body) {
    }
}
