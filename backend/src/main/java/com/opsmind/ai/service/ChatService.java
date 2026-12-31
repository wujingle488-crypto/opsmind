package com.opsmind.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opsmind.ai.entity.AgentStep;
import com.opsmind.ai.entity.ChatMessage;
import com.opsmind.ai.entity.ChatSession;
import com.opsmind.ai.mapper.AgentStepMapper;
import com.opsmind.ai.mapper.ChatMessageMapper;
import com.opsmind.ai.mapper.ChatSessionMapper;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.common.exception.BizException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 会话与消息存储
 */
@Slf4j
@Service
public class ChatService {

    @Resource
    private ChatSessionMapper sessionMapper;

    @Resource
    private ChatMessageMapper messageMapper;

    @Resource
    private AgentStepMapper stepMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public ChatSession resolveSession(Long sessionId, SysUser user, String question) {
        if (sessionId != null) {
            ChatSession session = sessionMapper.selectById(sessionId);
            if (session == null) {
                throw new BizException("会话不存在");
            }
            if (!session.getUserId().equals(user.getId())) {
                throw new BizException(403, "无权访问该会话");
            }
            return session;
        }
        ChatSession session = new ChatSession();
        session.setUserId(user.getId());
        session.setTitle(titleOf(question));
        session.setCreateTime(LocalDateTime.now());
        session.setUpdateTime(LocalDateTime.now());
        sessionMapper.insert(session);
        return session;
    }

    public List<ChatSession> listSessions(Long userId) {
        return sessionMapper.selectList(Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getUserId, userId)
                .orderByDesc(ChatSession::getUpdateTime));
    }

    public ChatSession getSession(Long id, SysUser user) {
        ChatSession session = sessionMapper.selectById(id);
        if (session == null) {
            throw new BizException("会话不存在");
        }
        if (!session.getUserId().equals(user.getId())) {
            throw new BizException(403, "无权访问该会话");
        }
        return session;
    }

    public void deleteSession(Long id, SysUser user) {
        getSession(id, user);
        sessionMapper.deleteById(id);
        messageMapper.delete(Wrappers.<ChatMessage>lambdaQuery().eq(ChatMessage::getSessionId, id));
        stepMapper.delete(Wrappers.<AgentStep>lambdaQuery().eq(AgentStep::getSessionId, id));
    }

    /** 会话详情：消息 + Agent 步骤 + 引用来源 */
    public List<Map<String, Object>> messages(Long sessionId) {
        List<ChatMessage> messages = messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByAsc(ChatMessage::getId));
        List<AgentStep> steps = stepMapper.selectList(Wrappers.<AgentStep>lambdaQuery()
                .eq(AgentStep::getSessionId, sessionId)
                .orderByAsc(AgentStep::getSeq));
        List<Map<String, Object>> result = new ArrayList<>();
        for (ChatMessage message : messages) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", message.getId());
            item.put("role", message.getRole());
            item.put("content", message.getContent());
            item.put("createTime", message.getCreateTime());
            item.put("references", readJson(message.getReferencesJson()));
            item.put("toolCalls", readJson(message.getToolCalls()));
            if ("assistant".equals(message.getRole())) {
                List<Map<String, Object>> own = new ArrayList<>();
                for (AgentStep step : steps) {
                    if (message.getId().equals(step.getMessageId())) {
                        Map<String, Object> s = new HashMap<>();
                        s.put("step", step.getStep());
                        s.put("title", step.getTitle());
                        s.put("status", step.getStatus());
                        s.put("detail", step.getDetail());
                        s.put("costMs", step.getCostMs());
                        own.add(s);
                    }
                }
                item.put("steps", own);
            }
            result.add(item);
        }
        return result;
    }

    public ChatMessage saveMessage(Long sessionId, String role, String content, String referencesJson, String toolCalls) {
        ChatMessage message = new ChatMessage();
        message.setSessionId(sessionId);
        message.setRole(role);
        message.setContent(content);
        message.setReferencesJson(referencesJson);
        message.setToolCalls(toolCalls);
        message.setCreateTime(LocalDateTime.now());
        messageMapper.insert(message);
        touch(sessionId);
        return message;
    }

    public Long saveStep(Long sessionId, Long messageId, int seq, String step, String title,
                         String status, String detail, int costMs) {
        AgentStep entity = new AgentStep();
        entity.setSessionId(sessionId);
        entity.setMessageId(messageId);
        entity.setStep(step);
        entity.setTitle(title);
        entity.setStatus(status);
        entity.setDetail(detail);
        entity.setCostMs(costMs);
        entity.setSeq(seq);
        entity.setCreateTime(LocalDateTime.now());
        stepMapper.insert(entity);
        return entity.getId();
    }

    /** 把本次执行步骤绑定到最终回答消息上 */
    public void bindSteps(Long sessionId, Long messageId) {
        stepMapper.update(null, Wrappers.<AgentStep>lambdaUpdate()
                .eq(AgentStep::getSessionId, sessionId)
                .isNull(AgentStep::getMessageId)
                .set(AgentStep::getMessageId, messageId));
    }

    public void touch(Long sessionId) {
        ChatSession session = sessionMapper.selectById(sessionId);
        if (session != null) {
            session.setUpdateTime(LocalDateTime.now());
            sessionMapper.updateById(session);
        }
    }

    public void updateTitle(Long sessionId, String title) {
        ChatSession session = sessionMapper.selectById(sessionId);
        if (session != null) {
            session.setTitle(title);
            sessionMapper.updateById(session);
        }
    }

    private String titleOf(String question) {
        if (!StringUtils.hasText(question)) {
            return "新会话";
        }
        String q = question.replaceAll("\\s+", " ").trim();
        return q.length() > 20 ? q.substring(0, 20) : q;
    }

    private Object readJson(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }
}
