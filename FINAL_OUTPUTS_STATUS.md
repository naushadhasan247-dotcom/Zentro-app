# Zentro / Netroflox integration status

This is a source handoff, not a production certification. Do not present any item marked incomplete as a working feature.

## Existing work preserved
- Google OAuth uses Supabase PKCE and persists/restores the authenticated session.
- VIP/admin checks use the authenticated JWT and server-side authorization.
- Theme settings persist through Supabase user settings.
- Follow/unfollow and mutual-follow checks use authenticated Supabase RPCs.
- Message translation uses the authenticated `translate-messages` Edge Function; provider setup is required.
- Supabase profiles and reels are mirrored to the app. Existing demo rows are purged from local Room storage.

## Completed (verified)
- Android SDK command-line tools, platform-tools, Build Tools 36.0.0/36.1.0, and Android platforms 34, 36, and 36.1 were installed under the user SDK directory; SDK licenses were accepted.
- A Gradle wrapper pinned to 9.3.1 was generated. With Java 21 and Gradle memory/workers constrained for this Codespace, `./gradlew assembleDebug testDebugUnitTest` passed after the ad-policy changes.
- All 12 unit tests passed (0 failures/errors/skips), including five ad-placement policy tests and profile checks that do not fabricate follower/post metrics.
- `compileReleaseKotlin processReleaseMainManifest` passed. A signed release APK/AAB was not built.
- The debug APK uses Google's test AdMob IDs and no project Supabase/provider credentials; it is not configured for live backend calling or production ad inventory.
- `git diff --check` passes.

## Ads: implementation and audit status
- **REAL — Android SDK integrations compile:** Google Mobile Ads 25.4.0, Start.io 5.4.0, and Unity Ads 4.19.0 dependencies are in `app/build.gradle.kts` (lines 185–187). `AdManager.initialize` initializes each only when its configured identifier is non-empty: AdMob at `AdManager.kt:64`, Start.io at `:72`, Unity at `:83`.
- **REAL — ad IDs are variant-configured:** release IDs are read from environment / `.env` into BuildConfig in `app/build.gradle.kts:48–83`; the debug build type uses Google's official test App/Rewarded/Interstitial IDs at `:102–106` and enables test mode. The release workflow passes identifiers by GitHub secret name at `.github/workflows/build-release.yml:45–51`. Secret presence and live inventory were not verifiable here; no values were read or printed.
- **REAL — permitted placements:** a Reels interstitial is attempted after every four `nextReel` advances (`ZentroViewModel.kt:1274`, `AdManager.kt:129`, `AdPlacementPolicy.kt:31–34`). A Profile rewarded video is offered from the blue-tick progress action (`ZentroViewModel.kt:337`, `ProfileScreen.kt:773`); progress changes only after the SDK reports completion (`AdManager.kt:241–333`). Ad completion adds a local-device progress count only; it does not grant verification or create a server-side verification request.
- **REAL — placement/frequency policy:** first-launch gating, a 75-second minimum gap, a maximum of three interstitials before session reset, and the four-reel cadence are enforced in `AdPlacementPolicy.kt:29–48`. `first_launch_done` is set when the first app session ends (`AdManager.kt:106–124`, started/ended by `MainActivity.kt:66–71`). Ad requests are restricted to Reels interstitials and Profile rewarded videos; no banner/app-open placements exist. Auth/onboarding, calls, chat typing, payment, settings, and all other screens are blocked. No additional placements were added to avoid interrupting those flows.
- **REAL — network order:** for both supported formats the waterfall is AdMob → Start.io → Unity (`AdManager.kt:166–182`); each next provider is attempted only when the previous provider fails to load/show. Provider SDK callbacks, not timer/UI completion, determine display and reward outcomes.
- **PARTIAL — blue-tick reward:** the ad provider reward callback increments a SharedPreferences count on this device only. It is not synced to Supabase, does not submit a verification request, and cannot grant a blue tick.
- **NOT TESTED — live ad delivery:** no physical-device ad request, fill, rendered impression, completed rewarded view, or production identifier was verified. The debug test configuration and policy unit tests are build/test verified; they do not prove live ad serving.
- **Network inventory:** SDK wiring is **REAL** for AdMob, Start.io, and Unity Ads; live configuration/fill is **NOT TESTED**. Identifiers are configured through `ADMOB_APP_ID`, `ADMOB_REWARDED_UNIT_ID`, `ADMOB_INTERSTITIAL_UNIT_ID`, `STARTIO_APP_ID`, `UNITY_GAME_ID`, `UNITY_REWARDED_PLACEMENT`, and `UNITY_INTERSTITIAL_PLACEMENT` (names only).
- **Release signing:** no signed APK/AAB was built. The release workflow requires `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` GitHub secrets; it decodes the keystore only in the ephemeral runner and passes passwords through the process environment. No keystore or signing password is committed.

