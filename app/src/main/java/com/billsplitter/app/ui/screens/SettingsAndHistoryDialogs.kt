package com.billsplitter.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.billsplitter.app.data.searchBills
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.model.PaymentInfo
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.PersonPalette
import com.billsplitter.app.model.SavedBillRecord
import com.billsplitter.app.model.SupportedCurrencies
import com.billsplitter.app.model.ThemeMode
import com.billsplitter.app.ui.BillUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Unified Settings, Currency, Theme, Payment Handles, and Manage Friends dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    uiState: BillUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetCurrencySymbol: (String) -> Unit,
    onUpdateFavorite: (personId: String, name: String, colorHex: Long) -> Unit,
    onDeleteFavorite: (personId: String) -> Unit,
    onSavePaymentInfo: (PaymentInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var editingPerson by remember { mutableStateOf<Person?>(null) }
    var venmo by remember(uiState.paymentInfo) { mutableStateOf(uiState.paymentInfo.venmoHandle) }
    var paypal by remember(uiState.paymentInfo) { mutableStateOf(uiState.paymentInfo.paypalHandle) }
    var cashApp by remember(uiState.paymentInfo) { mutableStateOf(uiState.paymentInfo.cashAppHandle) }
    var bankNote by remember(uiState.paymentInfo) { mutableStateOf(uiState.paymentInfo.bankNote) }

    AlertDialog(
        onDismissRequest = {
            onSavePaymentInfo(PaymentInfo(venmo, paypal, cashApp, bankNote))
            onDismiss()
        },
        title = { Text("Settings & Friends", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Theme (Auto / Light / Dark AMOLED)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = uiState.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                            ) {
                                Text(mode.label, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                // 2. Currency Picker
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Currency",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SupportedCurrencies.all.forEach { option ->
                            FilterChip(
                                selected = uiState.currencySymbol == option.symbol,
                                onClick = { onSetCurrencySymbol(option.symbol) },
                                label = { Text(option.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // 3. Payment Request Handles
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your Payment Handles",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Used for 1-tap payment requests on the Split screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = venmo,
                        onValueChange = { venmo = it },
                        label = { Text("Venmo username (without @)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = paypal,
                        onValueChange = { paypal = it },
                        label = { Text("PayPal.me handle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cashApp,
                        onValueChange = { cashApp = it },
                        label = { Text("Cash App \$Cashtag (without \$)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bankNote,
                        onValueChange = { bankNote = it },
                        label = { Text("Zelle / Monzo / Bank note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                // 4. Manage Saved Friends (Rename / Recolor / Delete)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Manage Friends (${uiState.favorites.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    uiState.favorites.forEach { person ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(person.colorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = person.name.firstOrNull()?.uppercase() ?: "?",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { editingPerson = person },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit ${person.name}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (person.id != "me" && uiState.favorites.size > 2) {
                                    IconButton(
                                        onClick = { onDeleteFavorite(person.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete ${person.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSavePaymentInfo(PaymentInfo(venmo, paypal, cashApp, bankNote))
                    onDismiss()
                }
            ) {
                Text("Done")
            }
        }
    )

    editingPerson?.let { person ->
        EditPersonDialog(
            person = person,
            onDismiss = { editingPerson = null },
            onSave = { name, colorHex ->
                onUpdateFavorite(person.id, name, colorHex)
                editingPerson = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditPersonDialog(
    person: Person,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var name by remember(person) { mutableStateOf(person.name) }
    var selectedColor by remember(person) { mutableStateOf(person.colorHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Friend", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Badge Color",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PersonPalette.colors.forEach { hex ->
                        val isSelected = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, selectedColor) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Saved Bill History dialog allowing users to revisit, check paid progress, reload, or delete past splits.
 */
@Composable
fun BillHistoryDialog(
    history: List<SavedBillRecord>,
    isLoading: Boolean,
    onLoadRecord: (SavedBillRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }
    var query by rememberSaveable { mutableStateOf("") }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val matches = remember(history, query) { history.searchBills(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Saved Bills (${history.size})", fontWeight = FontWeight.Bold) },
        text = {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else if (history.isEmpty()) {
                Text(
                    text = "No saved bills yet. Choose Save Bill on the Split screen to keep a copy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search saved bills") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (matches.isEmpty()) {
                        Text("No bills match your search.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                    items(matches, key = { it.id }) { record ->
                        val nonPayers = record.activePeople.filter { it.id != record.payerPersonId }
                        val paidCount = nonPayers.count { it.id in record.paidPersonIds }
                        val paidLabel = if (nonPayers.isEmpty()) {
                            "${record.items.size} items"
                        } else {
                            "$paidCount/${nonPayers.size} paid"
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onLoadRecord(record) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = record.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${dateFormatter.format(Date(record.savedAtMillis))} · ${record.activePeople.size} people · $paidLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = CurrencyFormat.formatCents(record.grandTotalCents, record.currencySymbol),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { deleteId = record.id }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete ${record.title}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
    history.firstOrNull { it.id == deleteId }?.let { record ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Delete saved bill?") },
            text = { Text("${record.title} will be removed from saved bills.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteId = null
                    onDeleteRecord(record.id)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Cancel") } }
        )
    }
}
