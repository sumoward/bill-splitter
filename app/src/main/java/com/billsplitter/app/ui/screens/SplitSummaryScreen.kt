package com.billsplitter.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.PersonBreakdown
import com.billsplitter.app.model.TipSplitMode
import com.billsplitter.app.ui.BillUiState
import kotlin.math.roundToInt

/**
 * Tip slider, service-charge detection banner, and colorful per-person breakdown of what everyone owes.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SplitSummaryScreen(
    uiState: BillUiState,
    onTipPercentChanged: (Float) -> Unit,
    onServiceChargeCentsChanged: (Int) -> Unit,
    onTipSplitModeChanged: (TipSplitMode) -> Unit,
    onSplitUnassignedEvenly: () -> Unit,
    buildShareText: () -> String
) {
    val context = LocalContext.current
    var showServiceChargeDialog by remember { mutableStateOf(false) }

    val summary = uiState.summary
    val tipPresets = listOf(0f, 10f, 12.5f, 15f, 20f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Unassigned warning card if anything was missed
        if (summary.unassignedItems.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFFFF3E0),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color(0xFFFFB74D), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = Color(0xFFE65100)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${summary.unassignedItems.size} unassigned item(s)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF5D2900)
                                )
                                Text(
                                    text = "${CurrencyFormat.formatCents(summary.unassignedSubtotalCents)} not yet assigned",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF7A3B00)
                                )
                            }
                        }
                        TextButton(onClick = onSplitUnassignedEvenly) {
                            Text("Split Evenly", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Smart Tip & Service Charge Card with Left/Right Slider
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Service charge status badge
                    val hasService = uiState.serviceChargeCents > 0
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (hasService) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (hasService) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (hasService) {
                                            "Service Charge on Bill: ${CurrencyFormat.formatCents(uiState.serviceChargeCents)}"
                                        } else {
                                            "No Service Charge on Bill"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (hasService) {
                                            "No additional tip added by default."
                                        } else {
                                            "Defaulted to 10% tip divided across everyone."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(onClick = { showServiceChargeDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (hasService) "Edit" else "Add")
                            }
                        }
                    }

                    // Left / Right Tip Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasService) "Extra Tip" else "Tip",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${formatTipPercent(uiState.tipPercent)}%  (${CurrencyFormat.formatCents(summary.additionalTipCents)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Slider(
                        value = uiState.tipPercent,
                        onValueChange = { raw ->
                            // Snap smoothly to 0.5% steps
                            val snapped = (raw * 2f).roundToInt() / 2f
                            onTipPercentChanged(snapped)
                        },
                        valueRange = 0f..30f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tipPresets.forEach { preset ->
                            FilterChip(
                                selected = kotlin.math.abs(uiState.tipPercent - preset) < 0.1f,
                                onClick = { onTipPercentChanged(preset) },
                                label = {
                                    Text(
                                        text = "${formatTipPercent(preset)}%",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }

                    // Tip division mode (Default: Even across everyone)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Divide tip & service charge",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = uiState.tipSplitMode == TipSplitMode.EVEN_ACROSS_EVERYONE,
                                onClick = { onTipSplitModeChanged(TipSplitMode.EVEN_ACROSS_EVERYONE) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) {
                                Text("Evenly (${uiState.activePeople.size})")
                            }
                            SegmentedButton(
                                selected = uiState.tipSplitMode == TipSplitMode.PROPORTIONAL_TO_ITEMS,
                                onClick = { onTipSplitModeChanged(TipSplitMode.PROPORTIONAL_TO_ITEMS) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) {
                                Text("By Item Share")
                            }
                        }
                    }
                }
            }
        }

        // 3. Per-Person Totals Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "What Everybody Owes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Total ${CurrencyFormat.formatCents(summary.grandTotalCents)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // 4. Colorful Per-Person Cards
        items(summary.personBreakdowns, key = { it.person.id }) { breakdown ->
            PersonBreakdownCard(breakdown = breakdown)
        }

        // 5. Share Totals Action
        item {
            Button(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Bill Split Summary")
                        putExtra(Intent.EXTRA_TEXT, buildShareText())
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Bill Split"))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share What Everyone Owes", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showServiceChargeDialog) {
        ServiceChargeDialog(
            currentCents = uiState.serviceChargeCents,
            onDismiss = { showServiceChargeDialog = false },
            onSave = { newCents ->
                onServiceChargeCentsChanged(newCents)
                showServiceChargeDialog = false
            }
        )
    }
}

@Composable
private fun PersonBreakdownCard(breakdown: PersonBreakdown) {
    val accent = Color(breakdown.person.colorHex)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = breakdown.person.name.firstOrNull()?.uppercase() ?: "?",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = breakdown.person.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${breakdown.assignedItems.size} item${if (breakdown.assignedItems.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = CurrencyFormat.formatCents(breakdown.totalOwedCents),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (breakdown.assignedItems.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                Spacer(Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    breakdown.assignedItems.forEach { share ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (share.splitCount > 1) {
                                    "${share.item.name} (1/${share.splitCount})"
                                } else {
                                    share.item.name
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = CurrencyFormat.formatCents(share.shareCents),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (breakdown.taxShareCents > 0) {
                    Text(
                        text = "Tax: ${CurrencyFormat.formatCents(breakdown.taxShareCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (breakdown.serviceChargeShareCents > 0) {
                    Text(
                        text = "Service: ${CurrencyFormat.formatCents(breakdown.serviceChargeShareCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (breakdown.tipShareCents > 0) {
                    Text(
                        text = "Tip: ${CurrencyFormat.formatCents(breakdown.tipShareCents)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceChargeDialog(
    currentCents: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember {
        mutableStateOf(if (currentCents > 0) "%.2f".format(currentCents / 100.0) else "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Service Charge on Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "If a service charge is entered, extra tip automatically resets to 0%. Clear it to restore the default 10% tip.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Service charge amount (e.g. 13.75)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val cents = ((text.replace(',', '.').toDoubleOrNull() ?: 0.0) * 100.0).roundToInt().coerceAtLeast(0)
            Button(onClick = { onSave(cents) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row {
                if (currentCents > 0) {
                    OutlinedButton(onClick = { onSave(0) }) {
                        Text("Remove")
                    }
                    Spacer(Modifier.width(6.dp))
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

private fun formatTipPercent(value: Float): String {
    return if (value % 1f == 0f) value.roundToInt().toString() else "%.1f".format(value)
}
