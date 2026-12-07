package com.digitalwallet.notification_service.service;

import com.digitalwallet.notification_service.dto.TransferNotificationEvent;
import com.digitalwallet.notification_service.model.ProcessedEvent;
import com.digitalwallet.notification_service.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final ProcessedEventRepository processedEventRepository;

    public Mono<Void> processTransferNotification(
            TransferNotificationEvent event) {

        log.info("Processing transfer: {}", event.getTransferId());

        ProcessedEvent processedEvent = new ProcessedEvent(
                null,
                event.getTransferId(),
                Instant.now()
        );

        return processedEventRepository.save(processedEvent)
                .doOnNext(saved ->
                        log.info("Notification event saved successfully")
                    )
                .flatMap(saved ->
                        Mono.<Void>fromRunnable(() -> {
                            log.info("Sending notifications for transfer: {}", event.getTransferId());
                            sendNotifications(event);
                        })
                )
                .doOnSuccess(ignored ->
                        log.info("Notification processing completed: {}", event.getTransferId())
                )
                .doOnError(error ->
                        System.err.println("PROCESSING ERROR: " + error.getMessage())
                )
                .onErrorResume(DuplicateKeyException.class, ex -> {
                    System.out.println(
                            "Duplicate event ignored: " + event.getTransferId()
                    );
                    return Mono.empty();
                });
    }

    private void sendNotifications(TransferNotificationEvent event) {

        double amount = event.getAmountInPaise() / 100.0;

        System.out.println("========== TRANSFER NOTIFICATION ==========");

        System.out.println(
                event.getSenderName()
                        + ": Payment of ₹" + amount
                        + " sent successfully to "
                        + event.getReceiverName()
                        + ". Transfer ID: " + event.getTransferId()
        );

        System.out.println(
                event.getReceiverName()
                        + ": You received ₹" + amount
                        + " from "
                        + event.getSenderName()
                        + ". Transfer ID: " + event.getTransferId()
        );

        System.out.println("===========================================");
    }}