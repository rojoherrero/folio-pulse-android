package com.foliopulse.android.ui.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.foliopulse.android.data.core.FolioCoreException
import com.foliopulse.android.data.core.PortfolioRepository
import com.foliopulse.android.data.core.SyncRepository
import com.foliopulse.android.ui.common.FolioFormatters
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniffi.folio_pulse_uniffi.FfiPurchaseInputMode
import java.time.LocalDate
import java.util.Locale

/**
 * ViewModel driving the Quick Purchase bottom sheet, historical EUR price lookup,
 * validation, and local SQLite purchase logging via [PortfolioRepository].
 */
class QuickPurchaseViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val syncRepository: SyncRepository,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuickPurchaseUiState())
    val uiState: StateFlow<QuickPurchaseUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var priceLookupJob: Job? = null

    init {
        viewModelScope.launch {
            portfolioRepository.dashboard.collect { snapshot ->
                val assets = snapshot?.trackedAssets.orEmpty()
                _uiState.update { state ->
                    val resolvedId = state.selectedAssetId?.takeIf { id ->
                        assets.any { it.id == id }
                    } ?: assets.firstOrNull()?.id
                    state.copy(trackedAssets = assets, selectedAssetId = resolvedId)
                }
            }
        }
    }

    fun open(
        preselectedAssetId: String? = null,
        prefillDateIso: String? = null,
        prefillAmountEur: Double? = null,
        prefillNotes: String = "",
        bannerNotice: String? = null,
    ) {
        cancelPriceLookup()
        val assets = portfolioRepository.dashboard.value?.trackedAssets.orEmpty()
        val resolvedAssetId = preselectedAssetId?.takeIf { id -> assets.any { it.id == id } }
            ?: assets.firstOrNull()?.id
        val resolvedDate = prefillDateIso?.trim()?.takeIf { FolioFormatters.parseIsoDate(it) != null }
            ?: todayProvider().toString()
        val amountText = prefillAmountEur?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { String.format(Locale.US, "%.2f", it) }
            .orEmpty()

        _uiState.value = QuickPurchaseUiState(
            isOpen = true,
            trackedAssets = assets,
            selectedAssetId = resolvedAssetId,
            dateIso = resolvedDate,
            inputMode = FfiPurchaseInputMode.BY_EUR_AMOUNT,
            amountOrQuantityText = amountText,
            unitPriceText = "",
            isUnitPriceManuallyEdited = false,
            feeText = "0",
            notesText = prefillNotes,
            priceLookupStatus = PriceLookupStatus.Idle,
            bannerNotice = bannerNotice,
            validationError = null,
            isSubmitting = false,
        )

        if (resolvedAssetId != null) {
            triggerPriceLookup(resolvedAssetId, resolvedDate, forceOverwriteManual = true)
        }
    }

    fun dismiss() {
        cancelPriceLookup()
        _uiState.update { it.copy(isOpen = false, isSubmitting = false) }
    }

    fun selectAsset(assetId: String) {
        val changed = _uiState.value.selectedAssetId != assetId
        _uiState.update { state ->
            state.copy(
                selectedAssetId = assetId,
                unitPriceText = if (changed) "" else state.unitPriceText,
                isUnitPriceManuallyEdited = false,
                validationError = null,
            )
        }
        val trimmedDate = _uiState.value.dateIso.trim()
        if (FolioFormatters.parseIsoDate(trimmedDate) != null) {
            triggerPriceLookup(assetId, trimmedDate, forceOverwriteManual = false)
        } else {
            cancelPriceLookup()
            _uiState.update { it.copy(priceLookupStatus = PriceLookupStatus.Idle) }
        }
    }

    fun setDateIso(dateIso: String) {
        val trimmedDate = dateIso.trim()
        val isValidDate = FolioFormatters.parseIsoDate(trimmedDate) != null
        val selectedAssetId = _uiState.value.selectedAssetId
        _uiState.update { state ->
            state.copy(
                dateIso = dateIso,
                isUnitPriceManuallyEdited = if (isValidDate && selectedAssetId != null) {
                    false
                } else {
                    state.isUnitPriceManuallyEdited
                },
                validationError = null,
            )
        }

        if (isValidDate && selectedAssetId != null) {
            triggerPriceLookup(selectedAssetId, trimmedDate, forceOverwriteManual = false)
        } else {
            cancelPriceLookup()
            _uiState.update { it.copy(priceLookupStatus = PriceLookupStatus.Idle) }
        }
    }

    fun selectToday() = setDateIso(todayProvider().toString())

    fun stepDateMinusOneMonth() {
        val stepped = QuickPurchaseValidator.stepMonths(_uiState.value.dateIso, -1L, todayProvider())
        setDateIso(stepped)
    }

    fun selectInputMode(mode: FfiPurchaseInputMode) {
        _uiState.update { it.copy(inputMode = mode, validationError = null) }
    }

    fun onAmountChange(text: String) {
        _uiState.update { it.copy(amountOrQuantityText = text, validationError = null) }
    }

    fun onUnitPriceChange(text: String) {
        _uiState.update {
            it.copy(
                unitPriceText = text,
                isUnitPriceManuallyEdited = text.isNotBlank(),
                validationError = null,
            )
        }
    }

    fun onFeeChange(text: String) {
        _uiState.update { it.copy(feeText = text, validationError = null) }
    }

    fun onNotesChange(text: String) {
        _uiState.update { it.copy(notesText = text) }
    }

    fun fetchPrice() {
        val state = _uiState.value
        val assetId = state.selectedAssetId?.takeIf { it.isNotBlank() } ?: run {
            _uiState.update { it.copy(validationError = "Select a tracked asset first.") }
            return
        }
        val trimmedDate = state.dateIso.trim()
        if (FolioFormatters.parseIsoDate(trimmedDate) == null) {
            _uiState.update { it.copy(validationError = "Enter a valid date (YYYY-MM-DD).") }
            return
        }
        _uiState.update { it.copy(validationError = null) }
        triggerPriceLookup(assetId, trimmedDate, forceOverwriteManual = true)
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val validation = QuickPurchaseValidator.validate(
            assetId = state.selectedAssetId,
            dateIso = state.dateIso,
            inputMode = state.inputMode,
            amountText = state.amountOrQuantityText,
            unitPriceText = state.unitPriceText,
            feeText = state.feeText,
            notesText = state.notesText,
        )
        when (validation) {
            is PurchaseValidationResult.Invalid -> {
                _uiState.update { it.copy(validationError = validation.message) }
            }

            is PurchaseValidationResult.Valid -> {
                cancelPriceLookup()
                val assetCode = state.selectedAsset?.displayCode?.ifBlank {
                    state.selectedAsset?.ticker
                } ?: "asset"

                _uiState.update { it.copy(isSubmitting = true, validationError = null) }
                viewModelScope.launch {
                    try {
                        portfolioRepository.recordPurchase(validation.input)
                        runCatching { syncRepository.refreshSyncStatus() }
                        _uiState.update {
                            it.copy(isOpen = false, isSubmitting = false, validationError = null)
                        }
                        _events.tryEmit("Purchase logged for $assetCode")
                    } catch (err: FolioCoreException) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                validationError = err.message ?: "Unable to record purchase",
                            )
                        }
                    }
                }
            }
        }
    }

    private fun triggerPriceLookup(
        assetId: String,
        dateIso: String,
        forceOverwriteManual: Boolean,
    ) {
        cancelPriceLookup()
        priceLookupJob = viewModelScope.launch {
            _uiState.update { it.copy(priceLookupStatus = PriceLookupStatus.Loading) }
            try {
                val point = portfolioRepository.lookupPriceOnDate(assetId, dateIso)
                _uiState.update { current ->
                    if (!current.isOpen ||
                        current.selectedAssetId != assetId ||
                        current.dateIso.trim() != dateIso
                    ) {
                        return@update current
                    }
                    val applyPrice = forceOverwriteManual || !current.isUnitPriceManuallyEdited
                    current.copy(
                        unitPriceText = if (applyPrice) {
                            FolioFormatters.formatPriceInput(point.priceEur)
                        } else {
                            current.unitPriceText
                        },
                        isUnitPriceManuallyEdited = if (applyPrice) false else current.isUnitPriceManuallyEdited,
                        priceLookupStatus = PriceLookupStatus.Matched(
                            dateIso = point.dateIso,
                            priceEur = point.priceEur,
                            isExactDate = point.dateIso == dateIso,
                        ),
                    )
                }
            } catch (err: FolioCoreException) {
                _uiState.update { current ->
                    if (!current.isOpen ||
                        current.selectedAssetId != assetId ||
                        current.dateIso.trim() != dateIso
                    ) {
                        return@update current
                    }
                    current.copy(
                        unitPriceText = if (!current.isUnitPriceManuallyEdited) "" else current.unitPriceText,
                        priceLookupStatus = PriceLookupStatus.Unavailable(
                            reason = err.message ?: "Price unavailable",
                        ),
                    )
                }
            }
        }
    }

    private fun cancelPriceLookup() {
        priceLookupJob?.cancel()
        priceLookupJob = null
    }

    companion object {
        fun factory(
            portfolioRepository: PortfolioRepository,
            syncRepository: SyncRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(QuickPurchaseViewModel::class.java)) {
                    "Unsupported ViewModel class: ${modelClass.name}"
                }
                return QuickPurchaseViewModel(portfolioRepository, syncRepository) as T
            }
        }
    }
}
