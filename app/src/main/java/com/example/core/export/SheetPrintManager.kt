package com.example.core.export

import android.content.Context
import com.example.core.layout.SheetLayoutResult
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PrintSheetConfig
import com.example.core.print.DirectPrintController
import com.example.core.print.DirectPrintJobSettings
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
}
