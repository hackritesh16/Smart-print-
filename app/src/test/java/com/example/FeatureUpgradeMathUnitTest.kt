package com.example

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
import com.example.core.scanner.DocumentSheetConfig
import com.example.core.scanner.DocumentSheetRenderer
import com.example.core.scanner.PlacementCorner
import com.example.core.scanner.ScannedDocumentPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FeatureUpgradeMathUnitTest {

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

        assertEquals(layoutOrig.totalCopiesPlaced, layoutCenter.totalCopiesPlaced)
        assertEquals(layoutOrig.totalCopiesPlaced, layoutExact.totalCopiesPlaced)
        assertEquals(layoutOrig.pages.first().slots, layoutCenter.pages.first().slots)
        assertEquals(layoutOrig.pages.first().slots, layoutExact.pages.first().slots)

        val page = layoutOrig.pages.first()
        val plan = CuttingGuideGeometry.computeForPage(page, baseConfig)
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

        val row0Slots = page.slots.filter { abs(it.outerYMm - page.slots.first().outerYMm) < 0.05 }.sortedBy { it.outerXMm }
        assertTrue(row0Slots.size >= 2)
        val expectedMidX = ((row0Slots[0].outerXMm + row0Slots[0].outerWidthMm) + row0Slots[1].outerXMm) / 2.0
        assertEquals(6.0, row0Slots[1].outerXMm - (row0Slots[0].outerXMm + row0Slots[0].outerWidthMm), 0.02)

        val verticalXs = plan.segments.filter { abs(it.x1Mm - it.x2Mm) < 0.01 }.map { it.x1Mm }
        assertTrue(
            "Expected vertical cut line at exact center-gap X=$expectedMidX mm, got $verticalXs",
            verticalXs.any { abs(it - expectedMidX) < 0.05 }
        )

        val col0Slots = page.slots.filter { abs(it.outerXMm - row0Slots[0].outerXMm) < 0.05 }.sortedBy { it.outerYMm }
        assertTrue(col0Slots.size >= 2)
        val expectedMidY = ((col0Slots[0].outerYMm + col0Slots[0].outerHeightMm) + col0Slots[1].outerYMm) / 2.0
        assertEquals(10.0, col0Slots[1].outerYMm - (col0Slots[0].outerYMm + col0Slots[0].outerHeightMm), 0.02)

        val horizontalYs = plan.segments.filter { abs(it.y1Mm - it.y2Mm) < 0.01 }.map { it.y1Mm }
        assertTrue(
            "Expected horizontal cut line at exact center-gap Y=$expectedMidY mm, got $horizontalYs",
            horizontalYs.any { abs(it - expectedMidY) < 0.05 }
        )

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
    fun cuttingGuides_mode2CenterGap_worksWith90DegreeRotationAndWarnsAtZeroGap() {
        val cfgRotated = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperPresetId = PaperSizePreset.PHOTO_4X6.id,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.PORTRAIT,
            margins = PageMargins(topMm = 4.0, bottomMm = 4.0, leftMm = 4.0, rightMm = 4.0),
            spacing = PhotoSpacing(horizontalGapMm = 4.0, verticalGapMm = 4.0, linked = true),
            allowSpaceSavingRotation = true,
            cuttingGuides = CuttingGuideSettings(enabled = true, mode = CuttingGuideMode.CENTER_GAP)
        )
        val layoutRot = PrintLayoutEngine.calculateLayout(
            cfgRotated,
            listOf(CustomerPhotoItem(id = "c1", label = "P1", imagePath = "", copies = 8))
        )
        val planRot = CuttingGuideGeometry.computeForPage(layoutRot.pages.first(), cfgRotated)
        assertTrue(planRot.segments.isNotEmpty())
        assertTrue(planRot.warnings.isEmpty())

        val cfgZero = cfgRotated.copy(
            spacing = PhotoSpacing(horizontalGapMm = 0.0, verticalGapMm = 0.0, linked = true)
        )
        val layoutZero = PrintLayoutEngine.calculateLayout(
            cfgZero,
            listOf(CustomerPhotoItem(id = "c1", label = "P1", imagePath = "", copies = 4))
        )
        val planZero = CuttingGuideGeometry.computeForPage(layoutZero.pages.first(), cfgZero)
        assertTrue(planZero.segments.isEmpty())
        assertTrue(planZero.warnings.any { it.contains("no white gap", ignoreCase = true) })
    }

    @Test
    fun cuttingGuides_mode3ExactSize_alignsToPhotoBoundariesOutsideBorderAndWarnsWhenTight() {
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
        val verticalXs = planOutside.segments.filter { abs(it.x1Mm - it.x2Mm) < 0.01 }.map { it.x1Mm }
        assertTrue(verticalXs.any { abs(it - firstSlot.photoXMm) < 0.02 })
        assertTrue(verticalXs.any { abs(it - (firstSlot.photoXMm + firstSlot.photoWidthMm)) < 0.02 })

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

    @Test
    fun documentCombiner_twoPagesOnSingleA4_allModes_aspectPreserved_andExactA4PdfPoints() {
        val doc1 = ScannedDocumentPage(
            id = "d1",
            label = "Page 1",
            sourceImagePath = "",
            sourceWidthPx = 2100,
            sourceHeightPx = 2970,
            quad = DocQuad.FULL_FRAME,
            rectifiedAspectRatio = 210.0 / 297.0
        )
        val doc2 = ScannedDocumentPage(
            id = "d2",
            label = "Page 2",
            sourceImagePath = "",
            sourceWidthPx = 2100,
            sourceHeightPx = 2970,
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

        for (mode in listOf(
            DocumentCombineLayoutMode.AUTO_FIT,
            DocumentCombineLayoutMode.SIDE_BY_SIDE,
            DocumentCombineLayoutMode.TOP_BOTTOM
        )) {
            val res = DocumentCombinerEngine.arrangeDocuments(
                config = baseConfig.copy(layoutMode = mode),
                documents = listOf(doc1, doc2)
            )
            assertTrue(res.isValid)
            assertEquals(1, res.totalPages)
            assertEquals(2, res.placements.size)
            assertNotNull(res.scaleReductionNotice)

            val p1 = res.placements[0]
            val p2 = res.placements[1]
            assertEquals(doc1.rectifiedAspectRatio, p1.widthMm / p1.heightMm, 0.015)
            assertEquals(doc2.rectifiedAspectRatio, p2.widthMm / p2.heightMm, 0.015)

            val separatedX = (p1.xMm + p1.widthMm <= p2.xMm + 0.05) || (p2.xMm + p2.widthMm <= p1.xMm + 0.05)
            val separatedY = (p1.yMm + p1.heightMm <= p2.yMm + 0.05) || (p2.yMm + p2.heightMm <= p1.yMm + 0.05)
            assertTrue("Placements overlapped in mode $mode", separatedX || separatedY)
        }

        // Manual move + snap + aspect-locked resize
        val autoRes = DocumentCombinerEngine.arrangeDocuments(baseConfig, listOf(doc1, doc2))
        val moved = DocumentCombinerEngine.moveWithSnap(
            target = autoRes.placements[0],
            dxMm = 5.0,
            dyMm = 4.0,
            config = baseConfig,
            siblingsOnSamePage = autoRes.placements
        )
        assertTrue(moved.xMm >= 0.0 && moved.xMm + moved.widthMm <= baseConfig.effectivePaperWidthMm)
        val resized = DocumentCombinerEngine.resizePlacement(
            target = moved,
            scaleFactor = 0.85,
            config = baseConfig,
            aspectRatio = doc1.rectifiedAspectRatio
        )
        assertEquals(doc1.rectifiedAspectRatio, resized.widthMm / resized.heightMm, 0.02)

        // Exact A4 PDF points (210 x 297 mm -> 595 x 842 pt)
        val (wPt, hPt) = DocumentSheetRenderer.computePdfPageSizePt(210.0, 297.0)
        assertEquals(595, wPt)
        assertEquals(842, hPt)
    }

    @Test
    fun docQuad_rotationAndUnrotation_mapsCornersAccuratelyForAllQuarterTurns() {
        val quad = DocQuad(
            topLeft = DocCornerPoint(0.10f, 0.20f),
            topRight = DocCornerPoint(0.85f, 0.25f),
            bottomRight = DocCornerPoint(0.90f, 0.80f),
            bottomLeft = DocCornerPoint(0.15f, 0.75f)
        )

        fun assertPointEquals(expected: DocCornerPoint, actual: DocCornerPoint) {
            assertEquals(expected.x, actual.x, 1e-5f)
            assertEquals(expected.y, actual.y, 1e-5f)
        }

        // 90° R (CW): (x, y) -> (1 - y, x)
        val r90 = quad.rotatedClockwise(1)
        assertPointEquals(DocCornerPoint(0.80f, 0.10f), r90.topLeft)
        assertPointEquals(DocCornerPoint(0.75f, 0.85f), r90.topRight)
        assertPointEquals(DocCornerPoint(0.20f, 0.90f), r90.bottomRight)
        assertPointEquals(DocCornerPoint(0.25f, 0.15f), r90.bottomLeft)

        // 180°: (x, y) -> (1 - x, 1 - y)
        val r180 = quad.rotatedClockwise(2)
        assertPointEquals(DocCornerPoint(0.90f, 0.80f), r180.topLeft)
        assertPointEquals(DocCornerPoint(0.15f, 0.75f), r180.topRight)
        assertPointEquals(DocCornerPoint(0.10f, 0.20f), r180.bottomRight)
        assertPointEquals(DocCornerPoint(0.85f, 0.25f), r180.bottomLeft)

        // 90° L (270° CW / -1): (x, y) -> (y, 1 - x)
        val l90 = quad.rotatedClockwise(-1)
        assertPointEquals(DocCornerPoint(0.20f, 0.90f), l90.topLeft)
        assertPointEquals(DocCornerPoint(0.25f, 0.15f), l90.topRight)
        assertPointEquals(DocCornerPoint(0.80f, 0.10f), l90.bottomRight)
        assertPointEquals(DocCornerPoint(0.75f, 0.85f), l90.bottomLeft)
        assertPointEquals(l90.topLeft, quad.rotatedClockwise(3).topLeft)

        // Round-trip inverse for all turns including negative and wrap-around values
        for (turns in listOf(-5, -1, 0, 1, 2, 3, 4, 5)) {
            val roundTrip = quad.rotatedClockwise(turns).unrotatedClockwise(turns)
            assertPointEquals(quad.topLeft, roundTrip.topLeft)
            assertPointEquals(quad.topRight, roundTrip.topRight)
            assertPointEquals(quad.bottomRight, roundTrip.bottomRight)
            assertPointEquals(quad.bottomLeft, roundTrip.bottomLeft)
        }
    }

    @Test
    fun documentCombiner_cornerDragResize_anchorsOppositeCorner_preservesRatio_andClampsBounds() {
        val config = DocumentSheetConfig(
            paperPresetId = PaperSizePreset.A4.id,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            orientation = PageOrientation.PORTRAIT,
            margins = PageMargins(topMm = 8.0, bottomMm = 8.0, leftMm = 8.0, rightMm = 8.0)
        )
        val ratio = 0.75
        val doc = ScannedDocumentPage(id = "d1", sourceImagePath = "", rectifiedAspectRatio = ratio)
        val base = DocumentCombinerEngine.arrangeDocuments(config, listOf(doc)).placements.first()
            .copy(xMm = 40.0, yMm = 50.0, widthMm = 90.0, heightMm = 120.0, rotationDegrees = 0f, lockAspectRatio = true)

        // 1. Drag BOTTOM_RIGHT outward: TOP_LEFT stays anchored at (40, 50)
        val grown = DocumentCombinerEngine.resizePlacementFromCorner(
            target = base,
            corner = PlacementCorner.BOTTOM_RIGHT,
            pointerXMm = 160.0,
            pointerYMm = 210.0,
            config = config,
            aspectRatio = ratio
        )
        assertEquals(40.0, grown.xMm, 0.01)
        assertEquals(50.0, grown.yMm, 0.01)
        assertEquals(120.0, grown.widthMm, 0.01)
        assertEquals(160.0, grown.heightMm, 0.01)
        assertEquals(ratio, grown.widthMm / grown.heightMm, 0.001)

        // 2. Drag TOP_LEFT inward: BOTTOM_RIGHT stays anchored at (130, 170)
        val shrunk = DocumentCombinerEngine.resizePlacementFromCorner(
            target = base,
            corner = PlacementCorner.TOP_LEFT,
            pointerXMm = 70.0,
            pointerYMm = 90.0,
            config = config,
            aspectRatio = ratio
        )
        assertEquals(130.0, shrunk.xMm + shrunk.widthMm, 0.01)
        assertEquals(170.0, shrunk.yMm + shrunk.heightMm, 0.01)
        assertEquals(60.0, shrunk.widthMm, 0.01)
        assertEquals(80.0, shrunk.heightMm, 0.01)
        assertEquals(ratio, shrunk.widthMm / shrunk.heightMm, 0.001)

        // 3. Drag past opposite corner: enforces minimum size bound >= 25mm
        val tooSmall = DocumentCombinerEngine.resizePlacementFromCorner(
            target = base,
            corner = PlacementCorner.BOTTOM_RIGHT,
            pointerXMm = 10.0,
            pointerYMm = 10.0,
            config = config,
            aspectRatio = ratio
        )
        assertEquals(40.0, tooSmall.xMm, 0.01)
        assertEquals(50.0, tooSmall.yMm, 0.01)
        assertTrue(tooSmall.widthMm >= 24.99 && tooSmall.heightMm >= 24.99)
        assertEquals(ratio, tooSmall.widthMm / tooSmall.heightMm, 0.001)

        // 4. Drag far outside A4 margins: clamps cleanly within printable bounds
        val clamped = DocumentCombinerEngine.resizePlacementFromCorner(
            target = base,
            corner = PlacementCorner.BOTTOM_RIGHT,
            pointerXMm = 400.0,
            pointerYMm = 500.0,
            config = config,
            aspectRatio = ratio
        )
        assertEquals(40.0, clamped.xMm, 0.01)
        assertEquals(50.0, clamped.yMm, 0.01)
        assertTrue(clamped.xMm + clamped.widthMm <= 202.01)
        assertTrue(clamped.yMm + clamped.heightMm <= 289.01)
        assertEquals(ratio, clamped.widthMm / clamped.heightMm, 0.001)

        // 5. Rotated 90° placement: opposite world corner stays anchored & all corners stay inside sheet
        val rotated = base.copy(xMm = 60.0, yMm = 80.0, widthMm = 60.0, heightMm = 80.0, rotationDegrees = 90f)
        val origAnchor = DocumentCombinerEngine.cornerPositionMm(rotated, PlacementCorner.TOP_LEFT)
        val resizedRot = DocumentCombinerEngine.resizePlacementFromCorner(
            target = rotated,
            corner = PlacementCorner.BOTTOM_RIGHT,
            pointerXMm = 10.0,
            pointerYMm = 200.0,
            config = config,
            aspectRatio = ratio
        )
        val newAnchor = DocumentCombinerEngine.cornerPositionMm(resizedRot, PlacementCorner.TOP_LEFT)
        assertEquals(origAnchor.first, newAnchor.first, 0.01)
        assertEquals(origAnchor.second, newAnchor.second, 0.01)
        assertEquals(ratio, resizedRot.widthMm / resizedRot.heightMm, 0.001)
        for (c in PlacementCorner.entries) {
            val (cx, cy) = DocumentCombinerEngine.cornerPositionMm(resizedRot, c)
            assertTrue("Corner $c x=$cx out of bounds", cx in 7.99..202.01)
            assertTrue("Corner $c y=$cy out of bounds", cy in 7.99..289.01)
        }
    }

    @Test
    fun photoEditSizingAndCoverScalePreserveAspectRatios() {
        // Passport 35 × 45 mm
        val passportAspect = com.example.core.imaging.PhotoEditProcessor.computeAspectRatio(35.0, 45.0)
        assertEquals(35.0 / 45.0, passportAspect.toDouble(), 0.001)

        val (prevW, prevH) = com.example.core.imaging.PhotoEditProcessor.computePreviewOutputSize(640, passportAspect)
        assertEquals(640, prevH)
        assertEquals(passportAspect, prevW.toFloat() / prevH.toFloat(), 0.01f)

        val (hqW, hqH) = com.example.core.imaging.PhotoEditProcessor.computeHighQualityRenderSize(35.0, 45.0, dpi = 300.0)
        assertEquals(413, hqW)
        assertEquals(531, hqH)

        // Large poster capped safely while preserving aspect ratio
        val (capW, capH) = com.example.core.imaging.PhotoEditProcessor.computeHighQualityRenderSize(
            targetWidthMm = 210.0,
            targetHeightMm = 297.0,
            dpi = 300.0,
            maxDimensionPx = 2048
        )
        assertEquals(2048, capH)
        assertEquals(210.0 / 297.0, capW.toDouble() / capH.toDouble(), 0.01)

        // Landscape 45 × 35 mm and Square 1:1
        val landAspect = com.example.core.imaging.PhotoEditProcessor.computeAspectRatio(45.0, 35.0)
        val (landW, landH) = com.example.core.imaging.PhotoEditProcessor.computePreviewOutputSize(640, landAspect)
        assertEquals(640, landW)
        assertEquals(landAspect, landW.toFloat() / landH.toFloat(), 0.01f)

        val (sqW, sqH) = com.example.core.imaging.PhotoEditProcessor.computePreviewOutputSize(640, 1.0f)
        assertEquals(640, sqW)
        assertEquals(640, sqH)

        // Cover scale with and without 90° quarter turn ensures zero blank gaps
        val coverNormal = com.example.core.imaging.PhotoEditProcessor.computeCoverScale(
            srcWidth = 1000f,
            srcHeight = 2000f,
            outputWidth = 350f,
            outputHeight = 450f,
            quarterTurns = 0
        )
        assertTrue(1000f * coverNormal >= 349.9f && 2000f * coverNormal >= 449.9f)

        val coverRotated = com.example.core.imaging.PhotoEditProcessor.computeCoverScale(
            srcWidth = 1000f,
            srcHeight = 2000f,
            outputWidth = 350f,
            outputHeight = 450f,
            quarterTurns = 1
        )
        assertTrue(2000f * coverRotated >= 349.9f && 1000f * coverRotated >= 449.9f)

        // Extreme aspect ratios clamp safely
        assertEquals(0.4f, com.example.core.imaging.PhotoEditProcessor.computeAspectRatio(10.0, 100.0), 0.0001f)
        assertEquals(2.5f, com.example.core.imaging.PhotoEditProcessor.computeAspectRatio(100.0, 10.0), 0.0001f)
    }

    @Test
    fun aiBackgroundRefinerPreservesPersonAndSmoothsEdges() {
        // Confidence curve: deep bg -> 0, deep fg -> 1, boundary smoothly between 0 and 1
        assertEquals(0f, com.example.core.imaging.AiBackgroundRefiner.refineConfidence(0.05f, 0.5f, 0.12f), 0.0001f)
        assertEquals(1f, com.example.core.imaging.AiBackgroundRefiner.refineConfidence(0.95f, 0.5f, 0.12f), 0.0001f)
        val mid = com.example.core.imaging.AiBackgroundRefiner.refineConfidence(0.50f, 0.5f, 0.12f)
        assertEquals(0.5f, mid, 0.001f)

        // Bilinear sampling interpolates smoothly
        val small = com.example.core.imaging.SegmentationMask(
            width = 2,
            height = 2,
            foregroundConfidence = floatArrayOf(0f, 1f, 0f, 1f)
        )
        assertEquals(0.5f, com.example.core.imaging.AiBackgroundRefiner.sampleMaskBilinear(small, 0.5f, 0.5f), 0.001f)

        // Separable smoothing dampens isolated spike
        val noisy = FloatArray(25) { 0f }
        noisy[12] = 1f
        val smoothed = com.example.core.imaging.AiBackgroundRefiner.smoothMaskSeparable(
            com.example.core.imaging.SegmentationMask(5, 5, noisy),
            radius = 1
        )
        assertTrue(smoothed.foregroundConfidence[12] < 0.5f)
        assertTrue(smoothed.foregroundConfidence[11] > 0f)

        // Composite replaces bg with custom blue while preserving opaque person pixels bit-for-bit
        val w = 10
        val h = 10
        val skinPixel = (0xFF shl 24) or (210 shl 16) or (165 shl 8) or 130
        val wallPixel = (0xFF shl 24) or (220 shl 16) or (220 shl 8) or 220
        val studioBlue = (0xFF shl 24) or (0x25 shl 16) or (0x63 shl 8) or 0xEB
        val srcPixels = IntArray(w * h) { wallPixel }
        val maskData = FloatArray(w * h) { 0f }
        for (y in 3..7) {
            for (x in 3..7) {
                srcPixels[y * w + x] = skinPixel
                maskData[y * w + x] = 1f
            }
        }
        val composited = com.example.core.imaging.AiBackgroundRefiner.compositeWithRefinedMask(
            pixels = srcPixels,
            width = w,
            height = h,
            rawMask = com.example.core.imaging.SegmentationMask(w, h, maskData),
            targetColorArgb = studioBlue,
            cutoutThreshold = 0.5f,
            edgeFeather = 0.3f
        )
        // Outer corner = exact replacement studio blue
        assertEquals(studioBlue, composited[0])
        // Center face pixel = bit-for-bit untouched original skin pixel
        assertEquals(skinPixel, composited[5 * w + 5])
    }
}
