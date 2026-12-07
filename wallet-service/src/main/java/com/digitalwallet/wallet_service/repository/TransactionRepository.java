package com.digitalwallet.wallet_service.repository;

import com.digitalwallet.wallet_service.model.Transaction;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;

public interface TransactionRepository
        extends ReactiveMongoRepository<Transaction, String> {

    Flux<Transaction> findByUserId(String userId);

    Flux<Transaction> findByUserIdOrderByCreatedAtDesc(String userId);

    @Query("{ 'userId': ?0 }")
    Flux<Transaction> findByUserId(
            String userId,
            Pageable pageable
    );
}