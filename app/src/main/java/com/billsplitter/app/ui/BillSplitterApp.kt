package com.billsplitter.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.billsplitter.app.ui.screens.AssignItemsScreen
import com.billsplitter.app.ui.screens.CameraCaptureScreen
import com.billsplitter.app.ui.screens.SplitSummaryScreen
import kotlinx.coroutines.launch

/**
 * Root app shell with smooth left/right swipe navigation across the 3 prototype stages:
 * 0. Snap Bill (clear full-screen camera + OCR)
 * 1. Tap Items (favorites + visual tap-to-assign bill)
 * 2. Tip & Split (tip slider + service charge detection + what everyone owes)
 */
@Composable
fun BillSplitterApp(
    viewModel: BillSplitterViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val scope = rememberCoroutineScope()

    fun slideTo(page: Int) {
        scope.launch { pagerState.animateScrollToPage(page) }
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

                        val unassignedCount = uiState.summary.unassignedItems.size
                        val statusText = when {
                            uiState.items.isEmpty() -> "Snap or try demo"
                            unassignedCount == 0 -> "${uiState.items.size} items · All assigned"
                            else -> "$unassignedCount of ${uiState.items.size} unassigned"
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
                            color = statusBg
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = statusFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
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
                            onClick = { slideTo(2) }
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
                    onLoadSample = { includeService ->
                        viewModel.loadSampleReceipt(includeService) { slideTo(1) }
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
                    onSaveItem = viewModel::addOrUpdateItem,
                    onDeleteItem = viewModel::deleteItem,
                    onSplitUnassignedEvenly = viewModel::assignAllUnassignedEvenly,
                    onLoadSample = { includeService ->
                        viewModel.loadSampleReceipt(includeService) { }
                    },
                    onGoToCamera = { slideTo(0) },
                    onGoToSummary = { slideTo(2) }
                )

                else -> SplitSummaryScreen(
                    uiState = uiState,
                    onTipPercentChanged = viewModel::setTipPercent,
                    onServiceChargeCentsChanged = viewModel::setServiceChargeCents,
                    onTipSplitModeChanged = viewModel::setTipSplitMode,
                    onSplitUnassignedEvenly = viewModel::assignAllUnassignedEvenly,
                    onGoToAssign = { slideTo(1) },
                    buildShareText = viewModel::buildShareableSummaryText
                )
            }
        }
    }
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
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
