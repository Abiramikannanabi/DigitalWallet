# Digital Wallet – Microservices Application

## 1. Project Overview

Digital Wallet is a microservices-based application that allows users to register, authenticate, add money to their wallets, transfer money to other users, and view their transaction history.

The application is built using Spring Boot WebFlux, MongoDB, and Google Cloud Pub/Sub.

The system uses separate microservices for authentication, wallet management, and notification processing.

A key design objective is maintaining financial consistency during money transfers while ensuring that notification failures do not affect successful payment operations.

## 2. Architecture

The application consists of three independently deployable microservices.

```mermaid
flowchart TD
    U[Client / Postman]

    U -->|Register / Login / JWT| A[Auth Service]
    U -->|Wallet Operations| W[Wallet Service]

    W -->|Retrieve User Details| A

    W -->|Save Transfer and Outbox Event| DB1[(Wallet MongoDB)]
    A --> DB2[(Auth MongoDB)]

    W -->|Publish Transfer Event| P[Google Cloud Pub/Sub]
    P -->|Consume Event| N[Notification Service]

    N --> DB3[(Notification MongoDB)]
    N -->|Sender and Receiver Notifications| C[Application Console]
```

### Microservices

| Service | Port | Responsibility |
|---|---:|---|
| Auth Service | 8081 | Registration, login, JWT authentication and logout |
| Wallet Service | 8080 | Wallet management, money addition, transfers and transaction history |
| Notification Service | 8083 | Asynchronous transfer notification processing |

Each service maintains its own MongoDB database.

| Service | Database |
|---|---|
| Auth Service | `wallet_auth_db` |
| Wallet Service | `wallet_db` |
| Notification Service | `wallet_notification_db` |

For detailed implementation information, refer to the individual service READMEs.

- [Auth Service](./auth-service/README.md)
- [Wallet Service](./wallet-service/README.md)
- [Notification Service](./notification-service/README.md)

## 3. Technology Stack

| Technology | Purpose |
|---|---|
| Java 17 | Programming language |
| Spring Boot | Microservice development |
| Spring WebFlux | Reactive REST APIs |
| Spring Security | Authentication and authorization |
| Spring Data Reactive MongoDB | Reactive database operations |
| MongoDB | Data persistence |
| Project Reactor | Reactive programming |
| JWT | Stateless authentication |
| Google Cloud Pub/Sub | Asynchronous messaging |
| JUnit 5 | Unit and integration testing |
| Mockito | Mocking dependencies during testing |
| Maven | Build and dependency management |

## 4. Application Workflow

### 4.1 User Registration and Authentication

1. A user registers through Auth Service.
2. Auth Service validates the registration details.
3. The password is hashed before being stored in MongoDB.
4. The user logs in using their email and password.
5. Auth Service generates a JWT access token.
6. The client uses the token to access protected APIs.

### 4.2 Adding Money

1. The authenticated user requests a money addition.
2. Wallet Service validates the amount and idempotency key.
3. The wallet balance is updated.
4. A credit transaction is recorded.
5. The operation is protected against duplicate requests through idempotency.

### 4.3 Money Transfer

Suppose User A has ₹1,000 and wants to transfer ₹300 to User B.

1. User A sends a transfer request.
2. Wallet Service validates the sender, receiver and transfer amount.
3. It checks the idempotency key.
4. It verifies that the sender has sufficient balance.
5. The sender's wallet is debited by ₹300.
6. The receiver's wallet is credited by ₹300.
7. Debit and credit transaction records are created.
8. An outbox event is saved in MongoDB.
9. The transfer is committed as a database transaction.

After the successful transfer:

| User | Previous Balance | Transfer | New Balance |
|---|---:|---:|---:|
| User A | ₹1,000 | -₹300 | ₹700 |
| User B | ₹500 | +₹300 | ₹800 |

### 4.4 Notification Processing

1. Wallet Service's outbox publisher retrieves pending events.
2. It publishes transfer events to Google Cloud Pub/Sub.
3. Notification Service consumes the events asynchronously.
4. It checks whether the transfer has already been processed.
5. It generates notifications for both sender and receiver.
6. The processed event is saved in MongoDB.
7. The Pub/Sub message is acknowledged after successful processing.

Notifications currently appear in the application console.

## 5. Important Business Rules

### Money Representation

Wallet balances and transfer amounts are stored in paise instead of using floating-point values.

For example:

- ₹100 = 10,000 paise
- ₹300 = 30,000 paise
- ₹1,000 = 100,000 paise

This avoids floating-point precision problems in financial calculations.

### Transfer Validation

- Sender and receiver must be valid users.
- A user cannot transfer money to themselves.
- Transfer amounts must be valid and positive.
- The sender must have sufficient balance.
- Duplicate operations must be prevented using idempotency keys.

### Transaction Consistency

MongoDB transactions are used to ensure that sender debit, receiver credit, transaction records and outbox event creation are committed together.

If an operation fails, the transaction is rolled back to prevent partial updates.

MongoDB must run as a replica set to support multi-document transactions.

## 6. Failure Handling and Reliability

### Atomic Money Transfers

