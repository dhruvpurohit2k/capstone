# Sample data

Apply [schema.sql](../backend/src/main/resources/db/schema.sql) before loading [data1.sql](../backend/src/main/resources/db/data1.sql). Hibernate runs with `ddl-auto=validate`.

To prepare a fresh local database and load the sample rows manually, run these commands from the repository root with your PostgreSQL connection configured.

```sh
psql -v ON_ERROR_STOP=1 -d healthdekho -f backend/src/main/resources/db/schema.sql
psql -v ON_ERROR_STOP=1 --single-transaction -d healthdekho -f backend/src/main/resources/db/data1.sql
```

Spring also loads `data1.sql` transactionally at startup with the `development` profile. The `prod` and `production` profiles disable automatic seeding. The sample includes five customer profiles, four products, three registered policies, 192 installments, three payments, three recommendations, and two claims. You can rerun the SQL in a single transaction to fill in missing sample rows.

To sign in to a seeded profile, set `INSURANCE_ADMIN_EMAIL` to its email in `customers` and set `INSURANCE_ADMIN_PASSWORD` in the backend deployment secrets. The seed assigns policy `HDK-2026-1001` to `rahul@gmail.com`. Additional customer logins can use `CUSTOMER_PASSWORD_HASHES`, a JSON object mapping their emails to bcrypt hashes.
