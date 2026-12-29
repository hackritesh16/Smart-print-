package com.example.core.export

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Log
import com.example.core.layout.SheetLayoutResult
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PrintSheetConfig
import com.example.core.print.PrintJobProcessor
import com.example.core.print.PrintSettings
import com.example.core.units.UnitConverter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Integrates directly with the Android System Print Framework (Brother Print Service Plugin,
 * Mopria, Default Print Service) with exact physical MediaSize and 100% scale preservation.
 */
class SheetPrintManager(private val context: Context) {

    /** [activity] must be the foreground Activity: PrintManager.print() rejects any other context. */
    fun printSheet(
        activity: Activity,
        jobName: String,
        layout: SheetLayoutResult,
        config: PrintSheetConfig,
        customersById: Map<String, CustomerPhotoItem>,
        calibration: CalibrationProfile?,
        printSettings: PrintSettings? = null
    ): Result<Unit> = runCatching {
        require(layout.isValid && layout.pages.isNotEmpty()) {
            layout.errorMessage ?: "Nothing to print."
        }
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Android Print Service is unavailable on this device.")

        val attributes = if (printSettings != null) {
            printSettings.toPrintAttributes("smartid")
        } else {
            val mediaSize = resolvePrintMediaSize(config)
            PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .setResolution(PrintAttributes.Resolution("smartid_300", "300 DPI Photo", 300, 300))
                .build()
        }

        val adapter = SmartIdPrintDocumentAdapter(
            cacheDir = context.cacheDir,
            jobName = jobName,
            layout = layout,
            config = config,
            customersById = customersById,
            calibration = calibration,
            printSettings = printSettings
        )
        checkNotNull(printManager.print(jobName, adapter, attributes)) {
            "Android did not create a print job."
        }
        Unit
    }.onFailure { Log.e(TAG, "Could not start print job \"$jobName\"", it) }

    fun printCalibrationSheet(
        activity: Activity,
        config: PrintSheetConfig,
        calibration: CalibrationProfile
    ): Result<Unit> = runCatching {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Android Print Service is unavailable on this device.")

        val mediaSize = resolvePrintMediaSize(config)
        val attributes = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setResolution(PrintAttributes.Resolution("calib_300", "300 DPI Calibration", 300, 300))
            .build()

        val adapter = CalibrationPrintAdapter(
            cacheDir = context.cacheDir,
            paperWidthMm = config.effectivePaperWidthMm,
            paperHeightMm = config.effectivePaperHeightMm,
            printerName = calibration.printerName,
            referenceLengthMm = calibration.referenceLengthMm
        )
        checkNotNull(printManager.print("Smart ID Print — Calibration Sheet", adapter, attributes)) {
            "Android did not create a print job."
        }
        Unit
    }.onFailure { Log.e(TAG, "Could not start calibration sheet print job", it) }

    companion object {
        private const val TAG = "SheetPrintManager"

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

private class SmartIdPrintDocumentAdapter(
    private val cacheDir: File,
    private val jobName: String,
    private val layout: SheetLayoutResult,
    private val config: PrintSheetConfig,
    private val customersById: Map<String, CustomerPhotoItem>,
    private val calibration: CalibrationProfile?,
    private val printSettings: PrintSettings?
) : PrintDocumentAdapter() {

    private var renderedPdfFile: File? = null
    private var processedPdfFile: File? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }

        val pageCount = if (printSettings != null) {
            PrintJobProcessor.computeOutputPageCount(layout.pages.size, printSettings)
        } else {
            layout.pages.size
        }

        val info = PrintDocumentInfo.Builder("$jobName.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
            .setPageCount(pageCount.coerceAtLeast(1))
            .build()

        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled()
            return
        }

        try {
            val tempPdf = File(cacheDir, "print_job_${System.currentTimeMillis()}.pdf")
            SheetRenderer.writeMultiPagePdf(
                outputFile = tempPdf,
                layout = layout,
                config = config,
                customersById = customersById,
                calibration = calibration
            )
            renderedPdfFile = tempPdf

            val finalFile = if (printSettings != null) {
                val outPdf = File(cacheDir, "print_job_processed_${System.currentTimeMillis()}.pdf")
                PrintJobProcessor.processPdf(tempPdf, outPdf, printSettings)
                processedPdfFile = outPdf
                outPdf
            } else {
                tempPdf
            }

            FileInputStream(finalFile).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                    input.copyTo(output)
                }
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            Log.e("SheetPrintManager", "Failed to render print document", e)
            callback.onWriteFailed(e.message ?: "Failed to prepare print document.")
        }
    }

    override fun onFinish() {
        renderedPdfFile?.delete()
        renderedPdfFile = null
        processedPdfFile?.delete()
        processedPdfFile = null
    }
}

private class CalibrationPrintAdapter(
    private val cacheDir: File,
    private val paperWidthMm: Double,
    private val paperHeightMm: Double,
    private val printerName: String,
    private val referenceLengthMm: Double
) : PrintDocumentAdapter() {

    private var tempFile: File? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = PrintDocumentInfo.Builder("SmartIDPrint_Calibration.pdf")
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(1)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback.onWriteCancelled()
            return
        }
        try {
            val file = File(cacheDir, "calibration_${System.currentTimeMillis()}.pdf")
            SheetRenderer.writeCalibrationTestPdf(
                outputFile = file,
                paperWidthMm = paperWidthMm,
                paperHeightMm = paperHeightMm,
                printerName = printerName,
                referenceLengthMm = referenceLengthMm
            )
            tempFile = file
            FileInputStream(file).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                    input.copyTo(output)
                }
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            Log.e("SheetPrintManager", "Failed to render calibration sheet", e)
            callback.onWriteFailed(e.message ?: "Calibration print failed.")
        }
    }

    override fun onFinish() {
        tempFile?.delete()
        tempFile = null
    }
}
