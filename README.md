# Zentro 4K Studio  (v4: Supabase + VIP Admin Panel)

## 1-minute setup (Supabase)
1. supabase.com -> New project. SQL Editor -> paste the whole `supabase_schema.sql` -> Run.
2. Run this ONCE with your own long random token (32+ chars) - this is your admin password:
   ```sql
   insert into public.admin_secrets (id, token_hash)
   values (1, extensions.crypt('PUT-YOUR-LONG-RANDOM-TOKEN-HERE', extensions.gen_salt('bf')))
   on conflict (id) do update set token_hash = excluded.token_hash;
   ```
3. Project Settings -> API: copy **Project URL** and the **anon public** key (NOT service_role).
4. Open `app/src/main/java/com/example/config/AppConfig.kt`, paste the keys (or add the same names as GitHub Secrets).
5. Build (Android Studio, or GitHub Actions -> Build APK -> Run workflow). Manual runs also publish a GitHub Release:
   `https://github.com/<user>/<repo>/releases/latest/download/zentro-latest.apk`  <- use as `apk_download_url`.
6. In the app: Profile -> crown icon -> VIP Admin Panel -> enter the token once.

## Force update
Each GitHub Actions run sets `versionCode = run number`. After publishing run #7, set (panel -> System, or SQL):
`latest_version_code = 7, force_update = true, apk_download_url = <release link>`.
Installs with a lower versionCode get a full-screen, non-dismissible update screen.

## Maintenance
Panel -> System -> Maintenance ON. Normal users see the Maintenance screen. An admin phone (token verified) keeps working.
If you reinstall during maintenance: tap the maintenance icon 5 times to enter the token.

## Notes
* The app boots as the built-in VIP profile; that profile is only synced to Supabase on a phone that holds the admin token.
* Admin actions are enforced in SQL (token required), not in the app. `supabase_schema.sql` has copy-paste SQL for doing everything directly in Supabase too.
* Never put the Supabase service_role key, OneSignal REST key or R2 secret key in the app.

---
# Nestroflox / Zentro 4K Studio

## Build the APK on GitHub
1. Push this project to a GitHub repo.
2. Repo -> Settings -> Secrets and variables -> Actions -> add the secrets you have:
   `AGORA_APP_ID`, `ADMOB_APP_ID`, `ADMOB_REWARDED_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`,
   `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_UPLOAD_PRESET`, `STARTIO_APP_ID`, `UNITY_GAME_ID`, `UNITY_REWARDED_PLACEMENT`, `UNITY_INTERSTITIAL_PLACEMENT`,
   `GEMINI_API_KEY` (optional: `AGORA_TOKEN`, `FACEBOOK_APP_ID`, `FACEBOOK_CLIENT_TOKEN`).
3. Actions tab -> "Build APK" -> Run workflow. Download `zentro-debug-apk` from the run's artifacts.

Missing secrets are fine: that service is simply switched off (AdMob falls back to Google test ids).
Use test ads on your own phone (`ADS_TEST_MODE=true`) so your ad accounts are not flagged for self-clicks.

## Local build
Copy `.env.example` to `.env`, fill in values, open in Android Studio.

## How follow / chat lock works
* Following is stored in the `follows` table (follower -> followee).
* Chat and calls unlock only when BOTH people follow each other.
* Tap Followers / Following on the profile to see the lists; people who follow you but you do not follow back show "Follow Back".
* Everything is stored on the device. Following someone from a different phone needs a shared backend (Firestore); not included yet.

## Calls
Agora RTC. Both people join the room `zentro_<userA>_<userB>`. There is no ringing/invite yet; both must press Call.

## Cloudinary (photo / video upload)
1. Cloudinary console -> Settings -> Upload -> Upload presets -> Add preset -> Signing mode **Unsigned**.
2. Add `CLOUDINARY_CLOUD_NAME` and `CLOUDINARY_UPLOAD_PRESET` as secrets (or in `.env`).
3. Used for: photos/videos sent in chat, feed posts with a photo, and camera captures ("upload" after shooting).
No API secret is stored in the app. Without the two values, uploads are skipped and the app says so.
Note: the Cloudinary URL is stored in the local database; showing it to *other* phones still needs a shared backend.
