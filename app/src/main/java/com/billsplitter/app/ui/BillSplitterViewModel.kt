package com.billsplitter.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.billsplitter.app.data.BillHistoryStore
import com.billsplitter.app.data.FavoritesStore
import com.billsplitter.app.data.PaymentLinks
import com.billsplitter.app.data.ReceiptOcrScanner
import com.billsplitter.app.data.ReceiptParser
import com.billsplitter.app.data.SettingsStore
import com.billsplitter.app.data.SplitCalculator
import com.billsplitter.app.data.completeLocalWrite
import com.billsplitter.app.data.useTemporaryCapture
import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.GroupMode
import com.billsplitter.app.model.ParsedReceipt
import com.billsplitter.app.model.PaymentInfo
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.PersonBreakdown
import com.billsplitter.app.model.PersonPalette
import com.billsplitter.app.model.SampleBill
import com.billsplitter.app.model.SampleReceipts
import com.billsplitter.app.model.SavedBillRecord
import com.billsplitter.app.model.SplitSummary
import com.billsplitter.app.model.ThemeMode
import com.billsplitter.app.model.TipSplitMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs

data class BillUiState(
    val currentBillId: String = UUID.randomUUID().toString(),
    val billTitle: String = "Current Bill",
    val favorites: List<Person> = PersonPalette.defaultFavorites,
    val groupMode: GroupMode = GroupMode.TWO_PERSON,
    val activePersonIds: List<String> = listOf("me", "brian"),
    val selectedPersonId: String = "me",
    val multiTapShareMode: Boolean = false,
    val capturedPhoto: Bitmap? = null,
    val highlightedItemId: String? = null,
    val items: List<BillItem> = emptyList(),
    val taxCents: Int = 0,
    val discountCents: Int = 0,
    val serviceChargeCents: Int = 0,
    val serviceChargeDetected: Boolean = false,
    val detectedServiceChargePercent: Double? = null,
    val detectedReceiptTotalCents: Int? = null,
    val tipPercent: Float = SplitCalculator.DEFAULT_TIP_WITHOUT_SERVICE_CHARGE,
    val tipSplitMode: TipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE,
    val currencySymbol: String = "$",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val payerPersonId: String = "me",
    val paidPersonIds: Set<String> = emptySet(),
    val paymentInfo: PaymentInfo = PaymentInfo(),
    val billHistory: List<SavedBillRecord> = emptyList(),
    val isInitializing: Boolean = true,
    val isHistoryLoading: Boolean = true,
    val canUndo: Boolean = false,
    val lastUndoLabel: String? = null,
    val isScanning: Boolean = false,
    val scanMessage: String? = null,
    val rawOcrText: String = "",
    val summary: SplitSummary = SplitCalculator.calculate(emptyList(), emptyList())
) {
    val activePeople: List<Person> by lazy {
        activePersonIds.mapNotNull { id -> favorites.find { it.id == id } }
    }

    val selectedPerson: Person?
        get() = favorites.find { it.id == selectedPersonId } ?: activePeople.firstOrNull()

    val payerPerson: Person?
        get() = activePeople.find { it.id == payerPersonId } ?: activePeople.firstOrNull()

    /**
     * Difference between printed receipt total (pre-extra-tip) and parsed items + tax + service - discount.
     * Null if no printed total was detected or if they match within 1 cent.
     */
    val receiptTotalDiscrepancyCents: Long?
        get() {
            val printed = detectedReceiptTotalCents ?: return null
            if (items.isEmpty()) return null
            val parsedBase = (summary.billItemsSubtotalCents - summary.discountCents).coerceAtLeast(0) +
                summary.taxCents + summary.serviceChargeCents
            val diff = printed - parsedBase
            return if (abs(diff) > 1) diff else null
        }
}

internal fun BillUiState.updatePayerFor(next: BillUiState): BillUiState {
    val nextPayerId = next.payerPerson?.id
    return next.copy(
        payerPersonId = nextPayerId ?: next.payerPersonId,
        paidPersonIds = if (payerPerson?.id == nextPayerId) next.paidPersonIds else emptySet()
    )
}

private data class ItemsSnapshot(
    val items: List<BillItem>,
    val label: String
)

class BillSplitterViewModel(application: Application) : AndroidViewModel(application) {

    private val favoritesStore = FavoritesStore(application)
    private val settingsStore = SettingsStore(application)
    private val historyStore = BillHistoryStore(application)

    private val undoStack = ArrayDeque<ItemsSnapshot>()

