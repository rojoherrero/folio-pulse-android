package com.foliopulse.android.di

import android.content.Context
import com.foliopulse.android.data.core.FolioCoreGateway
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.SyncRepository
import com.foliopulse.android.data.core.UniFFIFolioCoreGateway
import java.io.File

/**
 * Explicit manual DI container keeping composition isolated to a single root.
 */
class AppContainer(
    private val coreGateway: FolioCoreGateway,
) : AutoCloseable {

    val portfolioRepository: PortfolioRepository = PortfolioRepository(coreGateway)
    val syncRepository: SyncRepository = SyncRepository(coreGateway)

    override fun close() {
        coreGateway.close()
    }

    companion object {
        fun create(context: Context): AppContainer {
            val dbFile = File(context.filesDir, "folio_pulse.db")
            val keyDir = File(context.filesDir, "sync_keys")
            val gateway = UniFFIFolioCoreGateway.open(
                dbPath = dbFile.absolutePath,
                keyStorageDir = keyDir.absolutePath,
            )
            return AppContainer(gateway)
        }
    }
}
