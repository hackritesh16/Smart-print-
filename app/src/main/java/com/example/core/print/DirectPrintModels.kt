package com.example.core.print

import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PrintSheetConfig
import com.example.core.scanner.DocumentSheetConfig
import com.squareup.moshi.JsonClass

enum class PrinterProtocol(
    val label: String,
    val shortLabel: String,
    val defaultPort: Int,
    val defaultPath: String
) {
    IPP("Wi-Fi / IPP (Recommended)", "Wi-Fi IPP", 631, "/ipp/print"),
    IPPS("Wi-Fi / IPPS (TLS)", "Wi-Fi IPPS", 631, "/ipp/print"),
    RAW_9100("Network RAW TCP (9100)", "RAW 9100", 9100, ""),
    USB_OTG("USB OTG Direct", "USB OTG", 0, "")
}

enum class DirectPrintColorMode(val label: String, val ippValue: String) {
    COLOR("Color", "color"),
    MONOCHROME("B&W", "monochrome")
}

enum class DirectPrintQuality(
    val label: String,
    val renderDpi: Int,
    val ippQuality: Int,
    val isInkSave: Boolean
) {
    DRAFT("Draft", 150, 3, true),
    NORMAL("Normal", 200, 4, false),
    HIGH("High", 300, 5, false),
    BEST("Best", 300, 5, false)
}

enum class DirectImageScaling(val label: String, val ippScaling: String) {
    ACTUAL_SIZE("Actual 100%", "none"),
    FIT_TO_PAGE("Fit", "fit"),
    FILL_PAGE("Fill", "fill")
}

enum class DirectImagePosition(val label: String) {
    CENTER("Center"),
    TOP_LEFT("Top-Left"),
    TOP_CENTER("Top-Center"),
    BOTTOM_CENTER("Bottom-Center")
}

data class DirectPaperOption(
    val presetId: String,
    val label: String,
    val widthMm: Double,
    val heightMm: Double
) {
    companion object {
        val ALL = listOf(
            DirectPaperOption(PaperSizePreset.A4.id, "A4", 210.0, 297.0),
            DirectPaperOption(PaperSizePreset.PHOTO_4X6.id, "4×6\"", 101.6, 152.4),
            DirectPaperOption(PaperSizePreset.PHOTO_5X7.id, "5×7\"", 127.0, 177.8),
            DirectPaperOption(PaperSizePreset.US_LETTER.id, "Letter", 215.9, 279.4),
            DirectPaperOption("paper_legal", "Legal", 215.9, 355.6),
            DirectPaperOption("paper_a5", "A5", 148.0, 210.0),
            DirectPaperOption("paper_3_5x5", "3.5×5\"", 88.9, 127.0),
            DirectPaperOption("paper_8x10", "8×10\"", 203.2, 254.0)
        )
    }
}

@JsonClass(generateAdapter = true)
data class DirectPrintJobSettings(
    val paperPresetId: String = PaperSizePreset.A4.id,
    val paperWidthMm: Double = 210.0,
    val paperHeightMm: Double = 297.0,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val colorMode: DirectPrintColorMode = DirectPrintColorMode.COLOR,
    val copies: Int = 1,
    val quality: DirectPrintQuality = DirectPrintQuality.HIGH,
    val marginTopMm: Double = 0.0,
    val marginBottomMm: Double = 0.0,
    val marginLeftMm: Double = 0.0,
    val marginRightMm: Double = 0.0,
    val scaling: DirectImageScaling = DirectImageScaling.ACTUAL_SIZE,
    val position: DirectImagePosition = DirectImagePosition.CENTER
) {
    val effectiveWidthMm: Double
        get() {
            val s = minOf(paperWidthMm, paperHeightMm)
            val l = maxOf(paperWidthMm, paperHeightMm)
            return if (orientation == PageOrientation.PORTRAIT) s else l
        }

    val effectiveHeightMm: Double
        get() {
            val s = minOf(paperWidthMm, paperHeightMm)
            val l = maxOf(paperWidthMm, paperHeightMm)
            return if (orientation == PageOrientation.PORTRAIT) l else s
        }

    val hasMargins: Boolean
        get() = marginTopMm > 0.05 || marginBottomMm > 0.05 || marginLeftMm > 0.05 || marginRightMm > 0.05

    fun paperLabel(): String =
        DirectPaperOption.ALL.firstOrNull { it.presetId == paperPresetId }?.label
            ?: "${paperWidthMm.toInt()}×${paperHeightMm.toInt()} mm"

    fun compactSummary(): String {
        val orient = if (orientation == PageOrientation.PORTRAIT) "Portrait" else "Landscape"
        return "${paperLabel()} • $orient • ${colorMode.label} • ${copies}× • ${quality.label}"
    }

    companion object {
        fun fromSheetConfig(config: PrintSheetConfig): DirectPrintJobSettings {
            return DirectPrintJobSettings(
                paperPresetId = config.paperPresetId,
                paperWidthMm = config.paperWidthMm,
                paperHeightMm = config.paperHeightMm,
                orientation = config.orientation,
                colorMode = DirectPrintColorMode.COLOR,
                copies = 1,
                quality = DirectPrintQuality.HIGH,
                // SheetRenderer already bakes the sheet's exact photo margins into the PDF page.
                marginTopMm = 0.0,
                marginBottomMm = 0.0,
                marginLeftMm = 0.0,
                marginRightMm = 0.0,
                scaling = DirectImageScaling.ACTUAL_SIZE,
                position = DirectImagePosition.CENTER
            )
        }

        fun fromDocumentConfig(config: DocumentSheetConfig): DirectPrintJobSettings {
            return DirectPrintJobSettings(
                paperPresetId = config.paperPresetId,
                paperWidthMm = config.paperWidthMm,
                paperHeightMm = config.paperHeightMm,
                orientation = config.orientation,
                colorMode = DirectPrintColorMode.COLOR,
                copies = 1,
                quality = DirectPrintQuality.HIGH,
                marginTopMm = 0.0,
                marginBottomMm = 0.0,
                marginLeftMm = 0.0,
                marginRightMm = 0.0,
                scaling = DirectImageScaling.ACTUAL_SIZE,
                position = DirectImagePosition.CENTER
            )
        }
    }
}

