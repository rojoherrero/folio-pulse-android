package com.foliopulse.android.data.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uniffi.folio_pulse_uniffi.FfiLanListenerInfo
import uniffi.folio_pulse_uniffi.FfiPairOutcome
import uniffi.folio_pulse_uniffi.FfiSyncEventListener
import uniffi.folio_pulse_uniffi.FfiSyncReport
import uniffi.folio_pulse_uniffi.FfiSyncStatus

/**
 * Coroutine repository managing strictly LAN-only pairing and bidirectional sync state.
 */
class SyncRepository(
    private val dataSource: SyncDataSource,
) {
    private val _syncStatus = MutableStateFlow<FfiSyncStatus?>(null)
    val syncStatus: StateFlow<FfiSyncStatus?> = _syncStatus.asStateFlow()

    suspend fun refreshSyncStatus(): FfiSyncStatus {
        val status = dataSource.getSyncStatus()
        _syncStatus.value = status
        return status
    }

    suspend fun setDeviceName(name: String): FfiSyncStatus {
        val status = dataSource.setDeviceName(name)
        _syncStatus.value = status
        return status
    }

    suspend fun pairWithQrPayload(qrUri: String, localDeviceName: String): FfiPairOutcome {
        val outcome = dataSource.pairWithQrPayload(qrUri, localDeviceName)
        refreshSyncStatus()
        return outcome
    }

    suspend fun syncWithPeer(peerId: String, lanHost: String, port: UShort): FfiSyncReport {
        val report = dataSource.syncWithPeer(peerId, lanHost, port)
        refreshSyncStatus()
        return report
    }

    suspend fun startLanListener(
        bindLanIp: String,
        port: UShort,
        listener: FfiSyncEventListener? = null,
    ): FfiLanListenerInfo {
        val info = dataSource.startLanListener(bindLanIp, port, listener)
        refreshSyncStatus()
        return info
    }

    suspend fun stopLanListener() {
        dataSource.stopLanListener()
        refreshSyncStatus()
    }

    suspend fun revokePeer(peerId: String): FfiSyncStatus {
        val status = dataSource.revokePeer(peerId)
        _syncStatus.value = status
        return status
    }

    suspend fun deletePeer(peerId: String): FfiSyncStatus {
        val status = dataSource.deletePeer(peerId)
        _syncStatus.value = status
        return status
    }
}
