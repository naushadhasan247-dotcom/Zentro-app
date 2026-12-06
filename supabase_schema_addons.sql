-- Netroflox/Zentro add-on migration for Supabase Auth + realtime messaging.
-- Run AFTER the existing supabase_schema.sql in Supabase SQL Editor.
-- This migration creates secure backend primitives; the Android app must still be wired
-- to Supabase Auth sessions and these tables/RPCs before the features become live.

create extension if not exists pgcrypto with schema extensions;

-- Link existing text profile IDs to Supabase Auth identities.
alter table public.profiles add column if not exists auth_user_id uuid unique references auth.users(id) on delete cascade;
create index if not exists profiles_auth_user_id_idx on public.profiles(auth_user_id);

-- Keep the existing RPC name while binding profile writes to the authenticated owner.
do $$
begin
  if to_regprocedure('public.sync_profile(text,text,text,text,text,text,text,bigint,bigint,bigint,integer)') is not null
     and to_regprocedure('public._sync_profile_unchecked(text,text,text,text,text,text,text,bigint,bigint,bigint,integer)') is null then
    execute 'alter function public.sync_profile(text,text,text,text,text,text,text,bigint,bigint,bigint,integer) rename to _sync_profile_unchecked';
  end if;
end $$;

create or replace function public.sync_profile(
  p_id text, p_username text, p_full_name text, p_email text, p_avatar_url text, p_bio text,
  p_device_id text, p_followers bigint, p_following bigint, p_posts bigint, p_applied_ver int
) returns json language plpgsql security definer set search_path = public, auth as $$
declare result json;
begin
  if auth.uid() is null or p_id <> auth.uid()::text then
    raise exception 'Profile can only be synchronized by its authenticated owner';
  end if;
  result := public._sync_profile_unchecked(
    p_id, p_username, p_full_name, p_email, p_avatar_url, p_bio, p_device_id,
    p_followers, p_following, p_posts, p_applied_ver
  );
  update public.profiles set auth_user_id = auth.uid() where id = p_id;
  return result;
end $$;
revoke all on function public._sync_profile_unchecked(text,text,text,text,text,text,text,bigint,bigint,bigint,int) from public, anon, authenticated;
revoke all on function public.sync_profile(text,text,text,text,text,text,text,bigint,bigint,bigint,int) from public, anon;
grant execute on function public.sync_profile(text,text,text,text,text,text,text,bigint,bigint,bigint,int) to authenticated;

-- Admin check is derived from the verified Supabase JWT email, never from a client-supplied flag.
create or replace function public.is_net_admin()
returns boolean language sql stable security invoker
set search_path = public, auth
as $$
  select lower(coalesce(auth.jwt() ->> 'email', '')) in
    ('naushadalam5507@gmail.com', 'noushadalam5507@gmail.com')
$$;
revoke all on function public.is_net_admin() from public;
grant execute on function public.is_net_admin() to authenticated;

