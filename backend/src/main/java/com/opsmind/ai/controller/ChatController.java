package com.opsmind.ai.controller;

import com.opsmind.ai.dto.ChatRequest;
import com.opsmind.ai.entity.ChatSession;
import com.opsmind.ai.service.AgentOrchestrator;
import com.opsmind.ai.service.ChatService;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.auth.service.AuthService;
import com.opsmind.common.api.Result;
import com.opsmind.common.exception.BizException;
import com.opsmind.ticket.dto.TicketCreateRequest;
import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

@Tag(name = "AI 智能问答")
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    @Resource
    private ChatService chatService;

    @Resource
    private AgentOrchestrator agentOrchestrator;

    @Resource
    private AuthService authService;

    @Resource
    private TicketService ticketService;

    @Resource(name = "chatExecutor")
    private ExecutorService chatExecutor;

    @Operation(summary = "创建会话")
    @PostMapping("/sessions")
    public Result<ChatSession> createSession(@RequestParam(required = false) String title) {
        SysUser user = authService.currentUser();
        ChatSession session = chatService.resolveSession(null, user, title == null ? "新会话" : title);
        return Result.ok(session);
    }

    @Operation(summary = "我的会话列表")
    @GetMapping("/sessions")
    public Result<List<ChatSession>> sessions() {
        return Result.ok(chatService.listSessions(authService.currentUser().getId()));
    }

    @Operation(summary = "会话消息记录")
    @GetMapping("/sessions/{id}/messages")
    public Result<List<Map<String, Object>>> messages(@PathVariable Long id) {
        chatService.getSession(id, authService.currentUser());
        return Result.ok(chatService.messages(id));
    }

    @Operation(summary = "删除会话")
    @DeleteMapping("/sessions/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        chatService.deleteSession(id, authService.currentUser());
        return Result.ok();
    }

    @Operation(summary = "AI 对话（SSE 流式输出）")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody ChatRequest request) {
        SysUser user = authService.currentUser();
        SseEmitter emitter = new SseEmitter(180_000L);
        chatExecutor.execute(() -> agentOrchestrator.stream(request, user, emitter));
        return emitter;
    }

    @Operation(summary = "未解决转人工：把对话整理为工单并智能派单")
    @PostMapping("/sessions/{id}/transfer")
    public Result<Ticket> transfer(@PathVariable Long id) {
        SysUser user = authService.currentUser();
        ChatSession session = chatService.getSession(id, user);
        String question = lastUserQuestion(chatService, id);
        if (question == null) {
            throw new BizException("会话中还没有问题，无法转人工");
        }
        TicketCreateRequest request = new TicketCreateRequest();
        request.setTitle(titleOf(question));
        request.setDescription(question);
        request.setSessionId(session.getId());
        request.setAiSummary("AI 已尝试解答但未解决，自动整理对话内容为工单");
        Ticket ticket = ticketService.create(request, user, "AI");
        // 自动派单：按故障类型与工程师负载推荐处理人
        ticket = ticketService.autoAssign(ticket.getId(), user);
        session.setTicketId(ticket.getId());
        chatService.saveMessage(session.getId(), "assistant",
                "已为你创建工单 **" + ticket.getTicketNo() + "**，故障类型："
                        + ticket.getCategory() + "，已自动派单给 " + ticket.getEngineerName()
                        + "（" + ticket.getDept() + "），可在【工单管理】中查看进度。", null, null);
        return Result.ok(ticket);
    }

    @Operation(summary = "问题已解决（AI 自助解决，不占用人工工时）")
    @PostMapping("/sessions/{id}/resolved")
    public Result<Void> resolved(@PathVariable Long id, @RequestParam(required = false) Long ticketId) {
        ChatSession session = chatService.getSession(id, authService.currentUser());
        Long target = ticketId != null ? ticketId : session.getTicketId();
        if (target != null) {
            ticketService.aiResolve(target, "AI 建议方案已解决");
        }
        chatService.saveMessage(session.getId(), "assistant",
                "很高兴问题已经解决。本次解决方案会在人工确认后沉淀到知识库，帮助更多同事快速解决同类问题。", null, null);
        return Result.ok();
    }

    private String lastUserQuestion(ChatService chatService, Long sessionId) {
        List<Map<String, Object>> messages = chatService.messages(sessionId);
        for (int i = messages.size() - 1; i >= 0; i--) {
            if ("user".equals(messages.get(i).get("role"))) {
                return String.valueOf(messages.get(i).get("content"));
            }
        }
        return null;
    }

    private String titleOf(String question) {
        String title = question.replaceAll("\\s+", " ");
        return title.length() > 40 ? title.substring(0, 40) + "…" : title;
    }
}
