package com.foliopulse.android.di

import android.content.Context
import com.foliopulse.android.data.core.FolioCoreGateway
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.SyncRepository
import com.foliopulse.android.data.core.UniFFIFolioCoreGateway
import com.foliopulse.android.platform.mdns.AndroidNsdLanDiscovery
import com.foliopulse.android.platform.mdns.LanDiscoveryService
import com.foliopulse.android.platform.network.AndroidWifiLanGuard
import com.foliopulse.android.platform.network.WifiLanGuard
import com.foliopulse.android.platform.security.AndroidKeyStoreKeyWrapper
import com.foliopulse.android.platform.security.FileBackedSecretVault
import com.foliopulse.android.platform.security.SecretVault
import java.io.File

/**
 * Explicit manual DI container wiring the hardware-backed [SecretVault],
 * Android LAN platform adapters, and the UniFFI [FolioCoreGateway].
 */
class AppContainer(
    private val coreGateway: FolioCoreGateway,
    val wifiLanGuard: WifiLanGuard,
    val lanDiscoveryService: LanDiscoveryService,
    val secretVault: SecretVault,
) : AutoCloseable {

    val portfolioRepository: PortfolioRepository = PortfolioRepository(coreGateway)
    val syncRepository: SyncRepository = SyncRepository(coreGateway)

    override fun close() {
        coreGateway.close()
    }

    companion object {
        fun create(context: Context): AppContainer {
            val appContext = context.applicationContext
            val dbFile = File(appContext.filesDir, "folio_pulse.db")
            val keyDir = File(appContext.filesDir, "sync_keys")

            val secretVault = FileBackedSecretVault(
                keyStorageDir = keyDir,
                keyWrapper = AndroidKeyStoreKeyWrapper(),
            )
            val wifiLanGuard = AndroidWifiLanGuard(appContext)
            val lanDiscoveryService = AndroidNsdLanDiscovery(appContext, wifiLanGuard)
            val gateway = UniFFIFolioCoreGateway.openSealed(
                dbPath = dbFile.absolutePath,
                keyStorageDir = keyDir.absolutePath,
                secretVault = secretVault,
            )
            return AppContainer(
                coreGateway = gateway,
                wifiLanGuard = wifiLanGuard,
                lanDiscoveryService = lanDiscoveryService,
                secretVault = secretVault,
            )
        }
    }
}
