package com.example.core.print

import android.print.PrintAttributes
import com.example.core.model.PageOrientation
import com.example.core.units.UnitConverter
import com.squareup.moshi.JsonClass

enum class PrintOrientation(val label: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape");

    fun toPageOrientation(): PageOrientation = when (this) {
        PORTRAIT -> PageOrientation.PORTRAIT
        LANDSCAPE -> PageOrientation.LANDSCAPE
    }
}

enum class DuplexMode(val label: String, val shortLabel: String) {
    ONE_SIDED("Print on one side", "One-sided"),
    TWO_SIDED_LONG_EDGE("Print on two sides (Flip long edge)", "Long edge"),
    TWO_SIDED_SHORT_EDGE("Print on two sides (Flip short edge)", "Short edge");

    fun toAndroidDuplexMode(): Int = when (this) {
        ONE_SIDED -> PrintAttributes.DUPLEX_MODE_NONE
        TWO_SIDED_LONG_EDGE -> PrintAttributes.DUPLEX_MODE_LONG_EDGE
        TWO_SIDED_SHORT_EDGE -> PrintAttributes.DUPLEX_MODE_SHORT_EDGE
    }
}

enum class CollationMode(val label: String, val example: String) {
    OFF("Off", "1,1,1 / 2,2,2 / 3,3,3"),
    ON("On", "1,2,3 / 1,2,3 / 1,2,3")
}

enum class PagesPerSheet(val count: Int, val label: String) {
    ONE(1, "1"),
    TWO(2, "2"),
    FOUR(4, "4"),
    NINE(9, "9"),
    SIXTEEN(16, "16")
}

enum class PrintPaperSize(
    val id: String,
    val label: String,
    val dimensionsLabel: String,
    val widthMm: Double,
    val heightMm: Double
) {
    A4(
        id = "paper_a4",
        label = "A4",
        dimensionsLabel = "8.27\" × 11.69\" (210 × 297 mm)",
        widthMm = 210.0,
        heightMm = 297.0
    ),
    LETTER(
        id = "paper_letter",
        label = "Letter",
        dimensionsLabel = "8.5\" × 11\" (215.9 × 279.4 mm)",
        widthMm = 215.9,
        heightMm = 279.4
    ),
    LEGAL(
        id = "paper_legal",
        label = "Legal",
        dimensionsLabel = "8.5\" × 14\" (215.9 × 355.6 mm)",
        widthMm = 215.9,
        heightMm = 355.6
    ),
    A5(
        id = "paper_a5",
        label = "A5",
        dimensionsLabel = "5.83\" × 8.27\" (148 × 210 mm)",
        widthMm = 148.0,
        heightMm = 210.0
    ),
    PHOTO_4X6(
        id = "paper_4x6",
        label = "4 × 6 in Photo",
        dimensionsLabel = "4\" × 6\" (101.6 × 152.4 mm)",
        widthMm = 101.6,
        heightMm = 152.4
    ),
    PHOTO_5X7(
        id = "paper_5x7",
        label = "5 × 7 in Photo",
        dimensionsLabel = "5\" × 7\" (127 × 177.8 mm)",
        widthMm = 127.0,
        heightMm = 177.8
    ),
    PHOTO_3_5X5(
        id = "paper_3_5x5",
        label = "3.5 × 5 in Photo",
        dimensionsLabel = "3.5\" × 5\" (88.9 × 127 mm)",
        widthMm = 88.9,
        heightMm = 127.0
    ),
    PHOTO_8X10(
        id = "paper_8x10",
        label = "8 × 10 in Photo",
        dimensionsLabel = "8\" × 10\" (203.2 × 254 mm)",
        widthMm = 203.2,
        heightMm = 254.0
    );

    fun toMediaSize(orientation: PrintOrientation): PrintAttributes.MediaSize {
        val base = when (this) {
            A4 -> PrintAttributes.MediaSize.ISO_A4
            LETTER -> PrintAttributes.MediaSize.NA_LETTER
            LEGAL -> PrintAttributes.MediaSize.NA_LEGAL
            A5 -> PrintAttributes.MediaSize.ISO_A5
            PHOTO_4X6 -> PrintAttributes.MediaSize.NA_INDEX_4X6
            PHOTO_5X7 -> PrintAttributes.MediaSize("SMART_PRINT_5X7", "5 × 7 in Photo", 5000, 7000)
            PHOTO_3_5X5 -> PrintAttributes.MediaSize("SMART_PRINT_3_5X5", "3.5 × 5 in Photo", 3500, 5000)
            PHOTO_8X10 -> PrintAttributes.MediaSize("SMART_PRINT_8X10", "8 × 10 in Photo", 8000, 10000)
        }
        return if (orientation == PrintOrientation.LANDSCAPE) base.asLandscape() else base.asPortrait()
    }
}

enum class PaperType(val label: String, val subtitle: String) {
    PLAIN_PAPER("Plain Paper", "Standard 70–100 GSM bond paper"),
    INKJET_PAPER("Inkjet Paper", "Coated everyday inkjet sheets"),
    GLOSSY_PHOTO_PAPER("Glossy Photo Paper", "e.g., Brother BP71 / Compu Color 180 GSM"),
    MATTE_PAPER("Matte Paper", "e.g., Brother BP60 matte photo"),
    OTHER_PHOTO_PAPER("Other Photo Paper", "Glossy / third-party photo stock")
}

