
package com.digitalwallet.notification_service.controller;

import com.digitalwallet.notification_service.model.Notification;
import com.digitalwallet.notification_service.service.NotificationService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public Flux<Notification> getMyNotifications(
            ServerWebExchange exchange) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User is not authenticated"
            );
        }

        return notificationService.getUserNotifications(userId);
    }

    @GetMapping("/unread")
    public Flux<Notification> getUnreadNotifications(
            ServerWebExchange exchange) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User is not authenticated"
            );
        }

        return notificationService.getUnreadNotifications(userId);
    }
    @PatchMapping("/{id}/read")
    public Mono<Notification> markAsRead(
            @PathVariable String id,
            ServerWebExchange exchange) {

        String userId = exchange.getAttribute("authenticatedUserId");

        if (userId == null || userId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User is not authenticated"
            );
        }

        return notificationService.markAsRead(id, userId);
    }
}
