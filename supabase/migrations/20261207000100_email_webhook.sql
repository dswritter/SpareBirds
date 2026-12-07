-- Email on notification: an INSERT into public.notifications calls the notify-email Edge Function.
-- Replaces the dashboard "Database Webhook" so the setup is reproducible from migrations.
--
-- The function URL and shared secret live in Supabase Vault, not in this file:
--   vault name 'notify_function_url'    https://<ref>.supabase.co/functions/v1/notify-email
--   vault name 'notify_webhook_secret'  must equal the NOTIFY_WEBHOOK_SECRET function secret
-- Until both exist the trigger does nothing, so notifications are never blocked by email setup.

create extension if not exists pg_net with schema extensions;

create or replace function public._email_on_notification() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  v_url    text;
  v_secret text;
begin
  select decrypted_secret into v_url from vault.decrypted_secrets where name = 'notify_function_url';
  select decrypted_secret into v_secret from vault.decrypted_secrets where name = 'notify_webhook_secret';
  if v_url is null or v_secret is null then
    return new;
  end if;
  perform net.http_post(
    url := v_url,
    headers := jsonb_build_object('content-type', 'application/json', 'x-webhook-secret', v_secret),
    body := jsonb_build_object('type', 'INSERT', 'table', 'notifications', 'schema', 'public', 'record', to_jsonb(new)),
    timeout_milliseconds := 5000
  );
  return new;
exception when others then
  -- an email problem must never roll back the booking that created the notification
  return new;
end $$;

revoke all on function public._email_on_notification() from public, anon, authenticated;

drop trigger if exists notifications_email on public.notifications;
create trigger notifications_email
  after insert on public.notifications
  for each row execute function public._email_on_notification();
