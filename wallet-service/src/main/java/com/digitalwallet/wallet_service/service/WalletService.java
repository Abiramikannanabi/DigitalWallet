package com.digitalwallet.wallet_service.service;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import com.digitalwallet.wallet_service.dto.TransferNotificationEvent;
import com.digitalwallet.wallet_service.exception.InsufficientBalanceException;
import com.digitalwallet.wallet_service.repository.*;
import org.springframework.dao.DuplicateKeyException;
import com.digitalwallet.wallet_service.model.*;
import org.springframework.data.mongodb.core.aggregation.*;
import com.digitalwallet.wallet_service.dto.MonthlySummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.mongodb.core.FindAndModifyOptions;

import java.time.Instant;
import com.digitalwallet.wallet_service.dto.TransferResponse;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.dao.DuplicateKeyException;

@Service
@RequiredArgsConstructor
public class WalletService {


    private final WalletRepository walletRepository;
    private final ReactiveMongoTemplate reactiveMongoTemplate;
    private final TransactionRepository transactionRepository;
    private final TransferRepository transferRepository;
    private final TransactionalOperator transactionalOperator;
    private final MoneyAdditionRepository moneyAdditionRepository;
    private final OutboxEventRepository outboxEventRepository;

    public Mono<Wallet> createWallet(String userId) {

        return walletRepository.existsByUserId(userId)
                .flatMap(exists -> {
                    if (exists) {
                        return Mono.error(
                                new RuntimeException("Wallet already exists")
                        );
                    }

                    Instant now = Instant.now();

                    Wallet wallet = new Wallet(
                            null,
                            userId,
                            0L,
                            now,
                            now
                    );

                    return walletRepository.save(wallet);
                });
    }

    public Mono<Wallet> getWallet(String userId) {
        return walletRepository.findByUserId(userId)
                .switchIfEmpty(Mono.error(
                        new RuntimeException("Wallet not found")
                ));
    }

