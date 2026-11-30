# Database design

PostgreSQL uses BIGINT identity keys, DATE for dates, TIMESTAMP for creation and decision timestamps, and NUMERIC(15,2) for monetary amounts. Apply [schema.sql](../backend/src/main/resources/db/schema.sql) to a fresh database. Hibernate validates the tables mapped by the application at startup.

| Table | Application use |
| --- | --- |
| `customers` | Customer name, date of birth, unique email, phone number, optional address, and creation time. |
| `insurance_products` | Product catalog with a unique product code, whole-year term, premium, coverage, entry age limits, and availability. |
| `customer_policies` | Registered policies with a unique policy number, dates, term in years, premium and coverage snapshots, and policy status. The customer and product pair is unique. |
| `premium_installments` | Payment schedule, grace period, premium, penalty, amount paid, and status. The policy and installment number pair is unique. |
| `premium_payments` | Payment history with a receipt number, separate premium and penalty amounts, and optional payment method and unique transaction reference. |
| `policy_recommendations` | One row per recommended product, with its customer, goal, age, rationale, suitability description, model identifier, and creation time. |
| `insurance_claims` | Claims and decisions in the supplied schema and seed data. Claims are outside the current FR-1 through FR-3 application scope. |

The recommendation form sends the preferred term in months for FR-2. Available policy terms are provided to the model in years. Empty results have no recommendation row. Registration uses the recommended product ID and the same validations as browsing.

```mermaid
erDiagram
    CUSTOMERS ||--o{ CUSTOMER_POLICIES : owns
    INSURANCE_PRODUCTS ||--o{ CUSTOMER_POLICIES : defines
    CUSTOMER_POLICIES ||--|{ PREMIUM_INSTALLMENTS : schedules
    PREMIUM_INSTALLMENTS ||--o{ PREMIUM_PAYMENTS : receives
    CUSTOMERS ||--o{ POLICY_RECOMMENDATIONS : receives
    INSURANCE_PRODUCTS ||--o{ POLICY_RECOMMENDATIONS : appears_in
```
