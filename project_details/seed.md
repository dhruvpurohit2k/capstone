# Sample data

Apply [schema.sql](../backend/src/main/resources/db/schema.sql) before loading [data1.sql](../backend/src/main/resources/db/data1.sql). Hibernate runs with `ddl-auto=validate`.

To prepare a fresh local database and load the sample rows manually, run these commands from the repository root with your PostgreSQL connection configured.

```sh
psql -v ON_ERROR_STOP=1 -d healthdekho -f backend/src/main/resources/db/schema.sql
psql -v ON_ERROR_STOP=1 --single-transaction -d healthdekho -f backend/src/main/resources/db/data1.sql
```

Spring also loads `data1.sql` transactionally at startup with the `development` profile. The `prod` and `production` profiles disable automatic seeding. The sample includes five customer profiles, four products, three registered policies, 192 installments, three payments, and three recommendations. You can rerun the SQL in a single transaction to fill in missing sample rows.

`INSURANCE_ADMIN_PASSWORD` supplies the password for sign-in. Use the email of a seeded profile, such as `rahul@gmail.com`, which has policy `HDK-2026-1001`.
