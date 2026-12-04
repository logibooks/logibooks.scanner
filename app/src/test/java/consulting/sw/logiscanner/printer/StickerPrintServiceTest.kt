// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.printer

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StickerPrintServiceTest {

    @Test
    fun boxPrintingSendsServerBytesAndRejectsInvalidPayloads() = runTest {
        val client = RecordingClient()
        val service = StickerPrintService(PrinterTestPageRenderer(), client)
        val payload = "SIZE 58 mm,40 mm\r\nQRCODE server bytes\r\nPRINT 1,1\r\n"
        val label = consulting.sw.logiscanner.net.LabelPrintPayload("WBR_BOX", java.util.Base64.getEncoder().encodeToString(payload.toByteArray()), "TSPL", 58, 40)
        assertEquals(StickerPrintResult.Success, service.printServerSticker("AA:BB", "WBR_BOX") { label })
        assertEquals(payload, client.prints.single().payload)
        assertEquals(StickerPrintResult.MissingPrinter, service.printServerSticker(null, "WBR_BOX") { error("Must not fetch") })
        for (invalid in listOf(label.copy(template = "WBRN"), label.copy(language = "ZPL"), label.copy(widthMm = 40),
            label.copy(heightMm = 58), label.copy(contentBase64 = "!"), label.copy(contentBase64 = ""))) {
            assertTrue(service.printServerSticker("AA:BB", "WBR_BOX") { invalid } is StickerPrintResult.InvalidSticker)
        }
        assertEquals(1, client.prints.size)
        assertTrue(service.printServerSticker("AA:BB", "WBR_BOX") { throw IOException("offline") } is StickerPrintResult.Failed)
        try {
            service.printServerSticker("AA:BB", "WBR_BOX") { throw kotlinx.coroutines.CancellationException("cancelled") }
            error("Cancellation must propagate")
        } catch (_: kotlinx.coroutines.CancellationException) { }
    }

    @Test
    fun printTajikistanExportStickerSendsVectorAndBarcodePayload() = runTest {
        val client = RecordingClient()
        val service = StickerPrintService(PrinterTestPageRenderer(), client)

        val result = service.printTajikistanExportSticker("AA:BB", printableSticker())

        assertEquals(StickerPrintResult.Success, result)
        assertTrue(!client.prints.single().payload.contains("BITMAP"))
        assertTrue(client.prints.single().payload.contains("CODEPAGE 1251"))
        assertTrue(client.prints.single().payload.contains("TEXT "))
        assertTrue(client.prints.single().payload.contains("BARCODE"))
        assertTrue(client.prints.single().payload.contains("\"40856360164\""))
    }

    @Test
    fun printParcelStickerSendsWbrNPayload() = runTest {
        val client = RecordingClient()
        val service = StickerPrintService(PrinterTestPageRenderer(), client)

        val result = service.printParcelSticker(
            "AA:BB",
            ParcelSticker.WbrN("39639934424")
        )

        assertEquals(StickerPrintResult.Success, result)
        assertTrue(!client.prints.single().payload.contains("BITMAP"))
        assertTrue(client.prints.single().payload.contains("CODEPAGE 1251"))
        assertTrue(client.prints.single().payload.contains("QRCODE"))
        assertTrue(client.prints.single().payload.contains("\"39639934424\""))
    }

    @Test
    fun ozonPrintUsesTheExpectedTemplateAndNeverSendsAfterCanceledFetch() = runTest {
        val client = RecordingClient()
        val service = StickerPrintService(PrinterTestPageRenderer(), client)
        val payload = "SIZE 58 mm,40 mm\r\nPRINT 1,1\r\n"
        for (template in listOf("OZON_BOX", "OZON")) {
            val label = consulting.sw.logiscanner.net.LabelPrintPayload(template,
                java.util.Base64.getEncoder().encodeToString(payload.toByteArray()), "TSPL", 58, 40)
            assertEquals(StickerPrintResult.Success, service.printServerSticker("AA:BB", template) { label })
            val canceled = async {
                service.printServerSticker("AA:BB", template) {
                    kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]!!.cancel()
                    label
                }
            }
            canceled.join()
            assertTrue(canceled.isCancelled)
        }
        assertEquals(listOf(payload, payload), client.prints.map { it.payload })
    }

    @Test
    fun printMapsKnownFailures() = runTest {
        assertEquals(
            StickerPrintResult.PermissionMissing,
            StickerPrintService(PrinterTestPageRenderer(), FailingClient(PrinterPermissionMissingException()))
                .printParcelSticker("AA:BB", ParcelSticker.WbrN("15"))
        )
        assertEquals(
            StickerPrintResult.PrinterNotFound("AA:BB"),
            StickerPrintService(PrinterTestPageRenderer(), FailingClient(PrinterNotFoundException("AA:BB")))
                .printParcelSticker("AA:BB", ParcelSticker.WbrN("15"))
        )
        assertTrue(
            StickerPrintService(PrinterTestPageRenderer(), RecordingClient())
                .printParcelSticker("AA:BB", ParcelSticker.WbrN("bad\"code")) is StickerPrintResult.InvalidSticker
        )
        assertTrue(
            StickerPrintService(PrinterTestPageRenderer(), FailingClient(IOException("boom")))
                .printParcelSticker("AA:BB", ParcelSticker.WbrN("15")) is StickerPrintResult.Failed
        )
    }

    @Test
    fun printSerializesParcelAndTajikistanCallsThroughOneMutex() = runTest {
        val client = DelayingClient()
        val service = StickerPrintService(PrinterTestPageRenderer(), client)

        awaitAll(
            async { service.printParcelSticker("AA:BB", ParcelSticker.WbrN("15")) },
            async { service.printTajikistanExportSticker("AA:BB", printableSticker()) }
        )

        assertEquals(1, client.maxActiveCalls)
        assertEquals(2, client.calls)
    }

    private data class PrintCall(
        val address: String,
        val payload: String
    )

    private class RecordingClient : StickerPrinterClient {
        val prints = mutableListOf<PrintCall>()

        override suspend fun listBondedPrinters(): List<BluetoothPrinterDevice> = emptyList()

        override suspend fun print(address: String, payload: ByteArray) {
            prints += PrintCall(address, payload.toString(Charsets.UTF_8))
        }
    }

    private class FailingClient(private val exception: Exception) : StickerPrinterClient {
        override suspend fun listBondedPrinters(): List<BluetoothPrinterDevice> = emptyList()

        override suspend fun print(address: String, payload: ByteArray) {
            throw exception
        }
    }

    private class DelayingClient : StickerPrinterClient {
        var calls = 0
        var maxActiveCalls = 0
        private var activeCalls = 0

        override suspend fun listBondedPrinters(): List<BluetoothPrinterDevice> = emptyList()

        override suspend fun print(address: String, payload: ByteArray) {
            calls += 1
            activeCalls += 1
            maxActiveCalls = maxOf(maxActiveCalls, activeCalls)
            delay(25)
            activeCalls -= 1
        }
    }
}
