package com.example.core.model

import com.example.core.units.PhysicalUnit
import com.squareup.moshi.JsonClass
import java.util.UUID

enum class PhotoSizePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val widthMm: Double,
    val heightMm: Double
) {
    PASSPORT_35X45(
        id = "passport_35x45",
        title = "35 × 45 mm",
        subtitle = "EU, UK, India, Australia, Schengen",
        widthMm = 35.0,
        heightMm = 45.0
    ),
    STAMP_25X35(
        id = "stamp_25x35",
        title = "25 × 35 mm",
        subtitle = "Stamp Size / Mini ID / License",
        widthMm = 25.0,
        heightMm = 35.0
    ),
    US_2X2_IN(
        id = "us_2x2",
        title = "2 × 2 in",
        subtitle = "50.8 × 50.8 mm — US / India Visa",
        widthMm = 50.8,
        heightMm = 50.8
    ),
    SQUARE_35X35(
        id = "square_35x35",
        title = "35 × 35 mm",
        subtitle = "PAN / Square ID / OCI",
        widthMm = 35.0,
        heightMm = 35.0
    ),
    CHINA_33X48(
        id = "china_33x48",
        title = "33 × 48 mm",
        subtitle = "China Passport & Visa",
        widthMm = 33.0,
        heightMm = 48.0
    ),
    CANADA_50X70(
        id = "canada_50x70",
        title = "50 × 70 mm",
        subtitle = "Canada Passport & PR",
        widthMm = 50.0,
        heightMm = 70.0
    ),
    CUSTOM(
        id = "custom",
        title = "Custom Size",
        subtitle = "Enter exact W × H",
        widthMm = 35.0,
        heightMm = 45.0
    )
}

enum class PaperSizePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val widthMm: Double,
    val heightMm: Double
) {
    PHOTO_4X6(
        id = "paper_4x6",
        title = "4 × 6 in",
        subtitle = "101.6 × 152.4 mm (4R Photo)",
        widthMm = 101.6,
        heightMm = 152.4
    ),
    PHOTO_5X7(
        id = "paper_5x7",
        title = "5 × 7 in",
        subtitle = "127.0 × 177.8 mm (5R Photo)",
        widthMm = 127.0,
        heightMm = 177.8
    ),
    A4(
        id = "paper_a4",
        title = "A4",
        subtitle = "210 × 297 mm",
        widthMm = 210.0,
        heightMm = 297.0
    ),
    US_LETTER(
        id = "paper_letter",
        title = "US Letter",
        subtitle = "215.9 × 279.4 mm (8.5 × 11 in)",
        widthMm = 215.9,
        heightMm = 279.4
    ),
    CUSTOM(
        id = "paper_custom",
        title = "Custom Paper",
        subtitle = "Custom W × H",
        widthMm = 101.6,
        heightMm = 152.4
    )
}

enum class PageOrientation {
    PORTRAIT,
    LANDSCAPE
}

enum class BorderMode {
    INSIDE,
    OUTSIDE
}

@JsonClass(generateAdapter = true)
data class PageMargins(
    val topMm: Double = 5.0,
    val bottomMm: Double = 5.0,
    val leftMm: Double = 5.0,
    val rightMm: Double = 5.0,
    val linked: Boolean = true
) {
    val hasZeroMargin: Boolean
        get() = topMm <= 0.01 || bottomMm <= 0.01 || leftMm <= 0.01 || rightMm <= 0.01

    companion object {
        val DEFAULT = PageMargins(5.0, 5.0, 5.0, 5.0, linked = true)
    }
}

@JsonClass(generateAdapter = true)
data class PhotoSpacing(
    val horizontalGapMm: Double = 2.0,
    val verticalGapMm: Double = 2.0,
    val linked: Boolean = true,
    val autoSpacing: Boolean = false
) {
    companion object {
        val DEFAULT = PhotoSpacing(2.0, 2.0, linked = true, autoSpacing = false)
    }
}

@JsonClass(generateAdapter = true)
data class PhotoBorderSettings(
    val enabled: Boolean = true,
    val thicknessMm: Double = 0.5,
    val colorArgb: Long = 0xFF1F2937L,
    val roundedCorners: Boolean = false,
    val cornerRadiusMm: Double = 1.5,
    val mode: BorderMode = BorderMode.INSIDE
) {
    companion object {
        val DEFAULT = PhotoBorderSettings()
    }
}

enum class CuttingGuideMode(val label: String, val shortDesc: String) {
    ORIGINAL("Original", "Classic corner marks around each photo"),
    CENTER_GAP("Center-Gap", "Cut lines centered in white spacing between photos"),
    EXACT_SIZE("Exact-Size", "Precision external trim marks on exact photo boundaries")
}

enum class CuttingLineStyle(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    DOTTED("Dotted")
}

@JsonClass(generateAdapter = true)
data class CuttingGuideSettings(
    val enabled: Boolean = true,
    val mode: CuttingGuideMode = CuttingGuideMode.ORIGINAL,
    val colorArgb: Long = 0xFF64748BL,
    val markLengthMm: Double = 2.5,
    val strokeWidthMm: Double = 0.25,
    val lineStyle: CuttingLineStyle = CuttingLineStyle.SOLID
) {
    companion object {
        val DEFAULT = CuttingGuideSettings()
    }
}