Wallet Service uses MongoDB transactions to ensure that a transfer is completed as one logical operation.

If the transfer fails, partial wallet updates are rolled back.

### Idempotency

Idempotency keys help prevent duplicate money additions and transfers when clients retry requests.

### Outbox Pattern

The Outbox Pattern prevents a successful money transfer from depending directly on Notification Service availability.

The transfer and its notification event are stored in the same MongoDB transaction.

A separate publisher sends pending events to Google Cloud Pub/Sub.

### Asynchronous Notifications

Notification processing happens independently of the original transfer request.

If Notification Service is unavailable, unacknowledged Pub/Sub messages can be delivered again when the service becomes available, according to the subscription's retry and retention configuration.

### Duplicate Message Protection

Google Cloud Pub/Sub provides at-least-once delivery.

Notification Service maintains processed transfer records and a unique transfer ID index to prevent duplicate event processing.

## 7. Database Design

Each microservice owns its database.

### Auth Service – `wallet_auth_db`

- `users`: Stores user information, email and hashed passwords.

### Wallet Service – `wallet_db`

- `wallets`: Stores wallet balances.
- `transactions`: Stores credit and debit transactions.
- `transfers`: Stores transfer records.
- `moneyAdditions`: Stores money addition idempotency records.
- `outboxEvents`: Stores pending notification events.

### Notification Service – `wallet_notification_db`

- `processedEvents`: Stores processed transfer event IDs.

Indexes are maintained for important lookup and uniqueness requirements.

## 8. Prerequisites

Install the following before running the application:

- Java 17
- Maven
- MongoDB
- MongoDB configured as a replica set (`rs0`)
- Google Cloud project with Pub/Sub enabled
- Configured Pub/Sub topic and subscription
- Valid Google Cloud credentials

## 9. Configuration

Configure the required application properties and environment variables for each microservice.

Important configuration values include:

| Configuration | Purpose |
|---|---|
| `MONGODB_URI` | MongoDB connection string |
| `JWT_SECRET` | JWT signing secret |
| `GCP_PROJECT_ID` | Google Cloud project ID |
| `GCP_TOPIC_ID` | Pub/Sub topic ID |

Notification Service also requires the configured Pub/Sub subscription ID.

Example MongoDB connection strings:

```properties
MONGODB_URI=mongodb://localhost:27017/wallet_auth_db
MONGODB_URI=mongodb://localhost:27017/wallet_db?replicaSet=rs0
MONGODB_URI=mongodb://localhost:27017/wallet_notification_db?replicaSet=rs0
```

Use separate configuration values for each service according to its application properties.

Never commit actual credentials, JWT secrets or service account keys to Git.

## 10. Running the Application

Start MongoDB first and ensure that the replica set is configured.

Then start the microservices individually.

### 1. Auth Service

```powershell
cd auth-service
.\mvnw.cmd spring-boot:run
```

Runs on port `8081`.

### 2. Wallet Service

```powershell
cd wallet-service
.\mvnw.cmd spring-boot:run
```

Runs on port `8080`.

### 3. Notification Service

```powershell
cd notification-service
.\mvnw.cmd spring-boot:run
```

Runs on port `8083`.

Configure Google Cloud credentials and Pub/Sub settings before starting the services that use Pub/Sub.

## 11. Testing

The application uses JUnit 5 and Mockito for testing.

Testing focuses on important business and security scenarios, including:

- User registration and authentication.
- JWT validation and token revocation.
- Protected endpoint access.
- Money addition and duplicate request prevention.
- Successful money transfers.
- Insufficient balance handling.
- Transaction rollback.
- Transaction history and monthly spending.
- Asynchronous notification processing.
- Duplicate notification event protection.

Wallet Service also includes integration tests for MongoDB-backed operations.

## 12. Design Decisions

| Decision | Reason |
|---|---|
| Separate microservices | Independent responsibilities and deployment |
| Spring WebFlux | Reactive API and database programming |
| MongoDB | Document-oriented persistence |
| JWT authentication | Token-based access to protected APIs |
| Amounts stored in paise | Avoid floating-point precision issues |
| MongoDB transactions | Maintain consistency during transfers |
| Idempotency keys | Prevent duplicate financial operations |
| Outbox Pattern | Reliably coordinate database changes and event publishing |
| Google Cloud Pub/Sub | Decouple notification processing from payments |
| Processed event records | Protect against duplicate message processing |

## 13. Future Improvements

- Integrate an actual notification delivery provider.
- Add monitoring and centralized logging.
- Introduce an API Gateway if centralized routing becomes necessary.
- Add stronger distributed tracing across microservices.
- Improve operational handling for failed and repeatedly retried outbox events.

## 14. Project Structure

```text
DigitalWallet/
│
├── auth-service/
│   └── README.md
│
├── wallet-service/
│   └── README.md
│
├── notification-service/
│   └── README.md
│
└── README.md
```

Each microservice is independently buildable and deployable.

---

**Project:** Digital Wallet  
**Architecture:** Microservices  
**Backend:** Java, Spring Boot, Spring WebFlux  
**Database:** MongoDB  
**Messaging:** Google Cloud Pub/Sub