    private val _uiState = MutableStateFlow(BillUiState())
    val uiState: StateFlow<BillUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = preferencesMutex.withLock {
                withContext(Dispatchers.IO) { initialState() }
            }
            historyMutex.withLock {
                val history = withContext(Dispatchers.IO) { historyStore.loadHistory() }
                _uiState.update { it.copy(billHistory = history, isHistoryLoading = false) }
            }
        }
    }

    private fun initialState(): BillUiState {
        val savedFavorites = favoritesStore.loadFavorites()
        val initialActive = savedFavorites.take(2).map { it.id }
        val base = BillUiState(
            favorites = savedFavorites,
            groupMode = GroupMode.TWO_PERSON,
            activePersonIds = initialActive,
            selectedPersonId = initialActive.firstOrNull() ?: "me",
            payerPersonId = initialActive.firstOrNull() ?: "me",
            isInitializing = false,
            currencySymbol = settingsStore.loadCurrencySymbol(),
            themeMode = settingsStore.loadThemeMode(),
            paymentInfo = settingsStore.loadPaymentInfo()
        )
        return base.recalculated()
    }

    private fun pushUndoSnapshot(items: List<BillItem>, label: String) {
        if (undoStack.size >= MAX_UNDO_STEPS) {
            undoStack.removeFirst()
        }
        undoStack.addLast(ItemsSnapshot(items = items, label = label))
    }

    private fun clearUndoHistory() {
        undoStack.clear()
    }

    fun undoLastChange() {
        val snapshot = undoStack.removeLastOrNull() ?: return
        _uiState.update { state ->
            state.copy(
                items = snapshot.items,
                canUndo = undoStack.isNotEmpty(),
                lastUndoLabel = undoStack.lastOrNull()?.label
            ).recalculated()
        }
    }

    fun clearAllAssignments() {
        _uiState.update { state ->
            if (state.items.none { it.assignedPersonIds.isNotEmpty() }) return@update state
            pushUndoSnapshot(state.items, "Clear assignments")
            val cleared = state.items.map {
                it.copy(assignedPersonIds = emptySet(), assigneeWeights = emptyMap())
            }
            state.copy(
                items = cleared,
                canUndo = true,
                lastUndoLabel = "Clear assignments"
            ).recalculated()
        }
    }

    fun scanCapturedFile(file: File, onComplete: () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (_uiState.value.isScanning) {
                file.useTemporaryCapture { }
                return@launch
            }
            _uiState.update { it.copy(isScanning = true, scanMessage = null) }
            runCatching {
                file.useTemporaryCapture(ReceiptOcrScanner::scanFromFile)
            }.onSuccess { result ->
                applyParsedReceipt(result.parsedReceipt, result.previewBitmap, fallbackTitle = "Scanned Bill")
                onComplete()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = "Couldn't read bill: ${err.localizedMessage ?: "Try a clearer photo or add items manually."}"
                    )
                }
            }
        }
    }

    fun scanGalleryUri(uri: Uri, onComplete: () -> Unit) {
        viewModelScope.launch {
            if (_uiState.value.isScanning) return@launch
            _uiState.update { it.copy(isScanning = true, scanMessage = null) }
            runCatching {
                ReceiptOcrScanner.scanFromUri(getApplication(), uri)
            }.onSuccess { result ->
                applyParsedReceipt(result.parsedReceipt, result.previewBitmap, fallbackTitle = "Imported Bill")
                onComplete()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = "Couldn't read image: ${err.localizedMessage ?: "Please try another photo."}"
                    )
                }
            }
        }
    }

    fun cropCapturedPhoto(topFraction: Float, bottomFraction: Float, rescanWithOcr: Boolean) {
        val currentBitmap = _uiState.value.capturedPhoto ?: return
        val top = topFraction.coerceIn(0f, 0.85f)
        val bottom = bottomFraction.coerceIn((top + 0.1f).coerceAtMost(1f), 1f)

        val yStart = (currentBitmap.height * top).toInt().coerceIn(0, currentBitmap.height - 1)
        val cropHeight = (currentBitmap.height * (bottom - top)).toInt().coerceIn(1, currentBitmap.height - yStart)
        viewModelScope.launch {
            if (_uiState.value.isScanning) return@launch
            _uiState.update { it.copy(isScanning = true) }
            runCatching {
                val cropped = withContext(Dispatchers.Default) {
                    Bitmap.createBitmap(currentBitmap, 0, yStart, currentBitmap.width, cropHeight)
                }
                if (rescanWithOcr) {
                    val result = ReceiptOcrScanner.scanBitmap(cropped)
                    applyParsedReceipt(result.parsedReceipt, cropped, fallbackTitle = _uiState.value.billTitle)
                } else {
                    _uiState.update { it.copy(capturedPhoto = cropped, isScanning = false) }
                }
            }.onFailure {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun loadSampleBill(sample: SampleBill, onComplete: () -> Unit) {
        viewModelScope.launch {
            if (_uiState.value.isScanning) return@launch
            _uiState.update { it.copy(isScanning = true, scanMessage = null) }
            val parsed = withContext(Dispatchers.Default) { ReceiptParser.parseRawText(sample.rawText) }
            applyParsedReceipt(parsed, previewBitmap = null, fallbackTitle = sample.title,
                groupMode = sample.suggestedGroupMode)
            onComplete()
        }
    }

    fun loadSampleReceipt(includeServiceCharge: Boolean, onComplete: () -> Unit) {
        val sample = if (includeServiceCharge) SampleReceipts.all[1] else SampleReceipts.all[0]
        loadSampleBill(sample, onComplete)
    }

    private suspend fun applyParsedReceipt(
        parsed: ParsedReceipt,
        previewBitmap: Bitmap?,
        fallbackTitle: String,
        groupMode: GroupMode? = null
    ) {
        while (true) {
            val current = _uiState.value
            val updated = withContext(Dispatchers.Default) {
                current.withParsedReceipt(parsed, previewBitmap, fallbackTitle, groupMode)
            }
            if (_uiState.value !== current) continue
            clearUndoHistory()
            _uiState.value = updated
            if (parsed.detectedCurrencySymbol != null) {
                persistPreferences { settingsStore.saveCurrencySymbol(updated.currencySymbol) }
            }
            return
        }
    }

}

    fun setBillTitle(title: String) {
        val cleaned = title.trim()
        if (cleaned.isNotEmpty()) {
            _uiState.update { it.copy(billTitle = cleaned) }
        }
    }

    fun setCurrencySymbol(symbol: String) {
        persistPreferences { settingsStore.saveCurrencySymbol(symbol) }
        _uiState.update { it.copy(currencySymbol = symbol) }
    }

    fun setThemeMode(mode: ThemeMode) {
        persistPreferences { settingsStore.saveThemeMode(mode) }
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setHighlightedItem(itemId: String?) {
        _uiState.update { it.copy(highlightedItemId = itemId) }
    }

    fun setGroupMode(mode: GroupMode) {
        _uiState.update { it.withGroupMode(mode).recalculated() }
    }

    fun onPersonChipTapped(personId: String) {
        _uiState.update { state ->
            if (personId in state.activePersonIds) {
                state.copy(selectedPersonId = personId)
            } else {
                val updatedActive = when (state.groupMode) {
                    GroupMode.TWO_PERSON -> {
                        val first = state.activePersonIds.firstOrNull() ?: "me"
                        if (first == personId) listOf(personId) else listOf(first, personId)
                    }
                    GroupMode.MULTI_PERSON -> state.activePersonIds + personId
                }
                state.updatePayerFor(state.copy(
                    activePersonIds = updatedActive,
                    selectedPersonId = personId
                )).recalculated()
            }
        }
    }

    fun removePersonFromActiveGroup(personId: String) {
        _uiState.update { state ->
            if (state.activePersonIds.size <= 2) return@update state
            val updatedActive = state.activePersonIds.filterNot { it == personId }
            val updatedItems = state.items.map { item ->
                item.copy(
                    assignedPersonIds = item.assignedPersonIds - personId,
                    assigneeWeights = item.assigneeWeights - personId
                )
            }
            val newSelected = if (state.selectedPersonId == personId) {
                updatedActive.firstOrNull() ?: "me"
            } else {
                state.selectedPersonId
            }
            val newPayer = if (state.payerPersonId == personId) {
                updatedActive.firstOrNull() ?: "me"
            } else {
                state.payerPersonId
            }
            state.updatePayerFor(state.copy(
                activePersonIds = updatedActive,
                selectedPersonId = newSelected,
                payerPersonId = newPayer,
                paidPersonIds = state.paidPersonIds - personId,
                items = updatedItems
            )).recalculated()
        }
    }

    fun addFavoritePerson(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return

        _uiState.update { state ->
            val nextColor = PersonPalette.colors[state.favorites.size % PersonPalette.colors.size]
            val newPerson = Person(
                id = "p_${UUID.randomUUID().toString().take(8)}",
                name = trimmed,
                colorHex = nextColor,
                isFavorite = true
            )
            val updatedFavorites = state.favorites + newPerson

            val updatedActive = when (state.groupMode) {
                GroupMode.TWO_PERSON -> listOf(state.activePersonIds.firstOrNull() ?: "me", newPerson.id)
                GroupMode.MULTI_PERSON -> state.activePersonIds + newPerson.id
            }

            state.updatePayerFor(state.copy(
                favorites = updatedFavorites,
                activePersonIds = updatedActive,
                selectedPersonId = newPerson.id
            )).recalculated()
        }
        val favorites = _uiState.value.favorites
        persistPreferences { favoritesStore.saveFavorites(favorites) }
    }

    fun updateFavoritePerson(personId: String, newName: String, newColorHex: Long) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        _uiState.update { state ->
            val updated = state.favorites.map { p ->
                if (p.id == personId) p.copy(name = trimmed, colorHex = newColorHex) else p
            }
            state.copy(favorites = updated).recalculated()
        }
        val favorites = _uiState.value.favorites
        persistPreferences { favoritesStore.saveFavorites(favorites) }
    }

    fun deleteFavoritePerson(personId: String) {
        if (personId == "me") return
        _uiState.update { state ->
            if (state.favorites.size <= 2) return@update state
            val updatedFavorites = state.favorites.filterNot { it.id == personId }

            var updatedActive = state.activePersonIds.filterNot { it == personId }
            if (updatedActive.size < 2) {
                updatedActive = updatedFavorites.take(2).map { it.id }
            }
            val updatedItems = state.items.map { item ->
                item.copy(
                    assignedPersonIds = item.assignedPersonIds - personId,
                    assigneeWeights = item.assigneeWeights - personId
                )
            }
            val nextSelected = if (state.selectedPersonId in updatedActive) state.selectedPersonId else updatedActive.first()
            val nextPayer = if (state.payerPersonId in updatedActive) state.payerPersonId else updatedActive.first()

            state.updatePayerFor(state.copy(
                favorites = updatedFavorites,
                activePersonIds = updatedActive,
                selectedPersonId = nextSelected,
                payerPersonId = nextPayer,
                paidPersonIds = state.paidPersonIds - personId,
                items = updatedItems
            )).recalculated()
        }
        val favorites = _uiState.value.favorites
        persistPreferences { favoritesStore.saveFavorites(favorites) }
    }

    fun setMultiTapShareMode(enabled: Boolean) {
        _uiState.update { it.copy(multiTapShareMode = enabled) }
    }

    fun onItemTapped(itemId: String) {
        _uiState.update { state ->
            pushUndoSnapshot(state.items, "Tap item")
            val selectedId = state.selectedPersonId
            val updatedItems = state.items.map { item ->
                if (item.id != itemId) return@map item
                val nextAssignees = if (state.multiTapShareMode) {
                    if (selectedId in item.assignedPersonIds) {
                        item.assignedPersonIds - selectedId
                    } else {
                        item.assignedPersonIds + selectedId
                    }
                } else {
                    if (item.assignedPersonIds == setOf(selectedId)) {
                        emptySet()
                    } else {
                        setOf(selectedId)
                    }
                }
                val nextWeights = item.assigneeWeights.filterKeys { it in nextAssignees }
                item.copy(assignedPersonIds = nextAssignees, assigneeWeights = nextWeights)
            }
            state.copy(
                items = updatedItems,
                highlightedItemId = itemId,
                canUndo = true,
                lastUndoLabel = "Tap item"
            ).recalculated()
        }
    }

    fun shareItemWithEveryone(itemId: String) {
        _uiState.update { state ->
            pushUndoSnapshot(state.items, "Share all")
            val allActive = state.activePersonIds.toSet()
            val updatedItems = state.items.map { item ->
                if (item.id != itemId) return@map item
                val next = if (item.assignedPersonIds == allActive) emptySet() else allActive
                item.copy(assignedPersonIds = next, assigneeWeights = emptyMap())
            }
            state.copy(
                items = updatedItems,
                highlightedItemId = itemId,
                canUndo = true,
                lastUndoLabel = "Share all"
            ).recalculated()
        }
    }

    fun togglePersonOnItem(itemId: String, personId: String) {
        _uiState.update { state ->
            pushUndoSnapshot(state.items, "Edit split")
            val updatedItems = state.items.map { item ->
                if (item.id != itemId) return@map item
                val next = if (personId in item.assignedPersonIds) {
                    item.assignedPersonIds - personId
                } else {
                    item.assignedPersonIds + personId
                }
                val nextWeights = item.assigneeWeights.filterKeys { it in next }
                item.copy(assignedPersonIds = next, assigneeWeights = nextWeights)
            }
            state.copy(
                items = updatedItems,
                canUndo = true,
                lastUndoLabel = "Edit split"
            ).recalculated()
        }
    }

    fun removePersonFromItem(itemId: String, personId: String) {
        _uiState.update { state ->
            val target = state.items.find { it.id == itemId } ?: return@update state
            if (personId !in target.assignedPersonIds) return@update state
            pushUndoSnapshot(state.items, "Remove assignee")
            val updatedItems = state.items.map { item ->
                if (item.id != itemId) return@map item
                item.copy(
                    assignedPersonIds = item.assignedPersonIds - personId,
                    assigneeWeights = item.assigneeWeights - personId
                )
            }
            state.copy(
                items = updatedItems,
                canUndo = true,
                lastUndoLabel = "Remove assignee"
            ).recalculated()
        }
    }

    fun setItemAssigneeWeight(itemId: String, personId: String, weight: Int) {
        val safeWeight = weight.coerceIn(1, 10)
        _uiState.update { state ->
            pushUndoSnapshot(state.items, "Adjust weight")
            val updatedItems = state.items.map { item ->
                if (item.id != itemId) return@map item
                val nextAssignees = item.assignedPersonIds + personId
                val nextWeights = item.assigneeWeights + (personId to safeWeight)
                item.copy(assignedPersonIds = nextAssignees, assigneeWeights = nextWeights)
            }
            state.copy(
                items = updatedItems,
                canUndo = true,
                lastUndoLabel = "Adjust weight"
            ).recalculated()
        }
    }

    /**
     * Splits a multi-quantity item (e.g. "3x Craft IPA" $24.00) into N separate 1x items ($8.00 each)
     * with penny-exact distribution so individual drinks/plates can be assigned cleanly.
     */
    fun splitItemByQuantity(itemId: String) {
        _uiState.update { state ->
            val targetIndex = state.items.indexOfFirst { it.id == itemId }
            if (targetIndex < 0) return@update state
            val target = state.items[targetIndex]
            if (target.quantity <= 1) return@update state

            pushUndoSnapshot(state.items, "Split ${target.quantity}x ${target.name}")
            val unitPrices = SplitCalculator.splitEvenlyCents(target.priceCents, target.quantity)
            val expanded = unitPrices.mapIndexed { idx, unitPrice ->
                BillItem(
                    name = "${target.name} #${idx + 1}",
                    priceCents = unitPrice,
                    quantity = 1,
                    assignedPersonIds = emptySet(),
                    rawLine = target.rawLine,
                    normalizedTop = target.normalizedTop,
                    normalizedBottom = target.normalizedBottom
                )
            }
            val updated = buildList {
                addAll(state.items.subList(0, targetIndex))
                addAll(expanded)
                addAll(state.items.subList(targetIndex + 1, state.items.size))
            }
            state.copy(
                items = updated,
                canUndo = true,
                lastUndoLabel = "Split ${target.quantity}x ${target.name}"
            ).recalculated()
        }
    }

    fun addOrUpdateItem(existingId: String?, name: String, priceCents: Int, quantity: Int = 1) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || priceCents <= 0) return
        val safeQty = quantity.coerceIn(1, 20)

        _uiState.update { state ->
            pushUndoSnapshot(state.items, if (existingId == null) "Add item" else "Edit item")
            val updatedItems = if (existingId == null) {
                state.items + BillItem(name = cleanName, priceCents = priceCents, quantity = safeQty)
            } else {
                state.items.map { item ->
                    if (item.id == existingId) item.copy(name = cleanName, priceCents = priceCents, quantity = safeQty)
                    else item
                }
            }
            state.copy(
                items = updatedItems,
                canUndo = true,
                lastUndoLabel = if (existingId == null) "Add item" else "Edit item"
            ).recalculated()
        }
    }

    fun deleteItem(itemId: String) {
        _uiState.update { state ->
            pushUndoSnapshot(state.items, "Delete item")
            state.copy(
                items = state.items.filterNot { it.id == itemId },
                canUndo = true,
                lastUndoLabel = "Delete item"
            ).recalculated()
        }
    }

    fun assignAllUnassignedEvenly() {
        _uiState.update { state ->
            if (state.summary.unassignedItems.isEmpty()) return@update state
            pushUndoSnapshot(state.items, "Split rest evenly")
            val allActive = state.activePersonIds.toSet()
            val updatedItems = state.items.map { item ->
                if (item.assignedPersonIds.isEmpty()) item.copy(assignedPersonIds = allActive, assigneeWeights = emptyMap())
                else item
            }
            state.copy(
                items = updatedItems,
                canUndo = true,
                lastUndoLabel = "Split rest evenly"
            ).recalculated()
        }
    }

    fun setTaxCents(cents: Int) {
        _uiState.update { state ->
            state.copy(taxCents = cents.coerceAtLeast(0)).recalculated()
        }
    }

    fun setDiscountCents(cents: Int) {
        _uiState.update { state ->
            state.copy(discountCents = cents.coerceAtLeast(0)).recalculated()
        }
    }

    fun setTipPercent(percent: Float) {
        _uiState.update { state ->
            state.copy(tipPercent = percent.coerceIn(0f, SplitCalculator.MAX_TIP_PERCENT)).recalculated()
        }
    }

    fun setServiceChargeCents(cents: Int) {
        val safeCents = cents.coerceAtLeast(0)
        _uiState.update { state ->
            val hadService = state.serviceChargeCents > 0
            val nowHasService = safeCents > 0
            val adjustedTip = when {
                !hadService && nowHasService -> SplitCalculator.DEFAULT_TIP_WITH_SERVICE_CHARGE
                hadService && !nowHasService -> SplitCalculator.DEFAULT_TIP_WITHOUT_SERVICE_CHARGE
                else -> state.tipPercent
            }
            state.copy(
                serviceChargeCents = safeCents,
                serviceChargeDetected = nowHasService,
                tipPercent = adjustedTip
            ).recalculated()
        }
    }

    fun setTipSplitMode(mode: TipSplitMode) {
        _uiState.update { state ->
            state.copy(tipSplitMode = mode).recalculated()
        }
    }

    fun setPayerPerson(personId: String) {
        _uiState.update { state ->
            state.updatePayerFor(state.copy(payerPersonId = personId))
        }
    }

    fun togglePersonPaid(personId: String) {
        _uiState.update { state ->
            val next = if (personId in state.paidPersonIds) {
                state.paidPersonIds - personId
            } else {
                state.paidPersonIds + personId
            }
            state.copy(paidPersonIds = next)
        }
    }

    fun savePaymentInfo(info: PaymentInfo) {
        _uiState.update { it.copy(paymentInfo = settingsStore.normalizePaymentInfo(info)) }
        persistPreferences { settingsStore.savePaymentInfo(info) }
    }

    private fun persistPreferences(write: () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            preferencesMutex.completeLocalWrite(write)
        }
    }

    fun saveCurrentBillToHistory(onSaved: () -> Unit) {
        val state = _uiState.value
        if (state.items.isEmpty()) return
        val record = SavedBillRecord(
            id = state.currentBillId,
            title = state.billTitle.ifBlank { "Saved Bill" },
            savedAtMillis = System.currentTimeMillis(),
            currencySymbol = state.currencySymbol,
            grandTotalCents = state.summary.grandTotalCents,
            items = state.items,
            activePeople = state.activePeople,
            taxCents = state.taxCents,
            discountCents = state.discountCents,
            serviceChargeCents = state.serviceChargeCents,
            tipPercent = state.tipPercent,
            tipSplitMode = state.tipSplitMode,
            payerPersonId = state.payerPersonId,
            paidPersonIds = state.paidPersonIds
        )
        updateHistory({ historyStore.saveRecord(record) }, onSaved)
    }

    fun loadBillFromHistory(record: SavedBillRecord) {
        clearUndoHistory()
        _uiState.update { state ->
            val mergedFavorites = buildList {
                addAll(state.favorites)
                record.activePeople.forEach { savedPerson ->
                    if (none { it.id == savedPerson.id }) add(savedPerson)
                }
            }
            val activeIds = record.activePeople.map { it.id }.ifEmpty { state.activePersonIds }
            val mode = if (activeIds.size > 2) GroupMode.MULTI_PERSON else GroupMode.TWO_PERSON
            state.copy(
                currentBillId = record.id,
                billTitle = record.title,
                favorites = mergedFavorites,
                groupMode = mode,
                activePersonIds = activeIds,
                selectedPersonId = activeIds.firstOrNull() ?: "me",
                capturedPhoto = null,
                highlightedItemId = null,
                items = record.items,
                taxCents = record.taxCents,
                discountCents = record.discountCents,
                serviceChargeCents = record.serviceChargeCents,
                serviceChargeDetected = record.serviceChargeCents > 0,
                detectedReceiptTotalCents = null,
                tipPercent = record.tipPercent,
                tipSplitMode = record.tipSplitMode,
                currencySymbol = record.currencySymbol,
                payerPersonId = record.payerPersonId,
                paidPersonIds = record.paidPersonIds,
                canUndo = false,
                lastUndoLabel = null,
                scanMessage = "Loaded \"${record.title}\" from history."
            ).recalculated()
        }
    }

    fun deleteBillFromHistory(recordId: String) {
        updateHistory({ historyStore.deleteRecord(recordId) })
    }

    private fun updateHistory(write: () -> List<SavedBillRecord>, onComplete: () -> Unit = {}) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val updated = historyMutex.completeLocalWrite(write)
            ensureActive()
            _uiState.update { it.copy(billHistory = updated, isHistoryLoading = false) }
            onComplete()
        }
    }

    fun buildPersonPaymentRequestText(breakdown: PersonBreakdown): String {
        val state = _uiState.value
        val sym = state.currencySymbol
        val payer = state.payerPerson?.name ?: "Me"
        val amountFormatted = CurrencyFormat.formatCents(breakdown.totalOwedCents, sym)
        val info = state.paymentInfo

        return buildString {
            appendLine("Hi ${breakdown.person.name}! Your share for ${state.billTitle} is $amountFormatted (paid by $payer).")
            if (breakdown.assignedItems.isNotEmpty()) {
                val itemsList = breakdown.assignedItems.joinToString(", ") { share ->
                    when {
                        share.weight != 1 || share.totalWeight != share.splitCount ->
                            "${share.item.name} (${share.weight}/${share.totalWeight})"
                        share.splitCount > 1 -> "${share.item.name} (1/${share.splitCount})"
                        else -> share.item.name
                    }
                }
                appendLine("Items: $itemsList")
            }
            for ((provider, label) in listOf("venmo" to "Venmo", "paypal" to "PayPal", "cashapp" to "Cash App")) {
                PaymentLinks.build(provider, info, breakdown.totalOwedCents, state.billTitle)?.let {
                    appendLine("$label: $it")
                }
            }
            if (info.bankNote.isNotBlank()) {
                appendLine("Pay details: ${info.bankNote}")
            }
        }.trim()
    }

    fun buildPaymentUrl(provider: String, breakdown: PersonBreakdown): String? {
        val state = _uiState.value
        return PaymentLinks.build(provider, state.paymentInfo, breakdown.totalOwedCents, state.billTitle)
    }

    fun buildShareableSummaryText(): String {
        val state = _uiState.value
        val summary = state.summary
        val sym = state.currencySymbol
        val payer = state.payerPerson?.name
        return buildString {
            appendLine("BillSplit — ${state.billTitle}")
            if (!payer.isNullOrBlank()) {
                appendLine("Paid by: $payer")
            }
            appendLine("-------------------------")
            for (personRow in summary.personBreakdowns) {
                val paidTag = when {
                    personRow.person.id == state.payerPersonId -> " (Payer)"
                    personRow.person.id in state.paidPersonIds -> " [Paid ✓]"
                    else -> ""
                }
                appendLine("${personRow.person.name}: ${CurrencyFormat.formatCents(personRow.totalOwedCents, sym)}$paidTag")
                if (personRow.assignedItems.isNotEmpty()) {
                    val itemNames = personRow.assignedItems.joinToString(", ") { share ->
                        when {
                            share.weight != 1 || share.totalWeight != share.splitCount ->
                                "${share.item.name} (${share.weight}/${share.totalWeight})"
                            share.splitCount > 1 -> "${share.item.name} (1/${share.splitCount})"
                            else -> share.item.name
                        }
                    }
                    appendLine("  Items: $itemNames")
                }
                if (personRow.discountShareCents > 0) {
                    appendLine("  Discount: -${CurrencyFormat.formatCents(personRow.discountShareCents, sym)}")
                }
                if (personRow.taxShareCents > 0) {
                    appendLine("  Tax: ${CurrencyFormat.formatCents(personRow.taxShareCents, sym)}")
                }
                if (personRow.serviceChargeShareCents > 0) {
                    appendLine("  Service charge: ${CurrencyFormat.formatCents(personRow.serviceChargeShareCents, sym)}")
                }
                if (personRow.tipShareCents > 0) {
                    appendLine("  Tip: ${CurrencyFormat.formatCents(personRow.tipShareCents, sym)}")
                }
            }
            appendLine("-------------------------")
            if (summary.unassignedItems.isNotEmpty()) {
                val names = summary.unassignedItems.joinToString(", ") { it.name }
                appendLine(
                    "Unassigned (${CurrencyFormat.formatCents(summary.unassignedSubtotalCents, sym)}): $names"
                )
                appendLine(
                    "Assigned: ${CurrencyFormat.formatCents(summary.totalAssignedOwedCents, sym)} / Remaining: ${CurrencyFormat.formatCents(summary.remainingOwedCents, sym)} / Full Bill: ${CurrencyFormat.formatCents(summary.grandTotalCents, sym)}"
                )
            } else {
                appendLine("Grand Total: ${CurrencyFormat.formatCents(summary.grandTotalCents, sym)}")
            }
            if (summary.discountCents > 0) {
                appendLine("(Includes -${CurrencyFormat.formatCents(summary.discountCents, sym)} discount)")
            }
            if (summary.serviceChargeCents > 0) {
                appendLine("(Includes ${CurrencyFormat.formatCents(summary.serviceChargeCents, sym)} service charge)")
            } else if (summary.additionalTipCents > 0) {
                appendLine("(Includes ${summary.tipPercent.toInt()}% tip: ${CurrencyFormat.formatCents(summary.additionalTipCents, sym)})")
            }
            if (state.paymentInfo.hasAny) {
                appendLine("-------------------------")
                if (state.paymentInfo.venmoHandle.isNotBlank()) appendLine("Venmo: @${state.paymentInfo.venmoHandle}")
                if (state.paymentInfo.paypalHandle.isNotBlank()) appendLine("PayPal: paypal.me/${state.paymentInfo.paypalHandle}")
                if (state.paymentInfo.cashAppHandle.isNotBlank()) appendLine("Cash App: \$${state.paymentInfo.cashAppHandle}")
                if (state.paymentInfo.bankNote.isNotBlank()) appendLine("Pay info: ${state.paymentInfo.bankNote}")
            }
        }
    }

    companion object {
        private val historyMutex = Mutex()
        private val preferencesMutex = Mutex()
        private const val MAX_UNDO_STEPS = 20
    }
}

