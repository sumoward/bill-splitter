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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.billsplitter.app.ui.BillUiState
import kotlin.math.roundToInt

/**
 * Interactive visual bill display:
 * - Toggle between 2-Person (default) and Multi-Person (3-4+)
 * - Pick from persistent favorites (Me, Brian, Lexi, Denise, etc.)
 * - Tap any item on the bill to assign it to the selected person, or share across the group
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssignItemsScreen(
    uiState: BillUiState,
    onSetGroupMode: (GroupMode) -> Unit,
    onPersonChipTapped: (String) -> Unit,
    onRemovePersonFromGroup: (String) -> Unit,
    onAddFavoritePerson: (String) -> Unit,
    onToggleMultiTapShare: () -> Unit,
    onItemTapped: (String) -> Unit,
    onShareItemWithEveryone: (String) -> Unit,
    onTogglePersonOnItem: (itemId: String, personId: String) -> Unit,
    onSaveItem: (existingId: String?, name: String, priceCents: Int) -> Unit,
    onDeleteItem: (String) -> Unit,
    onSplitUnassignedEvenly: () -> Unit,
    onLoadSample: (includeServiceCharge: Boolean) -> Unit,
    onGoToCamera: () -> Unit,
    onGoToSummary: () -> Unit
) {
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<BillItem?>(null) }
    var showNewItemDialog by remember { mutableStateOf(false) }
    var showPhotoPreview by remember { mutableStateOf(true) }

    val selectedPerson = uiState.selectedPerson
    val selectedColor = selectedPerson?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary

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

                        // Favorites chip strip
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(uiState.favorites, key = { it.id }) { person ->
                                val isActive = person.id in uiState.activePersonIds
                                val isSelected = person.id == uiState.selectedPersonId
                                val pColor = Color(person.colorHex)

                                FavoritePersonChip(
                                    person = person,
                                    color = pColor,
                                    isActive = isActive,
                                    isSelected = isSelected,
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
                                    modifier = Modifier.clickable { showAddPersonDialog = true }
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

                        Spacer(Modifier.height(10.dp))

                        // Active tap brush instruction + multi-tap share toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(selectedColor)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (uiState.multiTapShareMode) {
                                        "Tap items to share with ${selectedPerson?.name ?: "person"}"
                                    } else {
                                        "Tap items to assign to ${selectedPerson?.name ?: "person"}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            FilterChip(
                                selected = uiState.multiTapShareMode,
                                onClick = onToggleMultiTapShare,
                                label = {
                                    Text(
                                        text = if (uiState.multiTapShareMode) "Share Tap: ON" else "Share Tap",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                                )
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
                        onLoadSampleNoService = { onLoadSample(false) },
                        onLoadSampleWithService = { onLoadSample(true) },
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
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (uiState.summary.unassignedItems.isNotEmpty()) {
                                TextButton(onClick = onSplitUnassignedEvenly) {
                                    Text("Split Rest Evenly", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            TextButton(onClick = { showNewItemDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Add Item", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                items(uiState.items, key = { it.id }) { item ->
                    val assignees = uiState.activePeople.filter { it.id in item.assignedPersonIds }
                    VisualBillItemRow(
                        item = item,
                        assignees = assignees,
                        onTap = { onItemTapped(item.id) },
                        onShareAll = { onShareItemWithEveryone(item.id) },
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

        // Bottom live strip showing everyone's running total + button to slide to Split & Tip
        if (uiState.items.isNotEmpty()) {
            Surface(
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val unassignedCount = uiState.summary.unassignedItems.size
                        Text(
                            text = if (unassignedCount == 0) {
                                "All items assigned!"
                            } else {
                                "$unassignedCount item${if (unassignedCount == 1) "" else "s"} left to tap"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (unassignedCount == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Total: ${CurrencyFormat.formatCents(uiState.summary.grandTotalCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = onGoToSummary,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Tip & Split")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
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
    canRemove: Boolean,
    onTap: () -> Unit,
    onRemove: () -> Unit
) {
    val bgColor = when {
        isSelected -> color
        isActive -> color.copy(alpha = 0.14f)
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
            modifier = Modifier.padding(start = 10.dp, end = if (canRemove) 6.dp else 12.dp, top = 7.dp, bottom = 7.dp),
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
                text = person.name,
                color = textColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected || isActive) FontWeight.Bold else FontWeight.Medium
            )
            if (canRemove) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove ${person.name} from group",
                    tint = textColor.copy(alpha = 0.8f),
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
    onTap: () -> Unit,
    onShareAll: () -> Unit,
    onEdit: () -> Unit
) {
    val primaryColor = assignees.firstOrNull()?.let { Color(it.colorHex) }
    val cardBg = when {
        assignees.isEmpty() -> MaterialTheme.colorScheme.surface
        assignees.size == 1 -> primaryColor!!.copy(alpha = 0.11f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
    }
    val borderCol = when {
        assignees.isEmpty() -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        assignees.size == 1 -> primaryColor!!.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    }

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
            // Left color indicator strip
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(primaryColor ?: MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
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

                Spacer(Modifier.height(4.dp))

                if (assignees.isEmpty()) {
                    Text(
                        text = "Tap to assign",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        assignees.forEach { person ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(person.colorHex)
                            ) {
                                Text(
                                    text = person.name,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onShareAll)
                    ) {
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit item",
                            modifier = Modifier.size(15.dp),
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
    onLoadSampleNoService: () -> Unit,
    onLoadSampleWithService: () -> Unit,
    onAddManualItem: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No Bill Scanned Yet",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Snap a clear photo of your receipt or load a sample bill to try tapping and splitting right away.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onTakePhoto,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Take Photo of Bill")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLoadSampleNoService,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sample: Dinner (10% Default Tip)")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onLoadSampleWithService,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sample: 12.5% Service Charge Included")
            }
            Spacer(Modifier.height(8.dp))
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
                        text = "Assigned to (tap to share):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(activePeople, key = { it.id }) { person ->
                            val selected = person.id in item.assignedPersonIds
                            FilterChip(
                                selected = selected,
                                onClick = { onTogglePerson(person.id) },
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
