package com.digitalwallet.notification_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.ReactiveMongoDatabaseFactory;
import org.springframework.data.mongodb.ReactiveMongoTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;

@Configuration
public class MongoTransactionConfig {

    @Bean
    public ReactiveMongoTransactionManager reactiveMongoTransactionManager(
            ReactiveMongoDatabaseFactory databaseFactory) {

        return new ReactiveMongoTransactionManager(databaseFactory);
    }

    @Bean
    public TransactionalOperator transactionalOperator(
            ReactiveMongoTransactionManager transactionManager) {

        return TransactionalOperator.create(transactionManager);
    }
}