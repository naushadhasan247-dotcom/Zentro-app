# Zentro 4K Studio  (v4: Supabase + VIP Admin Panel)

## Supabase setup
1. Run `supabase_schema.sql` in the Supabase SQL editor. It includes the Auth/realtime add-ons. Re-running `supabase_schema_addons.sql` is safe when applying it to an existing project.
2. Enable Google under Supabase Authentication -> Sign In / Providers. Configure the Google OAuth client and allow the redirect URI `com.example://auth/callback`.
3. Configure `SUPABASE_URL` and `SUPABASE_ANON_KEY` as local/GitHub build variables. Never put a `service_role` key in the APK.
4. Build (Android Studio, or GitHub Actions -> Build APK -> Run workflow). Manual runs also publish a GitHub Release:
   `https://github.com/<user>/<repo>/releases/latest/download/zentro-latest.apk`  <- use as `apk_download_url`.
5. Sign in with Google. Admin access is determined by the verified Supabase JWT email and checked again by the server. The allowlist in both SQL files is `naushadalam5507@gmail.com` and `noushadalam5507@gmail.com`; no client/admin token is used.
6. App Theme & Color selections (Royal Gold, Neon Purple, Cyber Blue, Emerald Green, Sunset Pink, Classic Dark) are stored with the signed-in user's `user_settings` JSON and applied through the app Material theme.
7. Home Create opens the existing camera in video mode for reels, the photo picker for a post preview, or the camera for a story capture. A public feed/story publishing backend, editing pipeline, and licensed music catalog are not configured; the app must not claim those actions have published content.

## AI Edge Function
Gemini requests are sent only to the authenticated `gemini-chat` Supabase Edge Function; the Android app no longer contains a Gemini API key or generates a fallback result. Deploy it with Supabase CLI and set `GEMINI_API_KEY` as an Edge Function secret. If the function/provider is unavailable, the app reports the failure and shows no generated reply.

## Monetization status
Creator balance, subscriptions, paid content and withdrawals are intentionally unavailable until a real payment provider, server-side payment verification/webhooks, and payout configuration are deployed. The app does not create local cash balances or claim a live payment.

## Force update
Each GitHub Actions run sets `versionCode = run number`. After publishing run #7, set (panel -> System, or SQL):
`latest_version_code = 7, force_update = true, apk_download_url = <release link>`.
Installs with a lower versionCode get a full-screen, non-dismissible update screen.

## Maintenance
Panel -> System -> Maintenance ON. Normal users see the Maintenance screen. An admin signed in with an allowlisted Google account can continue after Supabase verifies the JWT.

## Notes
* The app starts signed out. Google account name, email and profile photo come from the Supabase-verified Google identity.
* Admin actions are enforced in SQL from the signed-in Supabase JWT; the app does not trust a locally entered token or a hard-coded VIP profile.
* Never put the Supabase service_role key, OneSignal REST key or R2 secret key in the app.

---
# Nestroflox / Zentro 4K Studio

## Build the APK on GitHub
1. Push this project to a GitHub repo.
2. Repo -> Settings -> Secrets and variables -> Actions -> add the secrets you have:
   `AGORA_APP_ID`, `ADMOB_APP_ID`, `ADMOB_REWARDED_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`,
   `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_UPLOAD_PRESET`, `STARTIO_APP_ID`, `UNITY_GAME_ID`, `UNITY_REWARDED_PLACEMENT`, `UNITY_INTERSTITIAL_PLACEMENT`,
   (optional: `AGORA_TOKEN`, `FACEBOOK_APP_ID`, `FACEBOOK_CLIENT_TOKEN`).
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
