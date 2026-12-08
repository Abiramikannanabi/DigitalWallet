
package com.digitalwallet.wallet_service.controller;

import com.digitalwallet.wallet_service.client.AuthClient;
import com.digitalwallet.wallet_service.dto.AddMoneyRequest;
import com.digitalwallet.wallet_service.dto.MonthlySummaryResponse;
import com.digitalwallet.wallet_service.dto.TransferRequest;
import com.digitalwallet.wallet_service.dto.TransferResponse;
import com.digitalwallet.wallet_service.dto.UserLookupResponse;
import com.digitalwallet.wallet_service.model.Transaction;
import com.digitalwallet.wallet_service.model.Wallet;
import com.digitalwallet.wallet_service.service.WalletService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/wallets")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;
    private final AuthClient authClient;

    @PostMapping
    public Mono<ResponseEntity<Wallet>> createWallet(
            ServerWebExchange exchange) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            ));
        }

        return walletService.createWallet(userId)
                .map(wallet -> ResponseEntity
                        .status(HttpStatus.CREATED)
                        .body(wallet));
    }

    @PostMapping("/add-money")
    public Mono<ResponseEntity<Wallet>> addMoney(
            ServerWebExchange exchange,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody AddMoneyRequest request) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            ));
        }

        return walletService.addMoney(
                userId,
                request.getAmountInPaise(),
                idempotencyKey
        ).map(ResponseEntity::ok);
    }

    @GetMapping("/me")
    public Mono<ResponseEntity<Wallet>> getMyWallet(
            ServerWebExchange exchange) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            ));
        }

        return walletService.getWallet(userId)
                .map(ResponseEntity::ok);
    }

    @PostMapping("/transfer")
    public Mono<ResponseEntity<TransferResponse>> sendMoney(
            ServerWebExchange exchange,
            @RequestHeader("Authorization") String authorization,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {

        String senderUserId = exchange.getAttribute("authenticatedUserId");

        if (senderUserId == null || senderUserId.isBlank()) {
            return Mono.error((new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found")));
        }

        String accessToken = authorization.substring(7);

        Mono<UserLookupResponse> senderMono =
                authClient.getUserById(senderUserId, accessToken);

        Mono<UserLookupResponse> receiverMono =
                authClient.getUserByEmail(
                        request.getReceiverEmail(),
                        accessToken
                );

        return Mono.zip(senderMono, receiverMono)
                .flatMap(tuple -> {

                    UserLookupResponse sender = tuple.getT1();
                    UserLookupResponse receiver = tuple.getT2();

                    return walletService.sendMoney(
                            sender.getUserId(),
                            sender.getName(),
                            receiver.getUserId(),
                            receiver.getName(),
                            request.getAmountInPaise(),
                            idempotencyKey
                    );
                })
                .map(ResponseEntity::ok);
    }


    @GetMapping("/transactions")
    public Flux<Transaction> getTransactionHistory(
            ServerWebExchange exchange,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            ));
        }

        return walletService.getTransactionHistory(userId, page, size);
    }

    @GetMapping("/transactions/monthly-summary")
    public Mono<MonthlySummaryResponse> getMonthlySummary(
            ServerWebExchange exchange,
            @RequestParam int year,
            @RequestParam int month) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user not found"
            ));
        }

        return walletService.getMonthlySummary(userId, year, month);
    }
}
