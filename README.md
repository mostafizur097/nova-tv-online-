# NOVA TV — Universal Live TV Streaming Platform

NOVA TV is an Android Live TV streaming application built with **Jetpack Compose**, **Material Design 3**, **AndroidX Media3 ExoPlayer**, and **Firebase (Cloud Firestore & Google Sign-In via Jetpack Credential Manager)**.

## Legal & Authorized Streaming Policy

- NOVA TV streams **only** publicly authorized free-to-watch streams, official public reference streams, and user-imported legal M3U/M3U8 playlists.
- It does **not** bypass DRM, paid subscriptions, authentication gates, or geo-restrictions, and never scrapes unauthorized IPTV directories.
- Stream URLs enforce **HTTPS by default** and block unsafe URL schemes and private/loopback host addresses.

## Architecture Overview

- `app/src/main/java/com/example/model/` — Firestore-compatible `@Keep @IgnoreExtraProperties` models (`Channel`, `FavoriteRecord`, `HistoryRecord`, `UserPreferences`, `HomeSection`, `UiState`).
- `app/src/main/java/com/example/player/` — `NovaPlayerController` wrapping Media3 `ExoPlayer` with `DefaultTrackSelector`, adaptive bitrate streaming, audio focus, video quality / audio / subtitle track selection, bounded retries, and error classification.
- `app/src/main/java/com/example/repository/` — `ChannelRepository` (named Firestore DB + offline cache + `ServerTimestampBehavior.ESTIMATE`), `ChannelSourceManager` (safe OkHttp M3U downloader & SAF file reader), `PreferencesRepository` (`SharedPreferences`), and `PublicStreamCatalog`.
- `app/src/main/java/com/example/firebase/` — `AuthManager` (Credential Manager `GetSignInWithGoogleOption` + `GetGoogleIdOption`) and structured JSON `FirestoreErrorHandler`.
- `app/src/main/java/com/example/utils/` — `StreamUrlValidator`, `M3uPlaylistParser`, `ChannelFilterEngine`, `NetworkMonitor`, `LocaleHelper`.
- `app/src/main/java/com/example/viewmodel/` — `NovaMainViewModel` and `PlayerViewModel`.
- `app/src/main/java/com/example/ui/` — Adaptive Material 3 screens (`HomeScreen` with 15 dashboard sections, `ExploreScreen`, `SearchScreen`, `FavoritesScreen`, `SettingsScreen`, `PlayerScreen` with PiP & fullscreen landscape mode).

## Localization & Themes

- Supports **English** (`res/values/strings.xml`) and **Bengali** (`res/values-bn/strings.xml`) with runtime switching.
- Supports **Dark**, **Light**, and **System Default** Material 3 themes using NOVA TV brand colors (`#102344` Navy, `#00C985` Emerald, `#07111F` Dark Canvas).

## Firebase Setup & Security Rules

1. `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` configure the Firebase project and custom named Firestore database ID (`R.string.firestore_database_id`).
2. Never place Admin SDK or service account keys inside the Android app.
3. Deploy rules and test locally against the Firestore emulator:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```

## Testing & APK Build Instructions

- **Run JVM & Robolectric Tests:**
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Build Debug APK:**
  ```bash
  gradle :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/app-debug.apk`
- **Build Signed Release APK:**
  Configure `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables (with key alias `upload`), then run:
  ```bash
  gradle :app:assembleRelease
  ```
  Output: `app/build/outputs/apk/release/app-release.apk`
