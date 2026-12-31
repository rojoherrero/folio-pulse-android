# Changelog — `folio-pulse-android`

All notable milestones and changes in `folio-pulse-android` are documented here.

## Unreleased — Milestone 5 · 2: Android Platform Adapters

### Added
- **Wi-Fi Guard (`platform/network/`)**: Added `WifiLanGuard`, `AndroidWifiLanGuard` (`ConnectivityManager` enforcing `TRANSPORT_WIFI` + split-tunnel VPN LAN IP lookup + reactive `Flow<WifiLanState>`), and pure `LanIpFilter` matching Rust's `LanPolicy::StrictLanOnly`.
- **mDNS Discovery & Foreground Advertising (`platform/mdns/`)**: Added `LanDiscoveryService`, `AndroidNsdLanDiscovery` (`NsdManager` `_foliopulse._tcp.` browse + advertise with non-reference-counted `WifiManager.MulticastLock`, API 34+ `ServiceInfoCallback`, and serialized API 28–33 resolver queue), and `MdnsRecordParser`.
- **100% Offline QR Scanner (`platform/qr/`)**: Added `QrPairingParser`, `ZxingQrDecoder` (`com.google.zxing:core` luminance decoding), `QrImageAnalyzer`, and reusable CameraX `QrScannerView` with runtime `CAMERA` permission gate, torch toggle, and single-shot debounced callback.
- **Hardware-Backed Secret Storage (`platform/security/`)**: Added `SecretVault`, `KeyWrapper`, `AndroidKeyStoreKeyWrapper` (AES-256-GCM master key in `AndroidKeyStore`), and fail-closed `FileBackedSecretVault` wired into `AppContainer` → `UniFFIFolioCoreGateway.openSealed(...)` → `FolioPulseCore.openWithSecretKey(...)`.
- **Updated UniFFI Bindings & Separated JVM Tests**: Synced updated `.so` + `folio_pulse_uniffi.kt` bindings and added unit test suites (`LanIpFilterTest`, `MdnsRecordParserTest`, `QrPairingParserAndZxingDecoderTest`, `SecretVaultTest`).

## 2026-12-31 — Milestone 5 · 1: Project Initialization & UniFFI Integration

### Added
- Initialized native Android Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`) project (`com.foliopulse.android`, `minSdk = 28`, `compileSdk = 36`, Jetpack Compose + Material 3).
- Integrated stripped, 16 KB-aligned `libfolio_pulse_uniffi.so` (`arm64-v8a`, `x86_64`) and generated `folio_pulse_uniffi.kt` bindings alongside `scripts/sync-uniffi-bindings.sh` and JNA Android runtime (`net.java.dev.jna:jna:5.18.1@aar`).
- Configured minimal privacy-first `AndroidManifest.xml` (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, runtime-only `CAMERA`; zero location permissions, zero Google Play Services, `allowBackup="false"`, cleartext traffic disabled).
- Implemented dark-first Material 3 financial theme (`ui/theme/`) matching the Linux Desktop color palette and tabular numeral typography.
- Implemented SOLID UniFFI wrapper layer (`PortfolioDataSource`, `SyncDataSource`, `UniFFIFolioCoreGateway` on `Dispatchers.IO`, `FolioCoreException`, `PortfolioRepository`, `SyncRepository`, `AppContainer`).
- Implemented initial 4-destination bottom navigation shell (`Dashboard`, `Holdings`, `Transactions`, `Sync & Settings`) wired to `AppShellViewModel` and live core bootstrap status.
- Added separated JVM unit test suite with LSP-compliant fake core gateway verifying repositories, ViewModel state transitions, error mapping, and `Dispatchers.IO` offloading.
- Added repository documentation (`AGENTS.md`, `README.md`, `CHANGELOG.md`, `LICENSE`).
