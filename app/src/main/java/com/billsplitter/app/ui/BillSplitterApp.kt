package com.billsplitter.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.CurrencyFormat
import com.billsplitter.app.ui.screens.AssignItemsScreen
import com.billsplitter.app.ui.screens.BillHistoryDialog
import com.billsplitter.app.ui.screens.CameraCaptureScreen
import com.billsplitter.app.ui.screens.SettingsDialog
import com.billsplitter.app.ui.screens.SplitSummaryScreen
import kotlinx.coroutines.launch

/**
 * Root app shell with smooth left/right swipe navigation across the 3 stages:
 * 0. Snap Bill (clear full-screen camera + OCR)
 * 1. Assign Items (favorites + visual tap-to-assign bill)
 * 2. Split (tip slider, tax/discount, payer tracking, payment links, PNG & text share)
 */
@Composable
fun BillSplitterApp(
    viewModel: BillSplitterViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    var showUnassignedGuardDialog by remember { mutableStateOf(false) }
    var allowProceedWithUnassigned by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    fun slideTo(page: Int) {
        scope.launch { pagerState.animateScrollToPage(page) }
    }

    fun requestGoToSplit() {
        if (uiState.items.isNotEmpty() && uiState.summary.unassignedItems.isNotEmpty()) {
            showUnassignedGuardDialog = true
        } else {
            slideTo(2)
        }
    }

    // Intercept horizontal swipes into 3. Split when unassigned items remain
    LaunchedEffect(pagerState.settledPage, uiState.summary.unassignedItems.size) {
        if (pagerState.settledPage != 2) {
            allowProceedWithUnassigned = false
        } else if (
            uiState.items.isNotEmpty() &&
            uiState.summary.unassignedItems.isNotEmpty() &&
            !allowProceedWithUnassigned
        ) {
            showUnassignedGuardDialog = true
            pagerState.animateScrollToPage(1)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BillSplit",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val unassignedCount = uiState.summary.unassignedItems.size
                            val statusText = when {
                                uiState.items.isEmpty() -> "Snap or demo"
                                unassignedCount == 0 -> "All assigned"
                                else -> "$unassignedCount unassigned"
                            }
                            val statusBg = when {
                                uiState.items.isEmpty() -> MaterialTheme.colorScheme.surfaceVariant
                                unassignedCount == 0 -> MaterialTheme.colorScheme.tertiaryContainer
                                else -> MaterialTheme.colorScheme.errorContainer
                            }
                            val statusFg = when {
                                uiState.items.isEmpty() -> MaterialTheme.colorScheme.onSurfaceVariant
                                unassignedCount == 0 -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onErrorContainer
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = statusBg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = uiState.items.isNotEmpty()) { slideTo(1) }
                            ) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            IconButton(
                                onClick = { showHistoryDialog = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = "Saved bills history",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { showSettingsDialog = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Settings, theme, currency & friends",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StagePill(
                            title = "1. Snap",
                            icon = Icons.Rounded.CameraAlt,
                            selected = pagerState.currentPage == 0,
                            modifier = Modifier.weight(1f),
                            onClick = { slideTo(0) }
                        )
                        StagePill(
                            title = "2. Assign",
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            selected = pagerState.currentPage == 1,
                            modifier = Modifier.weight(1f),
                            onClick = { slideTo(1) }
                        )
                        StagePill(
                            title = "3. Split",
                            icon = Icons.Rounded.Calculate,
                            selected = pagerState.currentPage == 2,
                            modifier = Modifier.weight(1f),
                            onClick = { requestGoToSplit() }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (page) {
                0 -> CameraCaptureScreen(
                    isScanning = uiState.isScanning,
                    scanMessage = uiState.scanMessage,
                    onPhotoCaptured = { file ->
                        viewModel.scanCapturedFile(file) { slideTo(1) }
                    },
                    onGalleryPicked = { uri ->
                        viewModel.scanGalleryUri(uri) { slideTo(1) }
                    },
                    onLoadSample = { sample ->
                        viewModel.loadSampleBill(sample) { slideTo(1) }
                    },
                    onSkipToBill = { slideTo(1) }
                )

                1 -> AssignItemsScreen(
                    uiState = uiState,
                    onSetGroupMode = viewModel::setGroupMode,
                    onPersonChipTapped = viewModel::onPersonChipTapped,
                    onRemovePersonFromGroup = viewModel::removePersonFromActiveGroup,
                    onAddFavoritePerson = viewModel::addFavoritePerson,
                    onSetMultiTapShareMode = viewModel::setMultiTapShareMode,
                    onItemTapped = viewModel::onItemTapped,
                    onShareItemWithEveryone = viewModel::shareItemWithEveryone,
                    onTogglePersonOnItem = viewModel::togglePersonOnItem,
                    onRemovePersonFromItem = viewModel::removePersonFromItem,
                    onSetItemWeight = viewModel::setItemAssigneeWeight,
                    onSplitItemByQty = viewModel::splitItemByQuantity,
                    onSaveItem = viewModel::addOrUpdateItem,
                    onDeleteItem = viewModel::deleteItem,
                    onSplitUnassignedEvenly = viewModel::assignAllUnassignedEvenly,
                    onUndo = viewModel::undoLastChange,
                    onClearAssignments = viewModel::clearAllAssignments,
                    onCropPhoto = viewModel::cropCapturedPhoto,
                    onLoadSample = { sample ->
                        viewModel.loadSampleBill(sample) { }
                    },
                    onGoToCamera = { slideTo(0) },
                    onGoToSummary = { requestGoToSplit() }
                )

                else -> SplitSummaryScreen(
                    uiState = uiState,
                    onTipPercentChanged = viewModel::setTipPercent,
                    onTaxCentsChanged = viewModel::setTaxCents,
                    onDiscountCentsChanged = viewModel::setDiscountCents,
                    onServiceChargeCentsChanged = viewModel::setServiceChargeCents,
                    onTipSplitModeChanged = viewModel::setTipSplitMode,
                    onSplitUnassignedEvenly = viewModel::assignAllUnassignedEvenly,
                    onSetPayerPerson = viewModel::setPayerPerson,
                    onTogglePersonPaid = viewModel::togglePersonPaid,
                    onSaveBillToHistory = viewModel::saveCurrentBillToHistory,
                    onOpenSettings = { showSettingsDialog = true },
                    onGoToAssign = { slideTo(1) },
                    buildShareText = viewModel::buildShareableSummaryText,
                    buildPersonRequestText = viewModel::buildPersonPaymentRequestText,
                    buildPaymentUrl = viewModel::buildPaymentUrl
                )
            }
        }
    }

    if (showUnassignedGuardDialog && uiState.summary.unassignedItems.isNotEmpty()) {
        UnassignedItemsGuardDialog(
            unassignedItems = uiState.summary.unassignedItems,
            unassignedSubtotalCents = uiState.summary.unassignedSubtotalCents,
            currencySymbol = uiState.currencySymbol,
            activePeopleCount = uiState.activePeople.size,
            onDismiss = {
                showUnassignedGuardDialog = false
                if (pagerState.currentPage != 1) slideTo(1)
            },
            onSplitEvenlyAndContinue = {
                viewModel.assignAllUnassignedEvenly()
                showUnassignedGuardDialog = false
                slideTo(2)
            },
            onProceedAnyway = {
                allowProceedWithUnassigned = true
                showUnassignedGuardDialog = false
                slideTo(2)
            }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            uiState = uiState,
            onSetThemeMode = viewModel::setThemeMode,
            onSetCurrencySymbol = viewModel::setCurrencySymbol,
            onUpdateFavorite = viewModel::updateFavoritePerson,
            onDeleteFavorite = viewModel::deleteFavoritePerson,
            onSavePaymentInfo = viewModel::savePaymentInfo,
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showHistoryDialog) {
        BillHistoryDialog(
            history = uiState.billHistory,
            isLoading = uiState.isHistoryLoading,
            onLoadRecord = { record ->
                viewModel.loadBillFromHistory(record)
                showHistoryDialog = false
                slideTo(1)
            },
            onDeleteRecord = viewModel::deleteBillFromHistory,
            onDismiss = { showHistoryDialog = false }
        )
    }
}

@Composable
private fun UnassignedItemsGuardDialog(
    unassignedItems: List<BillItem>,
    unassignedSubtotalCents: Long,
    currencySymbol: String,
    activePeopleCount: Int,
    onDismiss: () -> Unit,
    onSplitEvenlyAndContinue: () -> Unit,
    onProceedAnyway: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "${unassignedItems.size} Unassigned Item${if (unassignedItems.size == 1) "" else "s"}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${CurrencyFormat.formatCents(unassignedSubtotalCents, currencySymbol)} hasn't been assigned to anyone yet. How would you like to handle it before splitting?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        unassignedItems.take(5).forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (item.quantity > 1) "${item.quantity}x ${item.name}" else item.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = CurrencyFormat.formatCents(item.priceCents, currencySymbol),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                        if (unassignedItems.size > 5) {
                            Text(
                                text = "+ ${unassignedItems.size - 5} more unassigned",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSplitEvenlyAndContinue,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Split Evenly ($activePeopleCount ways) & Continue",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Go Back & Assign")
                    }
                    TextButton(
                        onClick = onProceedAnyway,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Continue Without Assigning",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun StagePill(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
