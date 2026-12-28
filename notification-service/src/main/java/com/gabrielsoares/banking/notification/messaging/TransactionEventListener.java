package com.gabrielsoares.banking.notification.messaging;

import com.gabrielsoares.banking.common.event.TransactionEvent;
import com.gabrielsoares.banking.notification.service.NotificationService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class TransactionEventListener {

    private final NotificationService notificationService;

    public TransactionEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = "${messaging.notifications.queue:banking.notifications.queue}")
    public void onTransactionEvent(TransactionEvent event) {
        notificationService.recordFromTransaction(event);
    }
}
