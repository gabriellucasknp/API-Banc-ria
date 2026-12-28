package com.gabrielsoares.banking.transaction.messaging;

import com.gabrielsoares.banking.common.event.TransactionEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TransactionEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String routingKey;

    public TransactionEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${messaging.transactions.exchange:banking.transactions.exchange}") String exchange,
            @Value("${messaging.transactions.routing-key:transaction.completed}") String routingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    public void publish(TransactionEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, event);
        } catch (Exception ex) {
            log.warn("Falha ao publicar evento de transação {} no RabbitMQ: {}", event.transactionId(), ex.getMessage());
        }
    }
}
