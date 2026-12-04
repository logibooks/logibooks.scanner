// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.ui

import android.os.Looper
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.squareup.moshi.Moshi
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import consulting.sw.logiscanner.MainActivity
import consulting.sw.logiscanner.net.LookupScanCandidate
import consulting.sw.logiscanner.net.RegisterTypes
import consulting.sw.logiscanner.net.SCAN_JOB_OPERATION_LOOKUP
import consulting.sw.logiscanner.net.SCAN_JOB_STATUS_IN_PROGRESS
import consulting.sw.logiscanner.net.ScanJob
import consulting.sw.logiscanner.net.ScanJobLookupPage
import consulting.sw.logiscanner.net.ScanJobLookupParcel
import consulting.sw.logiscanner.net.ScanJobMonitorAreas
import consulting.sw.logiscanner.net.ScanJobMonitorBox
import consulting.sw.logiscanner.net.ScanJobMonitorFollowTarget
import consulting.sw.logiscanner.net.ScanJobMonitorParcel
import consulting.sw.logiscanner.net.ScanJobMonitorSnapshot
import consulting.sw.logiscanner.net.ScanRequest
import consulting.sw.logiscanner.net.ScanResultItem
import consulting.sw.logiscanner.net.ScannedItemSources
import consulting.sw.logiscanner.net.StickerTemplates
import consulting.sw.logiscanner.repo.ScanJobMonitorRepository
import consulting.sw.logiscanner.repo.ScanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import org.robolectric.util.ReflectionHelpers
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h800dp")
class LookupMonitorFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private lateinit var core: LookupCore
    private lateinit var vm: MainViewModel

    @Before fun connect() {
        core = LookupCore()
        compose.runOnIdle {
            vm = ViewModelProvider(compose.activity)[MainViewModel::class.java]
            ReflectionHelpers.setField(vm, "scanJobMonitorRepo", ScanJobMonitorRepository(core.url, "test"))
            ReflectionHelpers.setField(vm, "scanRepo", ScanRepository(core.url, "test"))
            val state = ReflectionHelpers.getField<MutableStateFlow<MainState>>(vm, "_state")
            state.value = state.value.copy(isLoggedIn = true)
        }
    }

    @After fun close() = core.close()

    @Test fun lookupStartsWithTargetsAndPreservesPageThroughRemoteUpdateAndModeSwitch() {
        openLookup()
        assertEquals(ScanJobMonitorAreas.LOOKUP, core.restAreas.first())
        assertEquals(50, page()?.items?.size)

        compose.runOnIdle {
            vm.startScanning()
            vm.toggleMonitorAutoFollow()
            vm.changeLookupPage(2)
        }
        await { page()?.page == 2 }
        assertEquals(false, page()?.items?.single()?.found)

        core.confirmed += 51
        core.invalidateLookup()
        await { page()?.items?.singleOrNull()?.found == true }
        assertEquals(2, page()?.page)
        assertNull(vm.state.value.lookupMonitor.focus)

        compose.runOnIdle { vm.openLookupBox(7) }
        await { vm.state.value.monitorDetailSnapshot?.box?.boxId == 7 }
        compose.runOnIdle { vm.openMonitorRegister() }
        assertEquals(2, page()?.page)

        compose.runOnIdle { vm.toggleMonitorView() }
        await { vm.state.value.monitorSnapshot?.area == ScanJobMonitorAreas.BOXES && core.observedAreas.last() == 0 }
        compose.runOnIdle { vm.toggleMonitorView() }
        await { core.observedAreas.size == 3 && !vm.state.value.monitorLoading }

        assertTrue(vm.state.value.isScanning)
        assertEquals(2, page()?.page)
        assertEquals(listOf(4, 0, 4), core.observedAreas.toList())
        assertFalse("ClearScanJobMonitor" in core.hubCalls)
    }

    @Test fun localMatchFollowsOffPageAndBoxScanPreservesPrintingWithoutFindingParcels() {
        openLookup()
        compose.runOnIdle {
            vm.startScanning()
            vm.onScanned("MATCH")
        }
        await { vm.state.value.lookupMonitor.focus?.parcelId == 51 }
        assertEquals(2, page()?.page)
        assertEquals(1, vm.state.value.lookupMonitor.snapshot?.lookupFoundCount)
        assertEquals(listOf(51), core.followRequests.toList())

        compose.runOnIdle { vm.onScanned("MISS") }
        await { vm.state.value.lastCode == "MISS" && !vm.state.value.isBusy }
        assertNull(vm.state.value.lookupMonitor.focus)

        compose.runOnIdle { vm.onScanned("BOX") }
        await { vm.state.value.lookupMonitor.boxPrintTarget != null }
        val state = vm.state.value
        assertEquals(ScanJobMonitorAreas.LOOKUP, state.monitorSelectedScope.area)
        assertEquals(listOf("P-50"), state.lastLookupBox?.outstanding?.map { it.parcelNumber })
        assertEquals(MonitorStickerTarget(7, StickerTemplates.WBR_BOX), state.lookupMonitor.boxPrintTarget)
        assertEquals(1, state.lookupMonitor.snapshot?.lookupFoundCount)
        assertEquals(listOf(51), core.followRequests.toList())
    }

    @Test fun manualPageWinsWhenAnEarlierScanCompletesAndStillRefreshesProgress() {
        openLookup()
        compose.runOnIdle { vm.changeLookupPage(2) }
        await { page()?.page == 2 }
        core.holdMatch = true
        compose.runOnIdle {
            vm.startScanning()
            vm.onScanned("MATCH")
        }
        await { core.matchReceived.count == 0L }
        compose.runOnIdle { vm.changeLookupPage(1) }
        await { page()?.page == 1 }
        core.finishMatch.countDown()

        await { vm.state.value.lookupMonitor.snapshot?.lookupFoundCount == 1 }
        assertEquals(1, page()?.page)
        assertNull(vm.state.value.lookupMonitor.focus)
        assertTrue(core.followRequests.isEmpty())
    }

    @Test fun lookupDrillDownCanPrintAnotherScannedBoxAndReusesAutoFollowDetailRead() {
        openLookup()
        compose.runOnIdle {
            vm.openLookupBox(7)
            vm.toggleMonitorAutoFollow()
            vm.startScanning()
        }
        await { vm.state.value.monitorDetailSnapshot?.box?.boxId == 7 }
        compose.runOnIdle { vm.onScanned("BOX-B") }
        await { vm.state.value.lookupMonitor.boxPrintTarget?.id == 8 }
        assertEquals(7, vm.state.value.monitorSelectedScope.boxId)
        assertEquals(listOf(7, 8), core.boxRequests.toList())

        compose.runOnIdle {
            vm.toggleMonitorAutoFollow()
            vm.onScanned("BOX-B")
        }
        await { vm.state.value.lookupMonitor.boxPrintTarget?.id == 8 && vm.state.value.monitorDetailSnapshot?.box?.boxId == 8 }
        assertEquals(listOf(7, 8, 8), core.boxRequests.toList())
    }

    @Test fun nonPrintableLookupBoxSettlesFromTheAutoFollowDetail() {
        openLookup()
        core.denySecondBoxPrint = true
        compose.runOnIdle {
            vm.openLookupBox(7)
            vm.startScanning()
        }
        await { vm.state.value.monitorDetailSnapshot?.box?.boxId == 7 }
        compose.runOnIdle { vm.onScanned("BOX-B") }
        await { vm.state.value.monitorDetailSnapshot?.box?.boxId == 8 }
        compose.runOnIdle { vm.openMonitorRegister() }
        await { vm.state.value.monitorSelectedScope.area == ScanJobMonitorAreas.LOOKUP }
        assertNull(vm.state.value.lookupMonitor.boxPrintTarget)
        assertEquals(listOf(7, 8), core.boxRequests.toList())
    }

    @Test fun replacingAnAutoFollowDetailStillResolvesTheLastScannedBox() {
        openLookup()
        core.holdFirstReadOfSecondBox = true
        compose.runOnIdle {
            vm.openLookupBox(7)
            vm.startScanning()
        }
        await { vm.state.value.monitorDetailSnapshot?.box?.boxId == 7 }
        compose.runOnIdle { vm.onScanned("BOX-B") }
        await { core.secondBoxReceived.count == 0L }
        compose.runOnIdle { vm.openLookupBox(7) }
        await {
            vm.state.value.lookupMonitor.boxPrintTarget?.id == 8 && vm.state.value.monitorDetailSnapshot?.box?.boxId == 7
        }
        assertEquals(2, core.boxRequests.count { it == 8 })
    }

    @Test fun drillDownReturnsToTheDisplayedPageWhenPagingWasInFlight() {
        openLookup()
        core.holdPageTwo = true
        compose.runOnIdle { vm.changeLookupPage(2) }
        await { core.secondPageReceived.count == 0L }
        compose.runOnIdle { vm.openLookupBox(7) }
        await { vm.state.value.monitorDetailSnapshot?.box?.boxId == 7 }
        val reads = core.restAreas.count { it == ScanJobMonitorAreas.LOOKUP }
        core.finishSecondPage.countDown()
        await { core.restAreas.count { it == ScanJobMonitorAreas.LOOKUP } > reads }
        compose.runOnIdle { vm.openMonitorRegister() }
        assertEquals(1, page()?.page)
    }

    @Test fun jobFinishingBetweenReadAndObservationReturnsToJobSelection() {
        core.finishOnObserve = true
        compose.runOnIdle { vm.selectScanJob(job) }
        await { core.observedAreas.isNotEmpty() && vm.state.value.selectedScanJob == null }
        assertTrue(core.restAreas.count { it == ScanJobMonitorAreas.LOOKUP } >= 2)
        assertFalse(vm.state.value.isScanning)
    }

    @Test fun transportLossRetainsScanSessionAndRetryResubscribes() {
        openLookup()
        compose.runOnIdle { vm.startScanning() }
        core.dropTransport()
        await { vm.state.value.monitorConnectionError != null }
        assertEquals(job.id, vm.state.value.selectedScanJob?.id)
        assertTrue(vm.state.value.isScanning)
        assertEquals(1, page()?.page)

        compose.runOnIdle { vm.retryMonitor() }
        await { core.observedAreas.size == 2 && !vm.state.value.monitorLoading }
        assertNull(vm.state.value.monitorConnectionError)
        assertTrue(vm.state.value.isScanning)
    }

    private fun openLookup() {
        compose.runOnIdle { vm.selectScanJob(job) }
        await { page() != null && core.observedAreas.isNotEmpty() && !vm.state.value.monitorLoading }
    }

    private fun page(): ScanJobLookupPage? = vm.state.value.lookupMonitor.snapshot?.lookupPage
    private fun await(condition: () -> Boolean) {
        try {
            compose.waitUntil(10_000) {
                shadowOf(Looper.getMainLooper()).idleFor(150, TimeUnit.MILLISECONDS)
                condition()
            }
        } catch (failure: ComposeTimeoutException) {
            val state = vm.state.value
            val errors = ShadowLog.getLogsForTag("MainViewModel").mapNotNull { it.throwable?.stackTraceToString() }
            throw AssertionError(
                "Job=${state.selectedScanJob?.id}, page=${page()?.page}, areas=${core.restAreas}, " +
                    "observes=${core.observedAreas}, calls=${core.hubCalls}, error=${state.monitorConnectionError}, " +
                    "logs=$errors", failure
            )
        }
    }

    private class LookupCore : AutoCloseable {
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        private val executor = Executors.newCachedThreadPool()
        private val moshi = Moshi.Builder().build()
        private val connections = ConcurrentHashMap<String, Connection>()
        private val newestConnection = AtomicInteger()
        private val box = ScanJobMonitorBox(boxId = 7, boxCode = "017", printableTemplates = listOf("WBR_BOX"))
        val url: String get() = "http://127.0.0.1:${server.address.port}/api/"
        val restAreas = CopyOnWriteArrayList<Int>()
        val followRequests = CopyOnWriteArrayList<Int>()
        val boxRequests = CopyOnWriteArrayList<Int>()
        val observedAreas = CopyOnWriteArrayList<Int>()
        val hubCalls = CopyOnWriteArrayList<String>()
        val confirmed: MutableSet<Int> = ConcurrentHashMap.newKeySet()
        val matchReceived = CountDownLatch(1)
        val finishMatch = CountDownLatch(1)
        val secondPageReceived = CountDownLatch(1)
        val finishSecondPage = CountDownLatch(1)
        val secondBoxReceived = CountDownLatch(1)
        private val finishSecondBox = CountDownLatch(1)
        @Volatile var holdMatch = false
        @Volatile var holdPageTwo = false
        @Volatile var denySecondBoxPrint = false
        @Volatile var holdFirstReadOfSecondBox = false
        @Volatile var finishOnObserve = false
        @Volatile private var active = true

        init {
            server.executor = executor
            server.createContext("/api/ScanJobs/1/monitor") { exchange ->
                exchange.use {
                    val query = exchange.query()
                    val area = query.getValue("area").toInt()
                    restAreas += area
                    val boxId = query["boxId"]?.toInt()
                    if (boxId != null) boxRequests += boxId
                    if (boxId == 8 && holdFirstReadOfSecondBox && boxRequests.count { it == 8 } == 1) {
                        secondBoxReceived.countDown()
                        check(finishSecondBox.await(10, TimeUnit.SECONDS))
                    }
                    val snapshot = ScanJobMonitorSnapshot(
                        scanJobId = 1,
                        area = area,
                        status = if (active) SCAN_JOB_STATUS_IN_PROGRESS else 20,
                        registerType = RegisterTypes.WBR,
                        companyId = RegisterTypes.WBR,
                        totalParcels = 52,
                        lookupFoundCount = confirmed.size,
                        lookupNotFoundCount = 51 - confirmed.size,
                        box = when (boxId) {
                            7 -> box
                            8 -> box.copy(
                                boxId = 8, boxCode = "018",
                                printableTemplates = box.printableTemplates.takeUnless { denySecondBoxPrint }.orEmpty()
                            )
                            else -> null
                        }
                    )
                    if (area == ScanJobMonitorAreas.LOOKUP) {
                        assertEquals("50", query["pageSize"])
                        val follow = query["followParcelId"]?.toInt()
                        if (follow != null) followRequests += follow
                        val match = follow?.takeIf { it in confirmed }
                        val page = match?.let { (it - 1) / 50 + 1 } ?: query.getValue("page").toInt()
                        if (page == 2 && holdPageTwo) {
                            secondPageReceived.countDown()
                            check(finishSecondPage.await(10, TimeUnit.SECONDS))
                        }
                        val rows = (1..51).drop((page - 1) * 50).take(50).map { id ->
                            ScanJobLookupParcel(ScanJobMonitorParcel(parcelId = id, parcelNumber = "P-$id"), id in confirmed)
                        }
                        snapshot.lookupPage = ScanJobLookupPage(page, 51, rows, match)
                    }
                    exchange.respond(200, moshi.adapter(ScanJobMonitorSnapshot::class.java).toJson(snapshot))
                }
            }
            server.createContext("/api/ScanJobs/scan") { exchange ->
                exchange.use {
                    val request = moshi.adapter(ScanRequest::class.java).fromJson(exchange.requestBody.reader().readText())!!
                    exchange.respond(200, moshi.adapter(ScanResultItem::class.java).toJson(scan(request)))
                }
            }
            server.createContext("/api/ScanJobs/in-progress") { exchange -> exchange.use { it.respond(200, "[]") } }
            server.createContext("/hubs/scan-jobs/negotiate") { exchange ->
                exchange.use {
                    val id = newestConnection.incrementAndGet().toString()
                    connections[id] = Connection()
                    exchange.respond(200, """{"negotiateVersion":1,"connectionId":"$id","connectionToken":"$id",
                        "availableTransports":[{"transport":"LongPolling","transferFormats":["Text"]}]}""")
                }
            }
            server.createContext("/hubs/scan-jobs") { exchange ->
                exchange.use {
                    val connection = connections.getValue(exchange.query().getValue("id"))
                    when (exchange.requestMethod) {
                        "GET" -> {
                            val message = if (connection.started.getAndSet(true)) {
                                connection.messages.poll(2, TimeUnit.SECONDS).orEmpty()
                            } else {
                                ""
                            }
                            if (message == DROP_TRANSPORT) exchange.respond(204) else exchange.respond(200, message)
                        }
                        "POST" -> {
                            exchange.requestBody.reader().readText().split(RECORD_SEPARATOR)
                                .filter(String::isNotBlank).forEach { handleHubMessage(connection, it) }
                            exchange.respond(200)
                        }
                        "DELETE" -> {
                            connection.messages.offer(DROP_TRANSPORT)
                            exchange.respond(202)
                        }
                    }
                }
            }
            server.start()
        }

        private fun scan(request: ScanRequest): ScanResultItem = when (request.code) {
            "MATCH" -> {
                if (holdMatch) {
                    matchReceived.countDown()
                    check(finishMatch.await(10, TimeUnit.SECONDS))
                }
                confirmed += 51
                ScanResultItem(1, 1, 0, ScannedItemSources.PARCEL_STICKER, listOf("P-51"), null, "confirmed",
                    followTarget = ScanJobMonitorFollowTarget(parcelId = 51))
            }
            "MISS" -> ScanResultItem(0, 1, 0, ScannedItemSources.PARCEL_STICKER, listOf("P-99"), null, "notTarget",
                followTarget = ScanJobMonitorFollowTarget(parcelId = 99))
            "BOX-B" -> ScanResultItem(0, 0, 1, ScannedItemSources.BOX_STICKER, listOf("018"), null, "noOutstanding",
                followTarget = ScanJobMonitorFollowTarget(ScanJobMonitorAreas.BOX, boxId = 8))
            else -> ScanResultItem(0, 0, 1, ScannedItemSources.BOX_STICKER, listOf("017"), null, "inspectBox",
                lookupCandidates = listOf(LookupScanCandidate(50, "P-50", "017")),
                followTarget = ScanJobMonitorFollowTarget(ScanJobMonitorAreas.BOX, boxId = 7))
        }

        private fun handleHubMessage(connection: Connection, json: String) {
            val message = moshi.adapter(Map::class.java).fromJson(json)!!
            if (message.containsKey("protocol")) {
                connection.send("{}")
                return
            }
            val target = message["target"] as? String ?: return
            hubCalls += target
            val invocation = message["invocationId"] ?: return
            if (target == "ObserveScanJob") {
                val scope = (message["arguments"] as List<*>).single() as Map<*, *>
                val area = (scope["area"] as Number).toInt()
                observedAreas += area
                if (finishOnObserve) {
                    active = false
                    connection.send("""{"type":3,"invocationId":"$invocation","error":"Job has finished"}""")
                    return
                }
                connection.send(invalidation(area))
            }
            connection.send("""{"type":3,"invocationId":"$invocation"}""")
        }

        fun invalidateLookup() = latestConnection().send(invalidation(ScanJobMonitorAreas.LOOKUP))
        fun dropTransport() { latestConnection().messages.offer(DROP_TRANSPORT) }

        private fun latestConnection() = connections.getValue(newestConnection.get().toString())
        private fun invalidation(area: Int) =
            """{"type":1,"target":"ScanJobMonitorSnapshot","arguments":[{"scanJobId":1,"area":$area,"status":15}]}"""

        override fun close() {
            finishMatch.countDown()
            finishSecondPage.countDown()
            finishSecondBox.countDown()
            connections.values.forEach { it.messages.offer(DROP_TRANSPORT) }
            server.stop(0)
            executor.shutdownNow()
        }

        private fun HttpExchange.query(): Map<String, String> =
            requestURI.rawQuery.orEmpty().split('&').filter(String::isNotBlank)
                .associate { it.substringBefore('=') to it.substringAfter('=') }

        private fun HttpExchange.respond(status: Int, body: String = "") {
            val bytes = body.toByteArray()
            responseHeaders.set("Content-Type", "application/json")
            sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
            if (bytes.isNotEmpty()) responseBody.write(bytes)
        }

        private class Connection {
            val started = AtomicBoolean()
            val messages = LinkedBlockingQueue<String>()
            fun send(json: String) { messages.offer(json + RECORD_SEPARATOR) }
        }
    }

    private companion object {
        const val RECORD_SEPARATOR = '\u001e'
        const val DROP_TRANSPORT = "transport closed"
        val job = ScanJob(
            id = 1, name = "Lookup", description = null, status = "15", type = "30",
            registerType = RegisterTypes.WBR, operation = SCAN_JOB_OPERATION_LOOKUP
        )
    }
}