create table if not exists public.chat_conversations (
  id uuid primary key default gen_random_uuid(),
  created_by uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create table if not exists public.chat_members (
  conversation_id uuid not null references public.chat_conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  joined_at timestamptz not null default now(),
  last_read_at timestamptz,
  primary key (conversation_id, user_id)
);
create index if not exists chat_members_user_idx on public.chat_members(user_id);
create table if not exists public.chat_messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.chat_conversations(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  body text not null default '',
  media_url text not null default '',
  message_type text not null default 'text' check (message_type in ('text','image','video','audio','file','system')),
  reply_to uuid references public.chat_messages(id) on delete set null,
  deleted_for_everyone boolean not null default false,
  edited_at timestamptz,
  created_at timestamptz not null default now()
);
create index if not exists chat_messages_conversation_created_idx on public.chat_messages(conversation_id, created_at desc);
create table if not exists public.chat_typing (
  conversation_id uuid not null references public.chat_conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  is_typing boolean not null default false,
  updated_at timestamptz not null default now(),
  primary key (conversation_id, user_id)
);

create table if not exists public.post_comments (
  id uuid primary key default gen_random_uuid(),
  post_id text not null,
  user_id uuid not null references auth.users(id) on delete cascade,
  body text not null check (length(trim(body)) between 1 and 2000),
  created_at timestamptz not null default now()
);
create index if not exists post_comments_post_created_idx
  on public.post_comments(post_id, created_at);

create table if not exists public.user_settings (
  user_id uuid primary key references auth.users(id) on delete cascade,
  settings jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

alter table public.chat_conversations enable row level security;
alter table public.chat_members enable row level security;
alter table public.chat_messages enable row level security;
alter table public.chat_typing enable row level security;
alter table public.post_comments enable row level security;
alter table public.user_settings enable row level security;

drop policy if exists "public read post comments" on public.post_comments;
create policy "public read post comments" on public.post_comments
  for select to anon, authenticated using (true);
drop policy if exists "authenticated users add own comments" on public.post_comments;
create policy "authenticated users add own comments" on public.post_comments
  for insert to authenticated with check (user_id = auth.uid());
drop policy if exists "users manage own settings" on public.user_settings;
create policy "users manage own settings" on public.user_settings
  for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());

-- SECURITY DEFINER membership helpers avoid recursive RLS policies on chat_members.
create or replace function public.is_chat_member(p_conversation_id uuid)
returns boolean language sql stable security definer set search_path = public set row_security = off
as $$ select exists (select 1 from public.chat_members where conversation_id = p_conversation_id and user_id = auth.uid()) $$;
create or replace function public.is_chat_creator(p_conversation_id uuid)
returns boolean language sql stable security definer set search_path = public set row_security = off
as $$ select exists (select 1 from public.chat_conversations where id = p_conversation_id and created_by = auth.uid()) $$;
revoke all on function public.is_chat_member(uuid), public.is_chat_creator(uuid) from public;
grant execute on function public.is_chat_member(uuid), public.is_chat_creator(uuid) to authenticated;

drop policy if exists "members read conversations" on public.chat_conversations;
create policy "members read conversations" on public.chat_conversations for select to authenticated
using (public.is_chat_member(id));
drop policy if exists "members create conversations" on public.chat_conversations;
create policy "members create conversations" on public.chat_conversations for insert to authenticated
with check (created_by = auth.uid());
drop policy if exists "members read membership" on public.chat_members;
create policy "members read membership" on public.chat_members for select to authenticated
using (user_id = auth.uid() or public.is_chat_member(conversation_id));
drop policy if exists "creator adds members" on public.chat_members;
create policy "creator adds members" on public.chat_members for insert to authenticated
with check (public.is_chat_creator(conversation_id));
drop policy if exists "members read messages" on public.chat_messages;
create policy "members read messages" on public.chat_messages for select to authenticated
using (public.is_chat_member(conversation_id));
drop policy if exists "members send messages" on public.chat_messages;
create policy "members send messages" on public.chat_messages for insert to authenticated
with check (sender_id = auth.uid() and public.is_chat_member(conversation_id));
drop policy if exists "sender edits own messages" on public.chat_messages;
create policy "sender edits own messages" on public.chat_messages for update to authenticated
using (sender_id = auth.uid() and public.is_chat_member(conversation_id))
with check (sender_id = auth.uid());
drop policy if exists "members read typing" on public.chat_typing;
create policy "members read typing" on public.chat_typing for select to authenticated
using (public.is_chat_member(conversation_id));
drop policy if exists "members update own typing" on public.chat_typing;
create policy "members update own typing" on public.chat_typing for all to authenticated
using (user_id = auth.uid() and public.is_chat_member(conversation_id))
with check (user_id = auth.uid() and public.is_chat_member(conversation_id));

-- Username change history: enforce at most 3 changes in rolling 30 days in a server-side RPC.
create table if not exists public.username_change_log (
  id bigint generated always as identity primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  old_username text not null,
  new_username text not null,
  changed_at timestamptz not null default now()
);
alter table public.username_change_log enable row level security;
drop policy if exists "users read own username history" on public.username_change_log;
create policy "users read own username history" on public.username_change_log for select to authenticated using (user_id = auth.uid() or public.is_net_admin());

create or replace function public.change_my_username(p_new_username text)
returns void language plpgsql security definer set search_path = public, auth
as $$
declare v_old text; v_changes integer;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if length(trim(p_new_username)) < 3 or length(trim(p_new_username)) > 24 then raise exception 'Username must be 3-24 characters'; end if;
  select username into v_old from public.profiles where auth_user_id = auth.uid() for update;
  if v_old is null then raise exception 'Profile not linked to authenticated account'; end if;
  if not public.is_net_admin() then
    select count(*) into v_changes from public.username_change_log where user_id = auth.uid() and changed_at > now() - interval '30 days';
    if v_changes >= 3 then raise exception 'Username can only be changed 3 times in 30 days'; end if;
  end if;
  if exists (select 1 from public.profiles where lower(username) = lower(trim(p_new_username)) and auth_user_id <> auth.uid()) then raise exception 'Username already taken'; end if;
  update public.profiles set username = trim(p_new_username) where auth_user_id = auth.uid();
  insert into public.username_change_log(user_id, old_username, new_username) values(auth.uid(), v_old, trim(p_new_username));
end $$;
revoke all on function public.change_my_username(text) from public;
grant execute on function public.change_my_username(text) to authenticated;

-- Referral accounting. Reward is issued once when five distinct invited accounts complete signup.
create table if not exists public.referrals (
  id uuid primary key default gen_random_uuid(),
  referrer_id uuid not null references auth.users(id) on delete cascade,
  referred_user_id uuid not null unique references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  qualified_at timestamptz,
  reward_issued_at timestamptz,
  check (referrer_id <> referred_user_id)
);
alter table public.referrals enable row level security;
drop policy if exists "users read own referrals" on public.referrals;
create policy "users read own referrals" on public.referrals for select to authenticated using (referrer_id = auth.uid() or public.is_net_admin());

create table if not exists public.user_settings (
  user_id uuid primary key references auth.users(id) on delete cascade,
  settings jsonb not null default '{}'::jsonb check (jsonb_typeof(settings) = 'object'),
  updated_at timestamptz not null default now()
);
alter table public.user_settings enable row level security;
revoke all on public.user_settings from anon, authenticated;

create or replace function public.get_my_settings()
returns jsonb language plpgsql security definer set search_path = public, auth
as $$
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  return (select settings from public.user_settings where user_id = auth.uid());
end $$;

create or replace function public.save_my_settings(p_settings jsonb)
returns void language plpgsql security definer set search_path = public, auth
as $$
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_settings is null or jsonb_typeof(p_settings) <> 'object' then
    raise exception 'Settings must be a JSON object';
  end if;
  insert into public.user_settings(user_id, settings, updated_at)
  values (auth.uid(), p_settings, now())
  on conflict (user_id) do update set settings = excluded.settings, updated_at = excluded.updated_at;
end $$;
revoke all on function public.get_my_settings(), public.save_my_settings(jsonb) from public, anon;
grant execute on function public.get_my_settings(), public.save_my_settings(jsonb) to authenticated;

-- Push tokens are private to their owner; server-side notification delivery should use OneSignal REST key.
create table if not exists public.push_devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  onesignal_player_id text not null,
  platform text not null default 'android',
  updated_at timestamptz not null default now(),
  unique(user_id, onesignal_player_id)
);
alter table public.push_devices enable row level security;
drop policy if exists "users manage own push devices" on public.push_devices;
create policy "users manage own push devices" on public.push_devices for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());

