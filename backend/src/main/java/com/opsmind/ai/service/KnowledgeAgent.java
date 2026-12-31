package com.opsmind.ai.service;

import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.config.OpsMindProperties;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.common.enums.TicketPriority;
import com.opsmind.common.enums.TicketStatus;
import com.opsmind.knowledge.entity.KbDocument;
import com.opsmind.knowledge.service.KnowledgeService;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.entity.TicketRecord;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 知识总结 Agent：工单处理完成后，把处理过程总结为可复用的知识条目，进入待审核状态
 */
@Slf4j
@Service
public class KnowledgeAgent {

    @Resource
    private KnowledgeService knowledgeService;

    @Resource
    private OpsMindProperties properties;

    private ChatLanguageModel chatModel;

    @PostConstruct
    public void init() {
        OpsMindProperties.Ai ai = properties.getAi();
        if (!ai.available()) {
            return;
        }
        try {
            chatModel = OpenAiChatModel.builder()
                    .baseUrl(ai.getBaseUrl())
                    .apiKey(ai.getApiKey())
                    .modelName(ai.getChatModel())
                    .temperature(0.2)
                    .maxTokens(1024)
                    .timeout(java.time.Duration.ofSeconds(40))
                    .build();
        } catch (Exception e) {
            log.warn("知识总结 Agent 初始化失败，将使用模板总结：{}", e.getMessage());
        }
    }

    public KbDocument summarize(Ticket ticket, List<TicketRecord> records, SysUser operator) {
        String content = buildByTemplate(ticket, records);
        if (chatModel != null) {
            try {
                String prompt = "你是企业 IT 运维知识管理专家。请把下面这次故障处理过程总结成一篇可复用的知识库文档，"
                        + "包含【故障现象】【排查过程】【解决方案】【适用场景】【注意事项】五部分，使用 Markdown，"
                        + "不要编造未出现的信息。\n\n工单信息：\n" + content;
                String text = chatModel.generate(prompt);
                if (text != null && text.length() > 50) {
                    content = text;
                }
            } catch (Exception e) {
                log.warn("大模型总结失败，使用模板总结：{}", e.getMessage());
            }
        }
        String title = "【知识沉淀】" + ticket.getTitle() + "（" + ticket.getTicketNo() + "）";
        return knowledgeService.createDigestDraft(title, content, ticket.getCategory(), ticket.getId(), operator);
    }

    private String buildByTemplate(Ticket ticket, List<TicketRecord> records) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 故障现象\n").append(nullToEmpty(ticket.getDescription())).append("\n\n");
        sb.append("# 故障分类\n").append(TicketCategory.of(ticket.getCategory()).getLabel())
                .append("，优先级 ").append(TicketPriority.of(ticket.getPriority()).getLabel()).append("\n\n");
        sb.append("# 排查过程\n");
        if (records != null && !records.isEmpty()) {
            for (TicketRecord record : records) {
                sb.append("- ").append(record.getOperatorName() == null ? "系统" : record.getOperatorName())
                        .append("：").append(nullToEmpty(record.getContent())).append("\n");
            }
        } else {
            sb.append("- 无详细记录\n");
        }
        sb.append("\n# 解决方案\n").append(nullToEmpty(ticket.getSolution())).append("\n\n");
        if (ticket.getAiSolution() != null && !ticket.getAiSolution().isBlank()) {
            sb.append("# AI 建议方案\n").append(ticket.getAiSolution()).append("\n\n");
        }
        sb.append("# 适用场景\n")
                .append("出现同类").append(TicketCategory.of(ticket.getCategory()).getLabel())
                .append("现象时，可按本文档的排查顺序处理。\n\n");
        sb.append("# 注意事项\n")
                .append("1. 处理前先确认员工已尝试自助排查；\n")
                .append("2. 涉及账号与权限变更的操作需经过审批；\n")
                .append("3. 若问题涉及多人或整层网络，请立即升级为高优先级工单。\n\n");
        sb.append("> 来源工单：").append(ticket.getTicketNo())
                .append("，当前状态：").append(TicketStatus.of(ticket.getStatus()).getLabel());
        return sb.toString();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
