package com.digitalwallet.wallet_service.config;

import com.google.cloud.pubsub.v1.Publisher;
import com.google.pubsub.v1.ProjectTopicName;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@ConditionalOnProperty(
        name = "gcp.pubsub.enabled",
        havingValue = "true",
        matchIfMissing = true
)
@Configuration
public class PubSubConfig {

    @Value("${gcp.pubsub.project-id}")
    private String projectId;

    @Value("${gcp.pubsub.topic-id}")
    private String topicId;

    @Bean
    public Publisher publisher() throws IOException {

        ProjectTopicName topicName =
                ProjectTopicName.of(projectId, topicId);

        return Publisher.newBuilder(topicName).build();
    }
}