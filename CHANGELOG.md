# Changelog — `folio-pulse-android`

All notable milestones and changes in `folio-pulse-android` are documented here.

## Unreleased — Milestone 5 · 3: Dashboard, Holdings, Transactions & Quick Purchase / 1-Click DCA

### Added
- **Shared EUR Formatting & Desktop-Aligned Components (`ui/common/`, `ui/theme/`)**: Added `FolioFormatters` (exact parity with Rust `folio-pulse-core/src/domain/money.rs` `±0.004` deadband, EUR/percentage/quantity/DCA date formatting), desktop translucent badge/selection palette tokens in `FolioColors`, and reusable `FolioCard`, `AssetTypeBadge`, `TransactionKindBadge`, `SelectablePill`, and `EmptyStateCard`.
- **Dashboard (`ui/dashboard/`)**: Added `DashboardViewModel` and `DashboardScreen` with Material 3 pull-to-refresh (TTL-respecting live quote refresh with graceful offline fallback to cached prices and dismissible partial-refresh warnings), 2×2 KPI cards (`Net Worth`, `Total Invested`, `Unrealized P&L`, `Daily Change`), Due/Upcoming `DcaScheduleBanner` with 1-click `Log €X` (plus automatic offline fallback to pre-filled Quick Purchase) and `Log DCA…`, interactive Canvas `PerformanceChartCard` (`1M`/`3M`/`6M`/`YTD`/`1Y`/`ALL`, Portfolio Value vs. dashed Cost Basis, toggleable cyan Buy/DCA markers, touch scrub inspection, single-point/empty handling), and interactive Canvas `AllocationDonutCard` (`Asset`/`Type`/`Category`, tap-to-expand slice & synced legend).
- **Holdings (`ui/holdings/`)**: Added `HoldingsViewModel`, `HoldingsFilterSort`, `HoldingsScreen`, and `HoldingCard` with pull-to-refresh, case-insensitive search (ticker/name/ISIN/category), 6-way ascending/descending sort chips (`Value`, `P&L €`, `P&L %`, `Daily %`, `Weight`, `Name`), live vs. cached price styling, allocation progress bar, DCA schedule pill, and quick **`+ Buy`** action.
- **Transactions (`ui/transactions/`)**: Added `TransactionsViewModel` and `TransactionsScreen` displaying the chronological EUR ledger with `"All"` + per-tracked-asset filter chips, automatic reload on purchase/DCA mutations (`PortfolioRepository.mutationsVersion`), and a **`+ Buy`** FAB pre-selecting the active filter.
- **Quick Purchase Sheet (`ui/purchase/`)**: Added `QuickPurchaseValidator`, `QuickPurchaseViewModel`, and Material 3 `QuickPurchaseSheet` (`ModalBottomSheet`) with existing tracked-asset selector, date input with `-1m` / `Today` shortcuts and Material 3 `DatePickerDialog`, **`By EUR Amount`** / **`By Quantity`** toggle, automatic live/historical EUR price lookup (with cancellation on input change and manual offline override), live calculated preview, optional fee & notes, and immediate sync-status refresh.
- **Shell & Sync Overview (`ui/shell/`, `ui/sync/`)**: Wired all 4 bottom-navigation tabs (`Dashboard`, `Holdings`, `Transactions`, `Sync`), reactive top-bar `SyncStatusPill` (`pending` / `paired` / `LAN Ready`), shared `SnackbarHost`, and `SyncOverviewScreen`.
- **Separated JVM Unit Tests**: Added `FolioFormattersTest`, `DashboardViewModelTest`, `HoldingsFilterSortAndViewModelTest`, `TransactionsViewModelTest`, and `QuickPurchaseValidatorAndViewModelTest` (29 passing tests across 11 suites).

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
