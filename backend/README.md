# GymPR API

Use Node 22 or later and PostgreSQL 16. Run the following commands in this directory. Before migrating, copy [.env.example](.env.example) to `.env`, set a PostgreSQL DATABASE_URL and provide a random JWT_SECRET of at least 32 bytes. Generate a local secret with `node -p "require('crypto').randomBytes(32).toString('hex')"`. Keep it private.

```sh
npm ci
npm run prisma:generate
npx prisma migrate deploy
npm run seed
npm run dev
```

Use the checked-in migrations under [prisma](prisma) for a fresh database. Read [the upgrade procedure](../docs/RELEASE_READINESS.md) before touching existing data. Check `GET /health` for process availability and `GET /ready` for database readiness on port 4000. The stock development entry point listens on all interfaces. Restrict network access, and use a trusted HTTPS endpoint for the Android client.

## Local fixtures

On a disposable development database only, `npm run seed:demo` replaces the @gympr.app sample accounts and their associated rows. It includes the exercise catalog. The member is `demo@gympr.app` with password `demo1234`. The owner is `owner@gympr.app` with password `owner1234`. Never deploy those fixtures.

## Tests

Run `npm test` for fast regressions. To exercise PostgreSQL, use a separate local disposable database named `gympr_ci`, set DATABASE_URL for that database, set NODE_ENV to `test` and use a test-only JWT_SECRET. Apply migrations there and run the following command.

```sh
node --test test/postgres-smoke.test.js test/privacy.postgres.test.js test/workflows.postgres.test.js test/upgrade.postgres.test.js
```

See [access and API policy](ACCESS.md) for authentication, browsing, attendance, bookings, proof review and sandbox billing. The [CI workflow](../.github/workflows/ci.yml) exercises the Android app and API separately. No real payments or external media provider are configured.