private fun BillUiState.withGroupMode(mode: GroupMode): BillUiState {
    val newActive = when (mode) {
        GroupMode.TWO_PERSON -> {
            val kept = activePersonIds.take(2)
            if (kept.size == 2) kept else favorites.take(2).map { it.id }
        }
        GroupMode.MULTI_PERSON -> {
            if (activePersonIds.size >= 3) activePersonIds else favorites.take(4).map { it.id }
        }
    }
    val selected = if (selectedPersonId in newActive) selectedPersonId else newActive.firstOrNull() ?: selectedPersonId
    val payer = if (payerPersonId in newActive) payerPersonId else newActive.firstOrNull() ?: payerPersonId
    return updatePayerFor(copy(
        groupMode = mode,
        activePersonIds = newActive,
        selectedPersonId = selected,
        payerPersonId = payer
    ))
}

internal fun BillUiState.withParsedReceipt(
    parsed: ParsedReceipt,
    previewBitmap: Bitmap?,
    fallbackTitle: String,
    groupMode: GroupMode? = null
): BillUiState {
    val serviceCents = parsed.detectedServiceChargeCents ?: 0
    val discountCents = parsed.detectedDiscountCents ?: 0
    val hasService = serviceCents > 0
    val defaultTip = SplitCalculator.defaultTipPercent(hasService)
    val symbol = parsed.detectedCurrencySymbol ?: currencySymbol
    val message = when {
        parsed.items.isEmpty() ->
            "No line items detected automatically — tap + Add Item below to enter items."
        hasService && discountCents > 0 ->
            "Found ${parsed.items.size} items, ${CurrencyFormat.formatCents(discountCents, symbol)} discount & ${CurrencyFormat.formatCents(serviceCents, symbol)} service charge."
        hasService ->
            "Found ${parsed.items.size} items & a ${CurrencyFormat.formatCents(serviceCents, symbol)} service charge (extra tip set to 0%)."
        discountCents > 0 ->
            "Found ${parsed.items.size} items & a ${CurrencyFormat.formatCents(discountCents, symbol)} discount (defaulted to 10% tip)."
        else ->
            "Found ${parsed.items.size} items. No service charge detected — defaulted to 10% tip."
    }
    val state = if (groupMode == null) this else withGroupMode(groupMode)
    return state.copy(
        currentBillId = UUID.randomUUID().toString(),
        billTitle = parsed.detectedMerchantName ?: fallbackTitle,
        capturedPhoto = previewBitmap,
        highlightedItemId = null,
        items = parsed.items,
        taxCents = parsed.detectedTaxCents ?: 0,
        discountCents = discountCents,
        serviceChargeCents = serviceCents,
        serviceChargeDetected = hasService,
        detectedServiceChargePercent = parsed.detectedServiceChargePercent,
        detectedReceiptTotalCents = parsed.detectedTotalCents,
        tipPercent = defaultTip,
        currencySymbol = symbol,
        paidPersonIds = emptySet(),
        canUndo = false,
        lastUndoLabel = null,
        isScanning = false,
        scanMessage = message,
        rawOcrText = parsed.rawText
    ).recalculated()
}

private fun BillUiState.recalculated(): BillUiState {
    val computed = SplitCalculator.calculate(
        items = items,
        activePeople = activePeople,
        taxCents = taxCents,
        discountCents = discountCents,
        serviceChargeCents = serviceChargeCents,
        tipPercent = tipPercent,
        tipSplitMode = tipSplitMode
    )
    return copy(summary = computed)
}
