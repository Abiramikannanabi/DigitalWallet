# Postman demo — Digital Wallet

This collection demonstrates the assignment's end-to-end wallet flow against the APIs currently implemented in this repository.

## Prerequisites

1. Start MongoDB and configure the required environment variables for the services.
2. Start Auth Service at `http://localhost:8081`.
3. Start Wallet Service at `http://localhost:8080`.
4. Start Notification Service and configure its Google Cloud Pub/Sub project, topic, and subscription.
5. Import `DigitalWallet.postman_collection.json` into Postman.

## Run the flow

Run the requests in collection order:

1. Register User A and User B.
2. Log in both users; the collection saves their user IDs and access tokens automatically.
3. Create both wallets.
4. Add ₹1,000 to User A (`amountInPaise: 100000`).
5. Transfer ₹300 to User B (`amountInPaise: 30000`).
6. Retrieve both users' transaction histories and monthly summaries.
7. Log User A out and verify that the token is rejected by `/api/auth/me`.

The default emails are `wallet.user.a@example.com` and `wallet.user.b@example.com`. Change the collection variables before running if these addresses have already been registered. The default month/year variables are `12` and `2026`; change them to the month/year you want to inspect.

## Notification verification

Transfer notifications are published asynchronously through Google Cloud Pub/Sub. The current Notification Service exposes no HTTP endpoint for reading notification history. After the transfer request, verify the received/sent notification processing in the Notification Service logs (and the configured Pub/Sub subscriber). Do not interpret the absence of an HTTP notification response as a failed payment.

## Notes

- All money amounts in request bodies are in paise, not rupees.
- Idempotency keys are generated for add-money and transfer requests when each request runs.
- Wallet endpoints in the current implementation require the `X-User-Id` header. Transfer also requires User A's bearer token so Wallet Service can look up the sender and receiver through Auth Service.
- The collection's wallet-creation test accepts `409` to allow reruns where the wallet already exists. For a clean first run, use fresh user emails.
