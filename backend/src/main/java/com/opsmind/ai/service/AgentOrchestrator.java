package com.opsmind.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmind.ai.dto.ChatRequest;
import com.opsmind.ai.entity.ChatMessage;
import com.opsmind.ai.entity.ChatSession;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.config.OpsMindProperties;
import com.opsmind.common.enums.TicketCategory;
import com.opsmind.knowledge.service.KnowledgeService;
import com.opsmind.knowledge.service.VectorStoreService;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.service.TicketService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 调度中心
 * 固定流水线：意图识别 → 故障分类 → 知识检索(RAG) → 历史工单召回 → 生成方案 → 记录执行过程
 * 每一步都会通过 SSE 推送到前端，形成可解释的执行链路。
 */
@Slf4j
@Service
public class AgentOrchestrator {

    @Resource
    private ChatService chatService;

    @Resource
    private KnowledgeService knowledgeService;

    @Resource
    private TicketService ticketService;

    @Resource
    private LlmAgentService llmAgentService;

    @Resource
    private OpsMindProperties properties;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final List<String> createTicketKeywords = List.of("报修", "提交工单", "创建工单", "建工单", "转人工", "帮我修", "派人来");
    private final List<String> queryTicketKeywords = List.of("工单", "进度", "处理完", "处理到", "状态", "派给谁",
            "修好了吗", "指派", "派给", "改派", "转给", "交给", "派单", "谁在处理", "运维人员");

    /** 个人历史类问题：走用户画像（长记忆），不做知识检索 */
    private final List<String> profileKeywords = List.of("我之前", "我遇到", "我报过", "我的历史", "我经常", "我提交过哪些");

    public void stream(ChatRequest request, SysUser user, SseEmitter emitter) {
        try {
            String question = request.getQuestion() == null ? "" : request.getQuestion().trim();
            ChatSession session = chatService.resolveSession(request.getSessionId(), user, question);
            chatService.saveMessage(session.getId(), "user", question, null, null);
            send(emitter, "session", Map.of("sessionId", session.getId(), "title", session.getTitle()));

            int seq = 0;
            long start = System.currentTimeMillis();

            // 1. 意图识别
            String intent = detectIntent(question);
            long t = System.currentTimeMillis();
            Map<String, Object> intentStep = step(session.getId(), ++seq, "INTENT", "识别用户意图",
                    intentLabel(intent), (int) (System.currentTimeMillis() - t));
            send(emitter, "step", intentStep);

            // 2. 故障分类
            t = System.currentTimeMillis();
            TicketCategory category = TicketCategory.detectByKeyword(question);
            Map<String, Object> categoryStep = step(session.getId(), ++seq, "CLASSIFY", "故障分类",
                    "归类为「" + category.getLabel() + "」", (int) (System.currentTimeMillis() - t));
            send(emitter, "step", categoryStep);

            // 3. RAG 知识检索
            t = System.currentTimeMillis();
            List<VectorStoreService.RetrievedSegment> segments = isTicketOrProfile(intent)
                    ? List.of() : knowledgeService.retrieveReranked(question);
            String ragDetail = segments.isEmpty() ? "知识库未命中相关片段"
                    : (knowledgeService.rerankEnabled() ? "三路融合召回后精排保留 " : "三路融合命中 ")
                    + segments.size() + " 条：" + segments.stream()
                    .map(s -> "《" + s.title() + "》").distinct().reduce((a, b) -> a + "、" + b).orElse("");
            send(emitter, "step", step(session.getId(), ++seq, "RETRIEVE", "检索企业知识库",
                    ragDetail, (int) (System.currentTimeMillis() - t)));

            // 4. 历史相似工单召回
            t = System.currentTimeMillis();
            List<Ticket> similar = isTicketOrProfile(intent) ? List.of()
                    : ticketService.similar(category.name(), null, 3);
            send(emitter, "step", step(session.getId(), ++seq, "SIMILAR", "匹配历史相似工单",
                    similar.isEmpty() ? "暂无相似历史工单"
                            : "匹配 " + similar.size() + " 条：" + similar.stream()
                            .map(Ticket::getTicketNo).reduce((a, b) -> a + "、" + b).orElse(""),
                    (int) (System.currentTimeMillis() - t)));

            // 5. 生成解决方案
            List<Ticket> myTickets = "QUERY_TICKET".equals(intent)
                    ? ticketService.recentByReporter(user.getId(), 5) : List.of();
            AgentContext context = new AgentContext();
            context.setSession(session);
            context.setUser(user);
            context.setQuestion(question);
            context.setIntent(intent);
            context.setCategory(category.name());
            context.setSegments(segments);
            context.setSimilarTickets(similar);
            context.setMyTickets(myTickets);

            t = System.currentTimeMillis();
            Map<String, Object> generateStep = step(session.getId(), ++seq, "GENERATE", "分析故障原因并生成方案",
                    llmAgentService.enabled() ? "调用大模型生成回答" : "使用本地知识推理生成回答", 0);
            send(emitter, "step", Map.of("step", "GENERATE", "title", "分析故障原因并生成方案",
                    "status", "RUNNING", "detail", "正在生成…"));

            StringBuilder answer = new StringBuilder();
            List<Map<String, Object>> toolCalls = new ArrayList<>();
            llmAgentService.stream(context, new LlmAgentService.StreamHandler() {
                @Override
                public void onDelta(String token) {
                    send(emitter, "delta", Map.of("content", token));
                }

                @Override
                public void onToolCall(Map<String, Object> toolCall) {
                    toolCalls.add(toolCall);
                    send(emitter, "tool", toolCall);
                    send(emitter, "step", Map.of("step", "TOOL", "title", "调用业务工具",
                            "status", "DONE",
                            "detail", "调用 " + toolCall.get("tool") + " 完成业务操作"));
                }
            }, answer);

            generateStep.put("costMs", (int) (System.currentTimeMillis() - t));
            send(emitter, "step", generateStep);

            // 6. 保存回答
            List<Map<String, Object>> references = buildReferences(segments);
            ChatMessage message = chatService.saveMessage(session.getId(), "assistant", answer.toString(),
                    toJson(references), toJson(toolCalls));
            chatService.bindSteps(session.getId(), message.getId());

            send(emitter, "references", references);
            Map<String, Object> done = new LinkedHashMap<>();
            done.put("messageId", message.getId());
            done.put("sessionId", session.getId());
            done.put("content", answer.toString());
            done.put("costMs", (int) (System.currentTimeMillis() - start));
            done.put("mode", llmAgentService.mode());
            done.put("toolCalls", toolCalls);
            send(emitter, "done", done);
            emitter.complete();
        } catch (Exception e) {
            log.error("Agent 执行失败", e);
            try {
                send(emitter, "error", Map.of("message", "AI 服务异常：" + e.getMessage()));
                emitter.complete();
            } catch (Exception ignored) {
                emitter.completeWithError(e);
            }
        }
    }

