-- =====================================================================
-- Zentro / Netroflox Supabase schema (run the whole file in Supabase SQL Editor)
-- Base schema plus Auth/realtime add-on migration at the end. Security model:
--   * anon key can only READ public data (RLS + column grants).
--   * every WRITE goes through SECURITY DEFINER functions.
--   * admin functions at the end require the signed-in Supabase JWT email allow-list.
--   * you (project owner) can always edit any table directly from the Table Editor / SQL editor.
-- =====================================================================
create extension if not exists pgcrypto with schema extensions;

-- ---------------------------------------------------------------- tables
create table if not exists public.profiles (
  id               text primary key,
  username         text not null default '',
  full_name        text not null default '',
  email            text not null default '',
  avatar_url       text not null default '',
  bio              text not null default '',
  device_id        text not null default '',
  followers_count  bigint not null default 0,
  following_count  bigint not null default 0,
  posts_count      bigint not null default 0,
  followers_cmd    bigint,                      -- admin follower command (set/boost), applied once by the app
  followers_cmd_ver int not null default 0,
  is_verified      boolean not null default false,   -- blue tick
  is_gold_vip      boolean not null default false,   -- golden VIP badge
  is_pro           boolean not null default false,   -- Pro mode
  is_banned        boolean not null default false,
  ban_reason       text not null default '',
  last_seen        timestamptz not null default now(),
  created_at       timestamptz not null default now(),
  updated_at       timestamptz not null default now()
);
create index if not exists profiles_last_seen_idx on public.profiles (last_seen desc);
create index if not exists profiles_created_idx   on public.profiles (created_at desc);
create index if not exists profiles_username_idx  on public.profiles (lower(username));

create table if not exists public.blocked_devices (
  device_id  text primary key,
  reason     text not null default '',
  created_at timestamptz not null default now()
);

create table if not exists public.app_config (
  id                  int primary key default 1 check (id = 1),
  latest_version_code int  not null default 1,
  force_update        boolean not null default false,
  apk_download_url    text not null default '',      -- e.g. GitHub Release link
  update_message      text not null default 'नया वर्ज़न उपलब्ध है। जारी रखने के लिए ऐप अपडेट करें।',
  maintenance_mode    boolean not null default false,
  maintenance_message text not null default 'ऐप पर मेंटेनेंस चल रहा है। कृपया कुछ देर बाद आएँ।',
  bad_words           text not null default '',      -- extra words, comma separated
  updated_at          timestamptz not null default now()
);
insert into public.app_config (id) values (1) on conflict (id) do nothing;

