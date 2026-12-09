package com.example.core.units

import java.util.Locale
import kotlin.math.roundToInt

enum class PhysicalUnit(val symbol: String, val label: String) {
    MM("mm", "Millimetres"),
    CM("cm", "Centimetres"),
    IN("in", "Inches")
}

object UnitConverter {
    const val MM_PER_INCH = 25.4
    const val MM_PER_CM = 10.0
    const val PDF_POINTS_PER_INCH = 72.0
    const val PDF_POINTS_PER_MM = PDF_POINTS_PER_INCH / MM_PER_INCH // 72.0 / 25.4
    const val STANDARD_PRINT_DPI = 300.0

    fun toMm(value: Double, unit: PhysicalUnit): Double = when (unit) {
        PhysicalUnit.MM -> value
        PhysicalUnit.CM -> value * MM_PER_CM
        PhysicalUnit.IN -> value * MM_PER_INCH
    }

    fun fromMm(mm: Double, unit: PhysicalUnit): Double = when (unit) {
        PhysicalUnit.MM -> mm
        PhysicalUnit.CM -> mm / MM_PER_CM
        PhysicalUnit.IN -> mm / MM_PER_INCH
    }

    fun mmToPdfPoints(mm: Double): Double = mm * PDF_POINTS_PER_MM

    fun mmToPixels(mm: Double, dpi: Double = STANDARD_PRINT_DPI): Double = mm * dpi / MM_PER_INCH

    fun mmToPixelsInt(mm: Double, dpi: Double = STANDARD_PRINT_DPI): Int =
        mmToPixels(mm, dpi).roundToInt()

    fun mmToMils(mm: Double): Int = ((mm / MM_PER_INCH) * 1000.0).roundToInt()

    fun formatValue(mm: Double, unit: PhysicalUnit): String {
        val converted = fromMm(mm, unit)
        return when (unit) {
            PhysicalUnit.MM -> {
                if (kotlin.math.abs(converted - converted.roundToInt()) < 0.05) {
                    "${converted.roundToInt()} mm"
                } else {
                    String.format(Locale.US, "%.1f mm", converted)
                }
            }
            PhysicalUnit.CM -> String.format(Locale.US, "%.2f cm", converted)
            PhysicalUnit.IN -> String.format(Locale.US, "%.2f in", converted)
        }
    }

    fun formatInputNumber(mm: Double, unit: PhysicalUnit): String {
        val converted = fromMm(mm, unit)
        val formatted = when (unit) {
            PhysicalUnit.MM -> String.format(Locale.US, "%.1f", converted)
            PhysicalUnit.CM -> String.format(Locale.US, "%.2f", converted)
            PhysicalUnit.IN -> String.format(Locale.US, "%.2f", converted)
        }
        return formatted.trimEnd('0').trimEnd('.')
    }

    fun formatDimensions(widthMm: Double, heightMm: Double, unit: PhysicalUnit): String {
        val w = formatInputNumber(widthMm, unit)
        val h = formatInputNumber(heightMm, unit)
        return "$w × $h ${unit.symbol}"
    }
}
