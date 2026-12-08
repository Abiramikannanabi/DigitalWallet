package com.digitalwallet.notification_service.repository;

import com.digitalwallet.notification_service.model.Notification;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface NotificationRepository
        extends ReactiveMongoRepository<Notification, String> {

    Flux<Notification> findByUserIdOrderByCreatedAtDesc(String userId);

    Mono<Notification> findByTransferIdAndUserId(
            String transferId,
            String userId
    );

    Flux<Notification> findByUserIdAndReadFalseOrderByCreatedAtDesc(
            String userId
    );

    Mono<Notification> findByIdAndUserId(String id, String userId);
}