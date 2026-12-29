/** Only the addresses in ALLOWED_EMAILS may sign in. Without a list, nobody may. */
export function isAllowedEmail(email: string, list = process.env.ALLOWED_EMAILS ?? ""): boolean {
  return list.split(",").some((allowed) => allowed.trim() !== "" && allowed.trim().toLowerCase() === email.toLowerCase());
}
