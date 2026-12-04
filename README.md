# Banking Transaction System

A production-oriented Banking Transaction System built using Java, Spring Boot, and PostgreSQL.

The project demonstrates core banking operations such as account creation, deposits, withdrawals, fund transfers, and transaction history while following a layered architecture (Controller → Service → Repository). The project is being developed incrementally with production-grade features such as idempotency, concurrency handling, database locking, logging, and performance testing planned in upcoming iterations.

---

## Tech Stack

- Java 21
- Spring Boot
- Spring Data JPA
- Hibernate
- PostgreSQL
- Maven
- Lombok

---

## Features

### Implemented

- Create bank accounts
- View account details
- Deposit money
- Withdraw money
- Transfer funds between accounts
- Automatic transaction recording
- Transaction history API
- Global exception handling
- Layered architecture

---

## Project Structure

```text
src
├── controller
├── service
│   └── impl
├── repository
├── entity
├── dto
│   ├── request
│   └── response
├── exception
├── enums
└── config
```

---

## REST APIs

### Account APIs

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/accounts` | Create a new account |
| GET | `/accounts/{accountNumber}` | Get account details |
| POST | `/accounts/deposit` | Deposit money |
| POST | `/accounts/withdraw` | Withdraw money |
| POST | `/accounts/transfer` | Transfer money |

### Transaction APIs

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/transactions` | Get all transactions |

### Report & Analytics APIs (UI-Ready)

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/reports/summary` | System-wide KPIs (customers, accounts, balances, transaction stats) |
| GET | `/api/reports/daily-transactions?days=30` | Daily transaction volume and count grouped by type & status |
| GET | `/api/reports/breakdown` | Transaction count & volume breakdown by type & status |
| GET | `/api/reports/top-accounts?limit=10` | Top accounts ranked by transaction volume |
| GET | `/api/reports/transactions` | Paginated & filterable transaction search (`accountNumber`, `type`, `status`, `from`, `to`, `page`, `size`) |

---

## Architecture

```text
                Client
                   │
                   ▼
          AccountController
                   │
                   ▼
          AccountServiceImpl
                   │
        ┌──────────┴──────────┐
        │                     │
        ▼                     ▼
 Update Account        Record Transaction
        │                     │
        └──────────┬──────────┘
                   ▼
             PostgreSQL Database
```

---

## Project Status

### Completed

- Account Management & Customer CRUD
- Deposit, Withdraw & Transfer APIs
- Transaction Recording & History API
- Idempotency & Duplicate Transaction Prevention
- Concurrency Handling (`ExecutorService` + `CompletableFuture`)
- Pessimistic Database Locking & Deadlock Prevention
- Structured Logging (SLF4J + MDC) & Custom Exceptions
- Unit, Integration & Concurrency Stress Tests + Load Simulator
- SQL Reports, Database Indexes, `EXPLAIN ANALYZE` & CORS for UI

### Planned

- 50,000-Transaction Performance Testing (1/5/10/20 threads)
- Architecture & ER Diagrams
- Final Refactoring & Design Documentation

---

## Development Progress

- ✅ Day 1 – Project Setup, Database Design, Entities, Repositories
- ✅ Day 2 – DTOs, CRUD APIs, Deposit & Withdrawal APIs
- ✅ Day 3 – Transfer API, Business Validations, Exception Handling
- ✅ Day 4 – Transaction Module & Transaction History
- ✅ Day 5 – Idempotency & Duplicate Transaction Handling
- ✅ Day 6 – Concurrency Implementation (`ExecutorService`)
- ✅ Day 7 – Database Locking (`Pessimistic Locking`) & Deadlock Prevention
- ✅ Day 8 – Structured Logging & Custom Exceptions
- ✅ Day 9 – Unit Tests & Integration Tests
- ✅ Day 10 – Concurrency Tests & Load Simulator
- ✅ Day 11 – SQL Reports, Indexes, `EXPLAIN ANALYZE` & UI-Ready Report APIs