@JsonClass(generateAdapter = true)
data class PrinterDevice(
    val id: String,
    val name: String,
    val protocol: PrinterProtocol,
    val host: String = "",
    val port: Int = protocol.defaultPort,
    val resourcePath: String = protocol.defaultPath,
    val usbDeviceName: String = "",
    val usbVendorId: Int = 0,
    val usbProductId: Int = 0,
    val isSaved: Boolean = false
) {
    fun normalizedPath(): String {
        if (protocol != PrinterProtocol.IPP && protocol != PrinterProtocol.IPPS) return ""
        val trimmed = resourcePath.trim()
        if (trimmed.isEmpty()) return "/ipp/print"
        return if (trimmed.startsWith("/")) trimmed else "/$trimmed"
    }

    fun endpointUri(): String = when (protocol) {
        PrinterProtocol.IPP -> "ipp://$host:$port${normalizedPath()}"
        PrinterProtocol.IPPS -> "ipps://$host:$port${normalizedPath()}"
        PrinterProtocol.RAW_9100 -> "socket://$host:$port"
        PrinterProtocol.USB_OTG -> "usb://$usbVendorId:$usbProductId"
    }

    fun httpUrl(): String = when (protocol) {
        PrinterProtocol.IPP -> "http://$host:$port${normalizedPath()}"
        PrinterProtocol.IPPS -> "https://$host:$port${normalizedPath()}"
        else -> endpointUri()
    }

    fun subtitle(): String = when (protocol) {
        PrinterProtocol.IPP, PrinterProtocol.IPPS -> "$host:$port${normalizedPath()}"
        PrinterProtocol.RAW_9100 -> "$host:$port (RAW TCP)"
        PrinterProtocol.USB_OTG -> "USB OTG • ${usbDeviceName.ifBlank { "$usbVendorId:$usbProductId" }}"
    }
}

data class PrinterCapabilities(
    val isOnline: Boolean,
    val stateLabel: String,
    val stateReasons: List<String> = emptyList(),
    val makeAndModel: String? = null,
    val documentFormatsSupported: List<String> = emptyList(),
    val supportsPdf: Boolean = false,
    val supportsJpeg: Boolean = false,
    val supportsColor: Boolean = true,
    val maxCopies: Int = 1,
    val ieee1284DeviceId: String? = null,
    val compatibilityNote: String? = null
) {
    fun preferredDocumentFormat(): String? = when {
        supportsPdf -> "application/pdf"
        supportsJpeg -> "image/jpeg"
        else -> null
    }
}

enum class PrintJobPhase {
    IDLE,
    CONNECTING,
    CHECKING_PRINTER,
    RENDERING,
    TRANSMITTING,
    MONITORING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DirectPrintJobState(
    val phase: PrintJobPhase = PrintJobPhase.IDLE,
    val jobName: String = "",
    val printerName: String = "",
    val progress: Float = 0f,
    val statusMessage: String = "",
    val errorDetails: String? = null,
    val ippJobId: Int? = null,
    val ippJobState: String? = null
) {
    val isActive: Boolean
        get() = phase == PrintJobPhase.CONNECTING ||
            phase == PrintJobPhase.CHECKING_PRINTER ||
            phase == PrintJobPhase.RENDERING ||
            phase == PrintJobPhase.TRANSMITTING ||
            phase == PrintJobPhase.MONITORING

    val isVisible: Boolean
        get() = phase != PrintJobPhase.IDLE
}
