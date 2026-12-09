package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.export.ExportFormat
import com.example.core.export.SheetExportManager
import com.example.core.export.SheetPrintManager
import com.example.core.export.SheetRenderer
import com.example.core.layout.PrintLayoutEngine
import com.example.core.model.BorderMode
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PageMargins
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PhotoBorderSettings
import com.example.core.model.PhotoSpacing
import com.example.core.model.PrintSheetConfig
import com.example.core.model.SavedPresetData
import com.example.data.local.SmartIdDatabase
import com.example.data.local.SmartIdRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartIdExportAndRobolectricAcceptanceTest {

    private fun createSamplePortraitFile(context: Context, name: String): File {
        val file = File(context.cacheDir, name)
        val bmp = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(220, 232, 245))
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        bmp.recycle()
        return file
    }

    @Test
    fun acceptance7And11_a4And4x6PdfAnd300DpiRasterExportsHaveExactPhysicalDimensions() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val photoFile = createSamplePortraitFile(context, "test_portrait.jpg")
        val customer = CustomerPhotoItem(
            id = "c1",
            label = "Customer A",
            imagePath = photoFile.absolutePath,
            originalWidthPx = 600,
            originalHeightPx = 800,
            copies = 8
        )

        // 1. 4x6 Landscape exact PDF page point dimensions (152.4 x 101.6 mm -> 432 x 288 pt)
        val config4x6 = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperPresetId = PaperSizePreset.PHOTO_4X6.id,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.LANDSCAPE,
            margins = PageMargins(3.0, 3.0, 3.0, 3.0),
            spacing = PhotoSpacing(2.0, 2.0)
        )
        val layout4x6 = PrintLayoutEngine.calculateLayout(config4x6, listOf(customer))
        val (pt4x6W, pt4x6H) = SheetRenderer.computePdfPageSizePt(
            layout4x6.pageWidthMm,
            layout4x6.pageHeightMm
        )
        assertEquals(432, pt4x6W)
        assertEquals(288, pt4x6H)

        // 2. A4 Portrait exact PDF page point dimensions (210 x 297 mm -> 595 x 842 pt)
        val configA4 = config4x6.copy(
            paperPresetId = PaperSizePreset.A4.id,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            orientation = PageOrientation.PORTRAIT
        )
        val layoutA4 = PrintLayoutEngine.calculateLayout(configA4, listOf(customer))
        val (ptA4W, ptA4H) = SheetRenderer.computePdfPageSizePt(
            layoutA4.pageWidthMm,
            layoutA4.pageHeightMm
        )
        assertEquals(595, ptA4W)
        assertEquals(842, ptA4H)

        // 3. 300 DPI JPG & PNG Raster Exports produce real non-empty shareable files
        val exportManager = SheetExportManager(context)
        val jpgOutcome = exportManager.exportRasterImages(
            format = ExportFormat.JPG,
            layout = layout4x6,
            config = config4x6,
            customersById = mapOf(customer.id to customer),
            calibration = null,
            saveToGallery = false
        ).getOrThrow()
        assertTrue(jpgOutcome.localFiles.first().exists() && jpgOutcome.localFiles.first().length() > 1000)

        val pngOutcome = exportManager.exportRasterImages(
            format = ExportFormat.PNG,
            layout = layout4x6,
            config = config4x6,
            customersById = mapOf(customer.id to customer),
            calibration = null,
            saveToGallery = false
        ).getOrThrow()
        assertTrue(pngOutcome.localFiles.first().exists() && pngOutcome.localFiles.first().length() > 1000)

        // 4. Verify exact 300 DPI raster pixel dimensions (4x6 Landscape = 1800x1200 px; A4 = 2480x3508 px)
        val bitmap4x6 = SheetRenderer.renderPageBitmap(
            page = layout4x6.pages.first(),
            config = config4x6,
            customersById = mapOf(customer.id to customer),
            dpi = 300
        )
        assertEquals(1800, bitmap4x6.width)
        assertEquals(1200, bitmap4x6.height)
        bitmap4x6.recycle()

        val bitmapA4 = SheetRenderer.renderPageBitmap(
            page = layoutA4.pages.first(),
            config = configA4,
            customersById = mapOf(customer.id to customer),
            dpi = 300
        )
        assertEquals(2480, bitmapA4.width)
        assertEquals(3508, bitmapA4.height)
        bitmapA4.recycle()
    }

    @Test
    fun acceptance9_savedPresetsPersistAndLoadCorrectlyInRoom() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SmartIdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = SmartIdRepository(db.presetDao(), db.projectDao(), db.calibrationDao())
            val customConfig = PrintSheetConfig(
                photoWidthMm = 35.0,
                photoHeightMm = 45.0,
                paperWidthMm = 101.6,
                paperHeightMm = 152.4,
                margins = PageMargins(4.5, 6.0, 3.5, 3.5, linked = false),
                spacing = PhotoSpacing(1.5, 3.0, linked = false),
                border = PhotoBorderSettings(enabled = true, thicknessMm = 1.2, mode = BorderMode.OUTSIDE)
            )
            repo.savePreset(SavedPresetData(name = "Brother Studio 4x6", config = customConfig))
            val loaded = repo.presets.first()
            assertEquals(1, loaded.size)
            assertEquals("Brother Studio 4x6", loaded.first().name)
            assertEquals(4.5, loaded.first().config.margins.topMm, 1e-4)
            assertEquals(3.0, loaded.first().config.spacing.verticalGapMm, 1e-4)
            assertEquals(BorderMode.OUTSIDE, loaded.first().config.border.mode)
        } finally {
            db.close()
        }
    }

    @Test
    fun acceptance10_androidPrintMediaSizeMappingMatchesExactPhysicalPaper() {
        val cfg4x6 = PrintSheetConfig(
            paperPresetId = PaperSizePreset.PHOTO_4X6.id,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.LANDSCAPE
        )
        val media4x6 = SheetPrintManager.resolvePrintMediaSize(cfg4x6)
        assertEquals(6000, media4x6.widthMils)
        assertEquals(4000, media4x6.heightMils)

        val cfgA4 = cfg4x6.copy(
            paperPresetId = PaperSizePreset.A4.id,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            orientation = PageOrientation.PORTRAIT
        )
        val mediaA4 = SheetPrintManager.resolvePrintMediaSize(cfgA4)
        assertEquals(8270, mediaA4.widthMils)
        assertEquals(11690, mediaA4.heightMils)
    }
}
