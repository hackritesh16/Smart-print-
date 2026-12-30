package com.example.core.export

import android.content.Context
import android.print.PrintAttributes
import com.example.core.layout.SheetLayoutResult
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PrintSheetConfig
import com.example.core.print.DirectPrintController
import com.example.core.print.DirectPrintJobSettings
import com.example.core.units.UnitConverter
import java.io.File

/**
 * Coordinates direct in-app printing for passport photo sheets and calibration sheets
 * via [DirectPrintController] (IPP/IPPS, RAW 9100, USB OTG) — never invokes Android's
 * System Print Framework dialog or ACTION_PRINT.
 */
class SheetPrintManager(private val context: Context) {

    val directPrint: DirectPrintController = DirectPrintController.getInstance(context)

    fun printSheetDirect(
        jobName: String,
        layout: SheetLayoutResult,
        config: PrintSheetConfig,
        customersById: Map<String, CustomerPhotoItem>,
        calibration: CalibrationProfile?,
        settings: DirectPrintJobSettings,
        onCompleted: () -> Unit = {}
    ) {
        directPrint.printPdfJob(
            jobName = jobName,
            settings = settings,
            sourcePdfProvider = { targetPdf: File ->
                SheetRenderer.writeMultiPagePdf(
                    outputFile = targetPdf,
                    layout = layout,
                    config = config,
                    customersById = customersById,
                    calibration = calibration
                )
            },
            onCompleted = onCompleted
        )
    }

    fun printCalibrationSheetDirect(
        config: PrintSheetConfig,
        calibration: CalibrationProfile,
        settings: DirectPrintJobSettings = DirectPrintJobSettings.fromSheetConfig(config)
    ) {
        directPrint.printPdfJob(
            jobName = "SmartPrint_Calibration",
            settings = settings,
            sourcePdfProvider = { targetPdf: File ->
                SheetRenderer.writeCalibrationTestPdf(
                    outputFile = targetPdf,
                    paperWidthMm = config.effectivePaperWidthMm,
                    paperHeightMm = config.effectivePaperHeightMm,
                    printerName = calibration.printerName,
                    referenceLengthMm = calibration.referenceLengthMm
                )
            }
        )
    }

    companion object {
        /** Pure physical MediaSize dimension mapping (no PrintManager dialog). */
        fun resolvePrintMediaSize(config: PrintSheetConfig): PrintAttributes.MediaSize {
            val base = when (config.paperPresetId) {
                PaperSizePreset.A4.id -> PrintAttributes.MediaSize.ISO_A4
                PaperSizePreset.US_LETTER.id -> PrintAttributes.MediaSize.NA_LETTER
                PaperSizePreset.PHOTO_4X6.id -> PrintAttributes.MediaSize.NA_INDEX_4X6
                PaperSizePreset.PHOTO_5X7.id -> PrintAttributes.MediaSize(
                    "SMART_ID_5X7",
                    "5 × 7 in Photo",
                    5000,
                    7000
                )
                else -> {
                    val shortMils = UnitConverter.mmToMils(minOf(config.paperWidthMm, config.paperHeightMm))
                        .coerceAtLeast(1000)
                    val longMils = UnitConverter.mmToMils(maxOf(config.paperWidthMm, config.paperHeightMm))
                        .coerceAtLeast(1000)
                    PrintAttributes.MediaSize(
                        "SMART_ID_CUSTOM",
                        "Custom Photo Sheet",
                        shortMils,
                        longMils
                    )
                }
            }
            return if (config.orientation == PageOrientation.LANDSCAPE) {
                base.asLandscape()
            } else {
                base.asPortrait()
            }
        }
    }
}
