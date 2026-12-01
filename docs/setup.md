# Backend setup (one time, done by the project owner)

Docker isn't installed on the dev machine, so we develop against a **hosted Supabase dev project** rather than `supabase start`.

## 1. Create the project
1. Create a free project at supabase.com. Pick the Mumbai region (`ap-south-1`).
2. Link it locally:
   ```bash
   supabase login
   ```
   ```bash
   supabase link --project-ref <your-project-ref>
   ```
3. Push the schema, then seed it once:
   ```bash
   supabase db push
   ```
   Then paste `supabase/seed.sql` into the SQL editor. It is dev data only.

## 2. Auth settings (Dashboard → Authentication)
- **Providers:**
  - Enable **Phone**. The SMS provider can be left as-is, because the hook replaces delivery.
  - Enable **Email**.
  - Google is optional.
- **Hooks → Send SMS hook:** set it to HTTPS, pointing at `https://<ref>.supabase.co/functions/v1/send-sms-hook`. Copy the generated secret into `SEND_SMS_HOOK_SECRET`.
- **SMTP:** use Resend (`smtp.resend.com`, port 465, user `resend`, password = your Resend API key). The sender must be on a domain verified in Resend.
- **Test OTPs:** add `919999900001`–`919999900013` with a fixed code so you can sign in as the seeded accounts.
- **URL configuration:** add the web app URL and the mobile deep-link schemes (`sparebirds://auth-callback`).

## 3. Edge Functions
```bash
cp supabase/functions/.env.example supabase/functions/.env
```
Fill in `supabase/functions/.env` yourself. It is git-ignored; never commit it. Then upload the secrets and deploy both functions:
```bash
supabase secrets set --env-file supabase/functions/.env
```
```bash
supabase functions deploy send-sms-hook --no-verify-jwt
```
```bash
supabase functions deploy notify-email --no-verify-jwt
```
Both functions verify their own callers: the hook with a Standard Webhooks signature, and email with the `x-webhook-secret` header.

## 4. Database Webhook for email
Dashboard → Database → Webhooks → new webhook:
- **Table:** `public.notifications`
- **Event:** INSERT
- **Target:** HTTP POST to `https://<ref>.supabase.co/functions/v1/notify-email`
- **Header:** `x-webhook-secret: <NOTIFY_WEBHOOK_SECRET>`

## 5. Hand the clients their config
Each app needs only `SUPABASE_URL` and the **anon/publishable key**:
- Web: `web/.env.local` (git-ignored)
- Android: `android/local.properties` (git-ignored), read into `BuildConfig`
- iOS: `ios/Config/Secrets.xcconfig` (git-ignored)

The service-role key stays in Supabase secrets only.
