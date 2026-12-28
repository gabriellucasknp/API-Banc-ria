package com.gabrielsoares.banking.notification.service;

import com.gabrielsoares.banking.common.event.TransactionEvent;
import com.gabrielsoares.banking.common.exception.ResourceNotFoundException;
import com.gabrielsoares.banking.common.exception.UnauthorizedAccessException;
import com.gabrielsoares.banking.notification.domain.entity.Notification;
import com.gabrielsoares.banking.notification.dto.NotificationResponse;
import com.gabrielsoares.banking.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public NotificationResponse recordFromTransaction(TransactionEvent event) {
        String title = "Movimentação bancária: " + event.type();
        String message = String.format("Operação %s no valor de R$ %s (%s).",
                event.type(), event.amount(), event.description());
        Notification saved = notificationRepository.save(
                new Notification(event.customerId(), event.transactionId(), title, message)
        );
        return NotificationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listMyNotifications(UUID customerId, Pageable pageable) {
        return notificationRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable)
                .map(NotificationResponse::from);
    }

    @Transactional
    public NotificationResponse markAsRead(UUID notificationId, UUID customerId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notificação não encontrada"));
        if (!notification.getCustomerId().equals(customerId)) {
            throw new UnauthorizedAccessException("Você não tem permissão para alterar esta notificação");
        }
        notification.markAsRead();
        return NotificationResponse.from(notificationRepository.save(notification));
    }
}
