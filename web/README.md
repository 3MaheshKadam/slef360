# FocusForge web

Optional dashboard and `/api/v1` routes. The phone app never needs this to block apps.

```bash
npm install            # also generates the Prisma client
cp .env.example .env   # each setting is explained there, all may stay empty
npm run db:migrate     # only when DATABASE_URL is set
npm run dev            # http://localhost:3000/api/v1/health
npm run check          # lint, types and tests
npm run build
```

The sync and sign-in tests need an empty PostgreSQL database, given as `TEST_DATABASE_URL` with the migrations applied.
Without it they are skipped. To put the site online, see [WEB-SETUP.md](../docs/WEB-SETUP.md).
