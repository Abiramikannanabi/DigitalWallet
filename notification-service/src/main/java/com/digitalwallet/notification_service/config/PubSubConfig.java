
package com.digitalwallet.notification_service.config;

import com.digitalwallet.notification_service.dto.TransferNotificationEvent;
import com.digitalwallet.notification_service.service.NotificationService;
import com.google.cloud.pubsub.v1.MessageReceiver;
import com.google.cloud.pubsub.v1.Publisher;
import com.google.cloud.pubsub.v1.Subscriber;
import com.google.gson.Gson;
import com.google.pubsub.v1.ProjectSubscriptionName;
import com.google.pubsub.v1.ProjectTopicName;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

@Configuration
public class PubSubConfig {

    private static final Logger log =
            LoggerFactory.getLogger(PubSubConfig.class);

    @Value("${gcp.pubsub.project-id}")
    private String projectId;

    @Value("${gcp.pubsub.topic-id}")
    private String topicId;

    @Value("${gcp.pubsub.subscription-id}")
    private String subscriptionId;

    @Bean
    public Publisher publisher() throws IOException {
        ProjectTopicName topicName =
                ProjectTopicName.of(projectId, topicId);

        return Publisher.newBuilder(topicName).build();
    }

    @Bean
    public Subscriber subscriber(NotificationService notificationService) {

        ProjectSubscriptionName subscriptionName =
                ProjectSubscriptionName.of(projectId, subscriptionId);

        Gson gson = new Gson();

        MessageReceiver receiver = (message, consumer) -> {
            try {
                String json = message.getData().toStringUtf8();

                TransferNotificationEvent event =
                        gson.fromJson(json, TransferNotificationEvent.class);

                notificationService.processTransferNotification(event)
                        .subscribe(
                                ignored -> {},
                                error -> {
                                    log.error(
                                            "Notification processing failed for transfer: {}",
                                            event.getTransferId(),
                                            error
                                    );
                                    consumer.nack();
                                },
                                () -> {
                                    log.info(
                                            "Notification processed successfully for transfer: {}",
                                            event.getTransferId()
                                    );
                                    consumer.ack();
                                }
                        );

            } catch (Exception ex) {
                log.error("Invalid notification event received", ex);
                consumer.nack();
            }
        };

        return Subscriber.newBuilder(subscriptionName, receiver).build();
    }
}
