package com.digitalwallet.wallet_service.repository;

import com.digitalwallet.wallet_service.model.Wallet;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

public interface WalletRepository
        extends ReactiveMongoRepository<Wallet, String> {

    Mono<Wallet> findByUserId(String userId);

    Mono<Boolean> existsByUserId(String userId);
}