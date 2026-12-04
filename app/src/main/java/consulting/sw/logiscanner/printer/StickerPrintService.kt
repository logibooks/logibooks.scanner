// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.printer

import android.util.Log
import consulting.sw.logiscanner.net.LabelPrintPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class StickerPrintResult {
    object Success : StickerPrintResult()
    object MissingPrinter : StickerPrintResult()
    object PermissionMissing : StickerPrintResult()
    data class PrinterNotFound(val address: String) : StickerPrintResult()
    data class InvalidSticker(
        val message: String,
        val contentOverflow: Boolean = false
    ) : StickerPrintResult()
    data class Failed(val message: String?, val cause: Exception) : StickerPrintResult()
}

internal class StickerPrintService(
    private val renderer: PrinterTestPageRenderer,
    private val client: StickerPrinterClient,
    private val tajikistanRenderer: TajikistanExportStickerRenderer = TajikistanExportStickerRenderer(),
    private val parcelStickerRenderer: ParcelStickerRenderer = ParcelStickerRenderer()
) {
    private val mutex = Mutex()

    suspend fun listBondedPrinters(): List<BluetoothPrinterDevice> = client.listBondedPrinters()

    suspend fun printTestPage(address: String, title: String): PrinterTestReport {
        val timing = PrinterTestTiming()
        return try {
            timing.withQueueLock(mutex) {
                val payload = timing.measure(PrinterTestStage.PREPARE) { renderer.renderTestPage(title) }
                client.printTest(address, payload, timing)
            }
            timing.report()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            val error = when (failure) {
                is PrinterTestFailure -> failure.error
                is PrinterPermissionMissingException, is SecurityException -> PrinterTestError.PERMISSION
                is PrinterNotFoundException -> PrinterTestError.PRINTER_NOT_FOUND
                is PrinterUnavailableException -> PrinterTestError.CONNECTION
                else -> PrinterTestError.OTHER
            }
            if (failure !is PrinterTestFailure) Log.w("PrinterTest", "Printer test failed", failure)
            timing.report(error)
        }
    }

    suspend fun printTajikistanExportSticker(
        address: String?,
        sticker: TajikistanExportSticker
    ): StickerPrintResult {
        return printRendered(address) {
            tajikistanRenderer.render(sticker)
        }
    }

    suspend fun printParcelSticker(address: String?, sticker: ParcelSticker): StickerPrintResult {
        return printRendered(address) {
            parcelStickerRenderer.render(sticker)
        }
    }

    suspend fun printServerSticker(
        address: String?,
        template: String,
        loadLabel: suspend () -> LabelPrintPayload
    ): StickerPrintResult = printRendered(address) {
        loadLabel().decodeTspl(template)
    }

    suspend fun printTajikistanInvoice(address: String, payload: ByteArray): StickerPrintResult =
        printRendered(address) { payload }

    private suspend fun printRendered(
        address: String?,
        renderPayload: suspend () -> ByteArray
    ): StickerPrintResult {
        if (address.isNullOrBlank()) {
            return StickerPrintResult.MissingPrinter
        }

        val send = client.preparePrint(address)
        return mutex.withLock {
            try {
                val payload = renderPayload()
                currentCoroutineContext().ensureActive()
                send(payload)
                StickerPrintResult.Success
            } catch (ex: CancellationException) {
                throw ex
            } catch (_: PrinterPermissionMissingException) {
                StickerPrintResult.PermissionMissing
            } catch (ex: PrinterNotFoundException) {
                StickerPrintResult.PrinterNotFound(ex.address)
            } catch (ex: TajikistanStickerOverflowException) {
                StickerPrintResult.InvalidSticker(ex.message.orEmpty(), contentOverflow = true)
            } catch (ex: IllegalArgumentException) {
                StickerPrintResult.InvalidSticker(ex.message.orEmpty())
            } catch (ex: Exception) {
                StickerPrintResult.Failed(ex.message, ex)
            }
        }
    }
}
