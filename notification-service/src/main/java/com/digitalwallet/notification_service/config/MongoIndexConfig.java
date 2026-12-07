package com.digitalwallet.notification_service.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

@Configuration
public class MongoIndexConfig {

    @Bean
    ApplicationRunner createIndexes(ReactiveMongoTemplate template) {

        return args -> template.indexOps("processed_events")
                .createIndex(
                        new Index()
                                .on("transferId", Sort.Direction.ASC)
                                .unique()
                                .named("transferId")
                )
                .doOnSuccess(name ->
                        System.out.println("Created index: " + name)
                )
                .doOnError(error ->
                        System.err.println("Index creation failed: " + error)
                )
                .block();
    }
}