@JsonClass(generateAdapter = true)
data class PhotoEditParams(
    val zoom: Float = 1.0f,
    val panX: Float = 0.0f, // Normalized [-1f, 1f]
    val panY: Float = 0.0f, // Normalized [-1f, 1f]
    val rotationDegrees: Float = 0.0f, // Straighten [-45f, 45f]
    val quarterTurns: Int = 0, // 0, 1, 2, 3 (x 90 deg)
    val brightness: Float = 0.0f, // [-0.4f, 0.4f]
    val contrast: Float = 1.0f, // [0.6f, 1.5f]
    val saturation: Float = 1.0f, // [0.5f, 1.4f]
    val warmth: Float = 0.0f, // [-0.3f, 0.3f]
    val backgroundEditEnabled: Boolean = false,
    val backgroundColorArgb: Long = 0xFFFFFFFFL,
    val backgroundTolerance: Float = 0.18f, // Classic flood-fill tolerance
    val useAiBackgroundRemoval: Boolean = true, // Offline MediaPipe AI portrait segmentation
    val aiCutoutSensitivity: Float = 0.50f, // AI mask threshold [0.20f..0.80f]
    val backgroundEdgeFeather: Float = 0.45f, // Smooth edge refinement [0f..1f]
    val autoFaceCenteringEnabled: Boolean = true,
    val faceDetected: Boolean = false
) {
    val isModified: Boolean
        get() = zoom != 1.0f || panX != 0.0f || panY != 0.0f ||
            rotationDegrees != 0.0f || quarterTurns != 0 ||
            brightness != 0.0f || contrast != 1.0f ||
            saturation != 1.0f || warmth != 0.0f ||
            backgroundEditEnabled
}

@JsonClass(generateAdapter = true)
data class CustomerPhotoItem(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Customer 1",
    val imagePath: String,
    val originalWidthPx: Int = 0,
    val originalHeightPx: Int = 0,
    val copies: Int = 8,
    val useCustomSize: Boolean = false,
    val customPhotoPresetId: String = PhotoSizePreset.PASSPORT_35X45.id,
    val customWidthMm: Double = 35.0,
    val customHeightMm: Double = 45.0,
    val editParams: PhotoEditParams = PhotoEditParams()
)

@JsonClass(generateAdapter = true)
data class CalibrationProfile(
    val id: Long = 0,
    val printerName: String = "Brother DCP-T730DW",
    val referenceLengthMm: Double = 100.0,
    val measuredXMm: Double = 100.0,
    val measuredYMm: Double = 100.0,
    val offsetXMm: Double = 0.0,
    val offsetYMm: Double = 0.0,
    val isActive: Boolean = true
) {
    val scaleX: Double
        get() = if (measuredXMm > 10.0) referenceLengthMm / measuredXMm else 1.0

    val scaleY: Double
        get() = if (measuredYMm > 10.0) referenceLengthMm / measuredYMm else 1.0

    val isCalibrated: Boolean
        get() = kotlin.math.abs(measuredXMm - referenceLengthMm) > 0.05 ||
            kotlin.math.abs(measuredYMm - referenceLengthMm) > 0.05 ||
            kotlin.math.abs(offsetXMm) > 0.05 ||
            kotlin.math.abs(offsetYMm) > 0.05
}

@JsonClass(generateAdapter = true)
data class PrintSheetConfig(
    val photoPresetId: String = PhotoSizePreset.PASSPORT_35X45.id,
    val photoWidthMm: Double = 35.0,
    val photoHeightMm: Double = 45.0,
    val paperPresetId: String = PaperSizePreset.PHOTO_4X6.id,
    val paperWidthMm: Double = 101.6,
    val paperHeightMm: Double = 152.4,
    val orientation: PageOrientation = PageOrientation.LANDSCAPE,
    val margins: PageMargins = PageMargins.DEFAULT,
    val spacing: PhotoSpacing = PhotoSpacing.DEFAULT,
    val border: PhotoBorderSettings = PhotoBorderSettings.DEFAULT,
    val cuttingGuides: CuttingGuideSettings = CuttingGuideSettings.DEFAULT,
    val allowSpaceSavingRotation: Boolean = true,
    val displayUnit: PhysicalUnit = PhysicalUnit.MM,
    val exportDpi: Int = 300
) {
    val effectivePaperWidthMm: Double
        get() {
            val shortSide = minOf(paperWidthMm, paperHeightMm)
            val longSide = maxOf(paperWidthMm, paperHeightMm)
            return if (orientation == PageOrientation.PORTRAIT) shortSide else longSide
        }

    val effectivePaperHeightMm: Double
        get() {
            val shortSide = minOf(paperWidthMm, paperHeightMm)
            val longSide = maxOf(paperWidthMm, paperHeightMm)
            return if (orientation == PageOrientation.PORTRAIT) longSide else shortSide
        }
}

enum class QualityLevel(val label: String) {
    EXCELLENT("Print Ready (300+ DPI)"),
    GOOD("Good (200–299 DPI)"),
    LOW("Low Quality (<200 DPI — May Blur)")
}

data class EffectiveDpiReport(
    val effectiveDpi: Int,
    val level: QualityLevel,
    val warningMessage: String?
)

@JsonClass(generateAdapter = true)
data class SavedPresetData(
    val id: Long = 0,
    val name: String,
    val config: PrintSheetConfig,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class SavedProjectData(
    val id: Long = 0,
    val name: String,
    val config: PrintSheetConfig,
    val customers: List<CustomerPhotoItem>,
    val isShopMode: Boolean = false,
    val totalPages: Int = 1,
    val totalCopies: Int = 0,
    val isRecentPrint: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
