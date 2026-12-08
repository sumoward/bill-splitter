package com.billsplitter.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.billsplitter.app.data.FavoritesStore
import com.billsplitter.app.data.ReceiptOcrScanner
import com.billsplitter.app.data.ReceiptParser
import com.billsplitter.app.data.SplitCalculator
import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.GroupMode
import com.billsplitter.app.model.ParsedReceipt
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.PersonPalette
import com.billsplitter.app.model.SampleReceipts
import com.billsplitter.app.model.SplitSummary
import com.billsplitter.app.model.TipSplitMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class BillUiState(
    val favorites: List<Person> = PersonPalette.defaultFavorites,
    val groupMode: GroupMode = GroupMode.TWO_PERSON,
    val activePersonIds: List<String> = listOf("me", "brian"),
    val selectedPersonId: String = "me",
    val multiTapShareMode: Boolean = false,
    val capturedPhoto: Bitmap? = null,
    val items: List<BillItem> = emptyList(),
    val taxCents: Int = 0,
    val serviceChargeCents: Int = 0,
    val serviceChargeDetected: Boolean = false,
    val detectedServiceChargePercent: Double? = null,
    val tipPercent: Float = SplitCalculator.DEFAULT_TIP_WITHOUT_SERVICE_CHARGE,
    val tipSplitMode: TipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE,
    val isScanning: Boolean = false,
    val scanMessage: String? = null,
    val rawOcrText: String = "",
    val summary: SplitSummary = SplitCalculator.calculate(emptyList(), emptyList())
) {
    val activePeople: List<Person>
        get() = activePersonIds.mapNotNull { id -> favorites.find { it.id == id } }

    val selectedPerson: Person?
        get() = favorites.find { it.id == selectedPersonId } ?: activePeople.firstOrNull()
}

class BillSplitterViewModel(application: Application) : AndroidViewModel(application) {

    private val favoritesStore = FavoritesStore(application)
    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<BillUiState> = _uiState.asStateFlow()

    private fun initialState(): BillUiState {
        val savedFavorites = favoritesStore.loadFavorites()
        val initialActive = savedFavorites.take(2).map { it.id }
        val base = BillUiState(
            favorites = savedFavorites,
            groupMode = GroupMode.TWO_PERSON,
            activePersonIds = initialActive,
            selectedPersonId = initialActive.firstOrNull() ?: "me"
        )
        return base.recalculated()
    }

