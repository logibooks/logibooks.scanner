// Copyright (C) 2026 Maxim [maxirmx] Samsonov (www.sw.consulting)
// All rights reserved.
// This file is a part of LogiScanner application

package consulting.sw.logiscanner.printer

internal class PrinterTestPageRenderer {
    internal fun renderTestPage(title: String): ByteArray = listOf(
        "SIZE ${STICKER_WIDTH_MM} mm,${STICKER_HEIGHT_MM} mm",
        "GAP 2 mm,0 mm",
        "DENSITY 8",
        "DIRECTION 1",
        "REFERENCE 0,0",
        "CODEPAGE 1251",
        "CLS",
        centeredTestText(title, TEST_FIRST_LINE_Y_DOTS),
        centeredTestText("Проверка принтера", TEST_FIRST_LINE_Y_DOTS + TEST_LINE_SPACING_DOTS),
        "PRINT 1,1"
    ).joinToString("\r\n", postfix = "\r\n").toByteArray(charset("windows-1251"))

    private fun centeredTestText(value: String, y: Int): String =
        "TEXT ${STICKER_WIDTH_DOTS / 2},$y,\"3\",0,1,1,2,\"${normalizeCode(value)}\""

    private fun normalizeCode(code: String): String {
        val value = code.trim()
        require(value.isNotEmpty()) { "Sticker code must not be blank" }
        require(value.none { it == '"' || it.code < 0x20 || it.code == 0x7F }) {
            "Sticker code must not contain quotes or control characters"
        }
        return value
    }

    private companion object {
        const val STICKER_WIDTH_MM = 58
        const val STICKER_HEIGHT_MM = 40
        // RE310/TSPL coordinates are dots; these defaults target 203 dpi sticker stock.
        const val STICKER_WIDTH_DOTS = 464
        const val STICKER_HEIGHT_DOTS = 320
        const val TEST_FONT_HEIGHT_DOTS = 24
        const val TEST_LINE_SPACING_DOTS = 40
        const val TEST_FIRST_LINE_Y_DOTS = (STICKER_HEIGHT_DOTS - TEST_LINE_SPACING_DOTS - TEST_FONT_HEIGHT_DOTS) / 2
    }
}
