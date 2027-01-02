# `folio-pulse-android` Agent Guidelines

Native Android companion app (**Kotlin + Jetpack Compose + Material 3**) for the **Folio Pulse** EUR portfolio ecosystem, powered by the shared Rust core (`folio-pulse-core`) via UniFFI (`folio-pulse-uniffi`).

## Repository Layout

- `app/src/main/java/uniffi/folio_pulse_uniffi/` — Generated UniFFI Kotlin bindings (`folio_pulse_uniffi.kt`, synced from `../folio-pulse`). **Do not hand-edit.**
- `app/src/main/jniLibs/{arm64-v8a,x86_64}/` — Stripped 16 KB-aligned `libfolio_pulse_uniffi.so` artifacts synced via `scripts/sync-uniffi-bindings.sh`.
- `app/src/main/java/com/foliopulse/android/`:
  - `data/core/` — Segregated UniFFI gateway interfaces (`PortfolioDataSource`, `SyncDataSource`), `UniFFIFolioCoreGateway` (`Dispatchers.IO` offloading + KeyStore-sealed `openSealed`), error mapping (`FolioCoreException`), and coroutine repositories (`PortfolioRepository`, `SyncRepository`).
  - `platform/network/` — `WifiLanGuard`, `AndroidWifiLanGuard` (`ConnectivityManager` + `TRANSPORT_WIFI`), and pure `LanIpFilter`.
  - `platform/mdns/` — `LanDiscoveryService`, `AndroidNsdLanDiscovery` (`NsdManager` browse + advertise + `MulticastLock`), and pure `MdnsRecordParser`.
  - `platform/qr/` — `QrPairingParser`, offline `ZxingQrDecoder` (`com.google.zxing:core`), and reusable CameraX `QrScannerView`.
  - `platform/security/` — `SecretVault`, `KeyWrapper`, `AndroidKeyStoreKeyWrapper` (hardware-backed AES-256-GCM), and `FileBackedSecretVault`.
  - `di/` — Explicit manual dependency-injection container (`AppContainer`).
  - `ui/theme/` — Dark-first Material 3 financial theme aligned with Linux Desktop (`folio-pulse-desktop/src/ui/theme.rs`).
  - `ui/common/` — EUR-only formatters matching Rust `money.rs` (`FolioFormatters`) and shared dark-card/badge composables (`FolioComponents`).
  - `ui/navigation/` — 4-destination bottom navigation definitions (`Dashboard`, `Holdings`, `Transactions`, `Sync & Settings`).
  - `ui/dashboard/` — Portfolio Dashboard (`DashboardScreen`, `DashboardViewModel`, `KpiCardsSection`, `DcaScheduleBanner`, interactive Canvas `PerformanceChartCard` & `AllocationDonutCard`).
  - `ui/holdings/` — Searchable/sortable holdings list (`HoldingsScreen`, `HoldingCard`, `HoldingsViewModel`, `HoldingsFilterSort`).
  - `ui/transactions/` — Chronological ledger with asset chip filters and `+ Buy` FAB (`TransactionsScreen`, `TransactionsViewModel`).
  - `ui/purchase/` — Quick Purchase `ModalBottomSheet` (`QuickPurchaseSheet`, `QuickPurchaseViewModel`, `QuickPurchaseValidator`).
  - `ui/sync/` — Sync & Settings overview screen (`SyncOverviewScreen`).
  - `ui/shell/` — Root app shell, top bar Sync status pill, shared snackbar host, and `AppShellViewModel`.
- `app/src/test/java/com/foliopulse/android/` — Separated JVM unit tests using LSP-compliant fake gateways (no device required).
- `scripts/sync-uniffi-bindings.sh` — Reproducible sync (and optional rebuild) of `.so` + `.kt` UniFFI bindings from the sibling `folio-pulse` repository.

## Non-Negotiable Architecture & Privacy Invariants

1. **Strictly LAN-Only Sync (Zero Cloud / Zero Cellular Sync)**:
   - Never initiate LAN discovery, pairing, or sync without verifying an active `NetworkCapabilities.TRANSPORT_WIFI` connection at the Android OS layer (in addition to Rust's `LanGuard`).
   - Zero Google Play Services, zero Firebase, zero analytics/telemetry SDKs, zero cloud backup (`android:allowBackup="false"`).
2. **Minimal Permissions**:
   - Allowed manifest permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, and runtime-only `CAMERA` (for offline ZXing QR pairing).
   - **Never** add location permissions (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`).
3. **All UniFFI Calls Off the Main Thread**:
   - Every `FolioPulseCore` call (SQLite, HTTP market refresh, mTLS LAN sync) must execute on `Dispatchers.IO` (injected as a `CoroutineDispatcher` for deterministic unit testing).
4. **SOLID & File Size Discipline**:
   - Apply SRP, OCP, LSP, ISP, and DIP strictly. ViewModels and repositories depend on segregated data-source interfaces, never directly on JNI/UniFFI classes.
   - Keep non-test Kotlin source files cohesive and **≤ 350 LOC**. Split screens/ViewModels by feature before they grow monolithic.
5. **No Personal Data or Secrets**:
   - Never commit API keys, personal ISINs, personal balances, private keys, or LAN IPs into source code, tests, or docs. Use synthetic fixtures only.
6. **Git Worktrees & Documentation**:
   - Keep active working plans in gitignored `work/` (removed once reviewed) and record completed milestones in root `CHANGELOG.md`.

## Verification

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

When updating Rust/UniFFI bindings from the sibling `folio-pulse` repo:

```bash
./scripts/sync-uniffi-bindings.sh --build
```
