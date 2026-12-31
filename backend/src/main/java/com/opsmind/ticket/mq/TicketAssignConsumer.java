package com.opsmind.ticket.mq;

import com.opsmind.ticket.service.TicketNoticeService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TicketAssignConsumer {

    @Resource
    private TicketNoticeService ticketNoticeService;

    @RabbitListener(queues = RabbitMqConfig.QUEUE)
    public void onAssigned(TicketAssignMessage message) {
        ticketNoticeService.createFromMessage(message);
        log.info("已消费派单消息：{} -> {}", message.getTicketNo(), message.getEngineerName());
    }
}
