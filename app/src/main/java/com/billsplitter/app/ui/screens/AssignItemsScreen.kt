package com.billsplitter.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import kotlin.math.roundToInt

/**
 * Interactive visual bill display:
 * - Toggle between 2-Person (default) and Multi-Person (3-4+)
 * - Pick from persistent favorites (Me, Brian, Lexi, Denise, etc.) with live running subtotals
 * - Switch cleanly between Single Person tap and Multi-Split (2-way / 3-way) tap modes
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
    onSaveItem: (existingId: String?, name: String, priceCents: Int) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSplitUnassignedEvenly: () -> Unit,
    onLoadSample: (SampleBill) -> Unit,
    onGoToCamera: () -> Unit,
    onGoToSummary: () -> Unit
) {
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<BillItem?>(null) }
    var showNewItemDialog by remember { mutableStateOf(false) }
    var showPhotoPreview by remember { mutableStateOf(true) }
    var showDemoSwitcher by remember { mutableStateOf(false) }

    val selectedPerson = uiState.selectedPerson
    val selectedColor = selectedPerson?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val personSubtotalsById = remember(uiState.summary.personBreakdowns) {
        uiState.summary.personBreakdowns.associate { it.person.id to it.itemsSubtotalCents }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Group mode selector (2-Person default vs Multi-Person 3-4+)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Who's splitting?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            SingleChoiceSegmentedButtonRow {
                                SegmentedButton(
                                    selected = uiState.groupMode == GroupMode.TWO_PERSON,
                                    onClick = { onSetGroupMode(GroupMode.TWO_PERSON) },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    icon = { Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                ) {
                                    Text("2 People", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                                SegmentedButton(
                                    selected = uiState.groupMode == GroupMode.MULTI_PERSON,
                                    onClick = { onSetGroupMode(GroupMode.MULTI_PERSON) },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    icon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                ) {
                                    Text("3+ Group", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Favorites chip strip with live running subtotal for active diners
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(uiState.favorites, key = { it.id }) { person ->
                                val isActive = person.id in uiState.activePersonIds
                                val isSelected = person.id == uiState.selectedPersonId
                                val pColor = Color(person.colorHex)
                                val runningSubtotal = if (isActive) personSubtotalsById[person.id] ?: 0 else null

                                FavoritePersonChip(
                                    person = person,
                                    color = pColor,
                                    isActive = isActive,
                                    isSelected = isSelected,
                                    runningSubtotalCents = runningSubtotal,
                                    canRemove = uiState.groupMode == GroupMode.MULTI_PERSON &&
                                        isActive && uiState.activePersonIds.size > 2,
                                    onTap = { onPersonChipTapped(person.id) },
                                    onRemove = { onRemovePersonFromGroup(person.id) }
                                )
                            }

                            item {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showAddPersonDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = "Add person",
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Add",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Clear tap-behavior selector: Single Person vs Multi-Split (2-way / 3-way)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !uiState.multiTapShareMode,
                                onClick = { onSetMultiTapShareMode(false) },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text("Assign 1 Person", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            SegmentedButton(
                                selected = uiState.multiTapShareMode,
                                onClick = { onSetMultiTapShareMode(true) },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("Multi-Split (2–3+)", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(selectedColor)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (uiState.multiTapShareMode) {
                                    "Tap items to add or remove ${selectedPerson?.name ?: "person"} on shared dishes"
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

            // 2. Collapsible captured bill photo (crystal-clear reference while tapping items)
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
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Captured Bill Photo",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = if (showPhotoPreview) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle photo preview"
                                )
                            }
                            AnimatedVisibility(visible = showPhotoPreview) {
                                Image(
                                    bitmap = uiState.capturedPhoto.asImageBitmap(),
                                    contentDescription = "Captured receipt photo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF10151C))
                                )
                            }
                        }
                    }
                }
            }

            // 3. Scan status banner if present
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
                }

                items(uiState.items, key = { it.id }) { item ->
                    val assignees = uiState.activePeople.filter { it.id in item.assignedPersonIds }
                    val isAllShared = uiState.activePersonIds.isNotEmpty() &&
                        uiState.activePersonIds.all { it in item.assignedPersonIds }
                    VisualBillItemRow(
                        item = item,
                        assignees = assignees,
                        isAllShared = isAllShared,
                        onTap = { onItemTapped(item.id) },
                        onShareAll = { onShareItemWithEveryone(item.id) },
                        onRemoveAssignee = { personId -> onRemovePersonFromItem(item.id, personId) },
                        onEdit = { editingItem = item }
                    )
                }

                // Visual subtotal / service charge footer on the receipt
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
                            ReceiptMetaRow("Items Subtotal", CurrencyFormat.formatCents(uiState.summary.billItemsSubtotalCents))
                            if (uiState.taxCents > 0) {
                                ReceiptMetaRow("Tax", CurrencyFormat.formatCents(uiState.taxCents))
                            }
                            if (uiState.serviceChargeCents > 0) {
                                ReceiptMetaRow(
                                    label = "Service Charge (on bill)",
                                    value = CurrencyFormat.formatCents(uiState.serviceChargeCents),
                                    highlightColor = MaterialTheme.colorScheme.tertiary
                                )
                            } else {
                                ReceiptMetaRow(
                                    label = "Default Tip (${uiState.tipPercent.roundToInt()}%)",
                                    value = CurrencyFormat.formatCents(uiState.summary.additionalTipCents),
                                    highlightColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReceiptMetaRow(
                                label = "Grand Total",
                                value = CurrencyFormat.formatCents(uiState.summary.grandTotalCents),
                                bold = true
                            )
                        }
                    }
                }
            }
        }

        // Bottom live strip with progress bar, quick Split Rest action, and Tip & Split button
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
                                    "$unassignedCount unassigned (${CurrencyFormat.formatCents(uiState.summary.unassignedSubtotalCents)})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (unassignedCount == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Bill total: ${CurrencyFormat.formatCents(uiState.summary.grandTotalCents)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (unassignedCount > 0) {
                            FilledTonalButton(
                                onClick = onSplitUnassignedEvenly,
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
            onDismiss = { showNewItemDialog = false },
            onSave = { name, cents ->
                onSaveItem(null, name, cents)
                showNewItemDialog = false
            },
            onDelete = null,
            onTogglePerson = null
        )
    }

    editingItem?.let { current ->
        val latest = uiState.items.find { it.id == current.id } ?: current
        EditBillItemDialog(
            item = latest,
            activePeople = uiState.activePeople,
            onDismiss = { editingItem = null },
            onSave = { name, cents ->
                onSaveItem(latest.id, name, cents)
                editingItem = null
            },
            onDelete = {
                onDeleteItem(latest.id)
                editingItem = null
            },
            onTogglePerson = { personId -> onTogglePersonOnItem(latest.id, personId) }
        )
    }
}

@Composable
private fun FavoritePersonChip(
    person: Person,
    color: Color,
    isActive: Boolean,
    isSelected: Boolean,
    runningSubtotalCents: Int?,
    canRemove: Boolean,
    onTap: () -> Unit,
    onRemove: () -> Unit
) {
    val bgColor = when {
        isSelected -> color
        isActive -> color.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = when {
        isSelected -> Color.White
        isActive -> color
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        isSelected -> color
        isActive -> color.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        modifier = Modifier
            .border(1.5.dp, borderColor, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onTap)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = if (canRemove) 8.dp else 12.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) Color.White.copy(alpha = 0.25f) else color),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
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
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (runningSubtotalCents != null && runningSubtotalCents > 0) {
                    "${person.name} · ${CurrencyFormat.formatCents(runningSubtotalCents)}"
                } else {
                    person.name
                },
                color = textColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected || isActive) FontWeight.Bold else FontWeight.Medium
            )
            if (canRemove) {
                Spacer(Modifier.width(5.dp))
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
    isAllShared: Boolean,
    onTap: () -> Unit,
    onShareAll: () -> Unit,
    onRemoveAssignee: (String) -> Unit,
    onEdit: () -> Unit
) {
    val primaryColor = assignees.firstOrNull()?.let { Color(it.colorHex) }
    val cardBg = when {
        assignees.isEmpty() -> MaterialTheme.colorScheme.surface
        assignees.size == 1 -> primaryColor!!.copy(alpha = 0.10f)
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
            // Left status / person color indicator strip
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
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        assignees.forEach { person ->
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
                                        text = person.name,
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
                                text = "(split ${assignees.size} ways)",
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
                    text = CurrencyFormat.formatCents(item.priceCents),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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
                            color = if (isAllShared) Color.White else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit item or pick split people",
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
    onDismiss: () -> Unit,
    onSave: (name: String, priceCents: Int) -> Unit,
    onDelete: (() -> Unit)?,
    onTogglePerson: ((String) -> Unit)?
) {
    var name by remember(item?.id) { mutableStateOf(item?.name ?: "") }
    var priceText by remember(item?.id) {
        mutableStateOf(
            if (item != null) "%.2f".format(item.priceCents / 100.0) else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Add Bill Item" else "Edit Item & Split") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Price (e.g. 14.50)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (item != null && onTogglePerson != null) {
                    Text(
                        text = "Split between (tap any to toggle):",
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
                }
            }
        },
        confirmButton = {
            val parsedCents = ((priceText.replace(',', '.').toDoubleOrNull() ?: 0.0) * 100.0).roundToInt()
            Button(
                onClick = { onSave(name, parsedCents) },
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
