# Folio Pulse — Android Companion (`folio-pulse-android`)

Native **Kotlin + Jetpack Compose + Material 3** Android companion app for [Folio Pulse](https://github.com/rojoherrero/folio-pulse-docs), powered by the shared Rust core ([`folio-pulse`](https://github.com/rojoherrero/folio-pulse)) via **UniFFI**.

## Design Principles

- **Shared Rust Core via UniFFI**: Identical EUR portfolio math, DCA calendar, SQLite storage, market data adapters (Eulerpool / CoinGecko), and mTLS 1.3 LAN sync engine across Linux Desktop and Android.
- **Dark-First Financial UI**: Aligned with the Linux Desktop financial palette (`#0D1117` canvas, `#161D28` cards, tabular numerals for EUR figures).
- **Privacy-First & Offline-Capable**:
  - Zero cloud relays, zero Google Play Services, zero analytics, zero location permissions.
  - `android:allowBackup="false"` and cleartext HTTP disabled (`cleartextTrafficPermitted="false"`).
  - Strictly home Wi-Fi LAN-only bidirectional sync (`TRANSPORT_WIFI` + Rust `LanGuard`).

## Prerequisites

- Android SDK (`compileSdk = 36`, `minSdk = 28`) with `local.properties` pointing to `sdk.dir` (or `ANDROID_HOME` set).
- JDK 17+ (tested on OpenJDK 25 with Gradle 9.1 / AGP 9.0).
- Optional (only when rebuilding Rust bindings): sibling `../folio-pulse` checkout with Rust Android targets, `cargo-ndk`, and Android NDK r27+.

## Common Commands

```bash
# Run JVM unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK (arm64-v8a + x86_64, 16 KB page-aligned jniLibs)
./gradlew :app:assembleDebug

# Run Android Lint checks
./gradlew :app:lintDebug

# Rebuild and sync UniFFI .so libraries & Kotlin bindings from sibling ../folio-pulse
./scripts/sync-uniffi-bindings.sh --build
```

## Roadmap & Architecture Docs

Cross-repo architecture, sync protocol v1, Android UX specs, and milestone tracking live in [`folio-pulse-docs`](https://github.com/rojoherrero/folio-pulse-docs) and the [Folio Pulse GitHub Project](https://github.com/users/rojoherrero/projects/5).

## License

MIT — see [LICENSE](LICENSE).