    private List<Map<String, Object>> buildReferences(List<VectorStoreService.RetrievedSegment> segments) {
        List<Map<String, Object>> references = new ArrayList<>();
        for (VectorStoreService.RetrievedSegment segment : segments) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("docId", segment.docId());
            item.put("title", segment.title());
            item.put("category", segment.category());
            item.put("score", Math.round(segment.score() * 100) / 100.0);
            item.put("text", segment.text().length() > 220
                    ? segment.text().substring(0, 220) + "…" : segment.text());
            references.add(item);
        }
        return references;
    }

    private String detectIntent(String question) {
        if (queryTicketKeywords.stream().anyMatch(question::contains)) {
            return "QUERY_TICKET";
        }
        if (profileKeywords.stream().anyMatch(question::contains)) {
            return "PROFILE_QUERY";
        }
        if (createTicketKeywords.stream().anyMatch(question::contains)) {
            return "CREATE_TICKET";
        }
        return "KNOWLEDGE_QA";
    }

    private boolean isTicketOrProfile(String intent) {
        return "QUERY_TICKET".equals(intent) || "PROFILE_QUERY".equals(intent);
    }

    private String intentLabel(String intent) {
        return switch (intent) {
            case "QUERY_TICKET" -> "工单进度查询";
            case "PROFILE_QUERY" -> "个人历史回顾";
            case "CREATE_TICKET" -> "故障报修（需要创建工单）";
            default -> "知识库问答";
        };
    }

    private Map<String, Object> step(Long sessionId, int seq, String step, String title, String detail, int costMs) {
        chatService.saveStep(sessionId, null, seq, step, title, "DONE", detail, costMs);
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("step", step);
        event.put("title", title);
        event.put("status", "DONE");
        event.put("detail", detail);
        event.put("costMs", costMs);
        return event;
    }

    private void send(SseEmitter emitter, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data, org.springframework.http.MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            log.debug("SSE 连接已关闭：{}", e.getMessage());
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }
}
