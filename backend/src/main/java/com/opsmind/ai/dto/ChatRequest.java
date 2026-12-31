package com.opsmind.ai.dto;

import lombok.Data;

/**
 * 对话请求
 */
@Data
public class ChatRequest {

    private Long sessionId;

    private String question;

    /** 是否自动创建工单（AI 判断需要转人工时） */
    private Boolean autoCreateTicket;
}
