# Sample data

Apply [schema.sql](../backend/src/main/resources/db/schema.sql) before loading [data1.sql](../backend/src/main/resources/db/data1.sql). Hibernate runs with `ddl-auto=validate`.

To prepare a fresh local database and load the sample rows manually, run these commands from the repository root with your PostgreSQL connection configured.

```sh
psql -v ON_ERROR_STOP=1 -d healthdekho -f backend/src/main/resources/db/schema.sql
psql -v ON_ERROR_STOP=1 --single-transaction -d healthdekho -f backend/src/main/resources/db/data1.sql
```

Spring also loads `data1.sql` transactionally at startup when `SPRING_PROFILES_ACTIVE=development`. The sample includes five customer profiles, four products, three registered policies, 192 installments, three payments, three recommendations, and two claims.

To enable login for a customer profile, set `CUSTOMER_PASSWORD_HASHES` on the backend to a JSON object whose keys are customer email addresses and whose values are individually generated bcrypt hashes. Store this value with the deployment secrets. An email must also exist in `customers`.
