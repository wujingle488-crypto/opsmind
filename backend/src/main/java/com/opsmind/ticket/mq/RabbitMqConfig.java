package com.opsmind.ticket.mq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String EXCHANGE = "opsmind.ticket";
    public static final String QUEUE = "opsmind.ticket.assign";
    public static final String ROUTING_KEY = "ticket.assigned";

    @Bean
    public DirectExchange ticketExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue ticketAssignQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding ticketAssignBinding(Queue ticketAssignQueue, DirectExchange ticketExchange) {
        return BindingBuilder.bind(ticketAssignQueue).to(ticketExchange).with(ROUTING_KEY);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
