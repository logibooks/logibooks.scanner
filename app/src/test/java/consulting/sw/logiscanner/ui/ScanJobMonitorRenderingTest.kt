// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import consulting.sw.logiscanner.net.ParcelCheckStatusProjection
import consulting.sw.logiscanner.net.ParcelCheckStatusProjectionKinds
import consulting.sw.logiscanner.net.ScanJobLookupPage
import consulting.sw.logiscanner.net.ScanJobLookupParcel
import consulting.sw.logiscanner.net.ScanJobMonitorAreas
import consulting.sw.logiscanner.net.ScanJobMonitorParcel
import consulting.sw.logiscanner.net.ScanJobMonitorSnapshot
import consulting.sw.logiscanner.repo.ScanJobMonitorScope
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w400dp-h800dp")
class ScanJobMonitorRenderingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun overviewShowsOnlySuppliedLookupCountsIncludingZero() {
        val snapshot = mutableStateOf(ScanJobMonitorSnapshot(
            totalBoxes = 30,
            boxesWithStickerScanned = 10,
            boxesWithStickerNotScanned = 20,
            totalParcels = 70,
            parcelsWithStickerScanned = 30,
            parcelsWithStickerNotScanned = 40,
            restrictedParcels = 11,
            scannedItemsNotInRegister = 12,
            lookupRemainingCount = 7
        ))
        compose.setContent {
            MaterialTheme {
                renderMonitor(snapshot.value)
            }
        }

        assertCount("Remaining to find", "7")
        compose.onNodeWithText("Found").assertDoesNotExist()
        compose.onNodeWithText("Not found").assertDoesNotExist()

        compose.runOnIdle {
            snapshot.value = snapshot.value.copy(lookupRemainingCount = 2, lookupFoundCount = 3, lookupNotFoundCount = 0)
        }
        assertCount("Found", "3")
        assertCount("Not found", "0")
        assertCount("Remaining to find", "2")

        compose.runOnIdle {
            snapshot.value = snapshot.value.copy(lookupRemainingCount = 0, lookupFoundCount = null, lookupNotFoundCount = 4)
        }
        assertCount("Remaining to find", "0")
        assertCount("Not found", "4")
        compose.onNodeWithText("Found").assertDoesNotExist()

