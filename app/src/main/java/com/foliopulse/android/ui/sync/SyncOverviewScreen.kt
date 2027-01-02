package com.foliopulse.android.ui.sync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.foliopulse.android.ui.common.EmptyStateCard
import com.foliopulse.android.ui.common.FolioCard
import com.foliopulse.android.ui.common.FolioFormatters
import com.foliopulse.android.ui.common.FolioPillBadge
import com.foliopulse.android.ui.theme.FolioColors
import uniffi.folio_pulse_uniffi.FfiPeerInfo
import uniffi.folio_pulse_uniffi.FfiSyncStatus

@Composable
fun SyncOverviewScreen(
    syncStatus: FfiSyncStatus?,
    trackedAssetCount: Int,
    totalValueEur: Double,
    onRefreshCoreState: () -> Unit,
) {
    val activePeerCount = syncStatus?.peers?.count { !it.revoked } ?: 0
    val pendingChanges = syncStatus?.totalPendingLocalChanges ?: 0uL
    val assetWord = if (trackedAssetCount == 1) "asset" else "assets"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sync & Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = FolioColors.TextPrimary,
                )
                Text(
                    text = "${FolioFormatters.formatEur(totalValueEur)} · $trackedAssetCount tracked $assetWord",
                    style = MaterialTheme.typography.bodySmall,
                    color = FolioColors.TextSecondary,
                )
            }
            FolioPillBadge(
                text = "StrictLanOnly",
                backgroundColor = FolioColors.BgElevated,
                textColor = FolioColors.AccentCyan,
            )
        }

        LocalDeviceIdentityCard(
            syncStatus = syncStatus,
            activePeerCount = activePeerCount,
            pendingChanges = pendingChanges,
        )

        val peers = syncStatus?.peers.orEmpty()
        if (peers.isEmpty()) {
            EmptyStateCard(
                title = "No Desktop paired yet",
                message = "Pair Folio Pulse Android with your Linux Desktop on the same home Wi-Fi network to synchronize tracked assets, purchases, and DCA schedules privately.",
            )
        } else {
            PairedPeersCard(peers = peers)
        }

        FolioCard(containerColor = FolioColors.BgPanel) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onRefreshCoreState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, FolioColors.BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = FolioColors.BgElevated,
                        contentColor = FolioColors.TextPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Refresh Status",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Text(
                    text = "Full QR pairing, mDNS home-LAN discovery, peer sync triggers, and app settings controls will be wired in Milestone 5 · 4 (#9).",
                    style = MaterialTheme.typography.bodySmall,
                    color = FolioColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun LocalDeviceIdentityCard(
    syncStatus: FfiSyncStatus?,
    activePeerCount: Int,
    pendingChanges: ULong,
) {
    val deviceName = syncStatus?.localDeviceName?.ifBlank { "Android Device" } ?: "—"
    val shortDeviceId = syncStatus?.localDeviceId?.take(12)?.ifBlank { "—" } ?: "—"
    val listener = syncStatus?.listener

    FolioCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Local Device Identity",
                    style = MaterialTheme.typography.titleMedium,
                    color = FolioColors.TextPrimary,
                )
                if (pendingChanges > 0uL) {
                    FolioPillBadge(
                        text = "$pendingChanges pending LAN",
                        backgroundColor = FolioColors.BadgeDueBg,
                        textColor = FolioColors.WarningAmber,
                    )
                } else {
                    FolioPillBadge(
                        text = "Up to date",
                        backgroundColor = FolioColors.BadgeBuyBg,
                        textColor = FolioColors.PositiveGreen,
                    )
                }
            }

            IdentityMetricRow(label = "Device Name", value = deviceName)
            IdentityMetricRow(label = "Device ID", value = shortDeviceId)
            IdentityMetricRow(label = "Paired Peers", value = activePeerCount.toString())
            IdentityMetricRow(
                label = "LAN Listener",
                value = listener?.let { "${it.bindIp}:${it.port}" } ?: "Standby",
            )
            IdentityMetricRow(label = "Privacy Mode", value = "StrictLanOnly (No Cloud)")
        }
    }
}

@Composable
private fun PairedPeersCard(peers: List<FfiPeerInfo>) {
    FolioCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Paired Peers (${peers.size})",
                style = MaterialTheme.typography.titleMedium,
                color = FolioColors.TextPrimary,
            )
            peers.forEachIndexed { index, peer ->
                if (index > 0) {
                    HorizontalDivider(color = FolioColors.BorderSubtle)
                }
                PairedPeerRow(peer = peer)
            }
        }
    }
}

@Composable
private fun PairedPeerRow(peer: FfiPeerInfo) {
    val endpoint = if (!peer.lastKnownIp.isNullOrBlank() && peer.lastKnownPort != null) {
        "${peer.lastKnownIp}:${peer.lastKnownPort}"
    } else {
        "LAN address unknown"
    }
    val lastSyncText = FolioFormatters.formatLastUpdated(peer.lastSyncAtRfc3339) ?: "Not synced yet"

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = peer.peerName.ifBlank { peer.peerDeviceId.take(12) },
                style = MaterialTheme.typography.titleSmall,
                color = FolioColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (peer.pendingPushCount > 0uL && !peer.revoked) {
                    FolioPillBadge(
                        text = "${peer.pendingPushCount} pending",
                        backgroundColor = FolioColors.BadgeDueBg,
                        textColor = FolioColors.WarningAmber,
                    )
                }
                FolioPillBadge(
                    text = if (peer.revoked) "Revoked" else "Paired",
                    backgroundColor = if (peer.revoked) {
                        FolioColors.BadgeSellBg
                    } else {
                        FolioColors.BadgeBuyBg
                    },
                    textColor = if (peer.revoked) {
                        FolioColors.NegativeRed
                    } else {
                        FolioColors.PositiveGreen
                    },
                )
            }
        }
        Text(
            text = "${peer.peerDeviceId.take(12)} · $endpoint · $lastSyncText",
            style = MaterialTheme.typography.bodySmall,
            color = FolioColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun IdentityMetricRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = FolioColors.TextSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = FolioColors.TextPrimary,
        )
    }
}
