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

## Chat translations and mutual-follow access
1. Run the updated `supabase_schema.sql`. It adds a private per-user translation cache and the authenticated follow graph.
2. Deploy `supabase functions deploy translate-messages` and set `GOOGLE_TRANSLATION_API_KEY` as an Edge Function secret. Enable Google Cloud Translation API for the key. The key stays server-side; missing configuration returns an unavailable state and leaves the original message visible.
3. Choosing a supported app language (English, Hindi, Urdu, Arabic, Spanish, or French) automatically translates the most recent messages. Each message retains its original text and has a Translate / Translate again action. Urdu and Arabic content uses content-based RTL text direction. Translation variants are private to the signed-in user and saved in Supabase. Message text sent for translation is processed by Google Cloud Translation.
4. Follow/unfollow actions update `user_follows` through authenticated SQL functions. Text/media send actions and call start verify mutual follow on Supabase; a failed or unavailable verification keeps the action locked. Voice-note sending remains unavailable until recording and secure media upload are integrated.

## AI Edge Function
Gemini requests are sent only to the authenticated `gemini-chat` Supabase Edge Function; the Android app no longer contains a Gemini API key or generates a fallback result. Deploy it with Supabase CLI and set `GEMINI_API_KEY` as an Edge Function secret. If the function/provider is unavailable, the app reports the failure and shows no generated reply.

## Monetization status
Creator balance, subscriptions, paid content and withdrawals are intentionally unavailable until a real payment provider, server-side payment verification/webhooks, and payout configuration are deployed. Live viewer counts also require a deployed streaming provider and server presence; the app does not create local cash balances, payment confirmations, or viewer counts.

## Notifications and media production status
Lock-screen calling/message alerts need a configured Firebase project, FCM credentials, platform permission review, and server-side notification delivery. Android may restrict full-screen intent and wake behavior, so the app cannot promise a wake/ring when closed or force-stopped. Full editing/export and an online music catalog are not enabled until the media pipeline and licensed music provider are configured. Local media selection is not evidence that content was published.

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
* Follow edges are stored in Supabase `user_follows` and synchronized to the local UI cache.
* Chat text/voice/media sending and call start require the Supabase mutual-follow RPC to confirm both edges.
* Chat messages are still local Room data in this build; the SQL chat schema is not yet wired to message transport/realtime.

## Calls
Agora RTC. Both people join the room `zentro_<userA>_<userB>`. There is no configured server call invitation or FCM ringing flow yet; both must press Call.

## Cloudinary (photo / video upload)
1. Cloudinary console -> Settings -> Upload -> Upload presets -> Add preset -> Signing mode **Unsigned**.
2. Add `CLOUDINARY_CLOUD_NAME` and `CLOUDINARY_UPLOAD_PRESET` as secrets (or in `.env`).
3. Used for: photos/videos sent in chat, feed posts with a photo, and camera captures ("upload" after shooting).
No API secret is stored in the app. Without the two values, uploads are skipped and the app says so.
Note: the Cloudinary URL is stored in the local database; showing it to *other* phones still needs a shared backend.
