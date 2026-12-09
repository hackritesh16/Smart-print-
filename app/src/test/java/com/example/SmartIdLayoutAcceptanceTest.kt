package com.example

import com.example.core.imaging.ImageImportManager
import com.example.core.layout.LayoutPage
import com.example.core.layout.PrintLayoutEngine
import com.example.core.model.BorderMode
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PageMargins
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PhotoBorderSettings
import com.example.core.model.PhotoSpacing
import com.example.core.model.PrintSheetConfig
import com.example.core.model.QualityLevel
import com.example.core.units.PhysicalUnit
import com.example.core.units.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartIdLayoutAcceptanceTest {

    private fun assertNoOverlapAndWithinBounds(page: LayoutPage, margins: PageMargins) {
        val minX = margins.leftMm - 1e-4
        val minY = margins.topMm - 1e-4
        val maxX = page.pageWidthMm - margins.rightMm + 1e-4
        val maxY = page.pageHeightMm - margins.bottomMm + 1e-4

        for (slot in page.slots) {
            assertTrue("Slot left ${slot.outerXMm} < $minX", slot.outerXMm >= minX)
            assertTrue("Slot top ${slot.outerYMm} < $minY", slot.outerYMm >= minY)
            assertTrue("Slot right ${slot.outerXMm + slot.outerWidthMm} > $maxX", slot.outerXMm + slot.outerWidthMm <= maxX)
            assertTrue("Slot bottom ${slot.outerYMm + slot.outerHeightMm} > $maxY", slot.outerYMm + slot.outerHeightMm <= maxY)
        }

        for (i in page.slots.indices) {
            for (j in i + 1 until page.slots.size) {
                val a = page.slots[i]
                val b = page.slots[j]
                val separatedX = (a.outerXMm + a.outerWidthMm <= b.outerXMm + 1e-4) ||
                    (b.outerXMm + b.outerWidthMm <= a.outerXMm + 1e-4)
                val separatedY = (a.outerYMm + a.outerHeightMm <= b.outerYMm + 1e-4) ||
                    (b.outerYMm + b.outerHeightMm <= a.outerYMm + 1e-4)
                assertTrue("Slots $i and $j overlap!", separatedX || separatedY)
            }
        }
    }

    @Test
    fun acceptance1_35x45mmOn4x6InchSheetFits8WithoutOverlap() {
        val config = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperPresetId = PaperSizePreset.PHOTO_4X6.id,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.LANDSCAPE,
            margins = PageMargins(3.0, 3.0, 3.0, 3.0, linked = true),
            spacing = PhotoSpacing(2.0, 2.0, linked = true, autoSpacing = false),
            border = PhotoBorderSettings(enabled = true, thicknessMm = 0.5, mode = BorderMode.INSIDE)
        )
        val customer = CustomerPhotoItem(id = "c1", label = "Customer A", imagePath = "/tmp/a.jpg", copies = 8)
        val result = PrintLayoutEngine.calculateLayout(config, listOf(customer))

        assertTrue(result.isValid)
        assertEquals(8, result.copiesPerSheet)
        assertEquals(1, result.totalPages)
        assertEquals(8, result.totalCopiesPlaced)
        assertEquals(0, result.remainingUnusedSlots)
        result.pages.forEach { page ->
            assertNoOverlapAndWithinBounds(page, config.margins)
            page.slots.forEach { slot ->
                assertEquals(35.0, slot.photoWidthMm, 1e-4)
                assertEquals(45.0, slot.photoHeightMm, 1e-4)
            }
        }
    }

    @Test
    fun acceptance2_customPhotoSizeAndOutsideBorderIncludedInOccupiedSpace() {
        val baseConfig = PrintSheetConfig(
            photoWidthMm = 32.5,
            photoHeightMm = 42.5,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.LANDSCAPE,
            margins = PageMargins(4.0, 4.0, 4.0, 4.0, linked = true),
            spacing = PhotoSpacing(2.0, 2.0, linked = true),
            border = PhotoBorderSettings(enabled = true, thicknessMm = 2.0, mode = BorderMode.OUTSIDE),
            allowSpaceSavingRotation = false
        )
        val customer = CustomerPhotoItem(id = "c1", label = "Custom", imagePath = "/tmp/a.jpg", copies = 6)

        // 1. Standard non-rotated grid: exact 32.5x42.5 + 4.0mm outside border = 36.5x46.5mm
        val normalRes = PrintLayoutEngine.calculateLayout(baseConfig, listOf(customer))
        assertTrue(normalRes.isValid)
        val slot = normalRes.pages.first().slots.first()
        assertEquals(36.5, slot.outerWidthMm, 1e-4)
        assertEquals(46.5, slot.outerHeightMm, 1e-4)
        assertEquals(32.5, slot.photoWidthMm, 1e-4)
        assertEquals(42.5, slot.photoHeightMm, 1e-4)
        assertEquals(slot.outerXMm + 2.0, slot.photoXMm, 1e-4)
        assertEquals(slot.outerYMm + 2.0, slot.photoYMm, 1e-4)
        assertNoOverlapAndWithinBounds(normalRes.pages.first(), baseConfig.margins)

        // 2. With space-saving 90-degree rotation enabled: doubles capacity from 3/sheet to 6/sheet!
        val rotatedRes = PrintLayoutEngine.calculateLayout(
            baseConfig.copy(allowSpaceSavingRotation = true),
            listOf(customer)
        )
        assertTrue(rotatedRes.isValid)
        assertTrue(rotatedRes.rotatedForEfficiency)
        assertEquals(6, rotatedRes.copiesPerSheet)
        assertEquals(1, rotatedRes.totalPages)
        val rSlot = rotatedRes.pages.first().slots.first()
        assertEquals(46.5, rSlot.outerWidthMm, 1e-4)
        assertEquals(36.5, rSlot.outerHeightMm, 1e-4)
        assertNoOverlapAndWithinBounds(rotatedRes.pages.first(), baseConfig.margins)
    }

    @Test
    fun acceptance3_independentTopBottomLeftRightMarginsRespected() {
        val margins = PageMargins(topMm = 12.0, bottomMm = 8.0, leftMm = 15.0, rightMm = 6.0, linked = false)
        val config = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            orientation = PageOrientation.PORTRAIT,
            margins = margins,
            spacing = PhotoSpacing(2.0, 2.0)
        )
        val customer = CustomerPhotoItem(id = "c1", label = "Customer", imagePath = "/tmp/a.jpg", copies = 10)
        val result = PrintLayoutEngine.calculateLayout(config, listOf(customer))

        assertTrue(result.isValid)
        assertEquals(210.0 - 21.0, result.printableWidthMm, 1e-4)
        assertEquals(297.0 - 20.0, result.printableHeightMm, 1e-4)
        result.pages.forEach { assertNoOverlapAndWithinBounds(it, margins) }
    }

    @Test
    fun acceptance4_independentHorizontalAndVerticalGapsExact() {
        val config = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperWidthMm = 210.0,
            paperHeightMm = 297.0,
            orientation = PageOrientation.PORTRAIT,
            margins = PageMargins(5.0, 5.0, 5.0, 5.0),
            spacing = PhotoSpacing(horizontalGapMm = 4.5, verticalGapMm = 9.0, linked = false, autoSpacing = false),
            border = PhotoBorderSettings(enabled = false),
            allowSpaceSavingRotation = false
        )
        val customer = CustomerPhotoItem(id = "c1", label = "Customer", imagePath = "/tmp/a.jpg", copies = 10)
        val result = PrintLayoutEngine.calculateLayout(config, listOf(customer))

        assertTrue(result.isValid)
        val slots = result.pages.first().slots
        // First row: slot[0] and slot[1] gap should be exact 4.5 mm
        val measuredHGap = slots[1].outerXMm - (slots[0].outerXMm + slots[0].outerWidthMm)
        assertEquals(4.5, measuredHGap, 1e-4)
        // Find first slot on row 2 (same X as slot[0])
        val row2Slot = slots.first { kotlin.math.abs(it.outerXMm - slots[0].outerXMm) < 1e-3 && it.outerYMm > slots[0].outerYMm }
        val measuredVGap = row2Slot.outerYMm - (slots[0].outerYMm + slots[0].outerHeightMm)
        assertEquals(9.0, measuredVGap, 1e-4)
    }

    @Test
    fun acceptance5And6_multiCustomerShopModeAndAutoPagination() {
        val config = PrintSheetConfig(
            photoWidthMm = 35.0,
            photoHeightMm = 45.0,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            orientation = PageOrientation.LANDSCAPE,
            margins = PageMargins(3.0, 3.0, 3.0, 3.0),
            spacing = PhotoSpacing(2.0, 2.0)
        )
        val customers = listOf(
            CustomerPhotoItem(id = "a", label = "Customer A", imagePath = "/tmp/a.jpg", copies = 4),
            CustomerPhotoItem(id = "b", label = "Customer B", imagePath = "/tmp/b.jpg", copies = 6),
            CustomerPhotoItem(id = "c", label = "Customer C", imagePath = "/tmp/c.jpg", copies = 8)
        )
        val result = PrintLayoutEngine.calculateLayout(config, customers)

        assertTrue(result.isValid)
        assertEquals(18, result.totalCopiesPlaced)
        assertEquals(3, result.totalPages) // 8 + 8 + 2 = 18 across 3 sheets of 4x6
        assertEquals(6, result.remainingUnusedSlots)
        result.pages.forEach { assertNoOverlapAndWithinBounds(it, config.margins) }

        // Mixed photo sizes in Shop Mode
        val mixedCustomers = listOf(
            CustomerPhotoItem(id = "a", label = "Passport EU", imagePath = "/tmp/a.jpg", copies = 4, useCustomSize = true, customWidthMm = 35.0, customHeightMm = 45.0),
            CustomerPhotoItem(id = "b", label = "US Visa", imagePath = "/tmp/b.jpg", copies = 2, useCustomSize = true, customWidthMm = 50.8, customHeightMm = 50.8)
        )
        val mixedResult = PrintLayoutEngine.calculateLayout(config, mixedCustomers)
        assertTrue(mixedResult.isValid)
        assertEquals(6, mixedResult.totalCopiesPlaced)
        mixedResult.pages.forEach { assertNoOverlapAndWithinBounds(it, config.margins) }
    }

    @Test
    fun acceptance12_invalidDimensionsProduceUnderstandableErrors() {
        val hugePhotoConfig = PrintSheetConfig(
            photoWidthMm = 180.0,
            photoHeightMm = 200.0,
            paperWidthMm = 101.6,
            paperHeightMm = 152.4,
            margins = PageMargins(5.0, 5.0, 5.0, 5.0)
        )
        val customer = CustomerPhotoItem(id = "c1", label = "Customer", imagePath = "/tmp/a.jpg", copies = 2)
        val res1 = PrintLayoutEngine.calculateLayout(hugePhotoConfig, listOf(customer))
        assertFalse(res1.isValid)
        assertNotNull(res1.errorMessage)
        assertTrue(res1.errorMessage!!.contains("exceeds", ignoreCase = true))

        val negativeMarginConfig = PrintSheetConfig(
            margins = PageMargins(topMm = -3.0, bottomMm = 5.0, leftMm = 5.0, rightMm = 5.0)
        )
        val res2 = PrintLayoutEngine.calculateLayout(negativeMarginConfig, listOf(customer))
        assertFalse(res2.isValid)
        assertTrue(res2.errorMessage!!.contains("negative", ignoreCase = true))
    }

    @Test
    fun unitConversionsAndDpiQualityDetectionAreAccurate() {
        assertEquals(50.8, UnitConverter.toMm(2.0, PhysicalUnit.IN), 1e-4)
        assertEquals(35.0, UnitConverter.toMm(3.5, PhysicalUnit.CM), 1e-4)
        assertEquals(595.27559, UnitConverter.mmToPdfPoints(210.0), 1e-2)
        assertEquals(1800, UnitConverter.mmToPixelsInt(152.4, 300.0))

        val highDpi = ImageImportManager.calculateEffectiveDpi(1200, 1600, 35.0, 45.0, zoom = 1.0f)
        assertEquals(QualityLevel.EXCELLENT, highDpi.level)

        val lowDpi = ImageImportManager.calculateEffectiveDpi(200, 260, 35.0, 45.0, zoom = 1.0f)
        assertEquals(QualityLevel.LOW, lowDpi.level)
        assertNotNull(lowDpi.warningMessage)
    }
}
