import "dotenv/config";
import { defineConfig } from "prisma/config";

export default defineConfig({
  schema: "prisma/schema.prisma",
  migrations: { path: "prisma/migrations" },
  // Optional so that `prisma generate` and `next build` work without a database.
  datasource: { url: process.env.DATABASE_URL ?? "" },
});
