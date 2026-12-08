package com.digitalwallet.notification_service.service;

import com.digitalwallet.notification_service.dto.TransferNotificationEvent;
import com.digitalwallet.notification_service.model.Notification;
import com.digitalwallet.notification_service.model.ProcessedEvent;
import com.digitalwallet.notification_service.repository.NotificationRepository;
import com.digitalwallet.notification_service.repository.ProcessedEventRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;

import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final ProcessedEventRepository processedEventRepository;
    private final NotificationRepository notificationRepository;
    private final TransactionalOperator transactionalOperator;

    public Mono<Void> processTransferNotification(
            TransferNotificationEvent event) {

        log.info("Processing transfer: {}", event.getTransferId());

        return processedEventRepository
                .findByTransferId(event.getTransferId())
                .hasElement()
                .flatMap(alreadyProcessed -> {

                    if (alreadyProcessed) {
                        log.info(
                                "Transfer already processed: {}",
                                event.getTransferId()
                        );
                        return Mono.empty();
                    }

                    return createNotifications(event)
                            .then(markEventAsProcessed(event));
                })
                .as(transactionalOperator::transactional)
                .doOnSuccess(ignored ->
                        log.info("Processing completed: {}", event.getTransferId())
                )
                .doOnError(error ->
                        log.error("Processing failed: {}", event.getTransferId(), error)
                );
    }

    private Mono<Void> createNotifications(TransferNotificationEvent event) {

        double amount = event.getAmountInPaise() / 100.0;

        String transferMessage = String.format(
                "Money Transfer\nFrom: %s\nTo: %s\nAmount: ₹%.2f\nTransfer ID: %s",
                event.getSenderName(),
                event.getReceiverName(),
                amount,
                event.getTransferId()
        );

        Notification senderNotification = new Notification(
                null,
                event.getTransferId(),
                event.getSenderUserId(),
                transferMessage,
                false,
                Instant.now()
        );

        Notification receiverNotification = new Notification(
                null,
                event.getTransferId(),
                event.getReceiverUserId(),
                transferMessage,
                false,
                Instant.now()
        );
        log.info("");
        log.info("========== MONEY TRANSFER ==========");
        log.info("From       : {}", event.getSenderName());
        log.info("To         : {}", event.getReceiverName());
        log.info("Amount     : ₹{}", String.format("%.2f", amount));
        log.info("Transfer ID: {}", event.getTransferId());
        log.info("=====================================");

        return notificationRepository.save(senderNotification)
                .then(notificationRepository.save(receiverNotification))
                .then();
    }
    private Mono<Void> markEventAsProcessed(
            TransferNotificationEvent event) {

        ProcessedEvent processedEvent = new ProcessedEvent(
                null,
                event.getTransferId(),
                Instant.now()
        );

        return processedEventRepository.save(processedEvent)
                .doOnSuccess(saved ->
                        log.info(
                                "Transfer marked as processed: {}",
                                event.getTransferId()
                        )
                )
                .then();
    }
    public Flux<Notification> getUserNotifications(String userId) {

        return notificationRepository
                .findByUserIdOrderByCreatedAtDesc(userId);
    }

    // Get unread notifications for the authenticated user
    public Flux<Notification> getUnreadNotifications(String userId) {
        return notificationRepository
                .findByUserIdAndReadFalseOrderByCreatedAtDesc(userId);
    }

    // Mark a notification as read
    public Mono<Notification> markAsRead(String notificationId, String userId) {

        return notificationRepository
                .findByIdAndUserId(notificationId, userId)

                .switchIfEmpty(Mono.error(
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Notification not found"
                        )
                ))

                .flatMap(notification -> {
                    notification.setRead(true);
                    return notificationRepository.save(notification);
                });
    }
}