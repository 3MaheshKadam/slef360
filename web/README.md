# FocusForge web

Optional dashboard and `/api/v1` routes. The phone app never needs this to block apps.

```bash
npm install            # also generates the Prisma client
cp .env.example .env   # then set DATABASE_URL, or leave it empty
npm run db:migrate     # only when DATABASE_URL is set
npm run dev            # http://localhost:3000/api/v1/health
npm run check          # lint, types and tests
npm run build
```
