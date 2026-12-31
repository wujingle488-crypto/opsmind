package com.opsmind.ai.service;

import com.opsmind.ai.entity.ChatSession;
import com.opsmind.auth.entity.SysUser;
import com.opsmind.knowledge.service.VectorStoreService;
import com.opsmind.ticket.entity.Ticket;
import lombok.Data;

import java.util.List;

/**
 * 单轮对话的上下文
 */
@Data
public class AgentContext {

    private ChatSession session;

    private SysUser user;

    private String question;

    private String intent;

    private String category;

    private List<VectorStoreService.RetrievedSegment> segments;

    private List<Ticket> similarTickets;

    private List<Ticket> myTickets;
}
