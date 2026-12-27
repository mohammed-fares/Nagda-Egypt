# DATABASE ERD — Nagda Egypt (نجدة مصر)

```mermaid
erDiagram
    USERS ||--o{ VEHICLES : owns
    USERS ||--o{ DEVICES : registers
    USERS ||--o{ NOTIFICATIONS : receives
    USERS ||--o{ WALLET_TRANSACTIONS : logs
    USERS ||--o| PHONE_IDENTITIES : reserves
    USERS ||--o| ACTIVE_SOS_LOCKS : holds
    USERS ||--o| KYC_SUBMISSIONS : submits
    USERS ||--o| TECHNICIAN_PROFILES : configures

    USERS ||--o{ SOS_TICKETS : creates
    SOS_TICKETS ||--|| SECRETS_ARRIVAL : isolates_otp
    SOS_TICKETS ||--o{ SOS_MESSAGES : hosts
    SOS_TICKETS ||--o{ SOS_EVENTS : tracks
    SOS_TICKETS ||--o| SOS_WAITLIST : queues
    SOS_TICKETS ||--o{ PAYMENTS : bills
    SOS_TICKETS ||--o{ INVOICES : issues

    MERCHANTS ||--o{ MERCHANT_PRODUCTS : lists
    MERCHANTS ||--o{ MERCHANT_ORDERS : receives
    MERCHANTS ||--o{ INVENTORY_LEDGER : audits
    SOS_TICKETS ||--o{ MERCHANT_ORDERS : links_relatedTicketId

    SOS_TICKETS ||--o{ SERVICE_ESCALATIONS : escalates_to
    SERVICE_ESCALATIONS ||--o{ OPERATIONS_ASSIGNMENTS : assigns
    SERVICE_ESCALATIONS ||--o{ OPERATIONS_CONTACT_LOGS : logs_consent
    SERVICE_ESCALATIONS ||--o{ OPERATIONS_NOTES : annotates
    SOS_TICKETS ||--o{ DEMAND_GAPS : records_missing

    VIRTUAL_USERS ||--o{ VIRTUAL_USER_SESSIONS : runs
    SIMULATION_SCENARIOS ||--o{ SIMULATION_SCHEDULES : schedules
    SIMULATION_SCENARIOS ||--o{ SIMULATION_EVENTS : emits
    SIMULATION_SCENARIOS ||--o{ MERCHANT_DEMO_ORDERS : spawns_demo
    SIMULATION_SCENARIOS ||--o{ TECHNICIAN_DEMO_JOBS : spawns_demo
    SIMULATION_SCENARIOS ||--o{ CUSTOMER_DEMO_REQUESTS : spawns_demo
    VIRTUAL_USERS ||--o{ SIMULATION_AUDIT_LOGS : audited_by
```

## ملاحظة العزل
لا توجد أي علاقة ربط أو مفتاح أجنبي بين مجموعات `SANDBOX` (`VIRTUAL_USERS`, `*_DEMO_*`, `SIMULATION_*`) ومجموعات `PRODUCTION` (`SOS_TICKETS`, `MERCHANT_PRODUCTS`, `INVENTORY_LEDGER`, `PAYMENTS`, `INVOICES`, `WALLET_TRANSACTIONS`).
