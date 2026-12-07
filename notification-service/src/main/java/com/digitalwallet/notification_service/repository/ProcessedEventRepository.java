package com.digitalwallet.notification_service.repository;

import com.digitalwallet.notification_service.model.ProcessedEvent;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

public interface ProcessedEventRepository
        extends ReactiveMongoRepository<ProcessedEvent, String> {

    Mono<ProcessedEvent> findByTransferId(String transferId);
}