    public Mono<Wallet> addMoney(
            String userId,
            long amountInPaise,
            String idempotencyKey) {

        if (amountInPaise <= 0) {
            return Mono.error(
                    new IllegalArgumentException("Amount must be greater than zero"));
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Mono.error(
                    new IllegalArgumentException("Idempotency key is required"));
        }

        return moneyAdditionRepository.findByIdempotencyKey(idempotencyKey)

                .flatMap(existing -> {
                    if (!existing.getUserId().equals(userId)
                            || existing.getAmountInPaise() != amountInPaise) {

                        return Mono.error(new IllegalArgumentException(
                                "Idempotency key already used for a different request"));
                    }

                    return walletRepository.findByUserId(userId)
                            .switchIfEmpty(Mono.error(
                                    new RuntimeException("Wallet not found")));
                })

                .switchIfEmpty(Mono.defer(() -> {
                    MoneyAddition addition = new MoneyAddition(
                            null,
                            idempotencyKey,
                            userId,
                            amountInPaise,
                            Instant.now()
                    );

                    Query query = new Query(
                            Criteria.where("userId").is(userId));

                    Update update = new Update()
                            .inc("balanceInPaise", amountInPaise)
                            .set("updatedAt", Instant.now());

                    return moneyAdditionRepository.save(addition)
                            .then(reactiveMongoTemplate.findAndModify(
                                    query,
                                    update,
                                    FindAndModifyOptions.options().returnNew(true),
                                    Wallet.class
                            ))
                            .switchIfEmpty(Mono.error(
                                    new RuntimeException("Wallet not found")))
                            .flatMap(wallet -> {
                                Transaction transaction = new Transaction(
                                        null,
                                        userId,
                                        TransactionEnums.TransactionType.CREDIT,
                                        amountInPaise,
                                        "Money added to wallet",
                                        TransactionEnums.TransactionStatus.SUCCESS,
                                        Instant.now()
                                );

                                return transactionRepository.save(transaction)
                                        .thenReturn(wallet);
                            });
                }))
                .as(transactionalOperator::transactional)

                .onErrorResume(DuplicateKeyException.class, ex ->
                        moneyAdditionRepository.findByIdempotencyKey(idempotencyKey)
                                .flatMap(existing -> {

                                    if (!existing.getUserId().equals(userId)
                                            || existing.getAmountInPaise() != amountInPaise) {

                                        return Mono.error(new IllegalArgumentException(
                                                "Idempotency key already used for a different request"));
                                    }

                                    return walletRepository.findByUserId(userId)
                                            .switchIfEmpty(Mono.error(
                                                    new RuntimeException("Wallet not found")));
                                })
                );
    }
    public Mono<TransferResponse> sendMoney(
            String senderUserId,
            String senderName,
            String receiverUserId,
            String receiverName,
            long amountInPaise,
            String idempotencyKey) {
        if (senderUserId == null || receiverUserId == null ||
                senderUserId.isBlank() || receiverUserId.isBlank()) {
            return Mono.error(new IllegalArgumentException("User IDs are required"));
        }

        if (senderUserId.equals(receiverUserId)) {
            return Mono.error(new IllegalArgumentException(
                    "You cannot transfer money to yourself"));
        }

        if (amountInPaise <= 0) {
            return Mono.error(new IllegalArgumentException(
                    "Amount must be greater than zero"));
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Mono.error(new IllegalArgumentException(
                    "Idempotency key is required"));
        }

        return transferRepository.findByIdempotencyKey(idempotencyKey)
                .flatMap(existing -> resolveExistingTransfer(
                        existing,
                        senderUserId,
                        receiverUserId,
                        amountInPaise
                ))
                .switchIfEmpty(Mono.defer(() ->
                        executeTransfer(
                                senderUserId,
                                senderName,
                                receiverUserId,
                                receiverName,
                                amountInPaise,
                                idempotencyKey
                        )
                ))
                .onErrorResume(DuplicateKeyException.class, exception ->
                        transferRepository.findByIdempotencyKey(idempotencyKey)
                                .switchIfEmpty(Mono.error(exception))
                                .flatMap(existing -> resolveExistingTransfer(
                                        existing,
                                        senderUserId,
                                        receiverUserId,
                                        amountInPaise
                                ))
                );
    }
    private Mono<TransferResponse> executeTransfer(
            String senderUserId,
            String senderName,
            String receiverUserId,
            String receiverName,
            long amountInPaise,
            String idempotencyKey) {

        return Mono.defer(() -> {

            Transfer transfer = new Transfer(
                    null,
                    idempotencyKey,
                    senderUserId,
                    receiverUserId,
                    amountInPaise,
                    TransactionEnums.TransactionStatus.SUCCESS,
                    Instant.now()
            );

            return walletRepository.findByUserId(senderUserId)
                    .switchIfEmpty(Mono.error(
                            new RuntimeException("Sender wallet not found")))
                    .then(walletRepository.findByUserId(receiverUserId))
                    .switchIfEmpty(Mono.error(
                            new RuntimeException("Receiver wallet not found")))

                    .then(transferRepository.save(transfer))

                    .flatMap(savedTransfer -> {

                        Query senderQuery = new Query(
                                Criteria.where("userId").is(senderUserId)
                                        .and("balanceInPaise").gte(amountInPaise)
                        );

                        Update debitUpdate = new Update()
                                .inc("balanceInPaise", -amountInPaise)
                                .set("updatedAt", Instant.now());

                        return reactiveMongoTemplate.findAndModify(
                                        senderQuery,
                                        debitUpdate,
                                        FindAndModifyOptions.options().returnNew(true),
                                        Wallet.class
                                )
                                .switchIfEmpty(Mono.error(
                                        new InsufficientBalanceException("Insufficient balance")))

                                .flatMap(senderWallet -> {

                                    Query receiverQuery = new Query(
                                            Criteria.where("userId").is(receiverUserId)
                                    );

                                    Update creditUpdate = new Update()
                                            .inc("balanceInPaise", amountInPaise)
                                            .set("updatedAt", Instant.now());

                                    return reactiveMongoTemplate.findAndModify(
                                                    receiverQuery,
                                                    creditUpdate,
                                                    FindAndModifyOptions.options().returnNew(true),
                                                    Wallet.class
                                            )
                                            .switchIfEmpty(Mono.error(
                                                    new RuntimeException("Receiver wallet not found")))

                                            .flatMap(receiverWallet -> {

                                                Transaction debit = new Transaction(
                                                        null,
                                                        senderUserId,
                                                        TransactionEnums.TransactionType.DEBIT,
                                                        amountInPaise,
                                                        "Money sent to " + receiverUserId,
                                                        TransactionEnums.TransactionStatus.SUCCESS,
                                                        Instant.now()
                                                );

                                                Transaction credit = new Transaction(
                                                        null,
                                                        receiverUserId,
                                                        TransactionEnums.TransactionType.CREDIT,
                                                        amountInPaise,
                                                        "Money received from " + senderUserId,
                                                        TransactionEnums.TransactionStatus.SUCCESS,
                                                        Instant.now()
                                                );

                                                return transactionRepository.save(debit)
                                                        .then(transactionRepository.save(credit))

                                                        .then(Mono.defer(() -> {

                                                            TransferNotificationEvent event = new TransferNotificationEvent(
                                                                    savedTransfer.getId(),
                                                                    senderUserId,
                                                                    senderName,
                                                                    receiverUserId,
                                                                    receiverName,
                                                                    amountInPaise,
                                                                    savedTransfer.getCreatedAt().toString()
                                                            );
                                                            OutboxEvent outboxEvent = new OutboxEvent(
                                                                    null,
                                                                    savedTransfer.getId(),
                                                                    event,
                                                                    "PENDING",
                                                                    Instant.now(),
                                                                    null,
                                                                    0
                                                            );

                                                            return outboxEventRepository.save(outboxEvent);
                                                        }))

                                                        .thenReturn(toTransferResponse(savedTransfer));
                                            });
                                });
                    });
        }).as(transactionalOperator::transactional);
    }
    private TransferResponse toTransferResponse(Transfer transfer) {

        return new TransferResponse(
                transfer.getId(),
                transfer.getSenderUserId(),
                transfer.getReceiverUserId(),
                transfer.getAmountInPaise(),
                transfer.getStatus(),
                "Transfer successful"
        );
    }
    public Flux<Transaction> getTransactionHistory(String userId) {

        return transactionRepository
                .findByUserIdOrderByCreatedAtDesc(userId);
    }
    public Flux<Transaction> getTransactionHistory(
            String userId,
            int page,
            int size) {

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        return transactionRepository.findByUserId(userId, pageable);
    }
    public Mono<MonthlySummaryResponse> getMonthlySummary(
            String userId,
            int year,
            int month) {

        if (userId == null || userId.isBlank()) {
            return Mono.error(
                    new IllegalArgumentException("User ID is required"));
        }

        if (month < 1 || month > 12) {
            return Mono.error(
                    new IllegalArgumentException("Month must be between 1 and 12"));
        }

        if (year < 1) {
            return Mono.error(
                    new IllegalArgumentException("Invalid year"));
        }

        Instant startDate = LocalDate.of(year, month, 1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();

        Instant endDate = LocalDate.of(year, month, 1)
                .plusMonths(1)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();

        MatchOperation matchOperation = Aggregation.match(
                new Criteria().andOperator(
                        Criteria.where("userId").is(userId),
                        Criteria.where("createdAt")
                                .gte(startDate)
                                .lt(endDate),
                        Criteria.where("status")
                                .is(TransactionEnums.TransactionStatus.SUCCESS)
                )
        );

        GroupOperation groupOperation = Aggregation.group()
                .sum(
                        ConditionalOperators.when(
                                Criteria.where("type")
                                        .is(TransactionEnums.TransactionType.CREDIT)
                        ).thenValueOf("amountInPaise").otherwise(0)
                ).as("totalReceivedInPaise")
                .sum(
                        ConditionalOperators.when(
                                Criteria.where("type")
                                        .is(TransactionEnums.TransactionType.DEBIT)
                        ).thenValueOf("amountInPaise").otherwise(0)
                ).as("totalSentInPaise");

        ProjectionOperation projectionOperation = Aggregation.project()
                .and("totalReceivedInPaise")
                .as("totalReceivedInPaise")
                .and("totalSentInPaise")
                .as("totalSentInPaise")
                .and(
                        ArithmeticOperators.Subtract.valueOf("totalReceivedInPaise")
                                .subtract("totalSentInPaise")
                ).as("netAmountInPaise");

       Aggregation aggregation = Aggregation.newAggregation(
                matchOperation,
                groupOperation,
                projectionOperation
        );

        return reactiveMongoTemplate.aggregate(
                        aggregation,
                        "transactions",
                        MonthlySummaryResponse.class
                )
                .next()
                .defaultIfEmpty(new MonthlySummaryResponse(0L, 0L, 0L));
    }
    private Mono<TransferResponse> resolveExistingTransfer(
            Transfer existing,
            String senderUserId,
            String receiverUserId,
            long amountInPaise) {

        if (!existing.getSenderUserId().equals(senderUserId)
                || !existing.getReceiverUserId().equals(receiverUserId)
                || existing.getAmountInPaise() != amountInPaise) {

            return Mono.error(new IllegalArgumentException(
                    "Idempotency key already used for a different transfer request"));
        }

        return Mono.just(toTransferResponse(existing));
    }

}