package com.digitalwallet.wallet_service.messaging;

import com.google.api.core.ApiFuture;
import com.google.cloud.pubsub.v1.Publisher;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "gcp.pubsub.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class TransferEventPublisher {

    private final Publisher publisher;

    public void publish(String json)
            throws ExecutionException, InterruptedException {

        PubsubMessage message = PubsubMessage.newBuilder()
                .setData(ByteString.copyFromUtf8(json))
                .build();

        ApiFuture<String> messageId = publisher.publish(message);

        System.out.println(
                "Transfer event published. Message ID: " + messageId.get()
        );
    }
}