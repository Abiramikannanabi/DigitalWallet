
package com.digitalwallet.wallet_service;

import com.digitalwallet.wallet_service.dto.TransferResponse;
import com.digitalwallet.wallet_service.exception.InsufficientBalanceException;
import com.digitalwallet.wallet_service.model.*;
import com.digitalwallet.wallet_service.repository.*;

import com.digitalwallet.wallet_service.service.WalletService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentMatchers;

import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.transaction.reactive.TransactionalOperator;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private ReactiveMongoTemplate reactiveMongoTemplate;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private TransactionalOperator transactionalOperator;

    @Mock
    private MoneyAdditionRepository moneyAdditionRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @InjectMocks
    private WalletService walletService;


    // ==========================================
    // ADD MONEY - VALIDATION TESTS
    // ==========================================

    @Test
    void addMoney_shouldRejectZeroAmount() {

        StepVerifier.create(
                        walletService.addMoney("alice123", 0, "key-001")
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Amount must be greater than zero"
                                )
                )
                .verify();

        verifyNoInteractions(moneyAdditionRepository);
    }

    @Test
    void addMoney_shouldRejectNegativeAmount() {

        StepVerifier.create(
                        walletService.addMoney("alice123", -100, "key-002")
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Amount must be greater than zero"
                                )
                )
                .verify();

        verifyNoInteractions(moneyAdditionRepository);
    }

    @Test
    void addMoney_shouldRejectNullIdempotencyKey() {

        StepVerifier.create(
                        walletService.addMoney("alice123", 10000, null)
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Idempotency key is required"
                                )
                )
                .verify();

        verifyNoInteractions(moneyAdditionRepository);
    }

    @Test
    void addMoney_shouldRejectBlankIdempotencyKey() {

        StepVerifier.create(
                        walletService.addMoney("alice123", 10000, " ")
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Idempotency key is required"
                                )
                )
                .verify();

        verifyNoInteractions(moneyAdditionRepository);
    }


    // ==========================================
    // SEND MONEY - VALIDATION TESTS
    // ==========================================

    @Test
    void sendMoney_shouldRejectMissingSenderId() {

        StepVerifier.create(
                        walletService.sendMoney(
                                null, "Alice",
                                "bob123", "Bob",
                                10000, "transfer-001"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals("User IDs are required")
                )
                .verify();

        verifyNoInteractions(transferRepository);
    }

    @Test
    void sendMoney_shouldRejectMissingReceiverId() {

        StepVerifier.create(
                        walletService.sendMoney(
                                "alice123", "Alice",
                                null, "Bob",
                                10000, "transfer-002"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals("User IDs are required")
                )
                .verify();

        verifyNoInteractions(transferRepository);
    }

    @Test
    void sendMoney_shouldRejectSelfTransfer() {

        StepVerifier.create(
                        walletService.sendMoney(
                                "alice123", "Alice",
                                "alice123", "Alice",
                                10000, "transfer-003"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "You cannot transfer money to yourself"
                                )
                )
                .verify();

        verifyNoInteractions(transferRepository);
    }

    @Test
    void sendMoney_shouldRejectZeroAmount() {

        StepVerifier.create(
                        walletService.sendMoney(
                                "alice123", "Alice",
                                "bob123", "Bob",
                                0, "transfer-004"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Amount must be greater than zero"
                                )
                )
                .verify();

        verifyNoInteractions(transferRepository);
    }

    @Test
    void sendMoney_shouldRejectNegativeAmount() {

        StepVerifier.create(
                        walletService.sendMoney(
                                "alice123", "Alice",
                                "bob123", "Bob",
                                -100, "transfer-005"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Amount must be greater than zero"
                                )
                )
                .verify();

        verifyNoInteractions(transferRepository);
    }

    @Test
    void sendMoney_shouldRejectBlankIdempotencyKey() {

        StepVerifier.create(
                        walletService.sendMoney(
                                "alice123", "Alice",
                                "bob123", "Bob",
                                10000, " "
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Idempotency key is required"
                                )
                )
                .verify();

        verifyNoInteractions(transferRepository);
    }


    // ==========================================
    // ADD MONEY - SUCCESS TEST
    // ==========================================

    @Test
    void addMoney_shouldSuccessfullyAddMoney() {

        String userId = "alice123";
        String key = "deposit-001";
        long amount = 10000;

        Wallet wallet = new Wallet(
                "wallet-001",
                userId,
                20000,
                Instant.now(),
                Instant.now()
        );

        MoneyAddition addition = new MoneyAddition(
                null,
                key,
                userId,
                amount,
                Instant.now()
        );

        when(moneyAdditionRepository.findByIdempotencyKey(key))
                .thenReturn(Mono.empty());

        when(moneyAdditionRepository.save(any(MoneyAddition.class)))
                .thenReturn(Mono.just(addition));

        when(reactiveMongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Wallet.class)
        )).thenReturn(Mono.just(wallet));

        when(transactionRepository.save(any(Transaction.class)))
                .thenAnswer(invocation ->
                        Mono.just(invocation.getArgument(0))
                );

        doAnswer(invocation -> invocation.getArgument(0))
                .when(transactionalOperator)
                .transactional(ArgumentMatchers.<Mono<Wallet>>any());

        StepVerifier.create(
                        walletService.addMoney(userId, amount, key)
                )
                .expectNextMatches(result ->
                        result.getUserId().equals(userId) &&
                                result.getBalanceInPaise() == 20000
                )
                .verifyComplete();

        verify(moneyAdditionRepository)
                .save(any(MoneyAddition.class));

        verify(reactiveMongoTemplate).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Wallet.class)
        );

        verify(transactionRepository)
                .save(any(Transaction.class));
    }


    // ==========================================
    // ADD MONEY - IDEMPOTENCY TEST
    // ==========================================

    @Test
    void addMoney_shouldNotAddMoneyAgainForSameKey() {

        String userId = "alice123";
        String key = "deposit-002";
        long amount = 10000;

        MoneyAddition existing = new MoneyAddition(
                "addition-001",
                key,
                userId,
                amount,
                Instant.now()
        );

        Wallet wallet = new Wallet(
                "wallet-001",
                userId,
                20000,
                Instant.now(),
                Instant.now()
        );

        when(moneyAdditionRepository.findByIdempotencyKey(key))
                .thenReturn(Mono.just(existing));

        when(walletRepository.findByUserId(userId))
                .thenReturn(Mono.just(wallet));

        doAnswer(invocation -> invocation.getArgument(0))
                .when(transactionalOperator)
                .transactional(ArgumentMatchers.<Mono<Wallet>>any());

        StepVerifier.create(
                        walletService.addMoney(userId, amount, key)
                )
                .expectNextMatches(result ->
                        result.getBalanceInPaise() == 20000
                )
                .verifyComplete();

        verify(walletRepository).findByUserId(userId);

        verify(moneyAdditionRepository, never())
                .save(any(MoneyAddition.class));

        verify(reactiveMongoTemplate, never()).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Wallet.class)
        );

        verifyNoInteractions(transactionRepository);
    }


    // ==========================================
    // ADD MONEY - IDEMPOTENCY CONFLICT TEST
    // ==========================================

    @Test
    void addMoney_shouldRejectSameKeyWithDifferentAmount() {

        String userId = "alice123";
        String key = "deposit-003";

        MoneyAddition existing = new MoneyAddition(
                "addition-001",
                key,
                userId,
                10000,
                Instant.now()
        );

        when(moneyAdditionRepository.findByIdempotencyKey(key))
                .thenReturn(Mono.just(existing));

        doAnswer(invocation -> invocation.getArgument(0))
                .when(transactionalOperator)
                .transactional(ArgumentMatchers.<Mono<Wallet>>any());

        StepVerifier.create(
                        walletService.addMoney(userId, 20000, key)
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Idempotency key already used for a different request"
                                )
                )
                .verify();

        verify(walletRepository, never()).findByUserId(anyString());

        verify(moneyAdditionRepository, never())
                .save(any(MoneyAddition.class));

        verifyNoInteractions(reactiveMongoTemplate);
    }


    @Test
    void sendMoney_shouldFailWhenBalanceIsInsufficient() {

        String senderId = "alice123";
        String receiverId = "bob123";
        String key = "transfer-insufficient-001";

        Wallet senderWallet = new Wallet(
                "wallet-001",
                senderId,
                5000, // ₹50
                Instant.now(),
                Instant.now()
        );

        Wallet receiverWallet = new Wallet(
                "wallet-002",
                receiverId,
                10000,
                Instant.now(),
                Instant.now()
        );

        Transfer savedTransfer = new Transfer(
                "transfer-001",
                key,
                senderId,
                receiverId,
                10000, // ₹100
                TransactionEnums.TransactionStatus.SUCCESS,
                Instant.now()
        );

        when(transferRepository.findByIdempotencyKey(key))
                .thenReturn(Mono.empty());

        when(walletRepository.findByUserId(senderId))
                .thenReturn(Mono.just(senderWallet));

        when(walletRepository.findByUserId(receiverId))
                .thenReturn(Mono.just(receiverWallet));

        when(transferRepository.save(any(Transfer.class)))
                .thenReturn(Mono.just(savedTransfer));

        when(reactiveMongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Wallet.class)
        )).thenReturn(Mono.empty());

        doAnswer(invocation -> invocation.getArgument(0))
                .when(transactionalOperator)
                .transactional(
                        ArgumentMatchers.<Mono<TransferResponse>>any()
                );

        StepVerifier.create(
                        walletService.sendMoney(
                                senderId,
                                "Alice",
                                receiverId,
                                "Bob",
                                10000,
                                key
                        )
                )
                .expectError(InsufficientBalanceException.class)
                .verify();

        verify(transferRepository).save(any(Transfer.class));

        verify(reactiveMongoTemplate, times(1)).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Wallet.class)
        );

        verifyNoInteractions(transactionRepository);
        verifyNoInteractions(outboxEventRepository);
    }

}
