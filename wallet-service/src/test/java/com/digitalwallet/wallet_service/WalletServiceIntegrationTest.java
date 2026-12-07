
package com.digitalwallet.wallet_service;

import com.digitalwallet.wallet_service.dto.TransferResponse;
import com.digitalwallet.wallet_service.exception.InsufficientBalanceException;
import com.digitalwallet.wallet_service.model.*;
import com.digitalwallet.wallet_service.repository.*;
import com.digitalwallet.wallet_service.service.WalletService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import reactor.test.StepVerifier;
import reactor.core.publisher.Mono;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

@SpringBootTest
@ActiveProfiles("test")
class WalletServiceIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private TransferRepository transferRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private MoneyAdditionRepository moneyAdditionRepository;

    @Autowired
    private OutboxEventRepository realOutboxRepository;

    @MockitoSpyBean
    private OutboxEventRepository outboxEventRepository;

    @MockitoSpyBean
    private TransactionRepository transactionRepositorySpy;


    @BeforeEach
    void cleanDatabase() {

        walletRepository.deleteAll().block();
        transferRepository.deleteAll().block();
        transactionRepository.deleteAll().block();
        moneyAdditionRepository.deleteAll().block();
        realOutboxRepository.deleteAll().block();

        org.mockito.Mockito.reset(
                outboxEventRepository,
                transactionRepositorySpy
        );
    }


    private Wallet createWallet(String userId, long balance) {

        Instant now = Instant.now();

        return new Wallet(
                null,
                userId,
                balance,
                now,
                now
        );
    }


    // ==========================================
    // 1. SUCCESSFUL TRANSFER
    // ==========================================

    @Test
    void transferShouldCommitSuccessfully() {

        walletRepository.save(createWallet("sender-101", 100000)).block();
        walletRepository.save(createWallet("receiver-101", 50000)).block();

        StepVerifier.create(
                        walletService.sendMoney(
                                "sender-101", "Alice",
                                "receiver-101", "Bob",
                                30000,
                                "success-101"
                        )
                )
                .expectNextMatches(response -> response != null)
                .verifyComplete();

        Wallet sender = walletRepository
                .findByUserId("sender-101").block();

        Wallet receiver = walletRepository
                .findByUserId("receiver-101").block();

        assertNotNull(sender);
        assertNotNull(receiver);

        assertEquals(70000, sender.getBalanceInPaise());
        assertEquals(80000, receiver.getBalanceInPaise());

        assertEquals(1, transferRepository.count().block());
        assertEquals(2, transactionRepository.count().block());
        assertEquals(1, realOutboxRepository.count().block());
    }


    // ==========================================
    // 2. OUTBOX FAILURE - TRANSACTION ROLLBACK
    // ==========================================

    @Test
    void transferShouldRollbackWhenOutboxSaveFails() {

        walletRepository.save(createWallet("sender-102", 100000)).block();
        walletRepository.save(createWallet("receiver-102", 50000)).block();

        doReturn(Mono.error(
                new RuntimeException("Simulated outbox failure")
        ))
                .when(outboxEventRepository)
                .save(any(OutboxEvent.class));

        StepVerifier.create(
                        walletService.sendMoney(
                                "sender-102", "Alice",
                                "receiver-102", "Bob",
                                30000,
                                "rollback-102"
                        )
                )
                .expectError(RuntimeException.class)
                .verify();

        Wallet sender = walletRepository
                .findByUserId("sender-102").block();

        Wallet receiver = walletRepository
                .findByUserId("receiver-102").block();

        assertEquals(100000, sender.getBalanceInPaise());
        assertEquals(50000, receiver.getBalanceInPaise());

        assertEquals(0, transferRepository.count().block());
        assertEquals(0, transactionRepository.count().block());
        assertEquals(0, realOutboxRepository.count().block());
    }


    // ==========================================
    // 3. DUPLICATE TRANSFER - IDEMPOTENCY
    // ==========================================

    @Test
    void duplicateTransferShouldNotDebitTwice() {

        walletRepository.save(createWallet("sender-103", 100000)).block();
        walletRepository.save(createWallet("receiver-103", 50000)).block();

        StepVerifier.create(
                        walletService.sendMoney(
                                "sender-103", "Alice",
                                "receiver-103", "Bob",
                                30000,
                                "duplicate-103"
                        )
                )
                .expectNextCount(1)
                .verifyComplete();

        StepVerifier.create(
                        walletService.sendMoney(
                                "sender-103", "Alice",
                                "receiver-103", "Bob",
                                30000,
                                "duplicate-103"
                        )
                )
                .expectNextCount(1)
                .verifyComplete();

        Wallet sender = walletRepository
                .findByUserId("sender-103").block();

        Wallet receiver = walletRepository
                .findByUserId("receiver-103").block();

        assertEquals(70000, sender.getBalanceInPaise());
        assertEquals(80000, receiver.getBalanceInPaise());

        assertEquals(1, transferRepository.count().block());
        assertEquals(2, transactionRepository.count().block());
        assertEquals(1, realOutboxRepository.count().block());
    }


    // ==========================================
    // 4. INSUFFICIENT BALANCE
    // ==========================================

    @Test
    void transferShouldNotChangeBalancesWhenInsufficient() {

        walletRepository.save(createWallet("sender-104", 5000)).block();
        walletRepository.save(createWallet("receiver-104", 10000)).block();

        StepVerifier.create(
                        walletService.sendMoney(
                                "sender-104", "Alice",
                                "receiver-104", "Bob",
                                10000,
                                "insufficient-104"
                        )
                )
                .expectError(InsufficientBalanceException.class)
                .verify();

        Wallet sender = walletRepository
                .findByUserId("sender-104").block();

        Wallet receiver = walletRepository
                .findByUserId("receiver-104").block();

        assertEquals(5000, sender.getBalanceInPaise());
        assertEquals(10000, receiver.getBalanceInPaise());

        assertEquals(0, transferRepository.count().block());
        assertEquals(0, transactionRepository.count().block());
        assertEquals(0, realOutboxRepository.count().block());
    }


    // ==========================================
    // 5. MISSING SENDER WALLET
    // ==========================================

    @Test
    void transferShouldFailWhenSenderWalletDoesNotExist() {

        walletRepository.save(createWallet("receiver-105", 50000)).block();

        StepVerifier.create(
                        walletService.sendMoney(
                                "missing-sender", "Alice",
                                "receiver-105", "Bob",
                                10000,
                                "missing-sender-105"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof RuntimeException &&
                                error.getMessage().equals("Sender wallet not found")
                )
                .verify();

        assertEquals(0, transferRepository.count().block());
        assertEquals(0, transactionRepository.count().block());
    }


    // ==========================================
    // 6. MISSING RECEIVER WALLET
    // ==========================================

    @Test
    void transferShouldFailWhenReceiverWalletDoesNotExist() {

        walletRepository.save(createWallet("sender-106", 50000)).block();

        StepVerifier.create(
                        walletService.sendMoney(
                                "sender-106", "Alice",
                                "missing-receiver", "Bob",
                                10000,
                                "missing-receiver-106"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof RuntimeException &&
                                error.getMessage().equals("Receiver wallet not found")
                )
                .verify();

        assertEquals(0, transferRepository.count().block());
        assertEquals(0, transactionRepository.count().block());
    }


    // ==========================================
    // 7. SUCCESSFUL MONEY ADDITION
    // ==========================================

    @Test
    void addMoneyShouldCommitSuccessfully() {

        walletRepository.save(createWallet("alice-107", 10000)).block();

        StepVerifier.create(
                        walletService.addMoney(
                                "alice-107",
                                20000,
                                "deposit-107"
                        )
                )
                .expectNextMatches(wallet ->
                        wallet.getBalanceInPaise() == 30000
                )
                .verifyComplete();

        Wallet wallet = walletRepository
                .findByUserId("alice-107").block();

        assertEquals(30000, wallet.getBalanceInPaise());

        assertEquals(1, moneyAdditionRepository.count().block());
        assertEquals(1, transactionRepository.count().block());
    }


    // ==========================================
    // 8. DUPLICATE MONEY ADDITION
    // ==========================================

    @Test
    void duplicateMoneyAdditionShouldNotCreditTwice() {

        walletRepository.save(createWallet("alice-108", 10000)).block();

        StepVerifier.create(
                        walletService.addMoney(
                                "alice-108",
                                20000,
                                "deposit-108"
                        )
                )
                .expectNextCount(1)
                .verifyComplete();

        StepVerifier.create(
                        walletService.addMoney(
                                "alice-108",
                                20000,
                                "deposit-108"
                        )
                )
                .expectNextCount(1)
                .verifyComplete();

        Wallet wallet = walletRepository
                .findByUserId("alice-108").block();

        assertEquals(30000, wallet.getBalanceInPaise());

        assertEquals(1, moneyAdditionRepository.count().block());
        assertEquals(1, transactionRepository.count().block());
    }


    // ==========================================
    // 9. MONEY ADDITION IDEMPOTENCY CONFLICT
    // ==========================================

    @Test
    void moneyAdditionShouldRejectSameKeyWithDifferentAmount() {

        walletRepository.save(createWallet("alice-109", 10000)).block();

        StepVerifier.create(
                        walletService.addMoney(
                                "alice-109",
                                20000,
                                "deposit-109"
                        )
                )
                .expectNextCount(1)
                .verifyComplete();

        StepVerifier.create(
                        walletService.addMoney(
                                "alice-109",
                                30000,
                                "deposit-109"
                        )
                )
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException &&
                                error.getMessage().equals(
                                        "Idempotency key already used for a different request"
                                )
                )
                .verify();

        Wallet wallet = walletRepository
                .findByUserId("alice-109").block();

        assertEquals(30000, wallet.getBalanceInPaise());

        assertEquals(1, moneyAdditionRepository.count().block());
        assertEquals(1, transactionRepository.count().block());
    }


    // ==========================================
    // 10. MONEY ADDITION TRANSACTION FAILURE
    // ==========================================

    @Test
    void addMoneyShouldRollbackWhenTransactionSaveFails() {

        walletRepository.save(createWallet("alice-110", 10000)).block();

        doReturn(Mono.error(
                new RuntimeException("Simulated transaction save failure")
        ))
                .when(transactionRepositorySpy)
                .save(any(Transaction.class));

        StepVerifier.create(
                        walletService.addMoney(
                                "alice-110",
                                20000,
                                "deposit-110"
                        )
                )
                .expectError(RuntimeException.class)
                .verify();

        Wallet wallet = walletRepository
                .findByUserId("alice-110").block();

        assertEquals(10000, wallet.getBalanceInPaise());

        assertEquals(0, moneyAdditionRepository.count().block());
        assertEquals(0, transactionRepository.count().block());
    }


    // ==========================================
    // 11. TRANSACTION HISTORY
    // ==========================================

    @Test
    void transactionHistoryShouldReturnUserTransactions() {

        Instant now = Instant.now();

        transactionRepository.save(new Transaction(
                null,
                "alice-111",
                TransactionEnums.TransactionType.CREDIT,
                20000,
                "Money added",
                TransactionEnums.TransactionStatus.SUCCESS,
                now.minusSeconds(120)
        )).block();

        transactionRepository.save(new Transaction(
                null,
                "alice-111",
                TransactionEnums.TransactionType.DEBIT,
                5000,
                "Money sent",
                TransactionEnums.TransactionStatus.SUCCESS,
                now
        )).block();

        transactionRepository.save(new Transaction(
                null,
                "bob-111",
                TransactionEnums.TransactionType.CREDIT,
                5000,
                "Money received",
                TransactionEnums.TransactionStatus.SUCCESS,
                now
        )).block();

        StepVerifier.create(
                        walletService.getTransactionHistory("alice-111")
                )
                .expectNextMatches(transaction ->
                        transaction.getUserId().equals("alice-111") &&
                                transaction.getType() == TransactionEnums.TransactionType.DEBIT
                )
                .expectNextMatches(transaction ->
                        transaction.getUserId().equals("alice-111") &&
                                transaction.getType() == TransactionEnums.TransactionType.CREDIT
                )
                .verifyComplete();
    }


    // ==========================================
    // 12. MONTHLY SUMMARY
    // ==========================================

    @Test
    void monthlySummaryShouldCalculateReceivedSentAndNetAmounts() {

        Instant now = Instant.now();

        int year = now.atZone(java.time.ZoneOffset.UTC).getYear();
        int month = now.atZone(java.time.ZoneOffset.UTC).getMonthValue();

        transactionRepository.save(new Transaction(
                null,
                "alice-112",
                TransactionEnums.TransactionType.CREDIT,
                50000,
                "Money received",
                TransactionEnums.TransactionStatus.SUCCESS,
                now
        )).block();

        transactionRepository.save(new Transaction(
                null,
                "alice-112",
                TransactionEnums.TransactionType.DEBIT,
                20000,
                "Money sent",
                TransactionEnums.TransactionStatus.SUCCESS,
                now
        )).block();

        StepVerifier.create(
                        walletService.getMonthlySummary(
                                "alice-112",
                                year,
                                month
                        )
                )
                .assertNext(summary -> {
                    assertEquals(50000, summary.getTotalReceivedInPaise());
                    assertEquals(20000, summary.getTotalSentInPaise());
                    assertEquals(30000, summary.getNetAmountInPaise());
                })
                .verifyComplete();
    }
}
