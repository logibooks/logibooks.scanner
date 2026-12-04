// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.ui

import consulting.sw.logiscanner.R
import consulting.sw.logiscanner.net.StickerTemplates
import consulting.sw.logiscanner.net.RegisterTypes
import consulting.sw.logiscanner.net.ScanJob
import consulting.sw.logiscanner.net.ScanJobMonitorFollowTarget
import consulting.sw.logiscanner.net.ScanResultItem
import consulting.sw.logiscanner.net.ScannedItemSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerOptionsTest {

    @Test
    fun mainStateDefaultsExternalScannerDisabled() {
        assertFalse(MainState().externalScannerEnabled)
    }

    @Test
    fun mainStateDefaultsSettingsClosed() {
        assertFalse(MainState().settingsOpen)
    }

    @Test
    fun settingsOpenClosePreservesScanState() {
        val state = MainState(
            externalScannerEnabled = true,
            isLoggedIn = true,
            selectedScanJob = scanJob(registerType = RegisterTypes.WBR),
            selectedScanJobTypeDisplay = "WBR",
            relabelingEnabled = true,
            printerBluetoothAddress = "AA:BB:CC:DD:EE:FF",
            isScanning = true,
            lastCode = "123"
        )

        val opened = openSettingsState(state)
        val closed = closeSettingsState(opened)

        assertEquals(state.copy(settingsOpen = true), opened)
        assertEquals(state, closed)
    }

    @Test
    fun stoppedScanWarningPreservesScanDataAndBusyState() {
        val state = MainState(
            isBusy = false,
            selectedScanJob = scanJob(registerType = RegisterTypes.WBR),
            isScanning = false,
            lastCode = "PREV",
            lastParcelCount = 1,
            lastBoxCount = 0,
            scanResultColor = ScanResultColor.OK
        )

        val warned = stoppedScanWarningState(state, "Stopped")

        assertFalse(warned.isBusy)
        assertFalse(warned.isScanning)
        assertEquals("PREV", warned.lastCode)
        assertEquals(1, warned.lastParcelCount)
        assertEquals(0, warned.lastBoxCount)
        assertEquals("Stopped", warned.error)
        assertEquals(ScanResultColor.IGNORED, warned.scanResultColor)
    }

    @Test
    fun mainStateDefaultsRelabelingOff() {
        assertFalse(MainState().relabelingEnabled)
    }

    @Test
    fun mainStateDefaultsPrinterAddressEmpty() {
        assertNull(MainState().printerBluetoothAddress)
    }

    @Test
    fun scanHintUsesHardwareOnlyTextWhenExternalScannerDisabled() {
        assertEquals(
            R.string.scan_hint_hardware_only,
            scanHintResId(externalScannerEnabled = false)
        )
    }

    @Test
    fun scanHintMentionsExternalScannerWhenEnabled() {
        assertEquals(
            R.string.scan_hint_external_enabled,
            scanHintResId(externalScannerEnabled = true)
        )
    }

    @Test
    fun scanHintTellsOperatorToStartWhenStopped() {
        assertEquals(
            R.string.scan_hint_stopped,
            scanHintResId(externalScannerEnabled = false, isScanning = false)
        )
        assertEquals(
            R.string.scan_hint_stopped,
            scanHintResId(externalScannerEnabled = true, isScanning = false)
        )
    }

    @Test
    fun scanTitleReflectsScanningState() {
        assertEquals(R.string.ready_to_scan, scanTitleResId(isScanning = true))
        assertEquals(R.string.scanning_stopped, scanTitleResId(isScanning = false))
    }

    @Test
    fun scanReceiverFollowsScanScreenVisibility() {
        val job = scanJob(registerType = RegisterTypes.WBR)

        assertTrue(scanReceiverEnabled(isLoggedIn = true, settingsOpen = false, selectedJob = job))
        assertFalse(scanReceiverEnabled(isLoggedIn = false, settingsOpen = false, selectedJob = job))
        assertFalse(scanReceiverEnabled(isLoggedIn = true, settingsOpen = true, selectedJob = job))
        assertFalse(scanReceiverEnabled(isLoggedIn = true, settingsOpen = false, selectedJob = null))
    }

    @Test
    fun hidScannerInputFollowsExternalScannerOption() {
        assertFalse(hidScannerInputEnabled(externalScannerEnabled = false))
        assertTrue(hidScannerInputEnabled(externalScannerEnabled = true))
    }

    @Test
    fun hidFocusRecoveryIsSuspendedOnlyForEnabledExternalScannerAndFocusedField() {
        assertFalse(
            hidFocusRecoverySuspended(
                externalScannerEnabled = false,
                textFieldFocused = false
            )
        )
        assertFalse(
            hidFocusRecoverySuspended(
                externalScannerEnabled = false,
                textFieldFocused = true
            )
        )
        assertFalse(
            hidFocusRecoverySuspended(
                externalScannerEnabled = true,
                textFieldFocused = false
            )
        )
        assertTrue(
            hidFocusRecoverySuspended(
                externalScannerEnabled = true,
                textFieldFocused = true
            )
        )
    }

    @Test
    fun relabelingIsAvailableOnlyForTajikistanJobsWithASelectedPrinter() {
        val tajikistan = scanJob(RegisterTypes.WBR_N, StickerTemplates.TAJIKISTAN_EXPORT)
        assertTrue(relabelingAvailable(tajikistan, printerSelected = true))
        assertFalse(relabelingAvailable(tajikistan, printerSelected = false))
        assertFalse(relabelingAvailable(scanJob(RegisterTypes.WBR_N), printerSelected = true))
        assertFalse(relabelingAvailable(scanJob(RegisterTypes.WBR), printerSelected = true))
        assertFalse(relabelingAvailable(null, printerSelected = true))
    }

    @Test
    fun automaticPrintingRequiresAnEnabledEligibleParcelScan() {
        val result = scanResultItem(stickerTemplate = StickerTemplates.TAJIKISTAN_EXPORT)
        assertTrue(shouldAutoPrintTajikistanExportSticker(true, result))
        assertFalse(shouldAutoPrintTajikistanExportSticker(false, result))
        for (ineligible in listOf(result.copy(stickerTemplate = null), result.copy(count = 0),
            result.copy(parcelCount = 2), result.copy(scanSource = ScannedItemSources.BOX_STICKER),
            result.copy(hasIssues = true))) {
            assertFalse(shouldAutoPrintTajikistanExportSticker(true, ineligible))
        }
        assertEquals(TajikistanExportStickerAutoPrintAction.PRINT,
            tajikistanExportStickerAutoPrintAction(true, result, hasPrintableSticker = true))
        assertEquals(TajikistanExportStickerAutoPrintAction.MISSING_DATA,
            tajikistanExportStickerAutoPrintAction(true, result, hasPrintableSticker = false))
        assertEquals(TajikistanExportStickerAutoPrintAction.NONE,
            tajikistanExportStickerAutoPrintAction(false, result, hasPrintableSticker = false))
    }

    private fun scanJob(registerType: Int, stickerTemplate: String? = null): ScanJob {
        return ScanJob(
            id = 1,
            name = "Job",
            description = null,
            status = "InProgress",
            type = "Scan",
            registerType = registerType,
            stickerTemplate = stickerTemplate
        )
    }

    private fun scanResultItem(
        count: Int = 1,
        hasIssues: Boolean = false,
        scanSource: Int = ScannedItemSources.PARCEL_STICKER,
        followTarget: ScanJobMonitorFollowTarget = ScanJobMonitorFollowTarget(),
        stickerTemplate: String? = null
    ): ScanResultItem {
        return ScanResultItem(
            count = count,
            parcelCount = count,
            boxCount = 0,
            scanSource = scanSource,
            itemNumbers = emptyList(),
            extData = null,
            hasIssues = hasIssues,
            followTarget = followTarget,
            stickerTemplate = stickerTemplate
        )
    }
}
