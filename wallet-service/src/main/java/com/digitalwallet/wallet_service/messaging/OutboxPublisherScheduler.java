package com.digitalwallet.wallet_service.messaging;

import com.digitalwallet.wallet_service.model.OutboxEvent;
import com.digitalwallet.wallet_service.repository.OutboxEventRepository;
import com.google.gson.Gson;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@ConditionalOnProperty(
        name = "wallet.outbox.scheduler-enabled",
        havingValue = "true",
        matchIfMissing = true
)
@Component
@RequiredArgsConstructor
public class OutboxPublisherScheduler {

    private final OutboxEventRepository outboxEventRepository;
    private final TransferEventPublisher transferEventPublisher;

    private final Gson gson = new Gson();

    @Scheduled(fixedDelay = 5000)
    public void publishPendingEvents() {

        outboxEventRepository.findByStatusOrderByCreatedAtAsc("PENDING")
                .doOnNext(e -> System.out.println("Outbox picked up: " + e.getTransferId()))
                .take(10)
                .subscribe(this::publishEvent,
                        error -> System.err.println("Outbox processing failed: " + error));
    }

    private void publishEvent(OutboxEvent event) {

        try {
            String json = gson.toJson(event.getEvent());

            transferEventPublisher.publish(json);

            event.setStatus("PUBLISHED");
            event.setPublishedAt(java.time.Instant.now());

            outboxEventRepository.save(event)
                    .subscribe();

        } catch (Exception ex) {
            event.setRetryCount(event.getRetryCount() + 1);
            outboxEventRepository.save(event).subscribe();
            System.err.println("Failed to publish transfer event: " + ex);
            ex.printStackTrace();
        }
    }
}