## Calling implementation: not yet end-to-end verified
- **Premium call icons:** 44dp matching handset/camera controls and animation compile, but visual fit, animation smoothness, and battery impact were not tested on a device.
- **WebRTC 1:1:** source includes Supabase Realtime offer/answer/ICE signaling, Google STUN (`stun.l.google.com:19302` and `stun1.l.google.com:19302`), Coturn short-lived credentials via `call-ice-config`, ICE restart, and bounded signaling reconnect. Kotlin compilation passed; neither server deployment nor live peer/device behavior was verified.
- **Agora 1:1:** source includes the Agora RTC engine and server-issued token flow. The certificate remains server-side. The WebRTC and Agora engines are mutually exclusive per call; `AUTO` starts Agora only after ending a failed/recovery-exhausted WebRTC attempt.
- **Group calls:** not implemented. The schema, call-room RPC, and current UI enforce pairwise/1:1 calls. Do not select either engine for a group-call claim.
- **TURN provider support:** the deployed-source implementation supports Coturn REST HMAC credentials (`TURN_URLS` + `TURN_SHARED_SECRET`). It does not call Twilio or Metered credential APIs; those require a separate provider-specific server adapter and secrets.

## Incomplete
- **Call lifecycle:** no persistent incoming-call listener, call-session state machine, FCM invite delivery, Accept/Reject/Busy/Cancel workflow, or call-state reconciliation between caller and callee is wired. Current signaling must not be described as a complete incoming calling system.
- **Push and background calls/messages:** no FCM service, token registration/delivery pipeline, incoming-call notification, foreground service, or lock-screen call activity is configured. Wake/full-screen behavior cannot be guaranteed, especially for a force-stopped app.
- **Chat:** app messages still use Room as their source of truth; Supabase Realtime send/receive, delivery receipts, and read receipts are not wired.
- **Creator earnings/wallet/withdrawals:** unavailable; no verified payment provider, server-side transaction ledger, webhook, or payout integration.
- **Live streaming/viewer counts:** local camera preview only; no broadcast publishing or real viewer counts.
- **Photo/video editing and music:** no complete trim/text/filter/speed export pipeline or three-source licensed music catalog and trim workflow.
- **Publishing:** public feed/story publishing is not configured.
- **Other backend authorization:** RLS/security for requested payments, live, push, media-library, and publishing tables has not been implemented or audited.

## Not verified / deployment required
- **Real video/audio calls:** no physical devices/two accounts were available. Camera/microphone permission handling, local/remote media, mute, camera flip, Wi-Fi/mobile-data handoff, TURN relay, and Agora fallback are not device-tested.
- **Supabase:** `supabase_schema.sql`, `call-ice-config`, and `agora-call-token` have not been applied/deployed to a live project or checked against its real RLS policies.
- **Coturn and Agora:** no TURN server/shared secret, Agora project, or certificate is configured in this environment.
- Edge Functions were not run against Supabase; no FCM incoming-call workflow, payments, live streaming, media editing, or external provider integration test passed.
- No PR was created or changed. A draft PR must remain draft until the required build and integration tests pass.

## Deployment and security requirements
- Apply `supabase_schema.sql` to the intended Supabase project and verify policies against real authenticated accounts before enabling features.
- Deploy `supabase/functions/agora-call-token` and set `AGORA_APP_CERTIFICATE` as a Supabase Edge Function secret before choosing Agora or Auto. The Agora App ID is public; the App Certificate must never be shipped in the APK or GitHub build variables.
- Deploy `supabase/functions/call-ice-config`; for Coturn, set `TURN_URLS` and `TURN_SHARED_SECRET` as Supabase Edge Function secrets. Optionally set `CALL_STUN_URLS` (comma-separated public STUN URLs); both Google STUN defaults remain enabled. Configure Coturn's `use-auth-secret`, matching `static-auth-secret`, `realm`, and firewall ports.
- Store `SUPABASE_URL` and `SUPABASE_ANON_KEY` as local `.env` or GitHub Actions build secrets for Android. Never use a Supabase `service_role` key in Android. Supabase supplies its project URL/anon key to Edge Functions; set only provider secrets there.
- Example deployment commands (replace placeholders locally; never send keys in chat): `supabase secrets set TURN_URLS='turn:turn.example.com:3478?transport=udp,turns:turn.example.com:5349?transport=tcp' TURN_SHARED_SECRET='YOUR_COTURN_SHARED_SECRET' AGORA_APP_CERTIFICATE='YOUR_AGORA_CERTIFICATE'`; then `supabase functions deploy call-ice-config` and `supabase functions deploy agora-call-token`.
- Keep Supabase service-role, FCM server, payment-provider, streaming-provider, OneSignal REST, TURN, and storage signing secrets on trusted server infrastructure. Never ship them in the APK.
- Set build variables from `.env.example` / the workflow configuration. Missing provider configuration means that feature remains unavailable; it must not produce a success-shaped fallback.
- To enable the release workflow, configure the four `ANDROID_KEYSTORE_*` / `ANDROID_KEY_ALIAS` GitHub Actions secrets listed above, using the existing app-signing keystore. To enable production ads, configure the ad identifier secret names listed in the Ads section. Do not put secret values in source or logs.
