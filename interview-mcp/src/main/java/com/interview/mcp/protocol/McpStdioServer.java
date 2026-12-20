package com.interview.mcp.protocol;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;

/**
 * STDIO 传输层：从 System.in 按行读取 JSON-RPC 报文，
 * 处理结果通过 System.out 输出，每个响应占一行。
 */
@Component
public class McpStdioServer {
    private final static Logger log = LoggerFactory.getLogger(McpStdioServer.class);

    private final McpProtocolHandler handler;
    private final BufferedReader in;
    private final PrintWriter out;

    @Autowired
    public McpStdioServer(McpProtocolHandler handler) {
        this(handler,
                new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)),
                new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true));
    }

    McpStdioServer(McpProtocolHandler handler, BufferedReader in, PrintWriter out) {
        this.handler = handler;
        this.in = in;
        this.out = out;
    }

    public void serve() {
        log.info("[MCP] STDIO server ready, waiting for JSON-RPC on stdin");
        try{
            String line;
            while((line = in.readLine())!= null){
                if(line.isBlank()){
                    continue;
                }
                String response = handler.handleLine(line);
                //notification 不输出响应
                if(response!=null){
                    out.println(response);
                    out.flush();
                }
            }
        }catch(IOException e){
            log.error("[MCP]读取stdin失败",e);
        }finally{
            out.flush();
            log.info("[MCP] stdin closed,server exiting");
        }
    }
}
