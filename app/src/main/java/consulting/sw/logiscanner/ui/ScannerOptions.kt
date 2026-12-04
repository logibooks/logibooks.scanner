// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.ui

import consulting.sw.logiscanner.R
import consulting.sw.logiscanner.net.StickerTemplates
import consulting.sw.logiscanner.net.ScanJob
import consulting.sw.logiscanner.net.ScannedItemSources
import consulting.sw.logiscanner.net.ScanResultItem

fun scanHintResId(externalScannerEnabled: Boolean): Int {
    return scanHintResId(externalScannerEnabled, isScanning = true)
}

fun scanHintResId(externalScannerEnabled: Boolean, isScanning: Boolean): Int {
    if (!isScanning) {
        return R.string.scan_hint_stopped
    }

    return if (externalScannerEnabled) {
        R.string.scan_hint_external_enabled
    } else {
        R.string.scan_hint_hardware_only
    }
}

fun scanTitleResId(isScanning: Boolean): Int {
    return if (isScanning) {
        R.string.ready_to_scan
    } else {
        R.string.scanning_stopped
    }
}

fun scanReceiverEnabled(
    isLoggedIn: Boolean,
    settingsOpen: Boolean,
    selectedJob: ScanJob?
): Boolean = isLoggedIn && !settingsOpen && selectedJob != null

fun hidScannerInputEnabled(externalScannerEnabled: Boolean): Boolean = externalScannerEnabled

fun hidFocusRecoverySuspended(
    externalScannerEnabled: Boolean,
    textFieldFocused: Boolean
): Boolean = externalScannerEnabled && textFieldFocused

fun hasSelectedPrinter(address: String?): Boolean = !address.isNullOrBlank()

fun relabelingAvailable(job: ScanJob?, printerSelected: Boolean): Boolean =
    printerSelected && job?.stickerTemplate == StickerTemplates.TAJIKISTAN_EXPORT

fun shouldAutoPrintTajikistanExportSticker(relabelingEnabled: Boolean, result: ScanResultItem): Boolean =
    relabelingEnabled && result.stickerTemplate == StickerTemplates.TAJIKISTAN_EXPORT
        && result.count == 1 && result.parcelCount == 1
        && result.scanSource == ScannedItemSources.PARCEL_STICKER && !result.hasIssues

enum class TajikistanExportStickerAutoPrintAction {
    NONE,
    PRINT,
    MISSING_DATA
}

fun tajikistanExportStickerAutoPrintAction(
    relabelingEnabled: Boolean,
    result: ScanResultItem,
    hasPrintableSticker: Boolean
): TajikistanExportStickerAutoPrintAction {
    if (!shouldAutoPrintTajikistanExportSticker(relabelingEnabled, result)) {
        return TajikistanExportStickerAutoPrintAction.NONE
    }
    return if (hasPrintableSticker) {
        TajikistanExportStickerAutoPrintAction.PRINT
    } else {
        TajikistanExportStickerAutoPrintAction.MISSING_DATA
    }
}
