package com.opsmind.ticket.mq;

import com.opsmind.ticket.entity.Ticket;
import com.opsmind.ticket.service.TicketNoticeService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Component
public class TicketAssignPublisher {

    @Resource
    private RabbitTemplate rabbitTemplate;

    @Resource
    private TicketNoticeService ticketNoticeService;

    public void publishAfterCommit(Ticket ticket) {
        Ticket snapshot = copy(ticket);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(snapshot);
                }
            });
            return;
        }
        send(snapshot);
    }

    private void send(Ticket ticket) {
        TicketAssignMessage message = new TicketAssignMessage();
        message.setTicketId(ticket.getId());
        message.setTicketNo(ticket.getTicketNo());
        message.setTitle(ticket.getTitle());
        message.setPriority(ticket.getPriority());
        message.setEngineerId(ticket.getEngineerId());
        message.setEngineerName(ticket.getEngineerName());
        try {
            rabbitTemplate.convertAndSend(RabbitMqConfig.EXCHANGE, RabbitMqConfig.ROUTING_KEY, message);
            log.info("派单消息已投递 RabbitMQ：{} -> {}", ticket.getTicketNo(), ticket.getEngineerName());
        } catch (Exception e) {
            log.warn("RabbitMQ 投递失败，改为直接写入通知：{}", e.getMessage());
            ticketNoticeService.createFromAssign(ticket);
        }
    }

    private Ticket copy(Ticket ticket) {
        Ticket snapshot = new Ticket();
        snapshot.setId(ticket.getId());
        snapshot.setTicketNo(ticket.getTicketNo());
        snapshot.setTitle(ticket.getTitle());
        snapshot.setPriority(ticket.getPriority());
        snapshot.setEngineerId(ticket.getEngineerId());
        snapshot.setEngineerName(ticket.getEngineerName());
        return snapshot;
    }
}
