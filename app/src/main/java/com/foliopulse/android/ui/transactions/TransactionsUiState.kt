package com.foliopulse.android.ui.transactions

import uniffi.folio_pulse_uniffi.FfiAsset
import uniffi.folio_pulse_uniffi.FfiTransaction

data class TransactionsUiState(
    val transactions: List<FfiTransaction> = emptyList(),
    val trackedAssets: List<FfiAsset> = emptyList(),
    val selectedAssetId: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
)
