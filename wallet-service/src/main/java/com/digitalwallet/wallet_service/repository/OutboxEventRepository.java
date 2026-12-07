package com.digitalwallet.wallet_service.repository;

import com.digitalwallet.wallet_service.model.OutboxEvent;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;

public interface OutboxEventRepository
        extends ReactiveMongoRepository<OutboxEvent, String> {

    Flux<OutboxEvent> findByStatusOrderByCreatedAtAsc(String status);
}