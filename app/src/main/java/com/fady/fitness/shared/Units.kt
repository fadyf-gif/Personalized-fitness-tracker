package com.fady.fitness.shared

import kotlin.math.abs
import kotlin.math.round

/*
 * Weight units. Kilograms are the ONLY unit stored or used in calculations. Pounds exist purely
 * at the edges: input is converted to kg the moment it is saved, and stored kg is converted to the
 * user's display unit when shown. Switching the display unit never rewrites stored data.
 */

/** Exact by definition (international avoirdupois pound). */
const val KG_PER_LB = 0.45359237

enum class WeightUnit(val symbol: String, val label: String) {
    KG("kg", "Kilograms (kg)"),
    LB("lbs", "Pounds (lbs)");

    companion object {
        /** Tolerant parser for stored preference strings ("kg", "lb", "lbs", enum names, null). */
        fun of(value: String?): WeightUnit = when (value?.trim()?.lowercase()) {
            "lb", "lbs", "pound", "pounds" -> LB
            else -> KG
        }
    }
}

fun toKg(value: Double, unit: WeightUnit): Double = if (unit == WeightUnit.LB) value * KG_PER_LB else value
fun fromKg(kg: Double, unit: WeightUnit): Double = if (unit == WeightUnit.LB) kg * LB_PER_KG else kg

private fun roundTo(v: Double, decimals: Int): Double {
    var f = 1.0
    repeat(decimals) { f *= 10.0 }
    return round(v * f) / f
}

/** Number only, rounded for display, trailing zeros trimmed: 154.32, 20.41, 100. */
fun weightNumber(kg: Double, unit: WeightUnit, decimals: Int = 1): String {
    val v = roundTo(fromKg(kg, unit), decimals)
    return if (abs(v - round(v)) < 1e-9) round(v).toLong().toString()
    else "%.${decimals}f".format(java.util.Locale.US, v).trimEnd('0').trimEnd('.')
}

/** "154.3 lbs" / "70 kg". */
fun formatWeight(kg: Double, unit: WeightUnit, decimals: Int = 1): String = "${weightNumber(kg, unit, decimals)} ${unit.symbol}"

/** Text placed in an input box when an existing value is reopened (2 decimals so 45 lbs reopens as 45). */
fun weightEditText(kg: Double, unit: WeightUnit): String = if (kg <= 0.0) "" else weightNumber(kg, unit, 2)

/**
 * A weight input as the user sees it: the typed text, the unit chosen beside it, and — when an existing
 * record was reopened — the exact kg value it came from. If the user leaves a reopened value untouched,
 * the original kg is kept bit-for-bit instead of being re-derived from rounded display text.
 */
data class WeightInput(val text: String, val unit: WeightUnit, val originalKg: Double? = null) {
    /** Parsed kilograms, or null for blank/invalid text. */
    fun toKgOrNull(): Double? {
        val t = text.trim()
        if (t.isEmpty()) return null
        if (originalKg != null && t == weightEditText(originalKg, unit)) return originalKg
        val v = t.toDoubleOrNull() ?: return null
        if (v < 0 || v.isNaN() || v.isInfinite()) return null
        return toKg(v, unit)
    }

    /** Changing the selector re-labels what was typed (100 → "100 lbs"); it does not convert the number. */
    fun withUnit(newUnit: WeightUnit): WeightInput = copy(unit = newUnit)

    companion object {
        /** Opens a stored kg value for editing in the given display unit. */
        fun reopen(kg: Double, unit: WeightUnit) = WeightInput(weightEditText(kg, unit), unit, kg)
    }
}

/** Validates a kg value against a range expressed in kg, giving the message in the user's unit. */
fun weightRangeMessage(minKg: Double, maxKg: Double, unit: WeightUnit): String =
    "${weightNumber(minKg, unit, 0)}–${weightNumber(maxKg, unit, 0)} ${unit.symbol}"
