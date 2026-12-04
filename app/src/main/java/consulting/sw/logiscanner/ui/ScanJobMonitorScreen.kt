// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import consulting.sw.logiscanner.R
import consulting.sw.logiscanner.net.BulkyItemsModes
import consulting.sw.logiscanner.net.ParcelCheckStatusProjection
import consulting.sw.logiscanner.net.RegisterTypes
import consulting.sw.logiscanner.net.ScanJobLookupParcel
import consulting.sw.logiscanner.net.ScannedItemSources
import consulting.sw.logiscanner.net.ScanJobMonitorAreas
import consulting.sw.logiscanner.net.ScanJobMonitorBox
import consulting.sw.logiscanner.net.ScanJobMonitorParcel
import consulting.sw.logiscanner.net.ScanJobMonitorSnapshot
import consulting.sw.logiscanner.printer.ParcelSticker
import consulting.sw.logiscanner.printer.TajikistanExportSticker
import consulting.sw.logiscanner.repo.ScanJobMonitorScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun ScanJobMonitorPanel(
    snapshot: ScanJobMonitorSnapshot?,
    detailSnapshot: ScanJobMonitorSnapshot?,
    selectedScope: ScanJobMonitorScope,
    lastCode: String?,
    lastParcelCount: Int?,
    lastBoxCount: Int?,
    lastScanSource: Int?,
    lastItemNumbers: List<String>,
    lastExtData: String?,
    lastLookupBox: LookupBoxResult? = null,
    lastSelectedParcels: List<SelectedParcelScan> = emptyList(),
    lastExtId: String?,
    lastTajikistanExportSticker: TajikistanExportSticker?,
    tajikistanInvoiceJobId: Int?,
    lastScanTime: String?,
    loading: Boolean,
    detailLoading: Boolean,
    error: String?,
    autoFollow: Boolean,
    bulkyItemsMode: Int,
    kgtAutoPrintEnabled: Boolean,
    relabelingModeAvailable: Boolean,
    printerSelected: Boolean,
    printerLoading: Boolean,
    printerMessage: String?,
    printerError: String?,
    onPrintKgtSticker: (String) -> Unit,
    onPrintParcelSticker: (ParcelSticker) -> Unit,
    loadTajikistanInvoice: suspend (Int, Int) -> ByteArray,
    onPrintTajikistanInvoice: (Int, ByteArray) -> Unit,
    jumpNumber: String,
    jumpLoading: Boolean,
    highlightedParcelId: Int?,
    onOpenRegister: () -> Unit,
    onOpenBox: (ScanJobMonitorBox) -> Unit,
    onToggleAutoFollow: () -> Unit,
    onToggleBulkyItemsMode: () -> Unit,
    onKgtAutoPrintEnabledChange: (Boolean) -> Unit,
    onJumpNumberChange: (String) -> Unit,
    onJumpToNumber: () -> Unit,
    onJumpFieldFocusChanged: (Boolean) -> Unit = {},
    onPrintMonitorSticker: (Int, MonitorStickerTarget) -> Unit,
    lookupMonitor: LookupMonitorState = LookupMonitorState(),
    overviewArea: Int = ScanJobMonitorAreas.BOXES,
    lookupAvailable: Boolean = false,
    scanJobId: Int? = snapshot?.scanJobId,
    updateError: String? = null,
    onOpenLookupBox: (Int) -> Unit = {},
    onChangeLookupPage: (Int) -> Unit = {},
    onToggleMonitorView: () -> Unit = {},
    onRetryMonitor: () -> Unit = {}
) {
    val lookupMode = overviewArea == ScanJobMonitorAreas.LOOKUP
    val overview = if (lookupMode) lookupMonitor.snapshot else snapshot
    val lookupVisible = selectedScope.area == ScanJobMonitorAreas.LOOKUP
    val lookupListState = key(scanJobId) { rememberLazyListState() }
    val lookupPage = lookupMonitor.snapshot?.lookupPage
    var positionedPage by rememberSaveable(scanJobId) { mutableStateOf(lookupPage?.page) }
    var expandedLookupParcelId by rememberSaveable(scanJobId) { mutableStateOf<Int?>(null) }
    var positionedFocusSequence by rememberSaveable(scanJobId) { mutableStateOf<Int?>(null) }
    val lookupFocus = lookupMonitor.focus
    LaunchedEffect(lookupVisible, lookupPage?.page, lookupFocus) {
        if (!lookupVisible || lookupPage == null) return@LaunchedEffect
        if (lookupFocus == null) positionedFocusSequence = null
        val newFocus = lookupFocus?.takeUnless { it.sequence == positionedFocusSequence }
        val index = if (newFocus == null) -1 else lookupPage.items.indexOfFirst {
            it.parcel.parcelId == newFocus.parcelId
        }
        when {
            newFocus != null && index >= 0 -> {
                expandedLookupParcelId = null
                lookupListState.scrollToItem(index)
                positionedFocusSequence = newFocus.sequence
            }
            positionedPage != lookupPage.page -> {
                expandedLookupParcelId = null
                if (lookupPage.items.isNotEmpty()) lookupListState.scrollToItem(0)
            }
        }
        positionedPage = lookupPage.page
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(if (lookupMode) R.string.monitor_lookup_title else R.string.monitor_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                MonitorRelabelingControls(
                    isTajikistanInvoiceJob = tajikistanInvoiceJobId != null,
                    relabelingOn = bulkyItemsMode != BulkyItemsModes.OFF,
                    relabelingAvailable = relabelingModeAvailable,
                    kgtAutoPrintEnabled = kgtAutoPrintEnabled,
                    printerSelected = printerSelected,
                    onToggleRelabeling = onToggleBulkyItemsMode,
                    onKgtAutoPrintEnabledChange = onKgtAutoPrintEnabledChange
                )
                if (lookupAvailable) {
                    IconButton(onClick = onToggleMonitorView, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = if (lookupMode) Icons.AutoMirrored.Filled.Sort else Icons.Filled.FilterList,
                            contentDescription = stringResource(
                                if (lookupMode) R.string.monitor_title else R.string.monitor_lookup_title
                            ),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleAutoFollow,
                    modifier = Modifier
                        .width(36.dp)
                        .height(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = if (autoFollow) {
                            stringResource(R.string.monitor_auto_follow_disable)
                        } else {
                            stringResource(R.string.monitor_auto_follow_enable)
                        },
                        tint = if (autoFollow) {
                            AutoFollowOnIconColor
                        } else {
                            AutoFollowOffIconColor
                        },
                        modifier = Modifier
                            .width(18.dp)
                            .height(18.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = jumpNumber,
                    onValueChange = onJumpNumberChange,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = true,
                    enabled = !jumpLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(onSearch = { onJumpToNumber() }),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .onFocusChanged { onJumpFieldFocusChanged(it.isFocused) },
                    decorationBox = { innerTextField ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (jumpNumber.isBlank()) {
                                    Text(
                                        stringResource(R.string.monitor_jump_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    }
                )
                IconButton(
                    onClick = onJumpToNumber,
                    enabled = !jumpLoading && jumpNumber.isNotBlank(),
                    modifier = Modifier
                        .width(44.dp)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardDoubleArrowRight,
                        contentDescription = stringResource(R.string.monitor_jump_action),
                        tint = if (!jumpLoading && jumpNumber.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier
                            .width(20.dp)
                            .height(20.dp)
                    )
                }
            }
            if (jumpLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error)
            }
            if (updateError != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        updateError,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryMonitor, enabled = !loading && !detailLoading) {
                        Text(stringResource(R.string.monitor_retry))
                    }
                }
            }

            PrinterStatusMessages(loading = printerLoading, message = printerMessage, error = printerError)
            if (!lookupMode) {
                LocalScanResult(
                    lastCode = lastCode,
                    lastParcelCount = lastParcelCount,
                    lastBoxCount = lastBoxCount,
                    lastScanSource = lastScanSource,
                    lastItemNumbers = lastItemNumbers,
                    lastExtData = lastExtData,
                    lastLookupBox = lastLookupBox,
                    lastSelectedParcels = lastSelectedParcels,
                    lastExtId = lastExtId,
                    lastTajikistanExportSticker = lastTajikistanExportSticker,
                    lastScanTime = lastScanTime,
                    printerSelected = printerSelected,
                    printerLoading = printerLoading,
                    onPrintKgtSticker = onPrintKgtSticker,
                    snapshot = snapshot,
                    detailSnapshot = detailSnapshot,
                    onPrintMonitorSticker = onPrintMonitorSticker
                )
            }

            if (loading && overview == null && selectedScope.area == overviewArea) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    stringResource(R.string.monitor_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            if (overview != null && selectedScope.area == overviewArea) {
                MonitorBoxesStatistics(
                    total = overview.totalBoxes,
                    scanned = overview.boxesWithStickerScanned,
                    notScanned = overview.boxesWithStickerNotScanned
                )
                MonitorParcelsStatistics(
                    total = overview.totalParcels,
                    scanned = overview.parcelsWithStickerScanned,
                    notScanned = overview.parcelsWithStickerNotScanned,
                    restricted = overview.restrictedParcels,
                    lookupFoundCount = overview.lookupFoundCount,
                    lookupNotFoundCount = overview.lookupNotFoundCount
                )
                MonitorAttribute(
                    label = stringResource(R.string.monitor_not_in_register),
                    value = overview.scannedItemsNotInRegister.toString()
                )
                if (!lookupMode || overview.lookupNotFoundCount == null) {
                    overview.lookupRemainingCount?.let { remaining ->
                        MonitorAttribute(
                            label = stringResource(R.string.monitor_lookup_remaining),
                            value = remaining.toString()
                        )
                    }
                }
            }

            when (selectedScope.area) {
                ScanJobMonitorAreas.BOXES -> snapshot?.let { MonitorBoxesList(it, onOpenBox) }
                ScanJobMonitorAreas.LOOKUP -> overview?.let {
                    LookupMonitorParcels(
                        snapshot = it,
                        listState = lookupListState,
                        expandedParcelId = expandedLookupParcelId,
                        followFocus = lookupFocus,
                        printerSelected = printerSelected,
                        printerLoading = printerLoading,
                        tajikistanInvoiceJobId = tajikistanInvoiceJobId,
                        pageNavigationEnabled = !loading && !jumpLoading,
                        onExpandParcel = { id ->
                            expandedLookupParcelId = id.takeUnless { id == expandedLookupParcelId }
                        },
                        onPrintKgtSticker = onPrintKgtSticker,
                        onPrintParcelSticker = onPrintParcelSticker,
                        loadTajikistanInvoice = loadTajikistanInvoice,
                        onPrintTajikistanInvoice = onPrintTajikistanInvoice,
                        onPrintMonitorSticker = onPrintMonitorSticker,
                        onOpenBox = onOpenLookupBox,
                        onChangePage = onChangeLookupPage
                    )
                }
                else -> MonitorBoxDetail(
                    snapshot = detailSnapshot,
                    loading = detailLoading,
                    highlightedParcelId = highlightedParcelId,
                    printerSelected = printerSelected,
                    printerLoading = printerLoading,
                    onPrintKgtSticker = onPrintKgtSticker,
                    onPrintParcelSticker = onPrintParcelSticker,
                    tajikistanInvoiceJobId = tajikistanInvoiceJobId,
                    loadTajikistanInvoice = loadTajikistanInvoice,
                    onPrintTajikistanInvoice = onPrintTajikistanInvoice,
                    onOpenRegister = onOpenRegister,
                    onPrintMonitorSticker = onPrintMonitorSticker,
                    backToLookup = lookupMode
                )
            }
        }
    }
}

@Composable
private fun LookupMonitorParcels(
    snapshot: ScanJobMonitorSnapshot,
    listState: LazyListState,
    expandedParcelId: Int?,
    followFocus: LookupMonitorFocus?,
    printerSelected: Boolean,
    printerLoading: Boolean,
    tajikistanInvoiceJobId: Int?,
    pageNavigationEnabled: Boolean,
    onExpandParcel: (Int) -> Unit,
    onPrintKgtSticker: (String) -> Unit,
    onPrintParcelSticker: (ParcelSticker) -> Unit,
    loadTajikistanInvoice: suspend (Int, Int) -> ByteArray,
    onPrintTajikistanInvoice: (Int, ByteArray) -> Unit,
    onPrintMonitorSticker: (Int, MonitorStickerTarget) -> Unit,
    onOpenBox: (Int) -> Unit,
    onChangePage: (Int) -> Unit
) {
    val page = snapshot.lookupPage ?: return
    Text(
        stringResource(R.string.monitor_lookup_candidates),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
    if (page.items.isEmpty()) {
        Text(
            stringResource(R.string.monitor_lookup_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        val weightCorrection = monitorWeightCorrection(snapshot)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(page.items, key = { index, row -> parcelExpansionKey(row.parcel, index) }) { _, row ->
                val parcelId = row.parcel.parcelId
                val focus = followFocus?.takeIf { it.parcelId == parcelId }
                MonitorParcelRow(
                    parcel = row.parcel,
                    registerType = snapshot.registerType,
                    weightCorrection = weightCorrection,
                    expanded = parcelId != null && parcelId == expandedParcelId,
                    highlighted = focus != null,
                    printerSelected = printerSelected,
                    printerLoading = printerLoading,
                    onPrintKgtSticker = onPrintKgtSticker,
                    onPrintParcelSticker = onPrintParcelSticker,
                    tajikistanInvoiceJobId = tajikistanInvoiceJobId,
                    loadTajikistanInvoice = loadTajikistanInvoice,
                    onPrintTajikistanInvoice = onPrintTajikistanInvoice,
                    onPrintOzonSticker = { onPrintMonitorSticker(snapshot.scanJobId, it) },
                    onToggleExpanded = { parcelId?.let(onExpandParcel) },
                    lookupParcel = row,
                    lookupFocusSequence = focus?.sequence,
                    onOpenLookupBox = onOpenBox
                )
            }
        }
    }
    val pages = lookupMonitorPageCount(page.totalCount)
    if (pages > 1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = { onChangePage(page.page - 1) }, enabled = pageNavigationEnabled && page.page > 1) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.monitor_lookup_previous_page))
            }
            Text(stringResource(R.string.monitor_lookup_page, page.page, pages))
            IconButton(onClick = { onChangePage(page.page + 1) }, enabled = pageNavigationEnabled && page.page < pages) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, stringResource(R.string.monitor_lookup_next_page))
            }
        }
    }
}

