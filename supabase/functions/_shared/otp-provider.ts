// OTP delivery behind one small interface, so the provider can change without touching auth.
//
// The project currently reuses an existing paid OTP/SMS account. Until its name and API are
// known, the generic "http-json" adapter covers most Indian SMS gateways (MSG91, 2Factor,
// Fast2SMS, Textlocal, ...): it POSTs JSON to a fixed HTTPS endpoint with an API-key header.
// When the provider is confirmed, add a dedicated adapter here and set OTP_PROVIDER to it.

export interface OtpProvider {
  send(phoneE164: string, otp: string): Promise<void>;
}

class ProviderError extends Error {}

function requireEnv(name: string): string {
  const v = Deno.env.get(name);
  if (!v) throw new ProviderError(`missing env ${name}`);
  return v;
}

/**
 * Generic JSON-over-HTTPS adapter.
 * Env:
 *   OTP_HTTP_URL           fixed https endpoint of the provider (never user-supplied)
 *   OTP_HTTP_KEY_HEADER    header name for the API key, e.g. "authkey" or "Authorization"
 *   OTP_HTTP_KEY           the API key (secret)
 *   OTP_HTTP_BODY          JSON template; {{phone}}, {{phone_national}} and {{otp}} are substituted
 *                          e.g. {"mobile":"{{phone}}","otp":"{{otp}}","template_id":"abc"}
 */
class HttpJsonProvider implements OtpProvider {
  private url: URL;
  constructor() {
    this.url = new URL(requireEnv("OTP_HTTP_URL"));
    if (this.url.protocol !== "https:") throw new ProviderError("OTP_HTTP_URL must be https");
  }

  async send(phoneE164: string, otp: string): Promise<void> {
    const keyHeader = requireEnv("OTP_HTTP_KEY_HEADER");
    const key = requireEnv("OTP_HTTP_KEY");
    const template = requireEnv("OTP_HTTP_BODY");
    const national = phoneE164.replace(/^\+91/, "");
    // Substitute into the parsed template so values are JSON-encoded, never spliced as raw text.
    const body = JSON.parse(template, (_k, v) =>
      typeof v === "string"
        ? v.replaceAll("{{phone}}", phoneE164.replace(/^\+/, ""))
            .replaceAll("{{phone_national}}", national)
            .replaceAll("{{otp}}", otp)
        : v
    );
    const res = await fetch(this.url, {
      method: "POST",
      headers: { "content-type": "application/json", [keyHeader]: key },
      body: JSON.stringify(body),
      redirect: "error",
      signal: AbortSignal.timeout(10_000),
    });
    if (!res.ok) throw new ProviderError(`provider responded ${res.status}`);
  }
}

export function getOtpProvider(): OtpProvider {
  const name = Deno.env.get("OTP_PROVIDER") ?? "http-json";
  switch (name) {
    case "http-json":
      return new HttpJsonProvider();
    default:
      throw new ProviderError(`unknown OTP_PROVIDER ${name}`);
  }
}

export function maskPhone(phoneE164: string): string {
  return phoneE164.length > 4 ? `${"*".repeat(phoneE164.length - 4)}${phoneE164.slice(-4)}` : "****";
}
