package com.digitalwallet.wallet_service;

import com.digitalwallet.wallet_service.model.*;
import com.digitalwallet.wallet_service.repository.*;
import com.digitalwallet.wallet_service.dto.TransferResponse;
import com.digitalwallet.wallet_service.service.WalletService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class WalletTransferConcurrencyIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private TransferRepository transferRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @BeforeEach
    void setUp() {

        Mono.when(
                transferRepository.deleteAll(),
                transactionRepository.deleteAll(),
                outboxEventRepository.deleteAll(),
                walletRepository.deleteAll()
        ).block(Duration.ofSeconds(10));

        Instant now = Instant.now();

        Wallet alice = new Wallet(
                null,
                "alice-test",
                100_000L,
                now,
                now
        );

        Wallet bob = new Wallet(
                null,
                "bob-test",
                0L,
                now,
                now
        );

        walletRepository.saveAll(List.of(alice, bob))
                .collectList()
                .block(Duration.ofSeconds(10));
    }

    @Test
    void shouldAllowOnlyOneTransferWhenTwoTransfersRunConcurrently() {

        Mono<TransferResponse> firstTransfer =
                walletService.sendMoney(
                        "alice-test",
                        "Alice",
                        "bob-test",
                        "Bob",
                        70_000L,
                        "concurrent-transfer-1"
                );

        Mono<TransferResponse> secondTransfer =
                walletService.sendMoney(
                        "alice-test",
                        "Alice",
                        "bob-test",
                        "Bob",
                        70_000L,
                        "concurrent-transfer-2"
                );

        List<Signal<TransferResponse>> results = Flux.merge(
                        firstTransfer.materialize(),
                        secondTransfer.materialize()
                )
                .collectList()
                .block(Duration.ofSeconds(30));

        assertNotNull(results);

        results.stream()
                .filter(Signal::isOnError)
                .forEach(signal -> {
                    System.out.println("TRANSFER REQUEST ERROR:");
                    signal.getThrowable().printStackTrace();
                });

        long successCount = results.stream()
                .filter(Signal::isOnNext)
                .count();

        long failureCount = results.stream()
                .filter(Signal::isOnError)
                .count();

        assertEquals(1, successCount,
                "Exactly one transfer should succeed");

        assertEquals(1, failureCount,
                "Exactly one transfer should fail");

        Wallet alice = walletRepository.findByUserId("alice-test")
                .block(Duration.ofSeconds(10));

        Wallet bob = walletRepository.findByUserId("bob-test")
                .block(Duration.ofSeconds(10));

        assertNotNull(alice);
        assertNotNull(bob);

        assertEquals(30_000L, alice.getBalanceInPaise(),
                "Alice should have ₹300 remaining");

        assertEquals(70_000L, bob.getBalanceInPaise(),
                "Bob should receive exactly ₹700");

        assertEquals(1L,
                transferRepository.count().block(Duration.ofSeconds(10)));

        assertEquals(2L,
                transactionRepository.count().block(Duration.ofSeconds(10)));

        assertEquals(1L,
                outboxEventRepository.count().block(Duration.ofSeconds(10)));
    }

    @Test
    void shouldProcessSameIdempotencyKeyOnlyOnceWhenRequestsRunConcurrently() {

        Mono<TransferResponse> firstRequest =
                walletService.sendMoney(
                        "alice-test",
                        "Alice",
                        "bob-test",
                        "Bob",
                        70_000L,
                        "same-idempotency-key"
                );

        Mono<TransferResponse> secondRequest =
                walletService.sendMoney(
                        "alice-test",
                        "Alice",
                        "bob-test",
                        "Bob",
                        70_000L,
                        "same-idempotency-key"
                );

        List<Signal<TransferResponse>> results = Flux.merge(
                        firstRequest.materialize(),
                        secondRequest.materialize()
                )
                .collectList()
                .block(Duration.ofSeconds(30));

        assertNotNull(results);

        results.stream()
                .filter(Signal::isOnError)
                .forEach(signal -> {
                    System.out.println("IDEMPOTENCY REQUEST ERROR:");
                    signal.getThrowable().printStackTrace();
                });

        List<TransferResponse> successfulResponses = results.stream()
                .filter(Signal::isOnNext)
                .map(Signal::get)
                .toList();

        long failureCount = results.stream()
                .filter(Signal::isOnError)
                .count();

        assertTrue(successfulResponses.size() >= 1,
                "At least one request should succeed");

        if (successfulResponses.size() == 2) {
            assertEquals(
                    successfulResponses.get(0).getTransferId(),
                    successfulResponses.get(1).getTransferId(),
                    "Both requests should return the same transfer ID"
            );
        }

        System.out.println("Successful requests: " + successfulResponses.size());
        System.out.println("Failed requests: " + failureCount);

        Wallet alice = walletRepository.findByUserId("alice-test")
                .block(Duration.ofSeconds(10));

        Wallet bob = walletRepository.findByUserId("bob-test")
                .block(Duration.ofSeconds(10));

        assertNotNull(alice);
        assertNotNull(bob);

        assertEquals(30_000L, alice.getBalanceInPaise());
        assertEquals(70_000L, bob.getBalanceInPaise());

        assertEquals(1L,
                transferRepository.count().block(Duration.ofSeconds(10)));

        assertEquals(2L,
                transactionRepository.count().block(Duration.ofSeconds(10)));

        assertEquals(1L,
                outboxEventRepository.count().block(Duration.ofSeconds(10)));
    }
}