create table if not exists public.broadcasts (
  id         bigserial primary key,
  title      text not null default 'Announcement',
  message    text not null,
  active     boolean not null default true,
  expires_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists public.reels (
  id              uuid primary key default gen_random_uuid(),
  author_id       text not null default '',
  author_name     text not null default '',
  author_handle   text not null default '',
  author_verified boolean not null default false,
  caption         text not null default '',
  video_url       text not null default '',
  thumbnail_url   text not null default '',
  audio_title     text not null default 'Original Audio',
  likes_count     bigint not null default 0,
  views_count     bigint not null default 0,
  comments_count  bigint not null default 0,
  shares_count    bigint not null default 0,
  is_deleted      boolean not null default false,
  created_at      timestamptz not null default now()
);
create index if not exists reels_created_idx on public.reels (created_at desc);
create index if not exists reels_author_idx  on public.reels (author_id);

-- Chats currently live only on each phone, so users REPORT a message; admin reviews the snapshot here.
create table if not exists public.message_reports (
  id               bigserial primary key,
  reporter_id      text not null,
  reported_user_id text not null default '',
  message_id       text not null default '',
  message_text     text not null default '',
  reason           text not null default '',
  status           text not null default 'open',   -- open | dismissed | actioned
  created_at       timestamptz not null default now()
);

create table if not exists public.admin_secrets (
  id         int primary key default 1 check (id = 1),
  token_hash text not null
);

-- ---------------------------------------------------------------- helpers / triggers
create or replace function public.touch_updated_at() returns trigger language plpgsql as $$
begin new.updated_at := now(); return new; end $$;

drop trigger if exists profiles_touch on public.profiles;
create trigger profiles_touch before update on public.profiles for each row execute function public.touch_updated_at();
drop trigger if exists app_config_touch on public.app_config;
create trigger app_config_touch before update on public.app_config for each row execute function public.touch_updated_at();

-- Masks words listed in app_config.bad_words (case-insensitive) with ***
create or replace function public.mask_bad_words(t text) returns text
language plpgsql stable set search_path = public as $$
declare w text; out_t text := t; list text;
begin
  if t is null or t = '' then return t; end if;
  select bad_words into list from public.app_config where id = 1;
  if coalesce(list, '') = '' then return t; end if;
  foreach w in array string_to_array(list, ',') loop
    w := btrim(w);
    if length(w) >= 2 then
      out_t := regexp_replace(out_t, regexp_replace(w, '([][\\.*+?^$(){}|-])', '\\\1', 'g'), repeat('*', length(w)), 'gi');
    end if;
  end loop;
  return out_t;
end $$;

create or replace function public.filter_reel_text() returns trigger language plpgsql as $$
begin new.caption := public.mask_bad_words(new.caption); return new; end $$;
drop trigger if exists reels_filter on public.reels;
create trigger reels_filter before insert or update of caption on public.reels
  for each row execute function public.filter_reel_text();

create or replace function public.filter_profile_text() returns trigger language plpgsql as $$
begin
  new.bio := public.mask_bad_words(new.bio);
  new.full_name := public.mask_bad_words(new.full_name);
  return new;
end $$;
drop trigger if exists profiles_filter on public.profiles;
create trigger profiles_filter before insert or update of bio, full_name on public.profiles
  for each row execute function public.filter_profile_text();

-- Raises unless p_token is the admin token. Not callable from the API (see grants below).
create or replace function public._require_admin(p_token text) returns void
language plpgsql security definer set search_path = public, extensions as $$
begin
  if not exists (select 1 from public.admin_secrets s where s.token_hash = crypt(coalesce(p_token, ''), s.token_hash)) then
    perform pg_sleep(1);  -- slows brute force
    raise exception 'not authorized';
  end if;
end $$;

create or replace function public.verify_admin(p_token text) returns boolean
language plpgsql security definer set search_path = public, extensions as $$
begin
  if exists (select 1 from public.admin_secrets s where s.token_hash = crypt(coalesce(p_token, ''), s.token_hash)) then
    return true;
  end if;
  perform pg_sleep(1);
  return false;
end $$;

-- ---------------------------------------------------------------- app-facing functions
create or replace function public.sync_profile(
  p_id text, p_username text, p_full_name text, p_email text, p_avatar_url text, p_bio text,
  p_device_id text, p_followers bigint, p_following bigint, p_posts bigint, p_applied_ver int
) returns json language plpgsql security definer set search_path = public as $$
declare r public.profiles; dev_blocked boolean := false;
begin
  if auth.uid() is null or p_id <> auth.uid()::text then
    raise exception 'Profile can only be synchronized by its authenticated owner';
  end if;
  if coalesce(p_id, '') = '' then raise exception 'id required'; end if;
  insert into public.profiles as p (id, auth_user_id, username, full_name, email, avatar_url, bio, device_id,
                                    followers_count, following_count, posts_count, last_seen)
  values (p_id, auth.uid(), coalesce(p_username,''), coalesce(p_full_name,''), coalesce(p_email,''), coalesce(p_avatar_url,''),
          coalesce(p_bio,''), coalesce(p_device_id,''), greatest(0, coalesce(p_followers,0)),
          greatest(0, coalesce(p_following,0)), greatest(0, coalesce(p_posts,0)), now())
  on conflict (id) do update set
    auth_user_id = auth.uid(),
    username = excluded.username, full_name = excluded.full_name, email = excluded.email,
    avatar_url = excluded.avatar_url, bio = excluded.bio,
    device_id = case when excluded.device_id <> '' then excluded.device_id else p.device_id end,
    following_count = excluded.following_count, posts_count = excluded.posts_count,
    -- an admin follower command that the app has not applied yet must not be overwritten
    followers_count = case when p.followers_cmd_ver > coalesce(p_applied_ver, 0) then p.followers_count
                           else excluded.followers_count end,
    last_seen = now()
  returning * into r;

  if coalesce(p_device_id, '') <> '' then
    dev_blocked := exists (select 1 from public.blocked_devices b where b.device_id = p_device_id);
  end if;

  return json_build_object(
    'id', r.id, 'username', r.username, 'full_name', r.full_name,
    'followers_count', r.followers_count, 'following_count', r.following_count, 'posts_count', r.posts_count,
    'is_verified', r.is_verified, 'is_gold_vip', r.is_gold_vip, 'is_pro', r.is_pro,
    'is_banned', (r.is_banned or dev_blocked),
    'ban_reason', case when r.is_banned then r.ban_reason when dev_blocked then 'Device blocked' else '' end,
    'followers_cmd', r.followers_cmd, 'followers_cmd_ver', r.followers_cmd_ver);
end $$;

create or replace function public.increment_reel_view(p_reel_id uuid) returns void
language sql security definer set search_path = public as $$
  update public.reels set views_count = views_count + 1 where id = p_reel_id and not is_deleted;
$$;

create or replace function public.report_message(
  p_reporter_id text, p_reported_user_id text, p_message_id text, p_message_text text, p_reason text
) returns void language plpgsql security definer set search_path = public as $$
begin
  if coalesce(p_reporter_id, '') = '' then raise exception 'reporter required'; end if;
  insert into public.message_reports (reporter_id, reported_user_id, message_id, message_text, reason)
  values (p_reporter_id, coalesce(p_reported_user_id,''), coalesce(p_message_id,''),
          left(coalesce(p_message_text,''), 2000), left(coalesce(p_reason,''), 300));
end $$;

-- Normal users publishing a reel (caption is auto-filtered by trigger). Banned users cannot post.
create or replace function public.user_publish_reel(
  p_user_id text, p_caption text, p_video_url text, p_thumbnail_url text, p_audio_title text
) returns uuid language plpgsql security definer set search_path = public as $$
declare pr public.profiles; new_id uuid;
begin
  select * into pr from public.profiles where id = p_user_id;
  if not found or pr.is_banned then raise exception 'not allowed'; end if;
  if coalesce(p_video_url, '') = '' then raise exception 'video url required'; end if;
  insert into public.reels (author_id, author_name, author_handle, author_verified, caption, video_url, thumbnail_url, audio_title)
  values (pr.id, pr.full_name, pr.username, pr.is_verified, coalesce(p_caption,''), p_video_url,
          coalesce(p_thumbnail_url,''), coalesce(nullif(p_audio_title,''), 'Original Audio'))
  returning id into new_id;
  update public.profiles set posts_count = posts_count + 1 where id = p_user_id;
  return new_id;
end $$;

-- ---------------------------------------------------------------- admin functions (token required)
create or replace function public.admin_stats(p_token text) returns json
language plpgsql security definer set search_path = public as $$
begin
  perform public._require_admin(p_token);
  return json_build_object(
    'total_users', (select count(*) from public.profiles),
    'new_today',   (select count(*) from public.profiles
                     where created_at >= (date_trunc('day', now() at time zone 'Asia/Kolkata') at time zone 'Asia/Kolkata')),
    'online_now',  (select count(*) from public.profiles where last_seen > now() - interval '2 minutes'),
    'banned',      (select count(*) from public.profiles where is_banned),
    'reels',       (select count(*) from public.reels where not is_deleted),
    'open_reports',(select count(*) from public.message_reports where status = 'open'));
end $$;

create or replace function public.admin_list_users(
  p_token text, p_search text default '', p_online_only boolean default false, p_limit int default 100
) returns json language plpgsql security definer set search_path = public as $$
declare res json;
begin
  perform public._require_admin(p_token);
  select coalesce(json_agg(row_to_json(t)), '[]'::json) into res from (
    select id, username, full_name, email, device_id, avatar_url, bio, followers_count, following_count, posts_count,
           is_verified, is_gold_vip, is_pro, is_banned, ban_reason, followers_cmd, followers_cmd_ver,
           (last_seen > now() - interval '2 minutes') as online
    from public.profiles
    where (coalesce(p_search,'') = '' or username ilike '%'||p_search||'%' or full_name ilike '%'||p_search||'%'
           or email ilike '%'||p_search||'%' or id = p_search)
      and (not p_online_only or last_seen > now() - interval '2 minutes')
    order by last_seen desc
    limit least(greatest(p_limit, 1), 500)) t;
  return res;
end $$;

create or replace function public.admin_set_ban(
  p_token text, p_user_id text, p_banned boolean, p_reason text default '', p_block_device boolean default false
) returns void language plpgsql security definer set search_path = public as $$
declare dev text;
begin
  perform public._require_admin(p_token);
  update public.profiles set is_banned = p_banned, ban_reason = case when p_banned then coalesce(p_reason,'') else '' end
   where id = p_user_id returning device_id into dev;
  if coalesce(dev, '') <> '' then
    if p_banned and p_block_device then
      insert into public.blocked_devices (device_id, reason) values (dev, coalesce(p_reason,'')) on conflict (device_id) do nothing;
    elsif not p_banned then
      delete from public.blocked_devices where device_id = dev;
    end if;
  end if;
end $$;

create or replace function public.admin_set_flags(
  p_token text, p_user_id text, p_is_pro boolean default null, p_is_verified boolean default null, p_is_gold_vip boolean default null
) returns void language plpgsql security definer set search_path = public as $$
begin
  perform public._require_admin(p_token);
  update public.profiles set is_pro = coalesce(p_is_pro, is_pro), is_verified = coalesce(p_is_verified, is_verified),
         is_gold_vip = coalesce(p_is_gold_vip, is_gold_vip) where id = p_user_id;
  update public.reels set author_verified = coalesce(p_is_verified, author_verified) where author_id = p_user_id;
end $$;

create or replace function public.admin_boost_followers(
  p_token text, p_user_id text, p_value bigint, p_mode text default 'add'
) returns void language plpgsql security definer set search_path = public as $$
declare nv bigint;
begin
  perform public._require_admin(p_token);
  update public.profiles
     set followers_count = greatest(0, case when p_mode = 'set' then p_value else followers_count + p_value end)
   where id = p_user_id returning followers_count into nv;
  update public.profiles set followers_cmd = nv, followers_cmd_ver = followers_cmd_ver + 1 where id = p_user_id;
end $$;

-- Boost likes/views of ONE reel (p_reel_id) or of ALL reels of a user (p_user_id)
create or replace function public.admin_boost_reels(
  p_token text, p_user_id text default null, p_reel_id uuid default null,
  p_likes bigint default 0, p_views bigint default 0, p_mode text default 'add'
) returns void language plpgsql security definer set search_path = public as $$
begin
  perform public._require_admin(p_token);
  update public.reels set
    likes_count = greatest(0, case when p_mode = 'set' then p_likes else likes_count + p_likes end),
    views_count = greatest(0, case when p_mode = 'set' then p_views else views_count + p_views end)
  where not is_deleted and ((p_reel_id is not null and id = p_reel_id) or (p_reel_id is null and p_user_id is not null and author_id = p_user_id));
end $$;

create or replace function public.admin_add_reel(
  p_token text, p_author_id text, p_caption text, p_video_url text, p_thumbnail_url text default '',
  p_audio_title text default 'Original Audio', p_likes bigint default 0, p_views bigint default 0,
  p_author_name text default null, p_author_handle text default null
) returns uuid language plpgsql security definer set search_path = public as $$
declare pr public.profiles; new_id uuid;
begin
  perform public._require_admin(p_token);
  select * into pr from public.profiles where id = p_author_id;
  insert into public.reels (author_id, author_name, author_handle, author_verified, caption, video_url, thumbnail_url, audio_title, likes_count, views_count)
  values (p_author_id, coalesce(p_author_name, pr.full_name, ''), coalesce(p_author_handle, pr.username, ''),
          coalesce(pr.is_verified, false), coalesce(p_caption,''), p_video_url, coalesce(p_thumbnail_url,''),
          coalesce(nullif(p_audio_title,''), 'Original Audio'), greatest(0,p_likes), greatest(0,p_views))
  returning id into new_id;
  return new_id;
end $$;

create or replace function public.admin_delete_reel(p_token text, p_reel_id uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  perform public._require_admin(p_token);
  update public.reels set is_deleted = true where id = p_reel_id;
end $$;

create or replace function public.admin_post_broadcast(
  p_token text, p_title text, p_message text, p_expire_hours int default 24
) returns bigint language plpgsql security definer set search_path = public as $$
declare nid bigint;
begin
  perform public._require_admin(p_token);
  insert into public.broadcasts (title, message, expires_at)
  values (coalesce(nullif(p_title,''), 'Announcement'), p_message,
          case when coalesce(p_expire_hours,0) > 0 then now() + make_interval(hours => p_expire_hours) end)
  returning id into nid;
  return nid;
end $$;

create or replace function public.admin_clear_broadcasts(p_token text) returns void
language plpgsql security definer set search_path = public as $$
begin
  perform public._require_admin(p_token);
  update public.broadcasts set active = false where active;
end $$;

create or replace function public.admin_update_config(
  p_token text, p_latest_version_code int default null, p_force_update boolean default null,
  p_apk_download_url text default null, p_update_message text default null,
  p_maintenance_mode boolean default null, p_maintenance_message text default null, p_bad_words text default null
) returns void language plpgsql security definer set search_path = public as $$
begin
  perform public._require_admin(p_token);
  update public.app_config set
    latest_version_code = coalesce(p_latest_version_code, latest_version_code),
    force_update        = coalesce(p_force_update, force_update),
    apk_download_url    = coalesce(p_apk_download_url, apk_download_url),
    update_message      = coalesce(p_update_message, update_message),
    maintenance_mode    = coalesce(p_maintenance_mode, maintenance_mode),
    maintenance_message = coalesce(p_maintenance_message, maintenance_message),
    bad_words           = coalesce(p_bad_words, bad_words)
  where id = 1;
end $$;

create or replace function public.admin_list_reports(p_token text) returns json
language plpgsql security definer set search_path = public as $$
declare res json;
begin
  perform public._require_admin(p_token);
  select coalesce(json_agg(row_to_json(t)), '[]'::json) into res from (
    select id, reporter_id, reported_user_id, message_text, reason, status
    from public.message_reports order by (status = 'open') desc, id desc limit 100) t;
  return res;
end $$;

create or replace function public.admin_resolve_report(p_token text, p_id bigint, p_ban_user boolean default false)
returns void language plpgsql security definer set search_path = public as $$
declare uid text;
begin
  perform public._require_admin(p_token);
  update public.message_reports set status = case when p_ban_user then 'actioned' else 'dismissed' end
   where id = p_id returning reported_user_id into uid;
  if p_ban_user and coalesce(uid,'') <> '' then
    update public.profiles set is_banned = true, ban_reason = 'Reported message' where id = uid;
  end if;
end $$;

-- ---------------------------------------------------------------- RLS + grants
alter table public.profiles        enable row level security;
alter table public.blocked_devices enable row level security;
alter table public.app_config      enable row level security;
alter table public.broadcasts      enable row level security;
alter table public.reels           enable row level security;
alter table public.message_reports enable row level security;
alter table public.admin_secrets   enable row level security;

drop policy if exists "public read profiles"   on public.profiles;
drop policy if exists "public read config"     on public.app_config;
drop policy if exists "public read broadcasts" on public.broadcasts;
drop policy if exists "public read reels"      on public.reels;
create policy "public read profiles"   on public.profiles   for select to anon, authenticated using (not is_banned);
create policy "public read config"     on public.app_config for select to anon, authenticated using (true);
create policy "public read broadcasts" on public.broadcasts for select to anon, authenticated
  using (active and (expires_at is null or expires_at > now()));
create policy "public read reels"      on public.reels      for select to anon, authenticated using (not is_deleted);
-- blocked_devices, message_reports, admin_secrets: RLS on and NO policy = unreachable from the API.

revoke all on all tables    in schema public from anon, authenticated;
revoke all on all sequences in schema public from anon, authenticated;
revoke execute on all functions in schema public from public, anon, authenticated;

grant select (id, username, full_name, avatar_url, bio, followers_count, following_count, posts_count,
              is_verified, is_gold_vip, is_pro, last_seen, created_at) on public.profiles to anon, authenticated;
grant select on public.app_config, public.broadcasts, public.reels to anon, authenticated;

grant execute on function
  public.verify_admin(text),
  public.increment_reel_view(uuid), public.report_message(text,text,text,text,text),
  public.user_publish_reel(text,text,text,text,text),
  public.admin_stats(text), public.admin_list_users(text,text,boolean,int),
  public.admin_set_ban(text,text,boolean,text,boolean), public.admin_set_flags(text,text,boolean,boolean,boolean),
  public.admin_boost_followers(text,text,bigint,text), public.admin_boost_reels(text,text,uuid,bigint,bigint,text),
  public.admin_add_reel(text,text,text,text,text,text,bigint,bigint,text,text), public.admin_delete_reel(text,uuid),
  public.admin_post_broadcast(text,text,text,int), public.admin_clear_broadcasts(text),
  public.admin_update_config(text,int,boolean,text,text,boolean,text,text),
  public.admin_list_reports(text), public.admin_resolve_report(text,bigint,boolean)
to anon, authenticated;
revoke execute on function public.sync_profile(text,text,text,text,text,text,text,bigint,bigint,bigint,int) from public, anon;
grant execute on function public.sync_profile(text,text,text,text,text,text,text,bigint,bigint,bigint,int) to authenticated;
revoke execute on function public.get_my_settings(), public.save_my_settings(jsonb) from public, anon;
grant execute on function public.get_my_settings(), public.save_my_settings(jsonb) to authenticated;

-- ---------------------------------------------------------------- Legacy admin_secrets table remains for backward compatibility only.
-- Admin authorization is replaced below by the exact Supabase JWT email.
--
-- Direct Supabase control (no app needed), examples:
--   update public.profiles set is_pro = true, is_verified = true where username = 'someone';
--   update public.app_config set maintenance_mode = true where id = 1;
--   update public.app_config set latest_version_code = 5, force_update = true,
--          apk_download_url = 'https://github.com/<you>/<repo>/releases/latest/download/app-release.apk' where id = 1;
--   insert into public.broadcasts (title, message) values ('Hello', 'New update is live!');
--   insert into public.reels (author_id, author_name, author_handle, caption, video_url)
--          values ('vip_admin_naushad', 'MD नौशाद आलम', 'noushadalam5507', 'My reel', 'https://...mp4');
--   update public.reels set is_deleted = true where id = '<uuid>';
-- Netroflox/Zentro add-on migration for Supabase Auth + realtime messaging.
-- Run AFTER the existing supabase_schema.sql in Supabase SQL Editor.
-- This migration creates secure backend primitives; the Android app must still be wired
-- to Supabase Auth sessions and these tables/RPCs before the features become live.

create extension if not exists pgcrypto with schema extensions;

-- Link existing text profile IDs to Supabase Auth identities.
alter table public.profiles add column if not exists auth_user_id uuid unique references auth.users(id) on delete cascade;
create index if not exists profiles_auth_user_id_idx on public.profiles(auth_user_id);

-- Admin check is derived from the verified Supabase JWT email, never from a client-supplied flag.
create or replace function public.is_net_admin()
returns boolean language sql stable security invoker
set search_path = public, auth
as $$
  select lower(coalesce(auth.jwt() ->> 'email', '')) in
    ('noshadalam5507@gmail.com', 'naushadalam5507@gmail.com', 'noushadalam5507@gmail.com')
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

alter table public.chat_conversations enable row level security;
alter table public.chat_members enable row level security;
alter table public.chat_messages enable row level security;
alter table public.chat_typing enable row level security;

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
      ('noshadalam5507@gmail.com', 'naushadalam5507@gmail.com', 'noushadalam5507@gmail.com') then
    raise exception 'not authorized';
  end if;
end $$;
create or replace function public.verify_admin(p_token text default null)
returns boolean language sql stable security definer set search_path = public, auth
as $$
  select lower(coalesce(auth.jwt() ->> 'email', '')) in
    ('noshadalam5507@gmail.com', 'naushadalam5507@gmail.com', 'noushadalam5507@gmail.com')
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

-- Authenticated follow graph. The client can only change its own edges; all relationship
-- checks used by chat/calls are recomputed from this table on the server.
create table if not exists public.user_follows (
  follower_id uuid not null references auth.users(id) on delete cascade,
  followee_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (follower_id, followee_id),
  check (follower_id <> followee_id)
);
alter table public.user_follows enable row level security;
revoke all on public.user_follows from public, anon, authenticated;

create or replace function public.get_my_follow_graph()
returns jsonb language sql stable security definer set search_path = public, auth set row_security = off
as $$
  select jsonb_build_object(
    'following', coalesce((
      select jsonb_agg(followee_id::text order by created_at desc)
      from public.user_follows where follower_id = auth.uid()
    ), '[]'::jsonb),
    'followers', coalesce((
      select jsonb_agg(follower_id::text order by created_at desc)
      from public.user_follows where followee_id = auth.uid()
    ), '[]'::jsonb)
  )
  where auth.uid() is not null
$$;

create or replace function public.are_mutual_followers(p_target_id uuid)
returns boolean language sql stable security definer set search_path = public, auth set row_security = off
as $$
  select auth.uid() is not null and p_target_id is not null and p_target_id <> auth.uid()
    and exists (select 1 from public.user_follows where follower_id = auth.uid() and followee_id = p_target_id)
    and exists (select 1 from public.user_follows where follower_id = p_target_id and followee_id = auth.uid())
$$;

create or replace function public.set_my_follow(p_target_id uuid, p_following boolean)
returns jsonb language plpgsql security definer set search_path = public, auth set row_security = off
as $$
declare now_following boolean; follows_me boolean;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_target_id is null or p_target_id = auth.uid() or p_following is null then
    raise exception 'Invalid follow request';
  end if;
  if p_following then
    insert into public.user_follows(follower_id, followee_id)
    values (auth.uid(), p_target_id) on conflict do nothing;
  else
    delete from public.user_follows where follower_id = auth.uid() and followee_id = p_target_id;
  end if;
  select exists (select 1 from public.user_follows where follower_id = auth.uid() and followee_id = p_target_id)
    into now_following;
  select exists (select 1 from public.user_follows where follower_id = p_target_id and followee_id = auth.uid())
    into follows_me;
  update public.profiles
    set following_count = (select count(*) from public.user_follows where follower_id = auth.uid()),
        updated_at = now()
    where auth_user_id = auth.uid();
  update public.profiles
    set followers_count = (select count(*) from public.user_follows where followee_id = p_target_id),
        updated_at = now()
    where auth_user_id = p_target_id;
  return jsonb_build_object(
    'is_following', now_following,
    'follows_me', follows_me,
    'is_mutual', now_following and follows_me
  );
end $$;

revoke all on function public.get_my_follow_graph(), public.are_mutual_followers(uuid),
  public.set_my_follow(uuid,boolean) from public, anon;
grant execute on function public.get_my_follow_graph(), public.are_mutual_followers(uuid),
  public.set_my_follow(uuid,boolean) to authenticated;

-- A conversation is readable/sendable only when every other participant is a mutual follow.
create or replace function public.is_chat_member(p_conversation_id uuid)
returns boolean language sql stable security definer set search_path = public, auth set row_security = off
as $$
  select auth.uid() is not null
    and exists (
      select 1 from public.chat_members mine
      where mine.conversation_id = p_conversation_id and mine.user_id = auth.uid()
    )
    and not exists (
      select 1 from public.chat_members other_member
      where other_member.conversation_id = p_conversation_id
        and other_member.user_id <> auth.uid()
        and not public.are_mutual_followers(other_member.user_id)
    )
$$;
drop policy if exists "creator adds members" on public.chat_members;
create policy "creator adds mutually-following members" on public.chat_members for insert to authenticated
with check (
  public.is_chat_creator(conversation_id)
  and (user_id = auth.uid() or public.are_mutual_followers(user_id))
);

-- Per-user translations are private. The original chat message remains in local chat history;
-- only translated variants are synchronized, scoped to the signed-in user and message id.
create table if not exists public.my_message_translations (
  user_id uuid not null references auth.users(id) on delete cascade,
  message_id text not null check (length(message_id) between 1 and 128),
  target_language text not null check (target_language in ('en','hi','ur','ar','es','fr')),
  translated_text text not null check (length(translated_text) between 1 and 12000),
  updated_at timestamptz not null default now(),
  primary key (user_id, message_id, target_language)
);
alter table public.my_message_translations enable row level security;
revoke all on public.my_message_translations from public, anon, authenticated;

create or replace function public.get_my_message_translations(p_message_ids text[], p_target_language text)
returns table(message_id text, translated_text text)
language sql stable security definer set search_path = public, auth set row_security = off
as $$
  select t.message_id, t.translated_text
  from public.my_message_translations t
  where auth.uid() is not null and t.user_id = auth.uid()
    and t.target_language = p_target_language and t.message_id = any(p_message_ids)
$$;

create or replace function public.save_my_message_translations(p_translations jsonb, p_target_language text)
returns void language plpgsql security definer set search_path = public, auth set row_security = off
as $$
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_target_language is null or p_target_language not in ('en','hi','ur','ar','es','fr') then
    raise exception 'Unsupported language';
  end if;
  if p_translations is null or jsonb_typeof(p_translations) <> 'array' or jsonb_array_length(p_translations) > 25 then
    raise exception 'Invalid translation batch';
  end if;
  if exists (
    select 1 from jsonb_array_elements(p_translations) as entry(item)
    where jsonb_typeof(item) <> 'object'
      or length(coalesce(item->>'message_id','')) not between 1 and 128
      or length(coalesce(item->>'translated_text','')) not between 1 and 12000
  ) then
    raise exception 'Invalid translation item';
  end if;
  insert into public.my_message_translations(user_id, message_id, target_language, translated_text, updated_at)
  select auth.uid(), item->>'message_id', p_target_language, item->>'translated_text', now()
  from jsonb_array_elements(p_translations) as entry(item)
  on conflict (user_id, message_id, target_language) do update
    set translated_text = excluded.translated_text, updated_at = excluded.updated_at;
end $$;

revoke all on function public.get_my_message_translations(text[],text),
  public.save_my_message_translations(jsonb,text) from public, anon;
grant execute on function public.get_my_message_translations(text[],text),
  public.save_my_message_translations(jsonb,text) to authenticated;

-- Private 1:1 call rooms. The room is stable per participant pair so either
-- authenticated client can join it after the server verifies mutual follow.
create table if not exists public.call_rooms (
  id uuid primary key default gen_random_uuid(),
  participant_low uuid not null references auth.users(id) on delete cascade,
  participant_high uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (participant_low, participant_high),
  check (participant_low < participant_high)
);
alter table public.call_rooms enable row level security;
revoke all on public.call_rooms from public, anon, authenticated;

create or replace function public.is_call_room_member(p_room_id uuid)
returns boolean language sql stable security definer
set search_path = public, auth set row_security = off
as $$
  select auth.uid() is not null and (
    exists (
      select 1 from public.call_rooms
      where id = p_room_id
        and auth.uid() in (participant_low, participant_high)
        and public.are_mutual_followers(
          case when auth.uid() = participant_low then participant_high else participant_low end
        )
    )
    or public.is_call_session_member(p_room_id)
  )
$$;
revoke all on function public.is_call_room_member(uuid) from public, anon;
grant execute on function public.is_call_room_member(uuid) to authenticated;

drop policy if exists "call participants read rooms" on public.call_rooms;
create policy "call participants read rooms" on public.call_rooms for select to authenticated
using (public.is_call_room_member(id));
grant select on public.call_rooms to authenticated;

create or replace function public.ensure_call_room(p_target_id uuid)
returns uuid language plpgsql security definer
set search_path = public, auth set row_security = off
as $$
declare
  v_low uuid;
  v_high uuid;
  v_room_id uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_target_id is null or p_target_id = auth.uid() then raise exception 'Invalid call participant'; end if;
  if not public.are_mutual_followers(p_target_id) then
    raise exception 'Calls require a mutual follow';
  end if;
  v_low := least(auth.uid(), p_target_id);
  v_high := greatest(auth.uid(), p_target_id);
  insert into public.call_rooms(participant_low, participant_high)
  values (v_low, v_high)
  on conflict (participant_low, participant_high)
  do update set updated_at = now()
  returning id into v_room_id;
  return v_room_id;
end $$;
revoke all on function public.ensure_call_room(uuid) from public, anon;
grant execute on function public.ensure_call_room(uuid) to authenticated;

create table if not exists public.call_sessions (
  id uuid primary key default gen_random_uuid(),
  created_by uuid not null references auth.users(id) on delete cascade,
  call_type text not null check (call_type in ('audio', 'video')),
  status text not null default 'ringing'
    check (status in ('ringing', 'active', 'ended', 'rejected', 'busy', 'canceled', 'missed')),
  created_at timestamptz not null default now(),
  answered_at timestamptz,
  ended_at timestamptz
);
create index if not exists call_sessions_status_idx on public.call_sessions(status, created_at desc);

create table if not exists public.call_participants (
  call_id uuid not null references public.call_sessions(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null check (role in ('caller', 'invitee')),
  status text not null default 'ringing'
    check (status in ('ringing', 'accepted', 'rejected', 'busy', 'left')),
  joined_at timestamptz,
  primary key (call_id, user_id)
);
create index if not exists call_participants_user_status_idx on public.call_participants(user_id, status);
alter table public.call_sessions enable row level security;
alter table public.call_participants enable row level security;
revoke all on public.call_sessions, public.call_participants from public, anon, authenticated;

create or replace function public.is_call_session_member(p_call_id uuid)
returns boolean language sql stable security definer
set search_path = public, auth set row_security = off
as $$
  select auth.uid() is not null and exists (
    select 1 from public.call_participants p
    where p.call_id = p_call_id and p.user_id = auth.uid()
  )
$$;
revoke all on function public.is_call_session_member(uuid) from public, anon;
grant execute on function public.is_call_session_member(uuid) to authenticated;
drop policy if exists "participants read own call sessions" on public.call_sessions;
create policy "participants read own call sessions" on public.call_sessions
  for select to authenticated using (public.is_call_session_member(id));
drop policy if exists "participants read call members" on public.call_participants;
create policy "participants read call members" on public.call_participants
  for select to authenticated using (public.is_call_session_member(call_id));
grant select on public.call_sessions, public.call_participants to authenticated;

create or replace function public.create_call_session(p_target_ids uuid[], p_call_type text)
returns uuid language plpgsql security definer
set search_path = public, auth set row_security = off
as $$
declare
  v_call_id uuid;
  v_target uuid;
  v_ids uuid[];
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_call_type not in ('audio', 'video') then raise exception 'Invalid call type'; end if;
  if p_target_ids is null or cardinality(p_target_ids) < 1 or cardinality(p_target_ids) > 7 then
    raise exception 'Calls support one to seven invited participants';
  end if;
  select array_agg(distinct target_id) into v_ids
    from unnest(p_target_ids) as target_id
    where target_id is not null and target_id <> auth.uid();
  if cardinality(v_ids) is null or cardinality(v_ids) <> cardinality(p_target_ids) then
    raise exception 'Invalid or duplicate call participant';
  end if;
  foreach v_target in array v_ids loop
    if not public.are_mutual_followers(v_target) then
      raise exception 'Calls require mutual follows with every participant';
    end if;
  end loop;
  if exists (
    select 1 from public.call_participants p
    join public.call_sessions s on s.id = p.call_id
    where p.user_id = any(array_append(v_ids, auth.uid()))
      and p.status in ('ringing', 'accepted')
      and s.status in ('ringing', 'active')
  ) then raise exception 'A participant is already in a call'; end if;

  insert into public.call_sessions(created_by, call_type)
    values (auth.uid(), p_call_type) returning id into v_call_id;
  insert into public.call_participants(call_id, user_id, role, status, joined_at)
    values (v_call_id, auth.uid(), 'caller', 'accepted', now());
  insert into public.call_participants(call_id, user_id, role)
    select v_call_id, target_id, 'invitee' from unnest(v_ids) as target_id;
  return v_call_id;
end $$;
revoke all on function public.create_call_session(uuid[], text) from public, anon;
grant execute on function public.create_call_session(uuid[], text) to authenticated;

create or replace function public.respond_to_call_session(p_call_id uuid, p_action text)
returns text language plpgsql security definer
set search_path = public, auth set row_security = off
as $$
declare
  v_call public.call_sessions;
  v_participant public.call_participants;
  v_pending int;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_action not in ('accept', 'reject', 'busy', 'cancel', 'end', 'leave') then
    raise exception 'Invalid call action';
  end if;
  select * into v_call from public.call_sessions where id = p_call_id for update;
  if not found then raise exception 'Call not found'; end if;
  select * into v_participant from public.call_participants
    where call_id = p_call_id and user_id = auth.uid() for update;
  if not found then raise exception 'Not a call participant'; end if;

  if p_action = 'cancel' then
    if v_call.created_by <> auth.uid() or v_call.status <> 'ringing' then
      raise exception 'Only the caller can cancel a ringing call';
    end if;
    update public.call_sessions set status = 'canceled', ended_at = now() where id = p_call_id;
  elsif p_action = 'accept' then
    if v_participant.status <> 'ringing' or v_call.status <> 'ringing' then
      raise exception 'Call is no longer available';
    end if;
    update public.call_participants set status = 'accepted', joined_at = now()
      where call_id = p_call_id and user_id = auth.uid();
    update public.call_sessions set status = 'active', answered_at = coalesce(answered_at, now())
      where id = p_call_id;
  elsif p_action in ('reject', 'busy') then
    if v_participant.status <> 'ringing' or v_call.status <> 'ringing' then
      raise exception 'Call is no longer ringing';
    end if;
    update public.call_participants set status = p_action
      where call_id = p_call_id and user_id = auth.uid();
    select count(*) into v_pending from public.call_participants
      where call_id = p_call_id and role = 'invitee' and status = 'ringing';
    if v_pending = 0 then
      update public.call_sessions set status = p_action, ended_at = now()
        where id = p_call_id and status = 'ringing';
    end if;
  else
    if v_participant.status <> 'accepted' then raise exception 'Call is not active for this participant'; end if;
    update public.call_participants set status = 'left'
      where call_id = p_call_id and user_id = auth.uid();
    if not exists (select 1 from public.call_participants where call_id = p_call_id and status = 'accepted') then
      update public.call_sessions set status = 'ended', ended_at = now() where id = p_call_id;
    end if;
  end if;
  return (select status from public.call_sessions where id = p_call_id);
end $$;
revoke all on function public.respond_to_call_session(uuid, text) from public, anon;
grant execute on function public.respond_to_call_session(uuid, text) to authenticated;

create or replace function public.is_current_user_call_channel()
returns boolean language sql stable security definer
set search_path = public, auth, realtime set row_security = off
as $$
  select auth.uid() is not null and (
    exists (
      select 1 from public.call_rooms r
      where realtime.topic() = 'call_' || r.id::text
        and auth.uid() in (r.participant_low, r.participant_high)
        and public.are_mutual_followers(
          case when auth.uid() = r.participant_low then r.participant_high else r.participant_low end
        )
    )
    or exists (
      select 1 from public.call_participants p
      join public.call_sessions s on s.id = p.call_id
      where realtime.topic() = 'call_' || s.id::text
        and p.user_id = auth.uid()
        and p.status in ('ringing', 'accepted')
        and s.status in ('ringing', 'active')
    )
  )
$$;
revoke all on function public.is_current_user_call_channel() from public, anon;
grant execute on function public.is_current_user_call_channel() to authenticated;

drop policy if exists "mutual followers receive private call signaling" on realtime.messages;
create policy "mutual followers receive private call signaling" on realtime.messages
for select to authenticated
using (realtime.messages.extension = 'broadcast' and public.is_current_user_call_channel());
drop policy if exists "mutual followers send private call signaling" on realtime.messages;
create policy "mutual followers send private call signaling" on realtime.messages
for insert to authenticated
with check (realtime.messages.extension = 'broadcast' and public.is_current_user_call_channel());

alter table public.app_config
  add column if not exists calling_mode text not null default 'WEBRTC',
  add column if not exists agora_app_id text not null default '';

alter table public.app_config
  drop constraint if exists app_config_calling_mode_check;
alter table public.app_config
  add constraint app_config_calling_mode_check
  check (calling_mode in ('WEBRTC', 'AGORA', 'AUTO'));

create or replace function public.admin_update_calling_config(
  p_token text,
  p_calling_mode text,
  p_agora_app_id text
) returns void language plpgsql security definer
set search_path = public, auth
as $$
declare
  v_mode text := upper(trim(coalesce(p_calling_mode, '')));
  v_app_id text := trim(coalesce(p_agora_app_id, ''));
begin
  perform public._require_admin(p_token);
  if v_mode not in ('WEBRTC', 'AGORA', 'AUTO') then
    raise exception 'Invalid calling mode';
  end if;
  if v_mode in ('AGORA', 'AUTO') and v_app_id !~ '^[A-Fa-f0-9]{32}$' then
    raise exception 'Agora App ID must be 32 hexadecimal characters';
  end if;
  update public.app_config
    set calling_mode = v_mode,
        agora_app_id = v_app_id
    where id = 1;
end
$$;
revoke all on function public.admin_update_calling_config(text, text, text) from public, anon;
grant execute on function public.admin_update_calling_config(text, text, text) to authenticated;

create table if not exists public.fcm_devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  fcm_token text not null unique,
  updated_at timestamptz not null default now()
);
alter table public.fcm_devices enable row level security;
drop policy if exists "users manage own FCM devices" on public.fcm_devices;
create policy "users manage own FCM devices" on public.fcm_devices
  for all to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
grant select, insert, update, delete on public.fcm_devices to authenticated;

do $$ begin
  alter publication supabase_realtime add table public.call_sessions;
exception when duplicate_object then null;
when undefined_object then raise notice 'Realtime publication is unavailable';
end $$;
do $$ begin
  alter publication supabase_realtime add table public.call_participants;
exception when duplicate_object then null;
when undefined_object then raise notice 'Realtime publication is unavailable';
end $$;
