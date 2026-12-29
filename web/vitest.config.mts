import { fileURLToPath } from "node:url";
import { defineConfig } from "vitest/config";

export default defineConfig({
  resolve: { alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) } },
  // One file at a time, because they share one database.
  test: { include: ["test/**/*.test.ts"], fileParallelism: false },
});