-- Enable Realtime for chat updates. Safe to rerun if publication/table already exists.
do $$ begin
  alter publication supabase_realtime add table public.chat_messages;
exception when duplicate_object then null;
when undefined_object then raise notice 'Create/enable supabase_realtime publication in project settings first';
end $$;
do $$ begin
  alter publication supabase_realtime add table public.chat_typing;
exception when duplicate_object then null;
when undefined_object then raise notice 'Realtime publication is unavailable';
end $$;

-- Replace legacy shared-token admin authorization. Admin RPCs already call _require_admin(),
-- so they now require the signed-in JWT email to match the exact allow-listed address.
create or replace function public._require_admin(p_token text default null)
returns void language plpgsql security definer set search_path = public, auth
as $$
begin
  if lower(coalesce(auth.jwt() ->> 'email', '')) not in
      ('naushadalam5507@gmail.com', 'noushadalam5507@gmail.com') then
    raise exception 'not authorized';
  end if;
end $$;
create or replace function public.verify_admin(p_token text default null)
returns boolean language sql stable security definer set search_path = public, auth
as $$
  select lower(coalesce(auth.jwt() ->> 'email', '')) in
    ('naushadalam5507@gmail.com', 'noushadalam5507@gmail.com')
$$;
revoke all on function public._require_admin(text) from public, anon;
revoke all on function public.verify_admin(text) from public, anon;
grant execute on function public.verify_admin(text) to authenticated;

-- Keep admin RPCs authenticated-only. The JWT check inside _require_admin is the authorization gate.
revoke execute on function public.admin_stats(text), public.admin_list_users(text,text,boolean,int),
  public.admin_set_ban(text,text,boolean,text,boolean), public.admin_set_flags(text,text,boolean,boolean,boolean),
  public.admin_boost_followers(text,text,bigint,text), public.admin_boost_reels(text,text,uuid,bigint,bigint,text),
  public.admin_add_reel(text,text,text,text,text,text,bigint,bigint,text,text), public.admin_delete_reel(text,uuid),
  public.admin_post_broadcast(text,text,text,int), public.admin_clear_broadcasts(text),
  public.admin_update_config(text,int,boolean,text,text,boolean,text,text), public.admin_list_reports(text),
  public.admin_resolve_report(text,bigint,boolean) from anon;
grant execute on function public.admin_stats(text), public.admin_list_users(text,text,boolean,int),
  public.admin_set_ban(text,text,boolean,text,boolean), public.admin_set_flags(text,text,boolean,boolean,boolean),
  public.admin_boost_followers(text,text,bigint,text), public.admin_boost_reels(text,text,uuid,bigint,bigint,text),
  public.admin_add_reel(text,text,text,text,text,text,bigint,bigint,text,text), public.admin_delete_reel(text,uuid),
  public.admin_post_broadcast(text,text,text,int), public.admin_clear_broadcasts(text),
  public.admin_update_config(text,int,boolean,text,text,boolean,text,text), public.admin_list_reports(text),
  public.admin_resolve_report(text,bigint,boolean) to authenticated;
