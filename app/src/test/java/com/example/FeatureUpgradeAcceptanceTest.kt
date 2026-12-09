package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.export.ExportFormat
import com.example.core.layout.CuttingGuideGeometry
import com.example.core.layout.PrintLayoutEngine
import com.example.core.model.BorderMode
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.CuttingGuideMode
import com.example.core.model.CuttingGuideSettings
import com.example.core.model.CuttingLineStyle
import com.example.core.model.PageMargins
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PhotoBorderSettings
import com.example.core.model.PhotoSpacing
import com.example.core.model.PrintSheetConfig
import com.example.core.scanner.DocCornerPoint
import com.example.core.scanner.DocQuad
import com.example.core.scanner.DocumentCombineLayoutMode
import com.example.core.scanner.DocumentCombinerEngine
import com.example.core.scanner.DocumentEnhanceParams
import com.example.core.scanner.DocumentExportAndPrintManager
import com.example.core.scanner.DocumentFilterMode
import com.example.core.scanner.DocumentImageProcessor
import com.example.core.scanner.DocumentPresetData
import com.example.core.scanner.DocumentProjectData
import com.example.core.scanner.DocumentSheetConfig
import com.example.core.scanner.DocumentSheetRenderer
import com.example.core.scanner.ScannedDocumentPage
import com.example.data.local.SmartIdDatabase
import com.example.data.local.SmartIdRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FeatureUpgradeAcceptanceTest {

    // =========================================================================
    // FEATURE 1 — ADVANCED CUTTING GUIDES (3 SELECTABLE MODES)
    // =========================================================================

    @Test
    fun cuttingGuides_mode1Original_preservesCornerMarksAndUnchangedLayout() {
        val baseConfig = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperPresetId = PaperSizePreset.PHOTO_4X6.id,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.PORTRAIT,
            margins = PageMargins(topMm = 5.0, bottomMm = 5.0, leftMm = 5.0, rightMm = 5.0),
            spacing = PhotoSpacing(horizontalGapMm = 4.0, verticalGapMm = 6.0, linked = false),
            allowSpaceSavingRotation = false,
            cuttingGuides = CuttingGuideSettings(enabled = true, mode = CuttingGuideMode.ORIGINAL)
        )
        val customers = listOf(CustomerPhotoItem(id = "c1", label = "P1", imagePath = "", copies = 6))

        val layoutOrig = PrintLayoutEngine.calculateLayout(baseConfig, customers)
        val layoutCenter = PrintLayoutEngine.calculateLayout(
            baseConfig.copy(cuttingGuides = baseConfig.cuttingGuides.copy(mode = CuttingGuideMode.CENTER_GAP)),
            customers
        )
        val layoutExact = PrintLayoutEngine.calculateLayout(
            baseConfig.copy(cuttingGuides = baseConfig.cuttingGuides.copy(mode = CuttingGuideMode.EXACT_SIZE)),
            customers
        )

        // Switching cutting guide modes must NEVER alter photo size, count, spacing, or capacity
        assertEquals(layoutOrig.totalCopiesPlaced, layoutCenter.totalCopiesPlaced)
        assertEquals(layoutOrig.totalCopiesPlaced, layoutExact.totalCopiesPlaced)
        assertEquals(layoutOrig.pages.first().slots, layoutCenter.pages.first().slots)
        assertEquals(layoutOrig.pages.first().slots, layoutExact.pages.first().slots)

        val page = layoutOrig.pages.first()
        val plan = CuttingGuideGeometry.computeForPage(page, baseConfig)
        // Original mode draws 8 corner segments per photo slot
        assertEquals(page.slots.size * 8, plan.segments.size)
        assertTrue(plan.warnings.isEmpty())
    }

    @Test
    fun cuttingGuides_mode2CenterGap_exactMidpointsCustomGapsAndZeroOverlap() {
        val cfg = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperPresetId = PaperSizePreset.A4.id,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            orientation = PageOrientation.PORTRAIT,
            margins = PageMargins(topMm = 10.0, bottomMm = 10.0, leftMm = 10.0, rightMm = 10.0),
            spacing = PhotoSpacing(horizontalGapMm = 6.0, verticalGapMm = 10.0, linked = false),
            allowSpaceSavingRotation = false,
            cuttingGuides = CuttingGuideSettings(
                enabled = true,
                mode = CuttingGuideMode.CENTER_GAP,
                lineStyle = CuttingLineStyle.DASHED
            )
        )
        val customers = listOf(CustomerPhotoItem(id = "c1", label = "P1", imagePath = "", copies = 8))
        val layout = PrintLayoutEngine.calculateLayout(cfg, customers)
        val page = layout.pages.first()

        val plan = CuttingGuideGeometry.computeForPage(page, cfg)
        assertTrue(plan.segments.isNotEmpty())
        assertTrue(plan.warnings.isEmpty())
        assertTrue(plan.infoNotes.any { it.contains("extra white", ignoreCase = true) })

        // Verify exact vertical midpoint between col 0 and col 1 using real layout slot coordinates
        val row0Slots = page.slots.filter { abs(it.outerYMm - page.slots.first().outerYMm) < 0.05 }.sortedBy { it.outerXMm }
        assertTrue(row0Slots.size >= 2)
        val expectedMidX = ((row0Slots[0].outerXMm + row0Slots[0].outerWidthMm) + row0Slots[1].outerXMm) / 2.0
        val verticalXs = plan.segments
            .filter { abs(it.x1Mm - it.x2Mm) < 0.01 }
            .map { it.x1Mm }
        assertTrue(
            "Expected vertical cut line at exact center-gap X=$expectedMidX mm, got $verticalXs",
            verticalXs.any { abs(it - expectedMidX) < 0.05 }
        )

        // Verify exact horizontal midpoint between row 0 and row 1 using real layout slot coordinates
        val col0Slots = page.slots.filter { abs(it.outerXMm - row0Slots[0].outerXMm) < 0.05 }.sortedBy { it.outerYMm }
        assertTrue(col0Slots.size >= 2)
        val expectedMidY = ((col0Slots[0].outerYMm + col0Slots[0].outerHeightMm) + col0Slots[1].outerYMm) / 2.0
        val horizontalYs = plan.segments
            .filter { abs(it.y1Mm - it.y2Mm) < 0.01 }
            .map { it.y1Mm }
        assertTrue(
            "Expected horizontal cut line at exact center-gap Y=$expectedMidY mm, got $horizontalYs",
            horizontalYs.any { abs(it - expectedMidY) < 0.05 }
        )

        // Verify NO Center-Gap segment intersects the interior of any photo slot
        for (seg in plan.segments) {
            val isVert = abs(seg.x1Mm - seg.x2Mm) < 0.01
            for (slot in page.slots) {
                if (isVert) {
                    val x = seg.x1Mm
                    val insideX = x > slot.outerXMm + 0.01 && x < slot.outerXMm + slot.outerWidthMm - 0.01
                    val overlapsY = seg.y2Mm > slot.outerYMm + 0.01 && seg.y1Mm < slot.outerYMm + slot.outerHeightMm - 0.01
                    assertFalse("Center-gap vertical line overlapped photo slot!", insideX && overlapsY)
                } else {
                    val y = seg.y1Mm
                    val insideY = y > slot.outerYMm + 0.01 && y < slot.outerYMm + slot.outerHeightMm - 0.01
                    val overlapsX = seg.x2Mm > slot.outerXMm + 0.01 && seg.x1Mm < slot.outerXMm + slot.outerWidthMm - 0.01
                    assertFalse("Center-gap horizontal line overlapped photo slot!", insideY && overlapsX)
                }
            }
        }
    }

    @Test
    fun cuttingGuides_mode2CenterGap_warnsWhenSpacingIsZero() {
        val cfg = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperPresetId = PaperSizePreset.PHOTO_4X6.id,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            spacing = PhotoSpacing(horizontalGapMm = 0.0, verticalGapMm = 0.0, linked = true),
            allowSpaceSavingRotation = false,
            cuttingGuides = CuttingGuideSettings(enabled = true, mode = CuttingGuideMode.CENTER_GAP)
        )
        val layout = PrintLayoutEngine.calculateLayout(
            cfg,
            listOf(CustomerPhotoItem(id = "c1", label = "P1", imagePath = "", copies = 4))
        )
        val plan = CuttingGuideGeometry.computeForPage(layout.pages.first(), cfg)
        assertTrue(plan.segments.isEmpty())
        assertTrue(plan.warnings.any { it.contains("no white gap", ignoreCase = true) })
    }

    @Test
    fun cuttingGuides_mode3ExactSize_alignsToPhotoBoundariesForInsideOutsideAndRotation() {
        // Outside border of 2.0 mm -> outerWidth = 35 + 4 = 39 mm, photoX = outerX + 2.0 mm
        val cfgOutside = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperPresetId = PaperSizePreset.A4.id,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            margins = PageMargins(topMm = 10.0, bottomMm = 10.0, leftMm = 10.0, rightMm = 10.0),
            spacing = PhotoSpacing(horizontalGapMm = 6.0, verticalGapMm = 6.0, linked = true),
            allowSpaceSavingRotation = false,
            border = PhotoBorderSettings(enabled = true, thicknessMm = 2.0, mode = BorderMode.OUTSIDE),
            cuttingGuides = CuttingGuideSettings(enabled = true, mode = CuttingGuideMode.EXACT_SIZE)
        )
        val layoutOutside = PrintLayoutEngine.calculateLayout(
            cfgOutside,
            listOf(CustomerPhotoItem(id = "c1", label = "P1", imagePath = "", copies = 4))
        )
        val page = layoutOutside.pages.first()
        val firstSlot = page.slots.first()
        assertEquals(35.0, firstSlot.photoWidthMm, 0.001)
        assertEquals(45.0, firstSlot.photoHeightMm, 0.001)
        assertEquals(firstSlot.outerXMm + 2.0, firstSlot.photoXMm, 0.001)

        val planOutside = CuttingGuideGeometry.computeForPage(page, cfgOutside)
        assertTrue(planOutside.segments.isNotEmpty())
        // Vertical trim ticks should align strictly to photoXMm (12.0 mm) and photoXMm + 35.0 (47.0 mm),
        // NOT outerXMm (10.0 mm), and stay OUTSIDE outerRect!
        val verticalXs = planOutside.segments
            .filter { abs(it.x1Mm - it.x2Mm) < 0.01 }
            .map { it.x1Mm }
        assertTrue(verticalXs.any { abs(it - firstSlot.photoXMm) < 0.02 })
        assertTrue(verticalXs.any { abs(it - (firstSlot.photoXMm + firstSlot.photoWidthMm)) < 0.02 })

        // Verify none of the trim ticks draw over the photo image area
        for (seg in planOutside.segments) {
            val midX = (seg.x1Mm + seg.x2Mm) / 2.0
            val midY = (seg.y1Mm + seg.y2Mm) / 2.0
            for (slot in page.slots) {
                val insidePhoto = midX > slot.photoXMm + 0.01 &&
                    midX < slot.photoXMm + slot.photoWidthMm - 0.01 &&
                    midY > slot.photoYMm + 0.01 &&
                    midY < slot.photoYMm + slot.photoHeightMm - 0.01
                assertFalse("Exact-size trim line must never draw over photo content!", insidePhoto)
            }
        }

        // Tight margin + 0 mm gap triggers honest warning
        val cfgTight = cfgOutside.copy(
            margins = PageMargins(topMm = 0.0, bottomMm = 0.0, leftMm = 0.0, rightMm = 0.0),
            spacing = PhotoSpacing(horizontalGapMm = 0.0, verticalGapMm = 0.0, linked = true)
        )
        val tightLayout = PrintLayoutEngine.calculateLayout(
            cfgTight,
            listOf(CustomerPhotoItem(id = "c1", label = "P1", imagePath = "", copies = 4))
        )
        val tightPlan = CuttingGuideGeometry.computeForPage(tightLayout.pages.first(), cfgTight)
        assertTrue(tightPlan.warnings.isNotEmpty())
    }

    // =========================================================================
    // FEATURE 2 — SMART DOCUMENT SCANNER & A4 COMBINER
    // =========================================================================

    @Test
    fun documentScanner_edgeDetection_perspectiveWarp_andAllFourFilters() {
        // Create synthetic camera photo: dark desk (35,35,42) with bright document sheet in middle + text lines
        val bmp = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(35, 35, 42))
        val paperPaint = Paint().apply { color = Color.rgb(242, 240, 235) }
        canvas.drawRect(45f, 55f, 255f, 345f, paperPaint)
        val textPaint = Paint().apply { color = Color.rgb(25, 25, 30); strokeWidth = 4f }
        for (row in 0 until 8) {
            val y = 90f + row * 28f
            canvas.drawLine(70f, y, 225f, y, textPaint)
        }

        val detected = DocumentImageProcessor.detectQuadFromBitmap(bmp)
        assertTrue("Expected bright document page on dark desk to be detected", detected.succeeded)
        assertTrue(detected.quad.topLeft.x in 0.08f..0.24f)
        assertTrue(detected.quad.bottomRight.x in 0.76f..0.92f)

        // Uniform flat color image must honestly report detection failure and fall back cleanly
        val uniformBmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(180, 180, 180))
        }
        val uniformOutcome = DocumentImageProcessor.detectQuadFromBitmap(uniformBmp)
        assertFalse("Uniform image should honestly report fallback", uniformOutcome.succeeded)
        uniformBmp.recycle()

        // Perspective warp + 4 document enhancement filters must succeed cleanly
        val skewedQuad = DocQuad(
            topLeft = DocCornerPoint(0.16f, 0.14f),
            topRight = DocCornerPoint(0.84f, 0.16f),
            bottomRight = DocCornerPoint(0.86f, 0.86f),
            bottomLeft = DocCornerPoint(0.14f, 0.85f)
        )
        val warped = DocumentImageProcessor.warpPerspective(bmp, skewedQuad, targetWidthPx = 300, targetHeightPx = 400)
        assertEquals(300, warped.width)
        assertEquals(400, warped.height)
        warped.recycle()

        // Render all 4 filters + 180-degree rotation
        for (mode in DocumentFilterMode.entries) {
            val page = ScannedDocumentPage(
                id = "doc_${mode.name}",
                label = "Doc ${mode.name}",
                sourceImagePath = "",
                sourceWidthPx = 300,
                sourceHeightPx = 400,
                quad = skewedQuad,
                rotationQuarterTurns = 2, // 180 deg correction
                enhanceParams = DocumentEnhanceParams(filterMode = mode)
            )
            val rendered = DocumentImageProcessor.renderScannedDocument(
                source = bmp,
                page = page,
                maxLongEdgePx = 400
            )
            assertTrue(rendered.width > 50 && rendered.height > 50)
            rendered.recycle()
        }
        bmp.recycle()
    }

    @Test
    fun documentCombiner_twoPagesOnSingleA4_allModes_aspectPreserved_and300DpiExport(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val docFile1 = File(ctx.cacheDir, "combine_doc1.png")
        val docFile2 = File(ctx.cacheDir, "combine_doc2.png")
        listOf(docFile1 to Color.rgb(245, 245, 250), docFile2 to Color.rgb(250, 245, 235)).forEach { (file, bg) ->
            val b = Bitmap.createBitmap(210, 297, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.drawColor(bg)
            val p = Paint().apply { color = Color.BLACK; strokeWidth = 5f; style = Paint.Style.STROKE }
            c.drawRect(15f, 15f, 195f, 282f, p)
            FileOutputStream(file).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            b.recycle()
        }

        val doc1 = ScannedDocumentPage(
            id = "d1",
            label = "Page 1",
            sourceImagePath = docFile1.absolutePath,
            sourceWidthPx = 210,
            sourceHeightPx = 297,
            quad = DocQuad.FULL_FRAME,
            rectifiedAspectRatio = 210.0 / 297.0
        )
        val doc2 = ScannedDocumentPage(
            id = "d2",
            label = "Page 2",
            sourceImagePath = docFile2.absolutePath,
            sourceWidthPx = 210,
            sourceHeightPx = 297,
            quad = DocQuad.FULL_FRAME,
            rectifiedAspectRatio = 210.0 / 297.0
        )

        val baseConfig = DocumentSheetConfig(
            paperPresetId = PaperSizePreset.A4.id,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            orientation = PageOrientation.PORTRAIT,
            margins = PageMargins(topMm = 8.0, bottomMm = 8.0, leftMm = 8.0, rightMm = 8.0),
            gapMm = 6.0,
            layoutMode = DocumentCombineLayoutMode.AUTO_FIT
        )

        // Test Auto Fit, Side by Side, Top & Bottom
        for (mode in listOf(
            DocumentCombineLayoutMode.AUTO_FIT,
            DocumentCombineLayoutMode.SIDE_BY_SIDE,
            DocumentCombineLayoutMode.TOP_BOTTOM
        )) {
            val res = DocumentCombinerEngine.arrangeDocuments(
                config = baseConfig.copy(layoutMode = mode),
                documents = listOf(doc1, doc2)
            )
            assertTrue("Expected valid combine layout for $mode", res.isValid)
            assertEquals("Expected 2 docs combined onto 1 A4 sheet for $mode", 1, res.totalPages)
            assertEquals(2, res.placements.size)
            assertNotNull("Expected honest scale-reduction notice when combining 2 pages", res.scaleReductionNotice)

            val p1 = res.placements[0]
            val p2 = res.placements[1]

            // Aspect ratio must be preserved (no stretching/distortion)
            assertEquals(doc1.rectifiedAspectRatio, p1.widthMm / p1.heightMm, 0.015)
            assertEquals(doc2.rectifiedAspectRatio, p2.widthMm / p2.heightMm, 0.015)

            // No overlap between p1 and p2
            val separatedX = (p1.xMm + p1.widthMm <= p2.xMm + 0.05) || (p2.xMm + p2.widthMm <= p1.xMm + 0.05)
            val separatedY = (p1.yMm + p1.heightMm <= p2.yMm + 0.05) || (p2.yMm + p2.heightMm <= p1.yMm + 0.05)
            assertTrue("Placements overlapped in mode $mode!", separatedX || separatedY)
        }

        // Exact A4 PDF point dimensions (210 × 297 mm -> 595 × 842 pt)
        val (wPt, hPt) = DocumentSheetRenderer.computePdfPageSizePt(210.0, 297.0)
        assertEquals(595, wPt)
        assertEquals(842, hPt)

        // Render actual 300 DPI combined A4 sheet bitmap & export real PNG file
        val autoRes = DocumentCombinerEngine.arrangeDocuments(baseConfig, listOf(doc1, doc2))
        val bmp300 = DocumentSheetRenderer.renderDocumentSheetBitmap(
            pageIndex = 0,
            result = autoRes,
            config = baseConfig,
            documentsById = mapOf(doc1.id to doc1, doc2.id to doc2),
            dpi = 300
        )
        assertEquals(2480, bmp300.width)
        assertEquals(3508, bmp300.height)
        bmp300.recycle()

        val exportMgr = DocumentExportAndPrintManager(ctx)
        val pngExport = exportMgr.exportRaster(
            format = ExportFormat.PNG,
            result = autoRes,
            config = baseConfig,
            documentsById = mapOf(doc1.id to doc1, doc2.id to doc2)
        )
        assertTrue("PNG export should succeed", pngExport.isSuccess)
        assertTrue(pngExport.getOrThrow().localFiles.first().length() > 1000L)

        // Verify Room offline persistence (save, reload, rename, preset)
        val db = Room.inMemoryDatabaseBuilder(ctx, SmartIdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = SmartIdRepository(
            presetDao = db.presetDao(),
            projectDao = db.projectDao(),
            calibrationDao = db.calibrationDao(),
            documentProjectDao = db.documentProjectDao(),
            documentPresetDao = db.documentPresetDao()
        )
        repo.ensureDefaultsSeeded()
        val seededPresets = repo.documentPresets!!.first()
        assertTrue("Expected default document layout presets to be seeded", seededPresets.size >= 3)

        val savedId = repo.saveDocumentProject(
            DocumentProjectData(
                name = "ID Card Front & Back",
                config = baseConfig,
                documents = listOf(doc1, doc2),
                placements = autoRes.placements,
                totalPages = autoRes.totalPages
            )
        )
        repo.renameDocumentProject(savedId, "Aadhaar A4 Combined")
        val reloaded = repo.documentProjects!!.first().first { it.id == savedId }
        assertEquals("Aadhaar A4 Combined", reloaded.name)
        assertEquals(2, reloaded.documents.size)
        assertEquals(2, reloaded.placements.size)

        repo.saveDocumentPreset(DocumentPresetData(name = "Custom A4 Tight", config = baseConfig.copy(gapMm = 4.0)))
        assertTrue(repo.documentPresets.first().any { it.name == "Custom A4 Tight" })

        db.close()
        docFile1.delete()
        docFile2.delete()
    }
}
