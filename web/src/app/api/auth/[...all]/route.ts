import { getAuth } from "@/lib/auth";

async function handle(request: Request) {
  const auth = getAuth();
  return auth ? auth.handler(request) : Response.json({ error: "not_configured" }, { status: 503 });
}

export { handle as GET, handle as POST };
