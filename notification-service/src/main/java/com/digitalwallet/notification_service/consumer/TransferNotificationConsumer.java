package com.digitalwallet.notification_service.consumer;

import com.google.cloud.pubsub.v1.Subscriber;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TransferNotificationConsumer {

    private final Subscriber subscriber;

    @PostConstruct
    public void startSubscriber() {
        subscriber.startAsync().awaitRunning();

        System.out.println(
                "Notification Service: Pub/Sub subscriber started"
        );
    }

    @PreDestroy
    public void stopSubscriber() {
        subscriber.stopAsync().awaitTerminated();

        System.out.println(
                "Notification Service: Pub/Sub subscriber stopped"
        );
    }
}