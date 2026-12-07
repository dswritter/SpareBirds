# Backend setup

Everything runs from the terminal with the Supabase CLI. Docker isn't needed: we develop against the hosted project (`pjotfbbiyjvxnczdamik`).

## 1. Sign in and link
```bash
supabase login
```
```bash
supabase link --project-ref pjotfbbiyjvxnczdamik
```

## 2. Schema
```bash
supabase db push --remote
```
The migrations include the email trigger. It stays silent until two Vault secrets exist (step 4). There is no seed data: sign in with a real phone number to create your first account.

## 3. Secrets file
```bash
cp supabase/functions/.env.example supabase/functions/.env
```
Fill in `supabase/functions/.env` yourself (it is git-ignored; never paste values into chat or commit them):
- `SEND_SMS_HOOK_SECRET`: a `v1,whsec_<base64>` string you generate.
- `NOTIFY_WEBHOOK_SECRET`: any long random string.
- `OTP_2FACTOR_API_KEY` and `OTP_2FACTOR_TEMPLATE` (the approved template name, `OTP1`).
- `RESEND_API_KEY`, `EMAIL_FROM` (quote it: `"SpareBirds <chirp@sparebirds.com>"`) and `APP_URL`.

Upload the secrets, then deploy both functions:
```bash
supabase secrets set --env-file supabase/functions/.env
```
```bash
supabase functions deploy send-sms-hook --no-verify-jwt --use-api
```
```bash
supabase functions deploy notify-email --no-verify-jwt --use-api
```
Both functions verify their own callers: the hook with a Standard Webhooks signature, email with the `x-webhook-secret` header.

## 4. Email trigger secrets (Vault)
The trigger on `public.notifications` reads its target from Vault. Store the function URL and the same value as `NOTIFY_WEBHOOK_SECRET`:
```sql
select vault.create_secret('https://pjotfbbiyjvxnczdamik.supabase.co/functions/v1/notify-email', 'notify_function_url');
select vault.create_secret('<NOTIFY_WEBHOOK_SECRET value>', 'notify_webhook_secret');
```

## 5. Auth settings
`supabase/config.jsonc` declares only what we manage: site URL, redirect URLs (web and `sparebirds://auth-callback`), phone sign-in with the Send SMS hook, and Resend SMTP. Preview and apply with the env loaded:
```bash
set -a; . supabase/functions/.env; set +a; supabase config diff
```
```bash
set -a; . supabase/functions/.env; set +a; supabase config push
```

## 6. Resend
Add `sparebirds.com` under Domains in Resend and let it write the DNS records. The sender is `chirp@sparebirds.com`.

## 7. Client config
Each app needs only the project URL and the **publishable** key (Dashboard → Project Settings → API Keys):
- Web: `web/.env.local`, and the same two variables in the Vercel project.
- Android: `android/local.properties` (`SUPABASE_URL`, `SUPABASE_ANON_KEY`).
- iOS: `ios/Config/Secrets.xcconfig`.

The secret / service-role key stays in Supabase only.
