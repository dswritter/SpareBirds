/** Only same-site relative paths are allowed as post-sign-in destinations (no open redirects). */
export function safeNext(next: unknown, fallback = "/"): string {
  if (typeof next !== "string") return fallback;
  if (!next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) return fallback;
  if (next.length > 500) return fallback;
  return next;
}

/** Adds or replaces a query param on a relative URL. */
export function withParam(path: string, key: string, value: string | null) {
  const u = new URL(path, "http://x");
  if (value === null) u.searchParams.delete(key);
  else u.searchParams.set(key, value);
  const qs = u.searchParams.toString();
  return u.pathname + (qs ? `?${qs}` : "") + u.hash;
}
