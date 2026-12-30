package com.example

import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PrintSheetConfig
import com.example.core.print.DirectImagePosition
import com.example.core.print.DirectImageScaling
import com.example.core.print.DirectPrintColorMode
import com.example.core.print.DirectPrintDocumentBuilder
import com.example.core.print.DirectPrintJobSettings
import com.example.core.print.DirectPrintQuality
import com.example.core.print.IppWireCodec
import com.example.core.print.PrinterProtocol
import com.example.core.scanner.DocumentSheetConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets

/**
 * Unit tests verifying the direct in-app printing engine (IPP wire codec, endpoint validation,
 * IEEE 1284 USB capability parsing, scaling/position geometry, and settings conversion).
 * No Android PrintManager dialog is ever invoked.
 */
class PrintInitiationTest {

    @Test
    fun ippGetPrinterAttributesEncodesValidRfc8010Header() {
        val packet = IppWireCodec.encodeGetPrinterAttributes("ipp://192.168.1.50:631/ipp/print", requestId = 42)
        assertTrue(packet.size > 20)
        assertEquals(1, packet[0].toInt()) // version major
        assertEquals(1, packet[1].toInt()) // version minor
        assertEquals(0x00, packet[2].toInt())
        assertEquals(0x0B, packet[3].toInt()) // Get-Printer-Attributes
        assertEquals(42, packet[7].toInt())
        assertEquals(0x03, packet.last().toInt()) // end-of-attributes-tag
    }

    @Test
    fun ippPrintJobHeaderIncludesAllConfiguredJobAttributes() {
        val settings = DirectPrintJobSettings(
            paperPresetId = PaperSizePreset.PHOTO_4X6.id,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.LANDSCAPE,
            colorMode = DirectPrintColorMode.MONOCHROME,
            copies = 3,
            quality = DirectPrintQuality.HIGH,
            scaling = DirectImageScaling.ACTUAL_SIZE
        )
        val header = IppWireCodec.encodePrintJobHeader(
            printerUri = "ipp://192.168.1.50:631/ipp/print",
            jobName = "PassportSheet",
            documentFormat = "application/pdf",
            settings = settings,
            bakeCopiesIntoDocument = false,
            minimalCompatibilityMode = false
        )
        val text = String(header, StandardCharsets.UTF_8)
        assertEquals(0x02, header[3].toInt()) // Print-Job
        assertTrue(text.contains("application/pdf"))
        assertTrue(text.contains("monochrome"))
        assertTrue(text.contains("na_index-4x6_4x6in"))
        assertTrue(text.contains("print-scaling"))
        assertTrue(text.contains("none"))
        assertTrue(text.contains("copies"))
        assertEquals(0x03, header.last().toInt())
    }

    @Test
    fun ippResponseParserReadsMultiValuedFormatsAndRangeOfInt() {
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        out.writeByte(2); out.writeByte(0) // IPP 2.0
        out.writeShort(0x0000) // successful-ok
        out.writeInt(7)
        out.writeByte(0x04) // printer-attributes-tag

        fun writeStr(tag: Int, name: String, value: String) {
            out.writeByte(tag)
            val nb = name.toByteArray(StandardCharsets.UTF_8)
            val vb = value.toByteArray(StandardCharsets.UTF_8)
            out.writeShort(nb.size); out.write(nb)
            out.writeShort(vb.size); out.write(vb)
        }

        writeStr(0x41, "printer-make-and-model", "Brother DCP-T730DW")
        writeStr(0x49, "document-format-supported", "application/pdf")
        writeStr(0x49, "", "image/jpeg") // multi-value continuation
        out.writeByte(0x23); out.writeShort("printer-state".length); out.writeBytes("printer-state"); out.writeShort(4); out.writeInt(3)
        out.writeByte(0x22); out.writeShort("color-supported".length); out.writeBytes("color-supported"); out.writeShort(1); out.writeByte(1)
        out.writeByte(0x33); out.writeShort("copies-supported".length); out.writeBytes("copies-supported"); out.writeShort(8); out.writeInt(1); out.writeInt(99)
        out.writeByte(0x03)

        val resp = IppWireCodec.parseResponse(baos.toByteArray())
        assertTrue(resp.isSuccess)
        assertEquals("Brother DCP-T730DW", resp.makeAndModel)
        assertEquals(listOf("application/pdf", "image/jpeg"), resp.documentFormatsSupported)
        assertEquals(3, resp.printerStateCode)
        assertEquals("Idle • Ready", resp.printerStateLabel())
        assertTrue(resp.supportsColor)
        assertEquals(99, resp.maxCopies)
    }

