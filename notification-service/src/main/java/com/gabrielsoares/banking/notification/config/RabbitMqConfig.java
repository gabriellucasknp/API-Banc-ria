package com.gabrielsoares.banking.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    @Bean
    public TopicExchange transactionsExchange(
            @Value("${messaging.transactions.exchange:banking.transactions.exchange}") String exchange
    ) {
        return new TopicExchange(exchange, true, false);
    }

    @Bean
    public Queue notificationsQueue(
            @Value("${messaging.notifications.queue:banking.notifications.queue}") String queue
    ) {
        return new Queue(queue, true);
    }

    @Bean
    public Binding notificationsBinding(
            Queue notificationsQueue,
            TopicExchange transactionsExchange,
            @Value("${messaging.transactions.routing-key:transaction.completed}") String routingKey
    ) {
        return BindingBuilder.bind(notificationsQueue).to(transactionsExchange).with(routingKey);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
