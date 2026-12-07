package com.digitalwallet.wallet_service.repository;

import com.digitalwallet.wallet_service.model.MoneyAddition;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

public interface MoneyAdditionRepository
        extends ReactiveMongoRepository<MoneyAddition, String> {

    Mono<MoneyAddition> findByIdempotencyKey(String idempotencyKey);
}