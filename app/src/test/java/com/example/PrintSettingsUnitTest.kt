package com.example

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintJobInfo
import android.print.PrintManager
import androidx.test.core.app.ApplicationProvider
import com.example.core.export.SheetPrintManager
import com.example.core.layout.PrintLayoutEngine
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PrintSheetConfig
import com.example.core.print.BindingOption
import com.example.core.print.CollationMode
import com.example.core.print.DuplexMode
import com.example.core.print.OutputQuality
import com.example.core.print.PagesPerSheet
import com.example.core.print.PaperType
import com.example.core.print.PrintColorMode
import com.example.core.print.PrintJobProcessor
import com.example.core.print.PrintOrientation
import com.example.core.print.PrintPaperSize
import com.example.core.print.PrintSettings
import com.example.core.print.PrintSettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrintSettingsUnitTest {

    class HostActivity : Activity() {
        var printService: PrintManager? = null
        override fun getSystemService(name: String): Any? =
            if (name == Context.PRINT_SERVICE) printService else super.getSystemService(name)
    }

    @Test
    fun photoPaperQuickPresetSetsAllRequiredFields() {
        val custom = PrintSettings(
            paperSize = PrintPaperSize.LEGAL,
            paperType = PaperType.MATTE_PAPER,
            outputQuality = OutputQuality.INK_SAVE,
            colorMode = PrintColorMode.GRAYSCALE,
            duplexMode = DuplexMode.TWO_SIDED_LONG_EDGE
        )
        assertFalse(custom.isPhotoPaperQuickPresetActive)

        val preset = custom.applyPhotoPaperQuickPreset()
        assertTrue(preset.isPhotoPaperQuickPresetActive)
        assertEquals(PrintPaperSize.A4, preset.paperSize)
        assertEquals(PaperType.OTHER_PHOTO_PAPER, preset.paperType)
        assertEquals(OutputQuality.BEST, preset.outputQuality)
        assertEquals(PrintColorMode.COLOR, preset.colorMode)
        assertEquals(DuplexMode.ONE_SIDED, preset.duplexMode)
    }

    @Test
    fun printAttributesMappingCoversOrientationSizeColorDuplexAndQuality() {
        val settings = PrintSettings(
            orientation = PrintOrientation.LANDSCAPE,
            duplexMode = DuplexMode.TWO_SIDED_SHORT_EDGE,
            paperSize = PrintPaperSize.LEGAL,
            outputQuality = OutputQuality.BEST,
            colorMode = PrintColorMode.GRAYSCALE
        )
        val attrs = settings.toPrintAttributes("test")
        assertEquals(PrintAttributes.COLOR_MODE_MONOCHROME, attrs.colorMode)
        assertEquals(PrintAttributes.DUPLEX_MODE_SHORT_EDGE, attrs.duplexMode)
        assertEquals(PrintAttributes.MediaSize.NA_LEGAL.asLandscape(), attrs.mediaSize)
        assertEquals(600, attrs.resolution?.horizontalDpi)
        assertEquals(600, attrs.resolution?.verticalDpi)

        val portraitA4 = PrintSettings(
            orientation = PrintOrientation.PORTRAIT,
            duplexMode = DuplexMode.TWO_SIDED_LONG_EDGE,
            paperSize = PrintPaperSize.A4,
            outputQuality = OutputQuality.INK_SAVE,
            colorMode = PrintColorMode.COLOR
        ).toPrintAttributes()
        assertEquals(PrintAttributes.COLOR_MODE_COLOR, portraitA4.colorMode)
        assertEquals(PrintAttributes.DUPLEX_MODE_LONG_EDGE, portraitA4.duplexMode)
        assertEquals(PrintAttributes.MediaSize.ISO_A4.asPortrait(), portraitA4.mediaSize)
        assertEquals(150, portraitA4.resolution?.horizontalDpi)
    }

    @Test
    fun collationOrderingMatchesOnAndOffSpecifications() {
        val collated = PrintJobProcessor.buildCollatedPageOrder(
            pageCount = 3,
            copies = 3,
            collation = CollationMode.ON
        )
        assertEquals(listOf(0, 1, 2, 0, 1, 2, 0, 1, 2), collated)

        val uncollated = PrintJobProcessor.buildCollatedPageOrder(
            pageCount = 3,
            copies = 3,
            collation = CollationMode.OFF
        )
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 2, 2, 2), uncollated)
    }

    @Test
    fun nUpGridAndCellGeometryCoverAllSupportedCounts() {
        assertEquals(1 to 1, PrintJobProcessor.gridFor(PagesPerSheet.ONE, PrintOrientation.PORTRAIT))
        assertEquals(1 to 2, PrintJobProcessor.gridFor(PagesPerSheet.TWO, PrintOrientation.PORTRAIT))
        assertEquals(2 to 1, PrintJobProcessor.gridFor(PagesPerSheet.TWO, PrintOrientation.LANDSCAPE))
        assertEquals(2 to 2, PrintJobProcessor.gridFor(PagesPerSheet.FOUR, PrintOrientation.PORTRAIT))
        assertEquals(3 to 3, PrintJobProcessor.gridFor(PagesPerSheet.NINE, PrintOrientation.PORTRAIT))
        assertEquals(4 to 4, PrintJobProcessor.gridFor(PagesPerSheet.SIXTEEN, PrintOrientation.LANDSCAPE))

        val cells = PrintJobProcessor.computeNUpCells(
            pageWidthPt = 595f,
            pageHeightPt = 842f,
            cols = 2,
            rows = 2,
            cellPaddingPt = 8f
        )
        assertEquals(4, cells.size)
        cells.forEach { cell ->
            assertTrue(cell.left >= 0f && cell.right <= 595f)
            assertTrue(cell.top >= 0f && cell.bottom <= 842f)
            assertTrue(cell.width > 0f && cell.height > 0f)
        }
    }

    @Test
    fun bindingGuttersAlternateCorrectlyOnDuplexBackSides() {
        val leftFront = PrintJobProcessor.computeBindingInsetsPt(0, BindingOption.LEFT_BINDING, DuplexMode.TWO_SIDED_LONG_EDGE, 10.0)
        val leftBack = PrintJobProcessor.computeBindingInsetsPt(1, BindingOption.LEFT_BINDING, DuplexMode.TWO_SIDED_LONG_EDGE, 10.0)
        assertTrue(leftFront[0] > 0f && leftFront[2] == 0f)
        assertTrue(leftBack[2] > 0f && leftBack[0] == 0f)

        val topFront = PrintJobProcessor.computeBindingInsetsPt(0, BindingOption.TOP_BINDING, DuplexMode.TWO_SIDED_SHORT_EDGE, 10.0)
        val topBack = PrintJobProcessor.computeBindingInsetsPt(1, BindingOption.TOP_BINDING, DuplexMode.TWO_SIDED_SHORT_EDGE, 10.0)
        assertTrue(topFront[1] > 0f && topFront[3] == 0f)
        assertTrue(topBack[3] > 0f && topBack[1] == 0f)

        val rightOneSided = PrintJobProcessor.computeBindingInsetsPt(1, BindingOption.RIGHT_BINDING, DuplexMode.ONE_SIDED, 10.0)
        assertTrue(rightOneSided[2] > 0f && rightOneSided[0] == 0f)
    }

    @Test
    fun bookletAndReverseFlipImpositionProduceValidSignatures() {
        val fourPageSpreads = PrintJobProcessor.buildBookletSpreads(listOf(0, 1, 2, 3))
        assertEquals(listOf(3 to 0, 1 to 2), fourPageSpreads)

        val fivePageSpreads = PrintJobProcessor.buildBookletSpreads(listOf(0, 1, 2, 3, 4))
        assertEquals(4, fivePageSpreads.size) // 8 padded pages -> 2 sheets -> 4 spreads
        assertEquals(null to 0, fivePageSpreads[0])
        assertEquals(1 to null, fivePageSpreads[1])
        assertEquals(null to 2, fivePageSpreads[2])
        assertEquals(3 to 4, fivePageSpreads[3])

        val reversePlan = PrintJobProcessor.buildImpositionPlan(
            sourcePageCount = 4,
            settings = PrintSettings(bindingOption = BindingOption.BOOKLET_REVERSE_FLIP)
        )
        assertEquals(2, reversePlan.size)
        assertFalse(reversePlan[0].slots.any { it.rotate180 })
        assertTrue(reversePlan[1].slots.all { it.rotate180 })
        assertEquals(2, reversePlan[1].slots[0].sourcePageIndex)
        assertEquals(1, reversePlan[1].slots[1].sourcePageIndex)
    }

    @Test
    fun colorMatricesReflectGrayscaleAndInkSaveMode() {
        val normal = PrintJobProcessor.buildColorMatrixValues(PrintColorMode.COLOR, OutputQuality.NORMAL)
        assertTrue(PrintJobProcessor.isIdentityColorMatrix(normal))

        val gray = PrintJobProcessor.buildColorMatrixValues(PrintColorMode.GRAYSCALE, OutputQuality.HIGH)
        assertFalse(PrintJobProcessor.isIdentityColorMatrix(gray))
        // R, G, B luminance rows should be identical for pure grayscale
        assertEquals(gray[0], gray[5], 1e-4f)
        assertEquals(gray[5], gray[10], 1e-4f)
        assertEquals(gray[1], gray[6], 1e-4f)
        assertEquals(gray[6], gray[11], 1e-4f)
        assertEquals(gray[2], gray[7], 1e-4f)
        assertEquals(gray[7], gray[12], 1e-4f)

        val inkSave = PrintJobProcessor.buildColorMatrixValues(PrintColorMode.COLOR, OutputQuality.INK_SAVE)
        assertFalse(PrintJobProcessor.isIdentityColorMatrix(inkSave))
        assertTrue(inkSave[4] > 0f) // positive brightness offset to lighten ink coverage
        assertTrue(inkSave[0] < 1f) // reduced contrast
    }

    @Test
    fun settingsStorePersistsAcrossInstancesAndHandlesCorruptJson() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("test_print_settings_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val store1 = PrintSettingsStore(prefs)
        val saved = PrintSettings(
            orientation = PrintOrientation.LANDSCAPE,
            duplexMode = DuplexMode.TWO_SIDED_LONG_EDGE,
            collation = CollationMode.OFF,
            pagesPerSheet = PagesPerSheet.FOUR,
            paperSize = PrintPaperSize.PHOTO_5X7,
            paperType = PaperType.GLOSSY_PHOTO_PAPER,
            outputQuality = OutputQuality.INK_SAVE,
            colorMode = PrintColorMode.GRAYSCALE,
            bindingOption = BindingOption.BOOKLET_REVERSE_FLIP,
            copies = 3,
            bindingGutterMm = 14.0
        )
        store1.save(saved)

        // New instance reading same SharedPreferences restores exact values
        val store2 = PrintSettingsStore(prefs)
        assertEquals(saved, store2.current)

        // Corrupt JSON safely falls back to defaults
        prefs.edit().putString("last_print_settings_json", "{invalid-json").commit()
        val store3 = PrintSettingsStore(prefs)
        assertEquals(PrintSettings.DEFAULT, store3.current)
    }

    @Test
    fun sheetPrintManagerMapsProvidedPrintSettingsToFrameworkAttributes() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val activity = Robolectric.buildActivity(HostActivity::class.java).setup().get()
        var capturedAttrs: PrintAttributes? = null

        val serviceClass = Class.forName("android.print.IPrintManager")
        val service = Proxy.newProxyInstance(serviceClass.classLoader, arrayOf(serviceClass)) { _, method, args ->
            if (method.name == "print") {
                capturedAttrs = args!![2] as? PrintAttributes
                Bundle().apply {
                    val info = PrintJobInfo::class.java.getConstructor().newInstance()
                    val extraJob = PrintManager::class.java.getDeclaredField("EXTRA_PRINT_JOB").apply { isAccessible = true }.get(null) as String
                    val extraDialog = PrintManager::class.java.getDeclaredField("EXTRA_PRINT_DIALOG_INTENT").apply { isAccessible = true }.get(null) as String
                    putParcelable(extraJob, info)
                    putParcelable(
                        extraDialog,
                        PendingIntent.getActivity(app, 0, Intent("test.PRINT"), PendingIntent.FLAG_IMMUTABLE).intentSender
                    )
                }
            } else null
        }
        activity.printService = PrintManager::class.java
            .getConstructor(Context::class.java, serviceClass, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .newInstance(activity, service, 0, 0)

        val config = PrintSheetConfig()
        val customer = CustomerPhotoItem(id = "c1", label = "A", imagePath = "unused.jpg", copies = 4)
        val settings = PrintSettings.PHOTO_PAPER_QUICK_PRESET.copy(
            orientation = PrintOrientation.LANDSCAPE,
            colorMode = PrintColorMode.GRAYSCALE
        )

        SheetPrintManager(app).printSheet(
            activity = activity,
            jobName = "custom_settings_job",
            layout = PrintLayoutEngine.calculateLayout(config, listOf(customer)),
            config = config,
            customersById = mapOf(customer.id to customer),
            calibration = null,
            printSettings = settings
        ).getOrThrow()

        assertNotNull(capturedAttrs)
        assertEquals(PrintAttributes.MediaSize.ISO_A4.asLandscape(), capturedAttrs!!.mediaSize)
        assertEquals(PrintAttributes.COLOR_MODE_MONOCHROME, capturedAttrs!!.colorMode)
        assertEquals(PrintAttributes.DUPLEX_MODE_NONE, capturedAttrs!!.duplexMode)
        assertEquals(600, capturedAttrs!!.resolution?.horizontalDpi)
    }
}
