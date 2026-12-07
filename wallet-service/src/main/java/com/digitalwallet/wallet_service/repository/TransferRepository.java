package com.digitalwallet.wallet_service.repository;

import com.digitalwallet.wallet_service.model.Transfer;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

public interface TransferRepository extends ReactiveMongoRepository<Transfer, String> {

    Mono<Transfer> findByIdempotencyKey(String idempotencyKey);
}