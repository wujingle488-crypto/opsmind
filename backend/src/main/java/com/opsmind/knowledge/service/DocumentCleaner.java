package com.opsmind.knowledge.service;

import com.opsmind.common.config.OpsMindProperties;
import dev.langchain4j.model.openai.OpenAiChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 文档清洗：入库前用大模型把原始资料整理成"适用场景 / 排查步骤 / 注意事项"结构，
 * 提升分块后的语义密度与检索命中率；未配置大模型时原样返回，保证离线可用。
 */
@Slf4j
@Component
public class DocumentCleaner {

    private static final String PROMPT = """
            你是企业 IT 运维知识库的整理助手。请把下面的原始资料改写成结构化知识条目，要求：
            1. 保留全部事实信息，不要增加原文没有的内容；
            2. 按"适用场景 / 操作步骤 / 注意事项"三部分组织，操作步骤用有序列表；
            3. 不要输出前言、结语与解释，直接输出整理后的正文；
            4. 使用简体中文。

            原始资料：
            %s
            """;

    private final OpenAiChatModel chatModel;

    public DocumentCleaner(OpsMindProperties properties) {
        OpsMindProperties.Ai ai = properties.getAi();
        this.chatModel = ai.available()
                ? OpenAiChatModel.builder()
                .baseUrl(ai.getBaseUrl())
                .apiKey(ai.getApiKey())
                .modelName(ai.getChatModel())
                .temperature(0.1)
                .maxTokens(2000)
                .timeout(java.time.Duration.ofSeconds(40))
                .logRequests(false)
                .logResponses(false)
                .build()
                : null;
    }

    public String clean(String title, String content) {
        if (chatModel == null || content == null || content.length() < 200) {
            return content;
        }
        try {
            String cleaned = chatModel.generate(String.format(PROMPT, content));
            if (cleaned == null || cleaned.isBlank()) {
                return content;
            }
            log.info("文档《{}》已完成结构化清洗：{} 字 → {} 字", title, content.length(), cleaned.length());
            return cleaned;
        } catch (Exception e) {
            log.warn("文档清洗失败，使用原文入库：{}", e.getMessage());
            return content;
        }
    }
}
