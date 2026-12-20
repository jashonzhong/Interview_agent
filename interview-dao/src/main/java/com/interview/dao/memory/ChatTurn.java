package com.interview.dao.memory;

/**
 * 一条会话记录
 * role 取 user/assistant，和LLM 的role对齐
 */
public record  ChatTurn(String role,String content) {

    public static ChatTurn user(String content){
        return new ChatTurn("user",content);
    }

    public static ChatTurn assistant(String content){
        return new ChatTurn("assistant",content);
    }
}