    @Test
    fun ippResponseReportsUnsupportedAttributeErrorForFallbackRetry() {
        val baos = ByteArrayOutputStream()
        val out = DataOutputStream(baos)
        out.writeByte(1); out.writeByte(1)
        out.writeShort(0x040B) // client-error-attributes-or-values-not-supported
        out.writeInt(3)
        out.writeByte(0x03)

        val resp = IppWireCodec.parseResponse(baos.toByteArray())
        assertFalse(resp.isSuccess)
        assertTrue(resp.isUnsupportedAttributeError)
    }

    @Test
    fun parsesIeee1284UsbDeviceIdAndMediaKeywords() {
        val parsed = IppWireCodec.parseIeee1284DeviceId("MFG:Brother;MDL:DCP-T730DW;CMD:PDF,JPEG,PWG;")
        assertEquals("Brother", parsed["MFG"])
        assertEquals("DCP-T730DW", parsed["MDL"])
        assertEquals("PDF,JPEG,PWG", parsed["CMD"])

        assertEquals("iso_a4_210x297mm", IppWireCodec.resolveIppMediaKeyword(210.0, 297.0))
        assertEquals("na_letter_8.5x11in", IppWireCodec.resolveIppMediaKeyword(215.9, 279.4))
        assertEquals("na_index-4x6_4x6in", IppWireCodec.resolveIppMediaKeyword(152.4, 101.6))
    }

    @Test
    fun normalizesManualPrinterEndpointsSafely() {
        val ipp = IppWireCodec.normalizePrinterEndpoint("Brother", PrinterProtocol.IPP, "http://192.168.1.40:631/ipp/print", 631, "ipp/print")
        assertNotNull(ipp)
        assertEquals("192.168.1.40", ipp!!.host)
        assertEquals("/ipp/print", ipp.resourcePath)
        assertEquals("ipp://192.168.1.40:631/ipp/print", ipp.endpointUri())

        val invalid = IppWireCodec.normalizePrinterEndpoint("Bad", PrinterProtocol.IPP, "   ", 631, "/ipp/print")
        assertNull(invalid)
    }

    @Test
    fun directPlacementMathRespectsScalingMarginsAndPosition() {
        // Actual 100% centered on A4 with 0 margins
        val actual = DirectPrintDocumentBuilder.computePlacementRect(
            sourceWidthPt = 200f, sourceHeightPt = 300f,
            pageWidthPt = 595f, pageHeightPt = 842f,
            marginLeftPt = 0f, marginTopPt = 0f, marginRightPt = 0f, marginBottomPt = 0f,
            scaling = DirectImageScaling.ACTUAL_SIZE,
            position = DirectImagePosition.CENTER
        )
        assertEquals(200f, actual.width, 0.01f)
        assertEquals(300f, actual.height, 0.01f)
        assertEquals((595f - 200f) / 2f, actual.left, 0.01f)
        assertEquals((842f - 300f) / 2f, actual.top, 0.01f)

        // Fit inside 20pt margins, Top-Left aligned
        val fit = DirectPrintDocumentBuilder.computePlacementRect(
            sourceWidthPt = 100f, sourceHeightPt = 200f,
            pageWidthPt = 400f, pageHeightPt = 440f,
            marginLeftPt = 20f, marginTopPt = 20f, marginRightPt = 20f, marginBottomPt = 20f,
            scaling = DirectImageScaling.FIT_TO_PAGE,
            position = DirectImagePosition.TOP_LEFT
        )
        assertEquals(200f, fit.width, 0.01f)
        assertEquals(400f, fit.height, 0.01f)
        assertEquals(20f, fit.left, 0.01f)
        assertEquals(20f, fit.top, 0.01f)

        // Fill covers entire printable box
        val fill = DirectPrintDocumentBuilder.computePlacementRect(
            sourceWidthPt = 100f, sourceHeightPt = 200f,
            pageWidthPt = 400f, pageHeightPt = 400f,
            marginLeftPt = 0f, marginTopPt = 0f, marginRightPt = 0f, marginBottomPt = 0f,
            scaling = DirectImageScaling.FILL_PAGE,
            position = DirectImagePosition.CENTER
        )
        assertEquals(400f, fill.width, 0.01f)
        assertEquals(800f, fill.height, 0.01f)
    }

    @Test
    fun directSettingsDeriveFromSheetAndDocumentConfigs() {
        val sheetCfg = PrintSheetConfig(paperPresetId = PaperSizePreset.PHOTO_4X6.id, paperWidthMm = 101.6, paperHeightMm = 152.4)
        val ds1 = DirectPrintJobSettings.fromSheetConfig(sheetCfg)
        assertEquals(PaperSizePreset.PHOTO_4X6.id, ds1.paperPresetId)
        assertEquals(DirectImageScaling.ACTUAL_SIZE, ds1.scaling)

        val docCfg = DocumentSheetConfig()
        val ds2 = DirectPrintJobSettings.fromDocumentConfig(docCfg)
        assertEquals(PaperSizePreset.A4.id, ds2.paperPresetId)
        assertEquals(DirectPrintColorMode.COLOR, ds2.colorMode)
    }
}