@Composable
internal fun MonitorRelabelingControls(
    isTajikistanInvoiceJob: Boolean,
    relabelingOn: Boolean,
    relabelingAvailable: Boolean,
    kgtAutoPrintEnabled: Boolean,
    printerSelected: Boolean,
    onToggleRelabeling: () -> Unit,
    onKgtAutoPrintEnabledChange: (Boolean) -> Unit
) {
    if (!isTajikistanInvoiceJob) {
        IconButton(
            onClick = onToggleRelabeling,
            enabled = relabelingAvailable,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Inventory2,
                contentDescription = stringResource(
                    if (relabelingOn) R.string.relabeling_mode_disable else R.string.relabeling_mode_enable
                ),
                tint = when {
                    !relabelingAvailable -> MaterialTheme.colorScheme.onSurfaceVariant
                    relabelingOn -> KgtModeOnIconColor
                    else -> KgtModeOffIconColor
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
    if (isTajikistanInvoiceJob || relabelingAvailable) {
        val autoPrintOn = if (isTajikistanInvoiceJob) relabelingOn else kgtAutoPrintEnabled
        val autoPrintAvailable = printerSelected && relabelingAvailable
        IconToggleButton(
            checked = autoPrintOn,
            onCheckedChange = { enabled ->
                if (isTajikistanInvoiceJob) onToggleRelabeling() else onKgtAutoPrintEnabledChange(enabled)
            },
            enabled = autoPrintAvailable,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_auto_print),
                contentDescription = stringResource(
                    if (isTajikistanInvoiceJob) R.string.tj_auto_print else R.string.kgt_auto_print_sticker
                ),
                tint = when {
                    !autoPrintAvailable -> MaterialTheme.colorScheme.onSurfaceVariant
                    autoPrintOn -> KgtModeOnIconColor
                    else -> KgtModeOffIconColor
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun MonitorBoxesList(
    snapshot: ScanJobMonitorSnapshot,
    onOpenBox: (ScanJobMonitorBox) -> Unit
) {
    val boxes = snapshot.boxes
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.monitor_boxes),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        if (boxes.isEmpty()) {
            Text(
                stringResource(R.string.monitor_empty_boxes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = boxes,
                    key = { box -> "${box.boxId}_${box.bucketIndex}_${box.boxCode}" }
                ) { box ->
                    MonitorBoxRow(box = box, onOpenBox = onOpenBox)
                }
            }
        }
    }
}

@Composable
private fun MonitorBoxRow(
    box: ScanJobMonitorBox,
    onOpenBox: (ScanJobMonitorBox) -> Unit
) {
    val context = LocalContext.current
    val isUnassigned = isUnassignedMonitorBox(box)
    val statusText = when {
        isUnassigned -> stringResource(R.string.monitor_unassigned_group)
        box.boxStickerScanned -> stringResource(R.string.monitor_scanned)
        else -> stringResource(R.string.monitor_waiting)
    }
    val statusBackground = when {
        isUnassigned -> MaterialTheme.colorScheme.secondaryContainer
        box.boxStickerScanned -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusContent = when {
        isUnassigned -> MaterialTheme.colorScheme.onSecondaryContainer
        box.boxStickerScanned -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val dimensionsText = formatMonitorBoxDimensions(box)?.let {
        stringResource(R.string.monitor_box_dimensions_value, it)
    }
    val weightText = formatMonitorBoxWeight(box.weightKg)?.let {
        stringResource(R.string.monitor_box_weight_value, it)
    }
    val measurementsText = listOfNotNull(dimensionsText, weightText).joinToString(" / ")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
            .clickable { onOpenBox(box) }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                monitorBoxDisplayName(context, box),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
            )
            StatusPill(
                statusText,
                statusBackground,
                statusContent,
                modifier = Modifier.alignByBaseline()
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MonitorBoxParcelProgressText(
                box,
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
            )
            if (measurementsText.isNotEmpty()) {
                Text(
                    measurementsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alignByBaseline()
                )
            }
        }
        val found = box.lookupFoundCount
        val notFound = box.lookupNotFoundCount
        if (found != null && notFound != null) {
            val foundLabel = stringResource(R.string.monitor_lookup_found)
            val notFoundLabel = stringResource(R.string.monitor_lookup_not_found)
            Text(
                "$foundLabel / $notFoundLabel — $found / $notFound",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun BoxStickerAttribute(box: ScanJobMonitorBox) {
    if (!isPhysicalMonitorBox(box)) return
    val label = stringResource(R.string.monitor_box_sticker)
    val value = box.boxSticker?.takeIf { it.isNotBlank() } ?: stringResource(R.string.monitor_not_set)
    MonitorAttribute(label, value)
}

@Composable
private fun MonitorBoxParcelProgressText(
    box: ScanJobMonitorBox,
    modifier: Modifier = Modifier
) {
    val restrictedColor = MaterialTheme.colorScheme.error
    val text = buildAnnotatedString {
        append("${box.totalParcels} / ")
        append("${box.parcelsWithStickerScanned} / ")
        append("${box.parcelsWithStickerNotScanned} / ")
        if (box.restrictedParcels > 0) {
            withStyle(SpanStyle(color = restrictedColor, fontWeight = FontWeight.Bold)) {
                append(box.restrictedParcels.toString())
            }
        } else {
            append(box.restrictedParcels.toString())
        }
    }

    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
internal fun MonitorBoxDetail(
    snapshot: ScanJobMonitorSnapshot?,
    loading: Boolean,
    highlightedParcelId: Int?,
    printerSelected: Boolean,
    printerLoading: Boolean,
    onPrintKgtSticker: (String) -> Unit,
    onPrintParcelSticker: (ParcelSticker) -> Unit,
    tajikistanInvoiceJobId: Int?,
    loadTajikistanInvoice: suspend (Int, Int) -> ByteArray,
    onPrintTajikistanInvoice: (Int, ByteArray) -> Unit,
    onOpenRegister: () -> Unit,
    onPrintMonitorSticker: (Int, MonitorStickerTarget) -> Unit,
    backToLookup: Boolean = false
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onOpenRegister, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (backToLookup) R.string.monitor_back_to_lookup else R.string.monitor_back_to_boxes))
        }

        if (loading && snapshot == null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.monitor_detail_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        val box = snapshot?.box
        if (box == null) {
            Text(
                stringResource(R.string.monitor_empty_parcels),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        val boxTitle = if (!isUnassignedMonitorBox(box) && box.boxCode.isNotBlank()) {
            stringResource(R.string.monitor_box_display_name, box.boxCode)
        } else {
            monitorBoxDisplayName(context, box)
        }
        val isUnassigned = isUnassignedMonitorBox(box)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                boxTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!isUnassigned) {
                StatusPill(
                    text = if (box.boxStickerScanned) {
                        stringResource(R.string.monitor_scanned)
                    } else {
                        stringResource(R.string.monitor_waiting)
                    },
                    background = if (box.boxStickerScanned) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (box.boxStickerScanned) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            MonitorParcelsStatistics(
                total = box.totalParcels,
                scanned = box.parcelsWithStickerScanned,
                notScanned = box.parcelsWithStickerNotScanned,
                restricted = box.restrictedParcels,
                lookupFoundCount = box.lookupFoundCount,
                lookupNotFoundCount = box.lookupNotFoundCount
            )
            if (isPhysicalMonitorBox(box)) {
                val notSetText = stringResource(R.string.monitor_not_set)
                MonitorAttribute(
                    label = stringResource(R.string.monitor_box_dimensions),
                    value = formatMonitorBoxDimensions(box)?.let {
                        stringResource(R.string.monitor_box_dimensions_value, it)
                    } ?: notSetText
                )
                MonitorAttribute(
                    label = stringResource(R.string.monitor_box_weight),
                    value = formatMonitorBoxWeight(box.weightKg)?.let {
                        stringResource(R.string.monitor_box_weight_value, it)
                    } ?: notSetText
                )
                val stickerLabel = stringResource(R.string.sticker)
                val stickerNumber = box.boxCode.ifBlank { notSetText }
                val printTarget = boxStickerTarget(snapshot, box)
                if (printTarget != null) {
                    StickerPrintAttribute(
                        label = stickerLabel,
                        value = stickerNumber,
                        printEnabled = printerSelected && !printerLoading,
                        contentDescription = stringResource(R.string.printer_print_box_sticker),
                        onPrint = { onPrintMonitorSticker(snapshot.scanJobId, printTarget) }
                    )
                } else {
                    MonitorAttribute(label = stickerLabel, value = stickerNumber)
                }
            }
            BoxStickerAttribute(box)
            if (box.boxScannedUserName.isNotBlank()) {
                MonitorAttribute(
                    label = stringResource(R.string.monitor_parcel_scanned_user),
                    value = box.boxScannedUserName
                )
            }
            if (!box.boxScannedTime.isNullOrBlank()) {
                MonitorAttribute(
                    label = stringResource(R.string.monitor_parcel_scanned_time),
                    value = formatMonitorTime(box.boxScannedTime)
                )
            }
        }

        Text(
            stringResource(R.string.monitor_parcels),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        val parcels = box.parcels.orEmpty()
        val weightCorrection = monitorWeightCorrection(snapshot)
        var expandedParcelKey by rememberSaveable(box.boxId, box.bucketIndex, box.boxCode) {
            mutableStateOf<String?>(null)
        }
        val listState = rememberLazyListState()
        LaunchedEffect(highlightedParcelId, parcels) {
            val targetIndex = parcels.indexOfFirst { parcel ->
                isHighlightedMonitorParcel(parcel, highlightedParcelId)
            }
            if (targetIndex >= 0) {
                expandedParcelKey = parcelExpansionKey(parcels[targetIndex], targetIndex)
                listState.animateScrollToItem(targetIndex)
            }
        }
        if (parcels.isEmpty()) {
            Text(
                stringResource(R.string.monitor_empty_parcels),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = parcels,
                    key = { index, parcel -> parcelExpansionKey(parcel, index) }
                ) { index, parcel ->
                    val parcelKey = parcelExpansionKey(parcel, index)
                    val highlighted = isHighlightedMonitorParcel(parcel, highlightedParcelId)
                    MonitorParcelRow(
                        parcel = parcel,
                        registerType = snapshot.registerType,
                        weightCorrection = weightCorrection,
                        expanded = expandedParcelKey == parcelKey,
                        highlighted = highlighted,
                        printerSelected = printerSelected,
                        printerLoading = printerLoading,
                        onPrintKgtSticker = onPrintKgtSticker,
                        onPrintParcelSticker = onPrintParcelSticker,
                        onPrintOzonSticker = { onPrintMonitorSticker(snapshot.scanJobId, it) },
                        tajikistanInvoiceJobId = tajikistanInvoiceJobId?.takeIf { it == snapshot.scanJobId },
                        loadTajikistanInvoice = loadTajikistanInvoice,
                        onPrintTajikistanInvoice = onPrintTajikistanInvoice,
                        onToggleExpanded = {
                            expandedParcelKey = if (expandedParcelKey == parcelKey) null else parcelKey
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun MonitorParcelRow(
    parcel: ScanJobMonitorParcel,
    registerType: Int,
    weightCorrection: MonitorWeightCorrection?,
    expanded: Boolean,
    highlighted: Boolean,
    printerSelected: Boolean,
    printerLoading: Boolean,
    onPrintKgtSticker: (String) -> Unit,
    onPrintParcelSticker: (ParcelSticker) -> Unit,
    tajikistanInvoiceJobId: Int?,
    loadTajikistanInvoice: suspend (Int, Int) -> ByteArray,
    onPrintTajikistanInvoice: (Int, ByteArray) -> Unit,
    onPrintOzonSticker: (MonitorStickerTarget) -> Unit = {},
    onToggleExpanded: () -> Unit,
    lookupParcel: ScanJobLookupParcel? = null,
    lookupFocusSequence: Int? = null,
    onOpenLookupBox: (Int) -> Unit = {}
) {
    val lookupFound = lookupParcel?.found == true
    val positiveStatus = if (lookupParcel == null) parcel.stickerScanned else lookupFound
    val statusText = when {
        lookupParcel != null && positiveStatus -> stringResource(R.string.monitor_lookup_parcel_found)
        lookupParcel != null -> stringResource(R.string.monitor_waiting)
        !parcel.isInRegister -> stringResource(R.string.monitor_not_in_register)
        parcel.stickerScanned -> stringResource(R.string.monitor_scanned)
        else -> stringResource(R.string.monitor_waiting)
    }
    val statusBackground = when {
        !parcel.isInRegister -> MaterialTheme.colorScheme.errorContainer
        positiveStatus -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusContent = when {
        !parcel.isInRegister -> MaterialTheme.colorScheme.onErrorContainer
        positiveStatus -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val rowShape = RoundedCornerShape(6.dp)
    val rowBackground = if (highlighted || lookupFound) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val rowModifier = if (highlighted) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.primary, rowShape)
    } else {
        Modifier
    }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var revealedLookupFocusSequence by rememberSaveable(parcel.parcelId) { mutableStateOf<Int?>(null) }

    LaunchedEffect(highlighted, expanded, lookupFocusSequence) {
        val shouldReveal = if (lookupParcel == null) {
            highlighted && expanded
        } else {
            lookupFocusSequence != null && lookupFocusSequence != revealedLookupFocusSequence
        }
        if (shouldReveal) {
            delay(250)
            bringIntoViewRequester.bringIntoView()
        }
        revealedLookupFocusSequence = lookupFocusSequence
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .background(rowBackground, rowShape)
            .then(rowModifier)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                parcelPrimaryText(parcel),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isRestrictedMonitorParcel(parcel)) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            StatusPill(statusText, statusBackground, statusContent)
            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier
                    .width(36.dp)
                    .height(36.dp)
            ) {
                Icon(
                    imageVector = if (expanded) {
                        Icons.Filled.KeyboardDoubleArrowUp
                    } else {
                        Icons.Filled.KeyboardDoubleArrowDown
                    },
                    contentDescription = stringResource(
                        if (expanded) {
                            R.string.monitor_collapse_parcel
                        } else {
                            R.string.monitor_expand_parcel
                        }
                    ),
                    modifier = Modifier
                        .width(18.dp)
                        .height(18.dp)
                )
            }
        }

        lookupParcel?.let { LookupParcelBox(it, onOpenLookupBox) }

        if (expanded) {
            val parcelId = parcel.parcelId
            val showInvoice = tajikistanInvoiceJobId != null && parcelId != null &&
                registerType == RegisterTypes.WBR_N && parcel.isInRegister
            val invoiceResult = if (showInvoice && printerSelected) {
                var result by remember(tajikistanInvoiceJobId, parcelId) { mutableStateOf<Result<ByteArray>?>(null) }
                LaunchedEffect(tajikistanInvoiceJobId, parcelId) {
                    result = try {
                        Result.success(loadTajikistanInvoice(tajikistanInvoiceJobId, parcelId))
                    } catch (ex: CancellationException) {
                        throw ex
                    } catch (ex: Exception) {
                        Result.failure(ex)
                    }
                }
                result
            } else {
                null
            }
            if (!parcel.productName.isNullOrBlank() || showInvoice) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        parcel.productName.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.weight(1f)
                    )
                    if (showInvoice) {
                        val payload = invoiceResult?.getOrNull()
                        StickerPrintButton(
                            printEnabled = payload != null && !printerLoading,
                            contentDescription = stringResource(R.string.printer_print_invoice),
                            onPrint = { payload?.let { onPrintTajikistanInvoice(tajikistanInvoiceJobId, it) } },
                            imageVector = Icons.Filled.Description
                        )
                    }
                }
            }
            invoiceResult?.exceptionOrNull()?.let { error ->
                Text(
                    text = error.message ?: stringResource(R.string.printer_invalid_sticker),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            MonitorParcelAttributes(
                parcel = parcel,
                registerType = registerType,
                weightCorrection = weightCorrection,
                printerSelected = printerSelected,
                printerLoading = printerLoading,
                onPrintKgtSticker = onPrintKgtSticker,
                onPrintParcelSticker = onPrintParcelSticker,
                onPrintOzonSticker = onPrintOzonSticker
            )
        }
    }
}

@Composable
private fun LookupParcelBox(row: ScanJobLookupParcel, onOpenBox: (Int) -> Unit) {
    val boxNumber = row.boxNumber?.takeIf { it.isNotBlank() }
    if (boxNumber == null) {
        Text(
            stringResource(R.string.monitor_lookup_without_box),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val boxId = row.boxId?.takeIf { it > 0 }
    val title = stringResource(R.string.monitor_box_display_name, boxNumber)
    val progress = stringResource(R.string.monitor_lookup_box_progress, row.boxFoundCount, row.boxTargetCount)
    val statusText = if (row.boxStickerScanned && row.boxFoundCount == 0) {
        "${stringResource(R.string.monitor_scanned)} · $progress"
    } else {
        progress
    }
    val scheme = MaterialTheme.colorScheme
    val (background, content) = when (row.lookupBoxStatus()) {
        LookupBoxStatus.WAITING -> scheme.surface to scheme.onSurfaceVariant
        LookupBoxStatus.PARTIAL -> Color(0xFFFFF2D6) to Color(0xFF6C4300)
        LookupBoxStatus.COMPLETE -> scheme.primaryContainer to scheme.onPrimaryContainer
    }
    val openBox = if (boxId != null) {
        Modifier.clickable(role = Role.Button, onClickLabel = title) { onOpenBox(boxId) }
    } else {
        Modifier
    }
    Text(
        "$title · $statusText",
        style = MaterialTheme.typography.bodySmall,
        color = content,
        modifier = Modifier.background(background, RoundedCornerShape(4.dp)).then(openBox)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

private fun isHighlightedMonitorParcel(
    parcel: ScanJobMonitorParcel,
    highlightedParcelId: Int?
): Boolean {
    return highlightedParcelId != null && parcel.parcelId == highlightedParcelId
}

internal data class ParcelStickerAction(
    val sticker: ParcelSticker,
    val displayValue: String
)

internal fun parcelStickerAction(
    registerType: Int,
    parcel: ScanJobMonitorParcel
): ParcelStickerAction? = when (registerType) {
    RegisterTypes.WBR_N -> {
        val sticker = parcel.sticker?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        ParcelStickerAction(
            sticker = ParcelSticker.WbrN(sticker),
            displayValue = sticker
        )
    }
    else -> null
}

@Composable
private fun MonitorParcelAttributes(
    parcel: ScanJobMonitorParcel,
    registerType: Int,
    weightCorrection: MonitorWeightCorrection?,
    printerSelected: Boolean,
    printerLoading: Boolean,
    onPrintKgtSticker: (String) -> Unit,
    onPrintParcelSticker: (ParcelSticker) -> Unit,
    onPrintOzonSticker: (MonitorStickerTarget) -> Unit
) {
    val stickerAction = parcelStickerAction(registerType, parcel)
    val ozonTarget = ozonParcelStickerTarget(registerType, parcel)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        stickerAction?.let { action ->
            StickerPrintAttribute(
                label = stringResource(R.string.sticker),
                value = action.displayValue,
                printEnabled = printerSelected && !printerLoading,
                contentDescription = stringResource(R.string.printer_print_sticker),
                onPrint = { onPrintParcelSticker(action.sticker) }
            )
        }
        monitorParcelAttributeSpecs(
            parcel,
            weightCorrection,
            includeSticker = stickerAction?.displayValue != parcel.sticker?.trim(),
            includeStickerCode = stickerAction?.displayValue != parcel.stickerCode?.trim()
        ).forEach { attribute ->
            val value = attribute.value
            val correctedValue = attribute.correctedValue
            if (attribute.checkStatusProjection != null) {
                MonitorParcelCheckStatusAttribute(attribute.checkStatusProjection)
            } else if (!value.isNullOrBlank() && !correctedValue.isNullOrBlank()) {
                MonitorCorrectedWeightAttribute(
                    label = stringResource(attribute.labelResId),
                    value = value,
                    correctedValue = correctedValue
                )
            } else if (attribute.labelResId == R.string.monitor_parcel_ext_id && kgtStickerCode(value) != null) {
                KgtPrintAttribute(
                    label = stringResource(attribute.labelResId),
                    value = value.orEmpty(),
                    printEnabled = canManualPrintKgtSticker(value, printerSelected),
                    onPrintKgtSticker = onPrintKgtSticker
                )
            } else if (attribute.labelResId == R.string.monitor_parcel_posting_number &&
                !value.isNullOrBlank() && ozonTarget != null
            ) {
                StickerPrintAttribute(
                    label = stringResource(attribute.labelResId),
                    value = value,
                    printEnabled = printerSelected && !printerLoading,
                    contentDescription = stringResource(R.string.printer_print_sticker),
                    onPrint = { onPrintOzonSticker(ozonTarget) }
                )
            } else if (!value.isNullOrBlank()) {
                MonitorAttribute(stringResource(attribute.labelResId), value)
            }
        }
    }
}

@Composable
private fun MonitorCorrectedWeightAttribute(
    label: String,
    value: String,
    correctedValue: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Row(
            modifier = Modifier.weight(0.58f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .width(14.dp)
                    .height(14.dp)
            )
            Text(
                correctedValue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun MonitorParcelCheckStatusAttribute(projection: ParcelCheckStatusProjection) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                stringResource(R.string.monitor_parcel_check_status),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.42f)
            )
            CheckStatusPill(
                text = projection.title.ifBlank { "-" },
                style = checkStatusStyle(projection.kind),
                modifier = Modifier.weight(0.58f)
            )
        }
        if (isIssueCheckStatusProjectionKind(projection.kind) && !projection.restrictionReason.isNullOrBlank()) {
            MonitorAttribute(
                stringResource(R.string.monitor_parcel_restriction_reason),
                projection.restrictionReason.orEmpty()
            )
        }
    }
}

@Composable
private fun MonitorBoxesStatistics(total: Int, scanned: Int, notScanned: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        MonitorAttribute(
            label = stringResource(R.string.monitor_boxes_total),
            value = total.toString()
        )
        MonitorAttribute(
            label = stringResource(R.string.monitor_stat_scanned),
            value = scanned.toString()
        )
        MonitorAttribute(
            label = stringResource(R.string.monitor_stat_not_scanned),
            value = notScanned.toString()
        )
    }
}

@Composable
private fun MonitorParcelsStatistics(
    total: Int,
    scanned: Int,
    notScanned: Int,
    restricted: Int,
    lookupFoundCount: Int?,
    lookupNotFoundCount: Int?
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        MonitorAttribute(
            label = stringResource(R.string.monitor_parcels_total),
            value = total.toString()
        )
        MonitorAttribute(
            label = stringResource(R.string.monitor_stat_scanned),
            value = scanned.toString()
        )
        MonitorAttribute(
            label = stringResource(R.string.monitor_stat_not_scanned),
            value = notScanned.toString()
        )
        MonitorAttribute(
            label = stringResource(R.string.monitor_restricted),
            value = restricted.toString()
        )
        if (lookupFoundCount != null) {
            MonitorAttribute(
                label = stringResource(R.string.monitor_lookup_found),
                value = lookupFoundCount.toString()
            )
        }
        if (lookupNotFoundCount != null) {
            MonitorAttribute(
                label = stringResource(R.string.monitor_lookup_not_found),
                value = lookupNotFoundCount.toString()
            )
        }
    }
}

@Composable
private fun MonitorAttribute(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun KgtPrintAttribute(
    label: String,
    value: String,
    printEnabled: Boolean,
    onPrintKgtSticker: (String) -> Unit
) {
    StickerPrintAttribute(
        label = label,
        value = value,
        printEnabled = printEnabled,
        contentDescription = stringResource(R.string.printer_print_sticker),
        onPrint = { onPrintKgtSticker(value) }
    )
}

@Composable
private fun StickerPrintAttribute(
    label: String,
    value: String,
    printEnabled: Boolean,
    contentDescription: String,
    onPrint: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Row(
            modifier = Modifier.weight(0.58f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            StickerPrintButton(printEnabled, contentDescription, onPrint)
        }
    }
}

@Composable
private fun StickerPrintButton(
    printEnabled: Boolean,
    contentDescription: String,
    onPrint: () -> Unit,
    imageVector: ImageVector = Icons.Filled.Print
) {
    IconButton(
        onClick = onPrint,
        enabled = printEnabled,
        modifier = Modifier.width(32.dp).height(32.dp)
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            modifier = Modifier.width(18.dp).height(18.dp)
        )
    }
}

private fun parcelExpansionKey(parcel: ScanJobMonitorParcel, index: Int): String {
    return parcel.parcelId?.let { "id:$it" }
        ?: parcel.parcelNumber.takeIf { it.isNotBlank() }?.let { "parcel:$it" }
        ?: parcel.postingNumber?.takeIf { it.isNotBlank() }?.let { "posting:$it" }
        ?: parcel.barcode?.takeIf { it.isNotBlank() }?.let { "barcode:$it" }
        ?: "index:$index"
}

@Composable
internal fun LocalScanResult(
    lastCode: String?,
    lastParcelCount: Int?,
    lastBoxCount: Int?,
    lastScanSource: Int?,
    lastItemNumbers: List<String>,
    lastExtData: String?,
    lastLookupBox: LookupBoxResult? = null,
    lastSelectedParcels: List<SelectedParcelScan> = emptyList(),
    lastExtId: String?,
    lastTajikistanExportSticker: TajikistanExportSticker?,
    lastScanTime: String?,
    printerSelected: Boolean,
    printerLoading: Boolean,
    onPrintKgtSticker: (String) -> Unit,
    snapshot: ScanJobMonitorSnapshot?,
    detailSnapshot: ScanJobMonitorSnapshot?,
    onPrintMonitorSticker: (Int, MonitorStickerTarget) -> Unit
) {
    val display = localScanResultDisplay(
        lastCode = lastCode,
        lastParcelCount = lastParcelCount,
        lastBoxCount = lastBoxCount,
        lastScanSource = lastScanSource,
        lastItemNumbers = lastItemNumbers,
        lastExtData = lastExtData,
        lastExtId = lastExtId,
        lastScanTime = lastScanTime
    ) ?: return
    val displayTime = formatLocalScanResultTime(display.scanTime)
    val displayDate = formatLocalScanResultDate(display.scanTime)
    val boxTarget = snapshot?.let { monitor ->
        localScanResultBox(display, monitor, detailSnapshot)?.let { box -> boxStickerTarget(monitor, box) }
    }
    val numberAttribute = display.numberKind?.let { numberKind ->
        val resources = LocalResources.current
        val value = display.itemNumbers.joinToString(", ")
        when (numberKind) {
            LocalScanResultNumberKind.BOX -> Pair(
                resources.getQuantityString(
                    R.plurals.monitor_local_scan_result_box_number_label,
                    display.itemNumbers.size
                ),
                value
            )
            LocalScanResultNumberKind.PARCEL -> Pair(
                resources.getQuantityString(
                    R.plurals.monitor_local_scan_result_parcel_number_label,
                    display.itemNumbers.size
                ),
                value
            )
        }
    }
    val title = if (displayTime.isNotBlank() || displayDate.isNotBlank()) {
        stringResource(R.string.monitor_local_scan_result_title, displayTime, displayDate).trim()
    } else {
        stringResource(R.string.monitor_local_scan_result_title_no_time)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = stringResource(R.string.monitor_local_scan_result_parcels, display.parcelCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.42f)
            )
            Text(
                text = stringResource(R.string.monitor_local_scan_result_boxes, display.boxCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.58f)
            )
        }
        display.hint?.takeIf { lastSelectedParcels.isEmpty() }?.let { hint ->
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        lastLookupBox?.let { LookupBoxTargets(it) }
        lastSelectedParcels.forEach { selected ->
            val title = selected.productName?.takeIf(String::isNotBlank)?.let { "$it #${selected.parcelId}" }
                ?: stringResource(R.string.parcel_selection_unnamed, selected.parcelId)
            val status = when (selected.lookupOutcome) {
                "confirmed" -> stringResource(R.string.parcel_selection_found)
                "alreadyConfirmed" -> stringResource(R.string.parcel_selection_confirmed)
                "notTarget" -> stringResource(R.string.parcel_selection_not_target)
                else -> null
            }
            val issue = stringResource(R.string.parcel_selection_issue).takeIf { selected.hasIssues }
            Text(
                listOfNotNull(title, status, issue).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = if (selected.hasIssues) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            selected.message?.takeIf(String::isNotBlank)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            selected.extId?.takeIf { kgtStickerCode(it) != null }?.let { extId ->
                KgtPrintAttribute(
                    stringResource(R.string.monitor_parcel_ext_id),
                    extId,
                    !printerLoading && canManualPrintKgtSticker(extId, printerSelected),
                    onPrintKgtSticker
                )
            }
            selected.exportOrderNumber?.let {
                MonitorAttribute(stringResource(R.string.printer_tj_sticker_order), it)
            }
        }
        display.extId?.takeIf { lastSelectedParcels.isEmpty() && kgtStickerCode(it) != null }?.let { extId ->
            KgtPrintAttribute(
                label = stringResource(R.string.monitor_parcel_ext_id),
                value = extId,
                printEnabled = canManualPrintKgtSticker(extId, printerSelected),
                onPrintKgtSticker = onPrintKgtSticker
            )
        }
        lastTajikistanExportSticker?.takeIf { lastSelectedParcels.isEmpty() }?.let { sticker ->
            MonitorAttribute(
                label = stringResource(R.string.printer_tj_sticker_order),
                value = sticker.orderNumber
            )
        }
        if (display.scanSource != ScannedItemSources.BOX_STICKER || snapshot?.companyId != RegisterTypes.WBR) {
            display.code?.let { code ->
                MonitorAttribute(label = stringResource(R.string.sticker), value = code)
            }
        }
        numberAttribute?.let { (label, value) ->
            if (snapshot != null && boxTarget != null) {
                StickerPrintAttribute(
                    label = label,
                    value = value,
                    printEnabled = printerSelected && !printerLoading,
                    contentDescription = stringResource(R.string.printer_print_box_sticker),
                    onPrint = { onPrintMonitorSticker(snapshot.scanJobId, boxTarget) }
                )
            } else {
                MonitorAttribute(label = label, value = value)
            }
        }
    }
}

@Composable
private fun LookupBoxTargets(result: LookupBoxResult) {
    val outstanding = result.outstanding.countsByParcelNumber()
    val confirmed = result.confirmed.countsByParcelNumber()
    val title = stringResource(R.string.monitor_lookup_candidates)
    when {
        outstanding.isNotEmpty() -> MonitorAttribute(title, lookupBoxTargetText(outstanding))
        confirmed.isEmpty() -> MonitorAttribute(title, stringResource(R.string.monitor_lookup_no_targets))
        else -> Text(title, style = MaterialTheme.typography.bodySmall)
    }
    if (confirmed.isNotEmpty()) {
        MonitorAttribute(
            stringResource(R.string.monitor_lookup_previously_found),
            lookupBoxTargetText(confirmed)
        )
    }
}

@Composable
private fun lookupBoxTargetText(counts: Map<String, Int>): String =
    counts.map { (number, count) ->
        if (count == 1) number else {
            val goods = LocalContext.current.resources.getQuantityString(R.plurals.monitor_lookup_goods_count, count, count)
            "$number ($goods)"
        }
    }.joinToString(", ")
