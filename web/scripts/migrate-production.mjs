// Vercel runs this before each build. Previews share the database, so only production may change it.
import { execSync } from "node:child_process";

if (process.env.VERCEL_ENV === "production" && process.env.DATABASE_URL) {
  execSync("npx prisma migrate deploy", { stdio: "inherit" });
} else {
  console.log("No migration: this is not production, or DATABASE_URL is not set.");
}
