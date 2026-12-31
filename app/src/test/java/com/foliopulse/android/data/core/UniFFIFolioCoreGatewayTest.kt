package com.foliopulse.android.data.core

import com.foliopulse.android.platform.security.SecretVaultException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import uniffi.folio_pulse_uniffi.FfiAllocationMode
import uniffi.folio_pulse_uniffi.FfiTimeframe
import uniffi.folio_pulse_uniffi.FolioPulseException
import java.util.concurrent.Executors

class UniFFIFolioCoreGatewayTest {

    @Test
    fun gatewayDefersCoreCreationUntilFirstIoCall() = runTest {
        var factoryCalls = 0
        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(
            coreFactory = {
                factoryCalls += 1
                fake
            },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        assertEquals(0, factoryCalls)
        val snapshot = gateway.getDashboardSnapshot(FfiTimeframe.M6, FfiAllocationMode.CATEGORY)
        assertEquals(1, factoryCalls)
        assertEquals(FfiTimeframe.M6, snapshot.timeframe)
        assertEquals(FfiAllocationMode.CATEGORY, snapshot.allocationMode)

        gateway.getSyncStatus()
        assertEquals(1, factoryCalls)

        gateway.close()
        assertTrue(fake.closed)
    }

    @Test
    fun gatewayExecutesCallsOnInjectedIoDispatcherThread() = runTest {
        val fake = FakeFolioCore()
        val executor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "folio-pulse-io-test-thread")
        }
        try {
            val gateway = UniFFIFolioCoreGateway(
                coreFactory = { fake },
                ioDispatcher = executor.asCoroutineDispatcher(),
            )
            gateway.getSyncStatus()
            assertEquals("folio-pulse-io-test-thread", fake.lastThreadName)
            gateway.close()
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun gatewayMapsAllFfiExceptionsToCoreExceptions() = runTest {
        val cases = listOf(
            FolioPulseException.Storage("disk") to FolioCoreException.Storage::class.java,
            FolioPulseException.Validation("bad input") to FolioCoreException.Validation::class.java,
            FolioPulseException.NotFound("missing") to FolioCoreException.NotFound::class.java,
            FolioPulseException.MarketData("http 503") to FolioCoreException.MarketData::class.java,
            FolioPulseException.LanPolicy("8.8.8.8", "public IP") to FolioCoreException.LanPolicy::class.java,
            FolioPulseException.Pairing("expired") to FolioCoreException.Pairing::class.java,
            FolioPulseException.UnauthorizedPeer("revoked") to FolioCoreException.UnauthorizedPeer::class.java,
            FolioPulseException.Sync("timeout") to FolioCoreException.Sync::class.java,
            FolioPulseException.Internal("unexpected") to FolioCoreException.Internal::class.java,
        )

        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(
            coreFactory = { fake },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        for ((ffiErr, expectedClass) in cases) {
            fake.nextError = ffiErr
            try {
                gateway.getSyncStatus()
                fail("Expected ${expectedClass.simpleName} for ${ffiErr::class.simpleName}")
            } catch (err: FolioCoreException) {
                assertEquals(expectedClass, err::class.java)
            }
        }
    }

    @Test
    fun closedGatewayRejectsSubsequentCalls() = runTest {
        val fake = FakeFolioCore()
        val gateway = UniFFIFolioCoreGateway(
            coreFactory = { fake },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        gateway.close()
        assertFalse(fake.closed) // Never instantiated before close

        try {
            gateway.getSyncStatus()
            fail("Expected FolioCoreException.Internal after close")
        } catch (err: FolioCoreException.Internal) {
            assertTrue(err.message.orEmpty().contains("closed"))
        }
    }

    @Test
    fun secretVaultFailureMapsToStorageException() = runTest {
        val gateway = UniFFIFolioCoreGateway(
            coreFactory = { throw SecretVaultException("keystore invalidated") },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        try {
            gateway.getSyncStatus()
            fail("Expected FolioCoreException.Storage for SecretVaultException")
        } catch (err: FolioCoreException.Storage) {
            assertTrue(err.message.orEmpty().contains("keystore invalidated"))
        }
    }
}
