package com.billsplitter.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.GroupMode
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.SampleBill
import com.billsplitter.app.model.SampleReceipts
import com.billsplitter.app.ui.BillUiState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive visual bill display:
 * - Toggle between 2-Person and 3+ Group
 * - Favorites with live running subtotals
 * - Single-tap assign, Multi-Split, Split by Qty, weighted shares, tap-name-to-remove, Undo/Clear
 * - Interactive receipt photo preview with OCR line highlight & crop/re-scan
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssignItemsScreen(
    uiState: BillUiState,
    onSetGroupMode: (GroupMode) -> Unit,
    onPersonChipTapped: (String) -> Unit,
    onRemovePersonFromGroup: (String) -> Unit,
    onAddFavoritePerson: (String) -> Unit,
    onSetMultiTapShareMode: (Boolean) -> Unit,
    onItemTapped: (String) -> Unit,
    onShareItemWithEveryone: (String) -> Unit,
    onTogglePersonOnItem: (itemId: String, personId: String) -> Unit,
    onRemovePersonFromItem: (itemId: String, personId: String) -> Unit,
    onSetItemWeight: (itemId: String, personId: String, weight: Int) -> Unit,
    onSplitItemByQty: (String) -> Unit,
    onSaveItem: (existingId: String?, name: String, priceCents: Int, quantity: Int) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSplitUnassignedEvenly: () -> Unit,
    onUndo: () -> Unit,
    onClearAssignments: () -> Unit,
    onCropPhoto: (topFraction: Float, bottomFraction: Float, rescanWithOcr: Boolean) -> Unit,
    onLoadSample: (SampleBill) -> Unit,
    onGoToCamera: () -> Unit,
    onGoToSummary: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val sym = uiState.currencySymbol

    var showAddPersonDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<BillItem?>(null) }
    var showNewItemDialog by remember { mutableStateOf(false) }
    var showPhotoPreview by remember { mutableStateOf(true) }
    var showCropControls by remember { mutableStateOf(false) }
    var cropRange by remember { mutableStateOf(0.05f..0.95f) }
    var showDemoSwitcher by remember { mutableStateOf(false) }

    val selectedPerson = uiState.selectedPerson
    val selectedColor = selectedPerson?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val personSubtotalsById = remember(uiState.summary.personBreakdowns) {
        uiState.summary.personBreakdowns.associate { it.person.id to it.itemsSubtotalCents }
    }
    val highlightedItem = remember(uiState.highlightedItemId, uiState.items) {
        uiState.items.find { it.id == uiState.highlightedItemId }
    }
    val hasAnyAssigned = remember(uiState.items) {
        uiState.items.any { it.assignedPersonIds.isNotEmpty() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. People & Assignment Mode Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Who's splitting?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            SingleChoiceSegmentedButtonRow {
                                SegmentedButton(
                                    selected = uiState.groupMode == GroupMode.TWO_PERSON,
                                    onClick = { onSetGroupMode(GroupMode.TWO_PERSON) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    icon = {
                                        Icon(
                                            Icons.Rounded.Group,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                ) {
                                    Text("2 People", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                SegmentedButton(
                                    selected = uiState.groupMode == GroupMode.MULTI_PERSON,
                                    onClick = { onSetGroupMode(GroupMode.MULTI_PERSON) },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    icon = {
                                        Icon(
                                            Icons.Rounded.Groups,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                ) {
                                    Text("3+ Group", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        // Active people chips with live subtotals
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(uiState.activePeople, key = { it.id }) { person ->
                                val isSelected = person.id == uiState.selectedPersonId
                                val canRemove = uiState.groupMode == GroupMode.MULTI_PERSON && uiState.activePeople.size > 2
                                ActivePersonPill(
                                    person = person,
                                    subtotalCents = personSubtotalsById[person.id] ?: 0,
                                    currencySymbol = sym,
                                    selected = isSelected,
                                    canRemove = canRemove,
                                    onSelect = { onPersonChipTapped(person.id) },
                                    onRemove = { onRemovePersonFromGroup(person.id) }
                                )
                            }
                        }

                        // Inactive favorites quick-add / quick-swap row
                        val inactiveFavorites = uiState.favorites.filter { it.id !in uiState.activePersonIds }
                        if (inactiveFavorites.isNotEmpty() || uiState.favorites.size < 12) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                items(inactiveFavorites, key = { it.id }) { fav ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onPersonChipTapped(fav.id) },
                                        label = {
                                            Text(
                                                text = if (uiState.groupMode == GroupMode.TWO_PERSON) {
                                                    "Swap: ${fav.name}"
                                                } else {
                                                    "+ ${fav.name}"
                                                },
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(fav.colorHex))
                                            )
                                        }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = { showAddPersonDialog = true },
                                        label = { Text("New Person", style = MaterialTheme.typography.labelMedium) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }
                            }
                        }

                        // Explicit Single vs Multi-Split (2-3+) toggle
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !uiState.multiTapShareMode,
                                onClick = { onSetMultiTapShareMode(false) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) {
                                Text("Assign 1 Person", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            SegmentedButton(
                                selected = uiState.multiTapShareMode,
                                onClick = { onSetMultiTapShareMode(true) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) {
                                Text("Multi-Split (2–3+)", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(selectedColor)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (uiState.multiTapShareMode) {
                                    "Tap items to add/remove ${selectedPerson?.name ?: "person"} on shared dishes"
                                } else {
                                    "Tap items to assign exclusively to ${selectedPerson?.name ?: "person"}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. Interactive Captured Bill Photo (with OCR Line Highlighting & Crop/Re-scan)
            if (uiState.capturedPhoto != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showPhotoPreview = !showPhotoPreview }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (highlightedItem?.normalizedTop != null) {
                                        "Receipt Photo · Highlighting ${highlightedItem.name}"
                                    } else {
                                        "Captured Bill Photo"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = {
                                            showPhotoPreview = true
                                            showCropControls = !showCropControls
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (showCropControls) "Done" else "Crop", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Icon(
                                        imageVector = if (showPhotoPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = "Toggle photo preview"
                                    )
                                }
                            }
                            AnimatedVisibility(visible = showPhotoPreview) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(230.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF0F172A))
                                    ) {
                                        Image(
                                            bitmap = uiState.capturedPhoto.asImageBitmap(),
                                            contentDescription = "Captured receipt photo",
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        // Draw interactive OCR line highlight or crop band
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            if (showCropControls) {
                                                val topPx = size.height * cropRange.start
                                                val bottomPx = size.height * cropRange.endInclusive
                                                drawRect(
                                                    color = Color(0x99000000),
                                                    topLeft = Offset.Zero,
                                                    size = Size(size.width, topPx)
                                                )
                                                drawRect(
                                                    color = Color(0x99000000),
                                                    topLeft = Offset(0f, bottomPx),
                                                    size = Size(size.width, size.height - bottomPx)
                                                )
                                                drawLine(
                                                    color = Color(0xFF2DD4BF),
                                                    start = Offset(0f, topPx),
                                                    end = Offset(size.width, topPx),
                                                    strokeWidth = 4f
                                                )
                                                drawLine(
                                                    color = Color(0xFF2DD4BF),
                                                    start = Offset(0f, bottomPx),
                                                    end = Offset(size.width, bottomPx),
                                                    strokeWidth = 4f
                                                )
                                            } else {
                                                val top = highlightedItem?.normalizedTop
                                                val bottom = highlightedItem?.normalizedBottom
                                                if (top != null && bottom != null && bottom > top) {
                                                    val y1 = (size.height * top).coerceIn(0f, size.height)
                                                    val y2 = (size.height * bottom).coerceIn(y1 + 10f, size.height)
                                                    drawRect(
                                                        color = Color(0x552DD4BF),
                                                        topLeft = Offset(0f, y1),
                                                        size = Size(size.width, y2 - y1)
                                                    )
                                                    drawLine(
                                                        color = Color(0xFF2DD4BF),
                                                        start = Offset(0f, y1),
                                                        end = Offset(size.width, y1),
                                                        strokeWidth = 3f
                                                    )
                                                    drawLine(
                                                        color = Color(0xFF2DD4BF),
                                                        start = Offset(0f, y2),
                                                        end = Offset(size.width, y2),
                                                        strokeWidth = 3f
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (showCropControls) {
                                        Text(
                                            text = "Trim top/bottom receipt edges:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        RangeSlider(
                                            value = cropRange,
                                            onValueChange = { next ->
                                                if (next.endInclusive - next.start >= 0.15f) {
                                                    cropRange = next
                                                }
                                            },
                                            valueRange = 0f..1f
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilledTonalButton(
                                                onClick = {
                                                    onCropPhoto(cropRange.start, cropRange.endInclusive, false)
                                                    cropRange = 0.05f..0.95f
                                                    showCropControls = false
                                                },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("Crop View", maxLines = 1, softWrap = false)
                                            }
                                            Button(
                                                onClick = {
                                                    onCropPhoto(cropRange.start, cropRange.endInclusive, true)
                                                    cropRange = 0.05f..0.95f
                                                    showCropControls = false
                                                },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("Crop & Re-scan", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Scan status banner + Receipt Total Check warning
            if (uiState.scanMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (uiState.serviceChargeDetected) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = uiState.scanMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = if (uiState.serviceChargeDetected) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            val discrepancy = uiState.receiptTotalDiscrepancyCents
            if (discrepancy != null && uiState.detectedReceiptTotalCents != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Receipt printed total (${CurrencyFormat.formatCents(uiState.detectedReceiptTotalCents, sym)}) differs by ${CurrencyFormat.formatCents(abs(discrepancy), sym)}. Check items, tax, or discounts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 4. Empty state OR Visual Receipt Items Card
            if (uiState.items.isEmpty()) {
                item {
                    EmptyBillCard(
                        onTakePhoto = onGoToCamera,
                        onLoadSample = onLoadSample,
                        onAddManualItem = { showNewItemDialog = true }
                    )
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bill Items (${uiState.items.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    TextButton(
                                        onClick = { showDemoSwitcher = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Demos",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showDemoSwitcher,
                                        onDismissRequest = { showDemoSwitcher = false }
                                    ) {
                                        SampleReceipts.all.forEach { sample ->
                                            DropdownMenuItem(
                                                text = {
                                                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                                        Text(
                                                            text = sample.title,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = sample.subtitle,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    showDemoSwitcher = false
                                                    onLoadSample(sample)
                                                }
                                            )
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = { showNewItemDialog = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = "Add Item",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Compact Undo & Clear All Assignments bar when relevant
                        if (uiState.canUndo || hasAnyAssigned) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (uiState.canUndo) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onUndo()
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Undo",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                                if (hasAnyAssigned) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onClearAssignments()
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.RestartAlt,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Clear All",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                items(uiState.items, key = { it.id }) { item ->
                    val assignees = uiState.activePeople.filter { it.id in item.assignedPersonIds }
                    val isAllShared = uiState.activePersonIds.isNotEmpty() &&
                        uiState.activePersonIds.all { it in item.assignedPersonIds }
                    VisualBillItemRow(
                        item = item,
                        assignees = assignees,
                        currencySymbol = sym,
                        isAllShared = isAllShared,
                        onTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onItemTapped(item.id)
                        },
                        onShareAll = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onShareItemWithEveryone(item.id)
                        },
                        onRemoveAssignee = { personId ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRemovePersonFromItem(item.id, personId)
                        },
                        onSplitQty = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSplitItemByQty(item.id)
                        },
                        onEdit = { editingItem = item }
                    )
                }

                // Visual subtotal / discount / tax / service charge footer on the receipt
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ReceiptMetaRow("Items Subtotal", CurrencyFormat.formatCents(uiState.summary.billItemsSubtotalCents, sym))
                            if (uiState.summary.discountCents > 0) {
                                ReceiptMetaRow(
                                    label = "Discount",
                                    value = "-${CurrencyFormat.formatCents(uiState.summary.discountCents, sym)}",
                                    highlightColor = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (uiState.taxCents > 0) {
                                ReceiptMetaRow("Tax", CurrencyFormat.formatCents(uiState.taxCents, sym))
                            }
                            if (uiState.serviceChargeCents > 0) {
                                ReceiptMetaRow(
                                    label = "Service Charge (detected)",
                                    value = CurrencyFormat.formatCents(uiState.serviceChargeCents, sym),
                                    highlightColor = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (uiState.summary.additionalTipCents > 0) {
                                ReceiptMetaRow(
                                    label = "Tip (${uiState.tipPercent.toInt()}%)",
                                    value = CurrencyFormat.formatCents(uiState.summary.additionalTipCents, sym)
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReceiptMetaRow(
                                label = "Estimated Total",
                                value = CurrencyFormat.formatCents(uiState.summary.grandTotalCents, sym),
                                bold = true
                            )
                        }
                    }
                }
            }
        }

        // Bottom live strip with progress bar, quick Split Rest action, and Split button
        if (uiState.items.isNotEmpty()) {
            val totalCount = uiState.items.size
            val unassignedCount = uiState.summary.unassignedItems.size
            val assignedCount = (totalCount - unassignedCount).coerceAtLeast(0)
            val progress = if (totalCount > 0) assignedCount.toFloat() / totalCount.toFloat() else 0f

            Surface(
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = if (unassignedCount == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (unassignedCount == 0) {
                                    "All $totalCount items assigned"
                                } else {
                                    "$unassignedCount unassigned (${CurrencyFormat.formatCents(uiState.summary.unassignedSubtotalCents, sym)})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (unassignedCount == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Bill total: ${CurrencyFormat.formatCents(uiState.summary.grandTotalCents, sym)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (unassignedCount > 0) {
                            FilledTonalButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSplitUnassignedEvenly()
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text("Split Rest", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }

                        Button(
                            onClick = onGoToSummary,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text("Split", maxLines = 1, softWrap = false)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAddPersonDialog) {
        AddPersonDialog(
            onDismiss = { showAddPersonDialog = false },
            onAdd = { name ->
                onAddFavoritePerson(name)
                showAddPersonDialog = false
            }
        )
    }

    if (showNewItemDialog) {
        EditBillItemDialog(
            item = null,
            activePeople = uiState.activePeople,
            currencySymbol = sym,
            onDismiss = { showNewItemDialog = false },
            onSave = { name, priceCents, qty ->
                onSaveItem(null, name, priceCents, qty)
                showNewItemDialog = false
            },
            onDelete = null,
            onTogglePerson = null,
            onSetWeight = null
        )
    }

    editingItem?.let { current ->
        val latest = uiState.items.find { it.id == current.id } ?: current
        EditBillItemDialog(
            item = latest,
            activePeople = uiState.activePeople,
            currencySymbol = sym,
            onDismiss = { editingItem = null },
            onSave = { name, priceCents, qty ->
                onSaveItem(latest.id, name, priceCents, qty)
                editingItem = null
            },
            onDelete = {
                onDeleteItem(latest.id)
                editingItem = null
            },
            onTogglePerson = { personId ->
                onTogglePersonOnItem(latest.id, personId)
            },
            onSetWeight = { personId, weight ->
                onSetItemWeight(latest.id, personId, weight)
            }
        )
    }
}

@Composable
private fun ActivePersonPill(
    person: Person,
    subtotalCents: Int,
    currencySymbol: String,
    selected: Boolean,
    canRemove: Boolean,
    onSelect: () -> Unit,
    onRemove: () -> Unit
) {
    val accent = Color(person.colorHex)
    val bgColor = if (selected) accent else accent.copy(alpha = 0.14f)
    val textColor = if (selected) Color.White else accent

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        modifier = Modifier
            .border(
                width = if (selected) 0.dp else 1.5.dp,
                color = accent.copy(alpha = 0.6f),
                shape = RoundedCornerShape(50)
            )
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier.padding(
                start = 10.dp,
                end = if (canRemove) 8.dp else 12.dp,
                top = 7.dp,
                bottom = 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White.copy(alpha = 0.22f) else accent),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Text(
                        text = person.name.firstOrNull()?.uppercase() ?: "?",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = if (subtotalCents > 0) {
                    "${person.name} · ${CurrencyFormat.formatCents(subtotalCents, currencySymbol)}"
                } else {
                    person.name
                },
                color = textColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            if (canRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove ${person.name} from group",
                    tint = textColor.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onRemove)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualBillItemRow(
    item: BillItem,
    assignees: List<Person>,
    currencySymbol: String,
    isAllShared: Boolean,
    onTap: () -> Unit,
    onShareAll: () -> Unit,
    onRemoveAssignee: (String) -> Unit,
    onSplitQty: () -> Unit,
    onEdit: () -> Unit
) {
    val primaryColor = assignees.firstOrNull()?.let { Color(it.colorHex) }
    val cardBg = when {
        assignees.isEmpty() -> MaterialTheme.colorScheme.surface
        assignees.size == 1 -> primaryColor!!.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
    }
    val borderCol = when {
        assignees.isEmpty() -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
        assignees.size == 1 -> primaryColor!!.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    }
    val stripCol = primaryColor ?: MaterialTheme.colorScheme.error.copy(alpha = 0.55f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, borderCol, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onTap)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(stripCol)
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.quantity > 1) "${item.quantity}x ${item.name}" else item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(5.dp))

                if (assignees.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "Unassigned · tap to assign",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else {
                    val customWeighted = item.hasCustomWeights()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        assignees.forEach { person ->
                            val w = item.weightFor(person.id)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(person.colorHex),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onRemoveAssignee(person.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 9.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = if (customWeighted) "${person.name} ${w}x" else person.name,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove ${person.name} from ${item.name}",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        if (assignees.size > 1) {
                            Text(
                                text = if (customWeighted) "(weighted)" else "(split ${assignees.size} ways)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = CurrencyFormat.formatCents(item.priceCents, currencySymbol),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (item.quantity > 1) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onSplitQty)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.CallSplit,
                                    contentDescription = "Split ${item.quantity}x into individual lines",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${item.quantity}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isAllShared) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onShareAll)
                    ) {
                        Text(
                            text = if (isAllShared) "All ✓" else "All",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAllShared) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit item or set custom split weights",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyBillCard(
    onTakePhoto: () -> Unit,
    onLoadSample: (SampleBill) -> Unit,
    onAddManualItem: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No Bill Scanned Yet",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Snap a clear photo of your receipt or load a demo bill to try tapping and splitting right away.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onTakePhoto,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Take Photo of Bill")
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Try a Demo Bill (${SampleReceipts.all.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SampleReceipts.all.forEach { sample ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onLoadSample(sample) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sample.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sample.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onAddManualItem) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add Items Manually")
            }
        }
    }
}

@Composable
private fun ReceiptMetaRow(
    label: String,
    value: String,
    bold: Boolean = false,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AddPersonDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Favorite Person") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name (e.g. Alex, Chris)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Save Favorite")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditBillItemDialog(
    item: BillItem?,
    activePeople: List<Person>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (name: String, priceCents: Int, quantity: Int) -> Unit,
    onDelete: (() -> Unit)?,
    onTogglePerson: ((String) -> Unit)?,
    onSetWeight: ((personId: String, weight: Int) -> Unit)?
) {
    var name by remember(item?.id) { mutableStateOf(item?.name ?: "") }
    var priceText by remember(item?.id) {
        mutableStateOf(
            if (item != null) "%.2f".format(item.priceCents / 100.0) else ""
        )
    }
    var qtyText by remember(item?.id) { mutableStateOf((item?.quantity ?: 1).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Add Bill Item" else "Edit Item & Custom Split") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Total ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Qty") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (item != null && onTogglePerson != null) {
                    Text(
                        text = "Split between (tap to toggle):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        activePeople.forEach { person ->
                            val selected = person.id in item.assignedPersonIds
                            val pColor = Color(person.colorHex)
                            FilterChip(
                                selected = selected,
                                onClick = { onTogglePerson(person.id) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(pColor)
                                    )
                                },
                                label = { Text(person.name) }
                            )
                        }
                    }

                    // Uneven share weights (e.g. 2:1 for shared wine or platters)
                    val assignedList = activePeople.filter { it.id in item.assignedPersonIds }
                    if (assignedList.size >= 2 && onSetWeight != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Share weights (e.g. 2x vs 1x):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        val totalWeight = assignedList.sumOf { item.weightFor(it.id) }.coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            assignedList.forEach { person ->
                                val w = item.weightFor(person.id)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(person.colorHex))
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${person.name} ($w/$totalWeight)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { if (w > 1) onSetWeight(person.id, w - 1) },
                                            enabled = w > 1,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease share", modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = "${w}x",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = { if (w < 10) onSetWeight(person.id, w + 1) },
                                            enabled = w < 10,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase share", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val parsedCents = ((priceText.replace(',', '.').toDoubleOrNull() ?: 0.0) * 100.0).roundToInt()
            val parsedQty = (qtyText.toIntOrNull() ?: 1).coerceIn(1, 20)
            Button(
                onClick = { onSave(name, parsedCents, parsedQty) },
                enabled = name.trim().isNotEmpty() && parsedCents > 0
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
