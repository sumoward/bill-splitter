package com.billsplitter.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.billsplitter.app.data.PaymentLinks
import com.billsplitter.app.data.Settlement
import com.billsplitter.app.data.SummaryImageRenderer
import com.billsplitter.app.data.settlement
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.PaymentInfo
import com.billsplitter.app.model.PersonBreakdown
import com.billsplitter.app.model.TipSplitMode
import com.billsplitter.app.ui.BillUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tip slider, editable tax/discount/service charge, "Who Paid?" tracker,
 * one-tap payment requests, saved bill history, and branded PNG + text sharing.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SplitSummaryScreen(
    uiState: BillUiState,
    onTipPercentChanged: (Float) -> Unit,
    onTaxCentsChanged: (Int) -> Unit,
    onDiscountCentsChanged: (Int) -> Unit,
    onServiceChargeCentsChanged: (Int) -> Unit,
    onTipSplitModeChanged: (TipSplitMode) -> Unit,
    onSplitUnassignedEvenly: () -> Unit,
    onSetPayerPerson: (String) -> Unit,
    onTogglePersonPaid: (String) -> Unit,
    onSaveBillToHistory: (() -> Unit) -> Unit,
    onOpenSettings: () -> Unit,
    onGoToAssign: () -> Unit,
    buildShareText: () -> String,
    buildPersonRequestText: (PersonBreakdown) -> String,
    buildPaymentUrl: (provider: String, breakdown: PersonBreakdown) -> String?
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val sym = uiState.currencySymbol

    var showServiceChargeDialog by remember { mutableStateOf(false) }
    var showTaxDialog by remember { mutableStateOf(false) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var requestBreakdown by remember { mutableStateOf<PersonBreakdown?>(null) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var savedFeedback by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isSharingCard by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1800)
            copiedFeedback = false
        }
    }
    LaunchedEffect(savedFeedback) {
        if (savedFeedback) {
            delay(2000)
            savedFeedback = false
        }
    }

    val summary = uiState.summary
    val tipPresets = remember { listOf(0f, 10f, 12.5f, 15f, 20f) }
    val payer = uiState.payerPerson
    val settlement = remember(summary, payer?.id, uiState.paidPersonIds) {
        summary.settlement(payer?.id.orEmpty(), uiState.paidPersonIds)
    }
    val allUnassigned = uiState.items.isNotEmpty() && summary.unassignedItems.size == uiState.items.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (uiState.items.isNotEmpty()) {
            item(key = "settlement") {
                SettlementCard(settlement, sym, payer?.name)
            }
        } else {
            item(key = "empty-split") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Nothing to split yet", style = MaterialTheme.typography.titleLarge)
                        Text("Add items or load a receipt to start calculating shares.")
                        TextButton(onClick = onGoToAssign) { Text("Go to Assign") }
                    }
                }
            }
        }
        // 1. Explicit Unassigned Items Resolution Card (safety net if user bypassed guard)
        if (summary.unassignedItems.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (allUnassigned) {
                                        "No items assigned yet (${CurrencyFormat.formatCents(summary.unassignedSubtotalCents, sym)})"
                                    } else {
                                        "${summary.unassignedItems.size} unassigned item${if (summary.unassignedItems.size == 1) "" else "s"} (${CurrencyFormat.formatCents(summary.unassignedSubtotalCents, sym)})"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "Not included in anyone's total below yet. Split evenly or assign them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            summary.unassignedItems.take(4).forEach { unassigned ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "• ${unassigned.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = CurrencyFormat.formatCents(unassigned.priceCents, sym),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            if (summary.unassignedItems.size > 4) {
                                Text(
                                    text = "+ ${summary.unassignedItems.size - 4} more unassigned",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSplitUnassignedEvenly()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text("Split Evenly", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onGoToAssign,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text("Assign Items", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // Receipt total mismatch alert (if printed total != items + tax + service - discount)
        val discrepancy = uiState.receiptTotalDiscrepancyCents
        if (discrepancy != null && uiState.detectedReceiptTotalCents != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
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
                            text = "Printed receipt total (${CurrencyFormat.formatCents(uiState.detectedReceiptTotalCents, sym)}) differs by ${CurrencyFormat.formatCents(abs(discrepancy), sym)}. Edit Tax or Discount below to reconcile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Charges (Tax, Discount, Service Charge) & Tip Slider Card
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
                    // Quick editable Tax & Discount chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChargeActionChip(
                            label = if (uiState.taxCents > 0) {
                                "Tax ${CurrencyFormat.formatCents(uiState.taxCents, sym)}"
                            } else {
                                "+ Add Tax"
                            },
                            active = uiState.taxCents > 0,
                            activeBg = MaterialTheme.colorScheme.secondaryContainer,
                            activeFg = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { showTaxDialog = true }
                        )
                        ChargeActionChip(
                            label = if (uiState.discountCents > 0) {
                                "Discount -${CurrencyFormat.formatCents(uiState.discountCents, sym)}"
                            } else {
                                "+ Discount"
                            },
                            active = uiState.discountCents > 0,
                            activeBg = MaterialTheme.colorScheme.tertiaryContainer,
                            activeFg = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                            onClick = { showDiscountDialog = true }
                        )
                    }

                    // Service charge status row
                    val hasService = uiState.serviceChargeCents > 0
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (hasService) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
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
                                            "Service Charge: ${CurrencyFormat.formatCents(uiState.serviceChargeCents, sym)}"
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

                    // Tip Slider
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
                            text = "${formatTipPercent(uiState.tipPercent)}%  (${CurrencyFormat.formatCents(summary.additionalTipCents, sym)})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Slider(
                        value = uiState.tipPercent,
                        onValueChange = { raw ->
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
                                selected = abs(uiState.tipPercent - preset) < 0.1f,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTipPercentChanged(preset)
                                },
                                label = {
                                    Text(
                                        text = "${formatTipPercent(preset)}%",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }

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
                                Text("Evenly (${uiState.activePeople.size})", maxLines = 1, softWrap = false)
                            }
                            SegmentedButton(
                                selected = uiState.tipSplitMode == TipSplitMode.PROPORTIONAL_TO_ITEMS,
                                onClick = { onTipSplitModeChanged(TipSplitMode.PROPORTIONAL_TO_ITEMS) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) {
                                Text("By Item Share", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        // 3. "Who Paid?" Selector Card
        if (uiState.activePeople.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Who paid the bill?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.activePeople, key = { it.id }) { person ->
                                val isPayer = person.id == uiState.payerPersonId
                                FilterChip(
                                    selected = isPayer,
                                    onClick = { onSetPayerPerson(person.id) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(person.colorHex))
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isPayer) "${person.name} (Paid)" else person.name,
                                            fontWeight = if (isPayer) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Per-Person Totals Header with honest reconciliation
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        text = if (summary.unassignedItems.isEmpty()) {
                            "Total ${CurrencyFormat.formatCents(summary.grandTotalCents, sym)}"
                        } else {
                            "Bill ${CurrencyFormat.formatCents(summary.grandTotalCents, sym)}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (summary.unassignedItems.isNotEmpty()) {
                    Text(
                        text = "Assigned so far: ${CurrencyFormat.formatCents(summary.totalAssignedOwedCents, sym)} · Remaining unassigned: ${CurrencyFormat.formatCents(summary.remainingOwedCents, sym)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // 5. Per-Person Breakdown Cards (with Paid ✓ toggle & 1-Tap Request)
        items(summary.personBreakdowns, key = { it.person.id }) { breakdown ->
            val isPayer = breakdown.person.id == payer?.id
            val isPaid = breakdown.person.id in uiState.paidPersonIds
            PersonBreakdownCard(
                breakdown = breakdown,
                currencySymbol = sym,
                isPayer = isPayer,
                isPaid = isPaid,
                payerName = payer?.name,
                onTogglePaid = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTogglePersonPaid(breakdown.person.id)
                },
                onRequestPayment = { requestBreakdown = breakdown }
            )
        }

        // 6. Save to History + Share PNG Card + Copy + Share Text Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            isSaving = true
                            onSaveBillToHistory {
                                isSaving = false
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                savedFeedback = true
                            }
                        },
                        enabled = uiState.items.isNotEmpty() && !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = if (savedFeedback) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(when {
                            isSaving -> "Saving…"
                            savedFeedback -> "Saved ✓"
                            else -> "Save Bill"
                        }, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            isSharingCard = true
                            scope.launch {
                                try {
                                    val uri = SummaryImageRenderer.renderAndSavePngUri(
                                        context = context,
                                        title = uiState.billTitle,
                                        summary = summary,
                                        currencySymbol = sym,
                                        payerName = payer?.name,
                                        paidPersonIds = uiState.paidPersonIds
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "BillSplit — ${uiState.billTitle}")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Summary Card"))
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Could not share the summary card.", Toast.LENGTH_SHORT).show()
                                } finally {
                                    isSharingCard = false
                                }
                            }
                        },
                        enabled = uiState.items.isNotEmpty() && !isSharingCard,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSharingCard) "Preparing…" else "Share Card", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("BillSplit Summary", buildShareText()))
                            copiedFeedback = true
                        },
                        modifier = Modifier.height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Copy bill summary"
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (copiedFeedback) "Copied" else "Copy", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "BillSplit — ${uiState.billTitle}")
                                putExtra(Intent.EXTRA_TEXT, buildShareText())
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Bill Split"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share Totals", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showServiceChargeDialog) {
        AmountEditDialog(
            title = "Service Charge on Bill",
            description = "If a service charge is entered, extra tip automatically resets to 0%. Clear it to restore the default 10% tip.",
            fieldLabel = "Service charge ($sym)",
            currentCents = uiState.serviceChargeCents,
            percentPresets = null,
            baseSubtotalCents = summary.billItemsSubtotalCents,
            onDismiss = { showServiceChargeDialog = false },
            onSave = { newCents ->
                onServiceChargeCentsChanged(newCents)
                showServiceChargeDialog = false
            }
        )
    }

    if (showTaxDialog) {
        AmountEditDialog(
            title = "Sales Tax / VAT",
            description = "Tax is split proportionally based on each person's item subtotal.",
            fieldLabel = "Tax amount ($sym)",
            currentCents = uiState.taxCents,
            percentPresets = null,
            baseSubtotalCents = summary.billItemsSubtotalCents,
            onDismiss = { showTaxDialog = false },
            onSave = { newCents ->
                onTaxCentsChanged(newCents)
                showTaxDialog = false
            }
        )
    }

    if (showDiscountDialog) {
        AmountEditDialog(
            title = "Discount / Promo / Happy Hour",
            description = "Discounts are prorated fairly across everyone's items before tip.",
            fieldLabel = "Discount amount ($sym)",
            currentCents = uiState.discountCents,
            percentPresets = listOf(10, 15, 20, 25),
            baseSubtotalCents = summary.billItemsSubtotalCents,
            onDismiss = { showDiscountDialog = false },
            onSave = { newCents ->
                onDiscountCentsChanged(newCents)
                showDiscountDialog = false
            }
        )
    }

    requestBreakdown?.let { target ->
        PaymentRequestDialog(
            breakdown = target,
            currencySymbol = sym,
            paymentInfo = uiState.paymentInfo,
            onOpenLink = { provider ->
                val url = buildPaymentUrl(provider, target) ?: return@PaymentRequestDialog
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
            onShareRequestText = {
                val msg = buildPersonRequestText(target)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, msg)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Send Payment Request"))
                requestBreakdown = null
            },
            onConfigureHandles = {
                requestBreakdown = null
                onOpenSettings()
            },
            onDismiss = { requestBreakdown = null }
        )
    }
}

@Composable
private fun SettlementCard(settlement: Settlement, currencySymbol: String, payerName: String?) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Settlement", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (settlement.owingCount == 0) {
                Text("No reimbursements for the current assignments.", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    CurrencyFormat.formatCents(settlement.outstandingCents, currencySymbol),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (settlement.outstandingCents == 0L) "All assigned reimbursements marked paid"
                    else if (payerName != null) "Still owed to $payerName"
                    else "Still owed",
                    style = MaterialTheme.typography.bodyMedium
                )
                LinearProgressIndicator(
                    progress = { settlement.paidCount.toFloat() / settlement.owingCount },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "${settlement.paidCount} of ${settlement.owingCount} marked paid · " +
                        "${CurrencyFormat.formatCents(settlement.paidCents, currencySymbol)} in marked shares",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun ChargeActionChip(
    label: String,
    active: Boolean,
    activeBg: Color,
    activeFg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) activeBg else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (active) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonBreakdownCard(
    breakdown: PersonBreakdown,
    currencySymbol: String,
    isPayer: Boolean,
    isPaid: Boolean,
    payerName: String?,
    onTogglePaid: () -> Unit,
    onRequestPayment: () -> Unit
) {
    val accent = Color(breakdown.person.colorHex)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accent.copy(alpha = if (isPaid) 0.25f else 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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
                            text = when {
                                isPayer -> "Paid the bill · ${breakdown.assignedItems.size} item${if (breakdown.assignedItems.size == 1) "" else "s"}"
                                !payerName.isNullOrBlank() && breakdown.totalOwedCents > 0 ->
                                    "Owes $payerName · ${breakdown.assignedItems.size} item${if (breakdown.assignedItems.size == 1) "" else "s"}"
                                else -> "${breakdown.assignedItems.size} item${if (breakdown.assignedItems.size == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = CurrencyFormat.formatCents(breakdown.totalOwedCents, currencySymbol),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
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
                        val ratioLabel = when {
                            share.weight != 1 || share.totalWeight != share.splitCount ->
                                "${share.item.name} (${share.weight}/${share.totalWeight})"
                            share.splitCount > 1 -> "${share.item.name} (1/${share.splitCount})"
                            else -> share.item.name
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = ratioLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = CurrencyFormat.formatCents(share.shareCents, currencySymbol),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (breakdown.discountShareCents > 0 || breakdown.taxShareCents > 0 || breakdown.serviceChargeShareCents > 0 || breakdown.tipShareCents > 0) {
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (breakdown.discountShareCents > 0) {
                        MetaPill(
                            text = "Discount -${CurrencyFormat.formatCents(breakdown.discountShareCents, currencySymbol)}",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    if (breakdown.taxShareCents > 0) {
                        MetaPill(
                            text = "Tax ${CurrencyFormat.formatCents(breakdown.taxShareCents, currencySymbol)}",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (breakdown.serviceChargeShareCents > 0) {
                        MetaPill(
                            text = "Service ${CurrencyFormat.formatCents(breakdown.serviceChargeShareCents, currencySymbol)}",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    if (breakdown.tipShareCents > 0) {
                        MetaPill(
                            text = "Tip ${CurrencyFormat.formatCents(breakdown.tipShareCents, currencySymbol)}",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Paid tracker + 1-tap payment request row for non-payers
            if (!isPayer && breakdown.totalOwedCents > 0) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPaid) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onTogglePaid)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPaid) Icons.Rounded.CheckCircle else Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (isPaid) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isPaid) "Paid ✓" else "Mark Paid",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isPaid) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    if (!isPaid) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onRequestPayment)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Request",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmountEditDialog(
    title: String,
    description: String,
    fieldLabel: String,
    currentCents: Int,
    percentPresets: List<Int>?,
    baseSubtotalCents: Long,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember {
        mutableStateOf(if (currentCents > 0) CurrencyFormat.decimalCents(currentCents) else "")
    }
    val cents = remember(text) { if (text.isBlank()) 0 else CurrencyFormat.parseCents(text) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(fieldLabel) },
                    isError = cents == null,
                    supportingText = if (cents == null) {
                        { Text("Enter an amount from 0 to 21474836.47.") }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!percentPresets.isNullOrEmpty() && baseSubtotalCents > 0) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        percentPresets.forEach { pct ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val calc = baseSubtotalCents.toBigDecimal()
                                        .multiply(pct.toBigDecimal()).movePointLeft(2)
                                        .setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
                                    text = CurrencyFormat.decimalCents(calc)
                                },
                                label = { Text("$pct% off") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { cents?.let(onSave) }, enabled = cents != null) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row {
                if (currentCents > 0) {
                    OutlinedButton(onClick = { onSave(0) }) {
                        Text("Clear")
                    }
                    Spacer(Modifier.width(6.dp))
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun PaymentRequestDialog(
    breakdown: PersonBreakdown,
    currencySymbol: String,
    paymentInfo: PaymentInfo,
    onOpenLink: (provider: String) -> Unit,
    onShareRequestText: () -> Unit,
    onConfigureHandles: () -> Unit,
    onDismiss: () -> Unit
) {
    val amount = CurrencyFormat.formatCents(breakdown.totalOwedCents, currencySymbol)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request $amount from ${breakdown.person.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (paymentInfo.venmoHandle.isNotBlank()) {
                    Button(
                        onClick = { onOpenLink("venmo") },
                        enabled = PaymentLinks.acceptsHandle(paymentInfo.venmoHandle),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Open Venmo (@${paymentInfo.venmoHandle})")
                    }
                }
                if (paymentInfo.paypalHandle.isNotBlank()) {
                    Button(
                        onClick = { onOpenLink("paypal") },
                        enabled = PaymentLinks.acceptsHandle(paymentInfo.paypalHandle),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Open PayPal.me/${paymentInfo.paypalHandle}")
                    }
                }
                if (paymentInfo.cashAppHandle.isNotBlank()) {
                    Button(
                        onClick = { onOpenLink("cashapp") },
                        enabled = PaymentLinks.acceptsHandle(paymentInfo.cashAppHandle),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Open Cash App (\$${paymentInfo.cashAppHandle})")
                    }
                }

                FilledTonalButton(
                    onClick = onShareRequestText,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send Itemized Text Request")
                }

                val hasInvalidHandle = listOf(paymentInfo.venmoHandle, paymentInfo.paypalHandle, paymentInfo.cashAppHandle)
                    .any { it.isNotBlank() && !PaymentLinks.acceptsHandle(it) }
                if (!paymentInfo.hasAny || hasInvalidHandle) {
                    TextButton(
                        onClick = onConfigureHandles,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (hasInvalidHandle) "Fix payment handles in Settings" else "Add payment handles in Settings")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun formatTipPercent(value: Float): String {
    return if (value % 1f == 0f) value.roundToInt().toString() else "%.1f".format(value)
}
