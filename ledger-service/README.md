# Ledger Service

Double-entry bookkeeping microservice for the Paytm payments platform.
Runs on **port 8084**, shares the same PostgreSQL and Kafka as the rest of the stack.

## Architecture

```
wallet-service  ──→ kafka: wallet.credited          ──→  ledger-service
transaction-service ──→ kafka: transaction.completed ──→  ledger-service
fraud-service ──→ kafka: transaction.fraud_confirmed ──→  ledger-service

ledger-service  ──→ kafka: ledger.posted             ──→  (audit / reporting)
```

## Chart of Accounts

| Code | Name                   | Type      | Normal Balance |
|------|------------------------|-----------|----------------|
| 1001 | Cash / Float Account   | ASSET     | DEBIT          |
| 1002 | Fees Receivable        | ASSET     | DEBIT          |
| 2001 | User Wallet Payable    | LIABILITY | CREDIT         |
| 2002 | Pending Settlement     | LIABILITY | CREDIT         |
| 3001 | Retained Earnings      | EQUITY    | CREDIT         |
| 4001 | Transaction Fee Revenue| REVENUE   | CREDIT         |
| 4002 | Topup Fee Revenue      | REVENUE   | CREDIT         |
| 5001 | Payment Gateway Expense| EXPENSE   | DEBIT          |
| 5002 | Fraud Loss Expense     | EXPENSE   | DEBIT          |

## Accounting Rules

### Wallet Topup (₹1000)
```
DR 1001  Cash / Float Account     1000.00
CR 2001  User Wallet Payable      1000.00
```

### P2P Transfer ₹500 (fee 0.5% = ₹2.50)
```
DR 2001  User Wallet Payable      500.00   (sender)
CR 2001  User Wallet Payable      497.50   (receiver)
CR 4001  Transaction Fee Revenue    2.50
```

### Fraud Write-off ₹200
```
DR 5002  Fraud Loss Expense       200.00
CR 1001  Cash / Float Account     200.00
```

## REST API

### List all accounts
```
GET /api/ledger/accounts
```

### Account balance
```
GET /api/ledger/accounts/2001/balance
```

### Account statement (all lines, newest first)
```
GET /api/ledger/accounts/2001/statement
```

### Manually post a journal entry
```
POST /api/ledger/journals
{
  "reference": "MANUAL-001",
  "description": "Opening balance entry",
  "lines": [
    { "accountCode": "1001", "debitAmount": 50000, "creditAmount": 0, "memo": "Opening cash" },
    { "accountCode": "3001", "debitAmount": 0, "creditAmount": 50000, "memo": "Opening equity" }
  ]
}
```

### Void a journal
```
POST /api/ledger/journals/MANUAL-001/void
```

### List all journals
```
GET /api/ledger/journals
```

## Running

### With Docker Compose (add to paytm-full stack)
```bash
# Copy docker-compose-snippet.yml into paytm-full/docker-compose.yml
# then:
cd paytm-full
docker-compose up -d ledger-service
```

### Standalone (local dev)
```bash
cd ledger-service
mvn spring-boot:run
# Expects postgres on localhost:5432 and kafka on localhost:9092
```

## Key Design Decisions

- **Idempotent posting**: reference field is UNIQUE — replaying a Kafka event never double-posts.
- **Immutable lines**: ledger lines are never updated; voiding creates a reversing entry.
- **Balance constraint**: `postJournal()` rejects any entry where ΣDebits ≠ ΣCredits.
- **`ledger.posted` topic**: emitted after every successful post, enabling async audit trail.
