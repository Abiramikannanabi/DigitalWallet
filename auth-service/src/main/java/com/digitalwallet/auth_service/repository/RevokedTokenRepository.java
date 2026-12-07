package com.digitalwallet.auth_service.repository;

import com.digitalwallet.auth_service.model.RevokedToken;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;

public interface RevokedTokenRepository
        extends ReactiveMongoRepository<RevokedToken, String> {
}