    fun scanCapturedFile(file: File, onComplete: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanMessage = null) }
            runCatching {
                ReceiptOcrScanner.scanFromFile(file)
            }.onSuccess { result ->
                applyParsedReceipt(result.parsedReceipt, result.previewBitmap)
                onComplete()
            }.onFailure { err ->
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
            _uiState.update { it.copy(isScanning = true, scanMessage = null) }
            runCatching {
                ReceiptOcrScanner.scanFromUri(getApplication(), uri)
            }.onSuccess { result ->
                applyParsedReceipt(result.parsedReceipt, result.previewBitmap)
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

    fun loadSampleBill(sample: com.billsplitter.app.model.SampleBill, onComplete: () -> Unit) {
        val parsed = ReceiptParser.parseRawText(sample.rawText)
        setGroupMode(sample.suggestedGroupMode)
        applyParsedReceipt(parsed, previewBitmap = null)
        onComplete()
    }

    fun loadSampleReceipt(includeServiceCharge: Boolean, onComplete: () -> Unit) {
        val sample = if (includeServiceCharge) SampleReceipts.all[1] else SampleReceipts.all[0]
        loadSampleBill(sample, onComplete)
    }

    private fun applyParsedReceipt(parsed: ParsedReceipt, previewBitmap: Bitmap?) {
        val serviceCents = parsed.detectedServiceChargeCents ?: 0
        val hasService = serviceCents > 0
        val defaultTip = SplitCalculator.defaultTipPercent(hasService)

        val message = when {
            parsed.items.isEmpty() ->
                "No line items detected automatically — tap + Add Item below to enter items."
            hasService ->
                "Found ${parsed.items.size} items & a ${CurrencyFormat.formatCents(serviceCents)} service charge (extra tip set to 0%)."
            else ->
                "Found ${parsed.items.size} items. No service charge detected — defaulted to 10% tip."
        }

        _uiState.update { state ->
            state.copy(
                capturedPhoto = previewBitmap,
                items = parsed.items,
                taxCents = parsed.detectedTaxCents ?: 0,
                serviceChargeCents = serviceCents,
                serviceChargeDetected = hasService,
                detectedServiceChargePercent = parsed.detectedServiceChargePercent,
                tipPercent = defaultTip,
                isScanning = false,
                scanMessage = message,
                rawOcrText = parsed.rawText
            ).recalculated()
        }
    }

    fun setGroupMode(mode: GroupMode) {
        _uiState.update { state ->
            val newActive = when (mode) {
                GroupMode.TWO_PERSON -> {
                    val kept = state.activePersonIds.take(2)
                    if (kept.size == 2) kept
                    else state.favorites.take(2).map { it.id }
                }
                GroupMode.MULTI_PERSON -> {
                    if (state.activePersonIds.size >= 3) state.activePersonIds
                    else state.favorites.take(4).map { it.id }
                }
            }
            val selected = if (state.selectedPersonId in newActive) {
                state.selectedPersonId
            } else {
                newActive.firstOrNull() ?: state.selectedPersonId
            }
            state.copy(
                groupMode = mode,
                activePersonIds = newActive,
                selectedPersonId = selected
            ).recalculated()
        }
    }

    /**
     * Tapping a favorite chip:
     * - If already active in the group: selects them as the current assignment brush.
     * - If NOT active:
     *   - In TWO_PERSON mode: swaps the 2nd slot (keeping "Me"/first person) and selects them.
     *   - In MULTI_PERSON mode: adds them to the active group and selects them.
     */
    fun onPersonChipTapped(personId: String) {
        _uiState.update { state ->
            if (personId in state.activePersonIds) {
                state.copy(selectedPersonId = personId).recalculated()
            } else {
                val updatedActive = when (state.groupMode) {
                    GroupMode.TWO_PERSON -> {
                        val first = state.activePersonIds.firstOrNull() ?: "me"
                        if (first == personId) listOf(personId) else listOf(first, personId)
                    }
                    GroupMode.MULTI_PERSON -> state.activePersonIds + personId
                }
                state.copy(
                    activePersonIds = updatedActive,
                    selectedPersonId = personId
                ).recalculated()
            }
        }
    }

    fun removePersonFromActiveGroup(personId: String) {
        _uiState.update { state ->
            if (state.activePersonIds.size <= 2) return@update state
            val updatedActive = state.activePersonIds.filterNot { it == personId }
            val updatedItems = state.items.map { item ->
                item.copy(assignedPersonIds = item.assignedPersonIds - personId)
            }
            val newSelected = if (state.selectedPersonId == personId) {
                updatedActive.firstOrNull() ?: "me"
            } else {
                state.selectedPersonId
            }
            state.copy(
                activePersonIds = updatedActive,
                selectedPersonId = newSelected,
                items = updatedItems
            ).recalculated()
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
            favoritesStore.saveFavorites(updatedFavorites)

            val updatedActive = when (state.groupMode) {
                GroupMode.TWO_PERSON -> listOf(state.activePersonIds.firstOrNull() ?: "me", newPerson.id)
                GroupMode.MULTI_PERSON -> state.activePersonIds + newPerson.id
            }

            state.copy(
                favorites = updatedFavorites,
                activePersonIds = updatedActive,
                selectedPersonId = newPerson.id
            ).recalculated()
        }
    }

    fun toggleMultiTapShareMode() {
        _uiState.update { it.copy(multiTapShareMode = !it.multiTapShareMode) }
    }

    fun setMultiTapShareMode(enabled: Boolean) {
        _uiState.update { it.copy(multiTapShareMode = enabled) }
    }

    /**
     * Tapping an item on the visual bill:
     * - Standard mode: 1 tap assigns the item exclusively to the selected person (or unassigns if already theirs).
     * - Multi-share mode: toggles the selected person in/out so multiple people share the item.
     */
    fun onItemTapped(itemId: String) {
        _uiState.update { state ->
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
                item.copy(assignedPersonIds = nextAssignees)
            }
            state.copy(items = updatedItems).recalculated()
        }
    }

    fun shareItemWithEveryone(itemId: String) {
        _uiState.update { state ->
            val allActive = state.activePersonIds.toSet()
            val updatedItems = state.items.map { item ->
                if (item.id != itemId) return@map item
                val next = if (item.assignedPersonIds == allActive) emptySet() else allActive
                item.copy(assignedPersonIds = next)
            }
            state.copy(items = updatedItems).recalculated()
        }
    }

    fun togglePersonOnItem(itemId: String, personId: String) {
        _uiState.update { state ->
            val updatedItems = state.items.map { item ->
                if (item.id != itemId) return@map item
                val next = if (personId in item.assignedPersonIds) {
                    item.assignedPersonIds - personId
                } else {
                    item.assignedPersonIds + personId
                }
                item.copy(assignedPersonIds = next)
            }
            state.copy(items = updatedItems).recalculated()
        }
    }

    fun removePersonFromItem(itemId: String, personId: String) {
        _uiState.update { state ->
            val updatedItems = state.items.map { item ->
                if (item.id != itemId || personId !in item.assignedPersonIds) return@map item
                item.copy(assignedPersonIds = item.assignedPersonIds - personId)
            }
            state.copy(items = updatedItems).recalculated()
        }
    }

    fun addOrUpdateItem(existingId: String?, name: String, priceCents: Int) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || priceCents <= 0) return

        _uiState.update { state ->
            val updatedItems = if (existingId == null) {
                state.items + BillItem(name = cleanName, priceCents = priceCents)
            } else {
                state.items.map { item ->
                    if (item.id == existingId) item.copy(name = cleanName, priceCents = priceCents)
                    else item
                }
            }
            state.copy(items = updatedItems).recalculated()
        }
    }

    fun deleteItem(itemId: String) {
        _uiState.update { state ->
            state.copy(items = state.items.filterNot { it.id == itemId }).recalculated()
        }
    }

    fun assignAllUnassignedEvenly() {
        _uiState.update { state ->
            val allActive = state.activePersonIds.toSet()
            val updatedItems = state.items.map { item ->
                if (item.assignedPersonIds.isEmpty()) item.copy(assignedPersonIds = allActive)
                else item
            }
            state.copy(items = updatedItems).recalculated()
        }
    }

    fun setTipPercent(percent: Float) {
        _uiState.update { state ->
            state.copy(tipPercent = percent.coerceIn(0f, 30f)).recalculated()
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

    fun buildShareableSummaryText(): String {
        val state = _uiState.value
        val summary = state.summary
        return buildString {
            appendLine("BillSplit Summary")
            appendLine("-------------------------")
            for (personRow in summary.personBreakdowns) {
                appendLine("${personRow.person.name}: ${CurrencyFormat.formatCents(personRow.totalOwedCents)}")
                if (personRow.assignedItems.isNotEmpty()) {
                    val itemNames = personRow.assignedItems.joinToString(", ") { share ->
                        if (share.splitCount > 1) "${share.item.name} (1/${share.splitCount})" else share.item.name
                    }
                    appendLine("  Items: $itemNames")
                }
                if (personRow.serviceChargeShareCents > 0) {
                    appendLine("  Service charge share: ${CurrencyFormat.formatCents(personRow.serviceChargeShareCents)}")
                }
                if (personRow.tipShareCents > 0) {
                    appendLine("  Tip share: ${CurrencyFormat.formatCents(personRow.tipShareCents)}")
                }
            }
            appendLine("-------------------------")
            if (summary.unassignedItems.isNotEmpty()) {
                val names = summary.unassignedItems.joinToString(", ") { it.name }
                appendLine(
                    "Unassigned (${CurrencyFormat.formatCents(summary.unassignedSubtotalCents)}): $names"
                )
                appendLine(
                    "Assigned Total: ${CurrencyFormat.formatCents(summary.totalAssignedOwedCents)} / Full Bill: ${CurrencyFormat.formatCents(summary.grandTotalCents)}"
                )
            } else {
                appendLine("Grand Total: ${CurrencyFormat.formatCents(summary.grandTotalCents)}")
            }
            if (summary.serviceChargeCents > 0) {
                appendLine("(Includes ${CurrencyFormat.formatCents(summary.serviceChargeCents)} service charge)")
            } else if (summary.additionalTipCents > 0) {
                appendLine("(Includes ${summary.tipPercent.toInt()}% tip: ${CurrencyFormat.formatCents(summary.additionalTipCents)})")
            }
        }
    }

    private fun BillUiState.recalculated(): BillUiState {
        val computed = SplitCalculator.calculate(
            items = items,
            activePeople = activePeople,
            taxCents = taxCents,
            serviceChargeCents = serviceChargeCents,
            tipPercent = tipPercent,
            tipSplitMode = tipSplitMode
        )
        return copy(summary = computed)
    }
}
