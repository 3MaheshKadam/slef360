import { answer, forPhone, problem, readJson } from "@/lib/api";
import { applySync, syncRequest } from "@/lib/sync";

export const POST = (request: Request) =>
  forPhone(request, async (db, phone) => {
    const sent = syncRequest.safeParse(await readJson(request));
    if (!sent.success) {
      // Paths only: the values are the user's.
      console.error("Sync refused", sent.error.issues.map((issue) => `${issue.path.join(".")} ${issue.code}`).slice(0, 10));
      return problem(400, "invalid_request");
    }
    return answer({ edits: await applySync(db, phone, sent.data) });
  });
