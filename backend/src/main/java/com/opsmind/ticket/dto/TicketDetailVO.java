package com.opsmind.ticket.dto;

import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.entity.TicketRecord;
import lombok.Data;

import java.util.List;

/**
 * 工单详情（含流转记录）
 */
@Data
public class TicketDetailVO {

    private Ticket ticket;

    private String categoryLabel;

    private String priorityLabel;

    private String statusLabel;

    private List<TicketRecord> records;
}
