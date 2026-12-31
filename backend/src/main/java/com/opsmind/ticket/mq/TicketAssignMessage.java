package com.opsmind.ticket.mq;

import lombok.Data;

@Data
public class TicketAssignMessage {

    private Long ticketId;
    private String ticketNo;
    private String title;
    private String priority;
    private Long engineerId;
    private String engineerName;
}