enum class OutputQuality(
    val label: String,
    val description: String,
    val resolutionDpi: Int,
    val renderDpiCap: Int
) {
    BEST("Best", "Maximum photo detail (600 DPI hint)", 600, 300),
    HIGH("High", "Crisp text & vivid color (300 DPI)", 300, 300),
    NORMAL("Normal", "Balanced speed & quality (200 DPI)", 200, 200),
    INK_SAVE("Ink Save Mode", "Lighter contrast to reduce ink usage", 150, 150)
}

enum class PrintColorMode(val label: String) {
    COLOR("Color"),
    GRAYSCALE("Grayscale / Monochrome");

    fun toAndroidColorMode(): Int = when (this) {
        COLOR -> PrintAttributes.COLOR_MODE_COLOR
        GRAYSCALE -> PrintAttributes.COLOR_MODE_MONOCHROME
    }
}

enum class BindingOption(val label: String, val subtitle: String) {
    NONE("None", "Standard full-sheet layout"),
    LEFT_BINDING("Left Binding", "Extra margin on left (alternates for duplex)"),
    RIGHT_BINDING("Right Binding", "Extra margin on right (alternates for duplex)"),
    TOP_BINDING("Top Binding", "Extra margin on top (alternates for duplex)"),
    BOTTOM_BINDING("Bottom Binding", "Extra margin on bottom (alternates for duplex)"),
    BOOKLET("Booklet", "Saddle-stitch 2-up signature order"),
    BOOKLET_REVERSE_FLIP("Booklet Reverse Flip", "Booklet with back sides rotated 180°")
}

@JsonClass(generateAdapter = true)
data class PrintSettings(
    val orientation: PrintOrientation = PrintOrientation.PORTRAIT,
    val duplexMode: DuplexMode = DuplexMode.ONE_SIDED,
    val collation: CollationMode = CollationMode.ON,
    val pagesPerSheet: PagesPerSheet = PagesPerSheet.ONE,
    val paperSize: PrintPaperSize = PrintPaperSize.A4,
    val paperType: PaperType = PaperType.PLAIN_PAPER,
    val outputQuality: OutputQuality = OutputQuality.NORMAL,
    val colorMode: PrintColorMode = PrintColorMode.COLOR,
    val bindingOption: BindingOption = BindingOption.NONE,
    val copies: Int = 1,
    val bindingGutterMm: Double = 10.0
) {
    val effectiveWidthMm: Double
        get() {
            val shortSide = minOf(paperSize.widthMm, paperSize.heightMm)
            val longSide = maxOf(paperSize.widthMm, paperSize.heightMm)
            return if (orientation == PrintOrientation.PORTRAIT) shortSide else longSide
        }

    val effectiveHeightMm: Double
        get() {
            val shortSide = minOf(paperSize.widthMm, paperSize.heightMm)
            val longSide = maxOf(paperSize.widthMm, paperSize.heightMm)
            return if (orientation == PrintOrientation.PORTRAIT) longSide else shortSide
        }

    val isPhotoPaperQuickPresetActive: Boolean
        get() = paperSize == PrintPaperSize.A4 &&
            paperType == PaperType.OTHER_PHOTO_PAPER &&
            outputQuality == OutputQuality.BEST &&
            colorMode == PrintColorMode.COLOR &&
            duplexMode == DuplexMode.ONE_SIDED

    fun applyPhotoPaperQuickPreset(): PrintSettings = copy(
        paperSize = PrintPaperSize.A4,
        paperType = PaperType.OTHER_PHOTO_PAPER,
        outputQuality = OutputQuality.BEST,
        colorMode = PrintColorMode.COLOR,
        duplexMode = DuplexMode.ONE_SIDED
    )

    fun toPrintAttributes(resolutionIdPrefix: String = "smart_print"): PrintAttributes {
        val resolution = PrintAttributes.Resolution(
            "${resolutionIdPrefix}_${outputQuality.resolutionDpi}",
            "${outputQuality.label} (${outputQuality.resolutionDpi} DPI)",
            outputQuality.resolutionDpi,
            outputQuality.resolutionDpi
        )
        return PrintAttributes.Builder()
            .setMediaSize(paperSize.toMediaSize(orientation))
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(colorMode.toAndroidColorMode())
            .setDuplexMode(duplexMode.toAndroidDuplexMode())
            .setResolution(resolution)
            .build()
    }

    fun targetPageSizePt(): Pair<Int, Int> {
        val wPt = UnitConverter.mmToPdfPoints(effectiveWidthMm).toInt().coerceAtLeast(72)
        val hPt = UnitConverter.mmToPdfPoints(effectiveHeightMm).toInt().coerceAtLeast(72)
        return wPt to hPt
    }

    fun shortSummary(): String = buildList {
        add(paperSize.label)
        add(orientation.label)
        add(colorMode.let { if (it == PrintColorMode.COLOR) "Color" else "Grayscale" })
        add(outputQuality.label)
        if (duplexMode != DuplexMode.ONE_SIDED) add(duplexMode.shortLabel)
        if (pagesPerSheet != PagesPerSheet.ONE) add("${pagesPerSheet.count}-up")
        if (bindingOption != BindingOption.NONE) add(bindingOption.label)
        if (copies > 1) add("$copies copies (${collation.label})")
    }.joinToString(" • ")

    companion object {
        val DEFAULT = PrintSettings()
        val PHOTO_PAPER_QUICK_PRESET = DEFAULT.applyPhotoPaperQuickPreset()
    }
}
