package com.berryfilm.core

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Retro orange date stamp formatting and layout.
 * Ported from reference-web/public/js/app.js and Section A6.
 * Pure Kotlin — no android.* imports.
 */
object DateStamp {

    const val COLOR_HEX = "#ff7828"
    const val GLOW_HEX = "#ff7828"

    /**
     * Formats a date into the retro 'YY MM DD format.
     * E.g. 2026-11-25 -> "'26 11 25", 2026-01-05 -> "'26 01 05"
     */
    fun format(year: Int, month: Int, day: Int): String {
        val yy = (year % 100).toString().padStart(2, '0')
        val mm = month.toString().padStart(2, '0')
        val dd = day.toString().padStart(2, '0')
        return "'$yy $mm $dd"
    }

    /**
     * Computes the font size according to Section A6:
     * max(22, round(width * 0.038))
     */
    fun computeFontSize(width: Int): Float {
        return max(22f, (width * 0.038f).roundToInt().toFloat())
    }

    /**
     * Padding from the right edge: 5% of width.
     */
    fun paddingRight(width: Int): Float = width * 0.05f

    /**
     * Padding from the bottom edge: 4% of height.
     */
    fun paddingBottom(height: Int): Float = height * 0.04f
}
