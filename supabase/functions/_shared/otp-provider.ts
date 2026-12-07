// OTP delivery behind one small interface, so the provider can change without touching auth.
//
// The project reuses an existing paid 2Factor.in account ("2factor", the default). The generic
// "http-json" adapter stays as a fallback for gateways that take JSON with an API-key header
// (MSG91, Fast2SMS, ...). To change provider, add an adapter here and set OTP_PROVIDER.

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

/**
 * 2Factor.in adapter (https://2factor.in): GET /API/V1/<api key>/SMS/<phone>/<otp>[/<template>].
 * The API key travels in the URL path, so this class never lets a URL reach a log or an error
 * message: every failure is rethrown as a fixed string.
 * Env:
 *   OTP_2FACTOR_API_KEY    the account API key (secret)
 *   OTP_2FACTOR_TEMPLATE   optional approved OTP template name (needed for DLT-registered Indian senders)
 */
class TwoFactorProvider implements OtpProvider {
  async send(phoneE164: string, otp: string): Promise<void> {
    const key = requireEnv("OTP_2FACTOR_API_KEY");
    const template = Deno.env.get("OTP_2FACTOR_TEMPLATE");
    // 2Factor takes a 10-digit Indian number or digits with the country code.
    const digits = phoneE164.replace(/^\+/, "");
    const phone = digits.startsWith("91") && digits.length === 12 ? digits.slice(2) : digits;
    const parts = [encodeURIComponent(key), "SMS", encodeURIComponent(phone), encodeURIComponent(otp)];
    if (template) parts.push(encodeURIComponent(template));
    let res: Response;
    try {
      res = await fetch(`https://2factor.in/API/V1/${parts.join("/")}`, {
        redirect: "error",
        signal: AbortSignal.timeout(10_000),
      });
    } catch {
      throw new ProviderError("2factor request failed");
    }
    let status = "";
    try {
      status = String((await res.json())?.Status ?? "");
    } catch {
      // fall through to the generic failure below
    }
    if (!res.ok || status.toLowerCase() !== "success") {
      throw new ProviderError(`2factor rejected the request (http ${res.status}, status ${status || "unknown"})`);
    }
  }
}

export function getOtpProvider(): OtpProvider {
  const name = Deno.env.get("OTP_PROVIDER") ?? "2factor";
  switch (name) {
    case "2factor":
      return new TwoFactorProvider();
    case "http-json":
      return new HttpJsonProvider();
    default:
      throw new ProviderError(`unknown OTP_PROVIDER ${name}`);
  }
}

export function maskPhone(phoneE164: string): string {
  return phoneE164.length > 4 ? `${"*".repeat(phoneE164.length - 4)}${phoneE164.slice(-4)}` : "****";
}
