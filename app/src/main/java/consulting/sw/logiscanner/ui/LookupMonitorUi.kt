// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.ui

import consulting.sw.logiscanner.net.RegisterTypes
import consulting.sw.logiscanner.net.SCAN_JOB_OPERATION_LOOKUP
import consulting.sw.logiscanner.net.ScanJob
import consulting.sw.logiscanner.net.ScanJobLookupParcel
import consulting.sw.logiscanner.net.ScanJobMonitorAreas
import consulting.sw.logiscanner.net.ScanJobMonitorSnapshot
import consulting.sw.logiscanner.repo.LOOKUP_MONITOR_PAGE_SIZE

internal fun ScanJob.supportsLookupMonitor(): Boolean =
    operation == SCAN_JOB_OPERATION_LOOKUP && registerType in setOf(
        RegisterTypes.OZON, RegisterTypes.WBR, RegisterTypes.WBR_N
    )

internal data class LookupMonitorState(
    val snapshot: ScanJobMonitorSnapshot? = null,
    val focus: LookupMonitorFocus? = null,
    val boxPrintTarget: MonitorStickerTarget? = null
)

internal data class LookupMonitorFocus(val parcelId: Int, val sequence: Int)

internal enum class LookupBoxStatus { WAITING, PARTIAL, COMPLETE }

internal fun ScanJobLookupParcel.lookupBoxStatus(): LookupBoxStatus = when {
    boxTargetCount > 0 && boxFoundCount == boxTargetCount -> LookupBoxStatus.COMPLETE
    boxStickerScanned || boxFoundCount > 0 -> LookupBoxStatus.PARTIAL
    else -> LookupBoxStatus.WAITING
}

internal fun lookupMonitorPageCount(totalCount: Int): Int =
    (totalCount.coerceAtLeast(1) - 1) / LOOKUP_MONITOR_PAGE_SIZE + 1

internal data class LookupMonitorRequest(val page: Int = 1, val followParcelId: Int? = null)

internal fun ScanJob.initialMonitorArea(): Int =
    if (supportsLookupMonitor()) ScanJobMonitorAreas.LOOKUP else ScanJobMonitorAreas.BOXES
