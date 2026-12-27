package com.example.core.scanner

import com.example.core.model.PageMargins
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.units.PhysicalUnit
import com.squareup.moshi.JsonClass
import java.util.UUID

@JsonClass(generateAdapter = true)
data class DocCornerPoint(
    val x: Float, // Normalized [0f..1f]
    val y: Float  // Normalized [0f..1f]
) {
    fun rotatedClockwise(quarterTurns: Int): DocCornerPoint =
        when (((quarterTurns % 4) + 4) % 4) {
            1 -> DocCornerPoint(1f - y, x)
            2 -> DocCornerPoint(1f - x, 1f - y)
            3 -> DocCornerPoint(y, 1f - x)
            else -> this
        }

    fun unrotatedClockwise(quarterTurns: Int): DocCornerPoint =
        rotatedClockwise(-quarterTurns)
}

@JsonClass(generateAdapter = true)
data class DocQuad(
    val topLeft: DocCornerPoint = DocCornerPoint(0.05f, 0.05f),
    val topRight: DocCornerPoint = DocCornerPoint(0.95f, 0.05f),
    val bottomRight: DocCornerPoint = DocCornerPoint(0.95f, 0.95f),
    val bottomLeft: DocCornerPoint = DocCornerPoint(0.05f, 0.95f)
) {
    fun rotatedClockwise(quarterTurns: Int): DocQuad {
        val turns = ((quarterTurns % 4) + 4) % 4
        if (turns == 0) return this
        return DocQuad(
            topLeft = topLeft.rotatedClockwise(turns),
            topRight = topRight.rotatedClockwise(turns),
            bottomRight = bottomRight.rotatedClockwise(turns),
            bottomLeft = bottomLeft.rotatedClockwise(turns)
        )
    }

    fun unrotatedClockwise(quarterTurns: Int): DocQuad =
        rotatedClockwise(-quarterTurns)

    companion object {
        val FULL_FRAME = DocQuad(
            DocCornerPoint(0f, 0f),
            DocCornerPoint(1f, 0f),
            DocCornerPoint(1f, 1f),
            DocCornerPoint(0f, 1f)
        )
        val DEFAULT_INSET = DocQuad()
    }
}

enum class DocumentFilterMode(val label: String, val desc: String) {
    ORIGINAL("Original", "Untouched rectified image"),
    COLOR_ENHANCED("Color Enhanced", "Brightens shadows while preserving ink & stamps"),
    GRAYSCALE("Grayscale", "Clean monochrome document scan"),
    BLACK_WHITE("Black & White", "High-contrast scan preserving handwriting")
}

@JsonClass(generateAdapter = true)
data class DocumentEnhanceParams(
    val filterMode: DocumentFilterMode = DocumentFilterMode.COLOR_ENHANCED,
    val brightness: Float = 0.0f, // [-0.35f..0.35f]
    val contrast: Float = 1.08f, // [0.6f..1.8f]
    val sharpness: Float = 0.25f, // [0f..1f]
    val shadowCorrection: Float = 0.25f, // [0f..1f]
    val whiteBalance: Float = 0.0f // [-0.3f..0.3f]
) {
    companion object {
        val DEFAULT = DocumentEnhanceParams()
        val ORIGINAL_CLEAN = DocumentEnhanceParams(
            filterMode = DocumentFilterMode.ORIGINAL,
            brightness = 0f,
            contrast = 1f,
            sharpness = 0f,
            shadowCorrection = 0f,
            whiteBalance = 0f
        )
    }
}

@JsonClass(generateAdapter = true)
data class OrientationSuggestion(
    val suggestedQuarterTurns: Int, // 0, 1 (90 CW), 2 (180), 3 (270 CW)
    val confidence: Float,
    val reason: String,
    val dismissed: Boolean = false
) {
    val suggestedDegrees: Int get() = (suggestedQuarterTurns % 4) * 90
}

@JsonClass(generateAdapter = true)
data class ScannedDocumentPage(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Document 1",
    val sourceImagePath: String,
    val sourceWidthPx: Int = 0,
    val sourceHeightPx: Int = 0,
    val quad: DocQuad = DocQuad.DEFAULT_INSET,
    val detectionSucceeded: Boolean = false,
    val detectionMessage: String = "Adjust corners manually if needed.",
    val rotationQuarterTurns: Int = 0, // 0, 1, 2, 3
    val straightenDegrees: Float = 0f, // [-15f..15f]
    val orientationSuggestion: OrientationSuggestion? = null,
    val enhanceParams: DocumentEnhanceParams = DocumentEnhanceParams.DEFAULT,
    val rectifiedAspectRatio: Double = 0.707 // width / height after warp + rotation
)

enum class DocumentCombineLayoutMode(val label: String) {
    AUTO_FIT("Auto Fit"),
    SIDE_BY_SIDE("Side by Side"),
    TOP_BOTTOM("Top & Bottom"),
    MANUAL("Manual")
}

@JsonClass(generateAdapter = true)
data class DocumentPlacement(
    val placementId: String = UUID.randomUUID().toString(),
    val documentId: String,
    val pageIndex: Int = 0,
    val xMm: Double,
    val yMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val rotationDegrees: Float = 0f,
    val zIndex: Int = 0,
    val lockAspectRatio: Boolean = true
)

@JsonClass(generateAdapter = true)
data class DocumentSheetConfig(
    val paperPresetId: String = PaperSizePreset.A4.id,
    val paperWidthMm: Double = PaperSizePreset.A4.widthMm,
    val paperHeightMm: Double = PaperSizePreset.A4.heightMm,
    val orientation: PageOrientation = PageOrientation.PORTRAIT,
    val margins: PageMargins = PageMargins(8.0, 8.0, 8.0, 8.0, linked = true),
    val gapMm: Double = 6.0,
    val layoutMode: DocumentCombineLayoutMode = DocumentCombineLayoutMode.AUTO_FIT,
    val snapToGuides: Boolean = true,
    val minimumReadableWidthMm: Double = 55.0,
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

@JsonClass(generateAdapter = true)
data class DocumentProjectData(
    val id: Long = 0,
    val name: String,
    val config: DocumentSheetConfig,
    val documents: List<ScannedDocumentPage>,
    val placements: List<DocumentPlacement>,
    val totalPages: Int = 1,
    val isRecentPrint: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
data class DocumentPresetData(
    val id: Long = 0,
    val name: String,
    val config: DocumentSheetConfig,
    val updatedAt: Long = System.currentTimeMillis()
)