        compose.runOnIdle { snapshot.value = ScanJobMonitorSnapshot() }
        compose.onNodeWithText("Remaining to find").assertDoesNotExist()
        compose.onNodeWithText("Found").assertDoesNotExist()
        compose.onNodeWithText("Not found").assertDoesNotExist()
    }

    @Test fun lookupRowsUseConfirmationAndKeepBoxAndPageActionsAvailable() {
        val lookup = ScanJobMonitorSnapshot(
            area = ScanJobMonitorAreas.LOOKUP,
            lookupFoundCount = 1,
            lookupNotFoundCount = 50,
            lookupPage = ScanJobLookupPage(
                page = 1,
                totalCount = 51,
                items = listOf(
                    ScanJobLookupParcel(
                        ScanJobMonitorParcel(parcelId = 1, parcelNumber = "P-001", stickerScanned = true),
                        boxNumber = "017",
                        boxId = 7,
                        boxStickerScanned = true,
                        boxTargetCount = 1
                    ),
                    ScanJobLookupParcel(
                        ScanJobMonitorParcel(
                            parcelId = 2,
                            parcelNumber = "P-002",
                            productName = "Parcel details",
                            checkStatusProjection = ParcelCheckStatusProjection(
                                ParcelCheckStatusProjectionKinds.DEFECT,
                                title = "Defective parcel"
                            )
                        ),
                        found = true,
                        boxNumber = "018",
                        boxTargetCount = 1,
                        boxFoundCount = 1
                    )
                )
            )
        )
        val focus = mutableStateOf<LookupMonitorFocus?>(null)
        var openedBox: Int? = null
        var requestedPage: Int? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MaterialTheme(colorScheme = lightColorScheme(onSurface = Color.Black, error = Color.Red)) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    renderMonitor(
                        lookup,
                        onOpenLookupBox = { openedBox = it },
                        onChangePage = { requestedPage = it },
                        lookupFocus = focus.value
                    )
                }
            }
        }

        compose.onNodeWithText("Lookup monitor").assertIsDisplayed()
        compose.onNodeWithContentDescription("Scan job monitor").assertExists()
        compose.onNode(hasText("Not scanned") and hasAnySibling(hasText("P-001"))).assertExists()
        compose.onNode(hasText("Found") and hasAnySibling(hasText("P-002"))).assertExists()
        assertEquals(Color.Black, textColor("P-001"))
        assertEquals(Color.Red, textColor("P-002"))
        compose.onNodeWithText("Box 017 · Scanned · Found 0 of 1").performClick()
        compose.onNodeWithText("Box 018 · Found 1 of 1").assertExists()
        compose.onNodeWithContentDescription("Next page").assertIsEnabled()
            .performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(7, openedBox)
            assertEquals(2, requestedPage)
        }

        val expandFound = hasContentDescription("Expand parcel") and hasAnySibling(hasText("P-002"))
        compose.onNode(expandFound).performScrollTo().performClick()
        compose.onNodeWithText("Parcel details").assertExists()
        compose.runOnIdle { focus.value = LookupMonitorFocus(2, 1) }
        compose.onNodeWithText("Parcel details").assertDoesNotExist()
        compose.onNode(expandFound).performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Parcel details").assertExists()
        compose.onNodeWithText("Defective parcel").assertExists()
        compose.runOnIdle { focus.value = LookupMonitorFocus(2, 2) }
        compose.onNodeWithText("Parcel details").assertDoesNotExist()
    }

    @Test fun lookupKeepsRegisterTotalsAndShowsLastScanOnlyInLegacyMode() {
        val snapshot = mutableStateOf(
            ScanJobMonitorSnapshot(
                area = ScanJobMonitorAreas.LOOKUP,
                totalBoxes = 30,
                totalParcels = 70,
                lookupFoundCount = 5,
                lookupNotFoundCount = 8,
                lookupPage = ScanJobLookupPage(page = 1, totalCount = 0, items = emptyList())
            )
        )
        compose.setContent {
            MaterialTheme {
                renderMonitor(snapshot.value, lastCode = "LATEST-SCAN")
            }
        }

        assertCount("Boxes total", "30")
        assertCount("Parcels total", "70")
        assertCount("Found", "5")
        assertCount("Not found", "8")
        compose.onNodeWithText("Last scan").assertDoesNotExist()
        compose.onNodeWithText("LATEST-SCAN").assertDoesNotExist()

        compose.runOnIdle {
            snapshot.value = snapshot.value.copy(area = ScanJobMonitorAreas.BOXES, lookupPage = null)
        }
        compose.onNodeWithText("Last scan").assertIsDisplayed()
        compose.onNodeWithText("LATEST-SCAN").assertIsDisplayed()
    }

    @Test fun relabelToggleAppearsOnlyForTajikistanJobsWithAPrinter() {
        val tajikistanJobId = mutableStateOf<Int?>(null)
        val printerSelected = mutableStateOf(false)
        val checked = mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                renderMonitor(
                    ScanJobMonitorSnapshot(scanJobId = 1),
                    tajikistanJobId = tajikistanJobId.value,
                    printerSelected = printerSelected.value,
                    relabelingEnabled = checked.value,
                    onRelabelingEnabledChange = { checked.value = it }
                )
            }
        }
        val off = "Relabeling is off. Tap to turn on"
        val on = "Relabeling is on. Tap to turn off"
        compose.onNodeWithContentDescription(off).assertDoesNotExist()
        compose.runOnIdle { printerSelected.value = true }
        compose.onNodeWithContentDescription(off).assertDoesNotExist()
        compose.runOnIdle {
            tajikistanJobId.value = 1
            printerSelected.value = false
        }
        compose.onNodeWithContentDescription(off).assertDoesNotExist()
        compose.runOnIdle { printerSelected.value = true }
        compose.onAllNodesWithContentDescription(off).assertCountEquals(1)
        compose.onNodeWithContentDescription(off).assertIsOff().performClick()
        compose.onNodeWithContentDescription(on).assertIsOn().performClick()
        compose.onNodeWithContentDescription(off).assertIsOff().performClick()
        compose.runOnIdle { printerSelected.value = false }
        compose.onNodeWithContentDescription(on).assertDoesNotExist()
        compose.onNodeWithContentDescription(off).assertDoesNotExist()
    }

    @Composable
    private fun renderMonitor(
        snapshot: ScanJobMonitorSnapshot,
        onOpenLookupBox: (Int) -> Unit = {},
        onChangePage: (Int) -> Unit = {},
        lastCode: String? = null,
        lookupFocus: LookupMonitorFocus? = null,
        tajikistanJobId: Int? = null,
        printerSelected: Boolean = false,
        relabelingEnabled: Boolean = false,
        onRelabelingEnabledChange: (Boolean) -> Unit = {}
    ) {
        val lookup = snapshot.area == ScanJobMonitorAreas.LOOKUP
        ScanJobMonitorPanel(
            snapshot = snapshot.takeUnless { lookup },
            detailSnapshot = null,
            selectedScope = ScanJobMonitorScope(snapshot.area),
            lastCode = lastCode,
            lastParcelCount = null,
            lastBoxCount = null,
            lastScanSource = null,
            lastItemNumbers = emptyList(),
            lastExtData = null,
            lastTajikistanExportSticker = null,
            tajikistanInvoiceJobId = tajikistanJobId,
            lastScanTime = null,
            loading = false,
            detailLoading = false,
            error = null,
            autoFollow = false,
            relabelingEnabled = relabelingEnabled,
            printerSelected = printerSelected,
            printerLoading = false,
            printerMessage = null,
            printerError = null,
            onPrintParcelSticker = {},
            loadTajikistanInvoice = { _, _ -> error("Not a TJ job") },
            onPrintTajikistanInvoice = { _, _ -> },
            jumpNumber = "",
            jumpLoading = false,
            highlightedParcelId = null,
            onOpenRegister = {},
            onOpenBox = {},
            onToggleAutoFollow = {},
            onRelabelingEnabledChange = onRelabelingEnabledChange,
            onJumpNumberChange = {},
            onJumpToNumber = {},
            onPrintMonitorSticker = { _, _ -> },
            lookupMonitor = LookupMonitorState(snapshot.takeIf { lookup }, focus = lookupFocus),
            overviewArea = snapshot.area,
            lookupAvailable = lookup,
            onOpenLookupBox = onOpenLookupBox,
            onChangeLookupPage = onChangePage
        )
    }

    private fun assertCount(label: String, value: String) {
        compose.onNodeWithText(label).assertIsDisplayed()
        compose.onNodeWithText(value).assertIsDisplayed()
    }

    private fun textColor(text: String): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color
    }
}
