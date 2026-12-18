package com.bhangarkhata.app.core

import kotlin.math.abs
import kotlin.math.roundToLong

/** Groups digits the Indian way: 12,34,56,789. */
fun groupIndian(value: Long): String {
    val negative = value < 0
    val digits = abs(value).toString()
    if (digits.length <= 3) return if (negative) "-$digits" else digits
    val last3 = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val restGrouped = rest.reversed().chunked(2).joinToString(",").reversed()
    val grouped = "$restGrouped,$last3"
    return if (negative) "-$grouped" else grouped
}

/** ₹12,34,567 — totals are shown to the rupee. */
fun formatRupees(paise: Long): String {
    val rupees = (paise / 100.0).roundToLong()
    return if (rupees < 0) "-₹" + groupIndian(-rupees) else "₹" + groupIndian(rupees)
}

/** ₹31 or ₹31.50 — rates keep their paise. */
fun formatRate(paise: Long): String {
    val sign = if (paise < 0) "-" else ""
    val p = abs(paise)
    val rupees = p / 100
    val rem = p % 100
    return if (rem == 0L) "$sign₹${groupIndian(rupees)}" else "$sign₹${groupIndian(rupees)}.${rem.toString().padStart(2, '0')}"
}

/** Plain number for an input field: 31 or 31.5 (no ₹, no grouping). */
fun paiseToInput(paise: Long): String {
    if (paise == 0L) return ""
    val rupees = paise / 100
    val rem = abs(paise % 100)
    return when {
        rem == 0L -> rupees.toString()
        rem % 10 == 0L -> "$rupees.${rem / 10}"
        else -> "$rupees.${rem.toString().padStart(2, '0')}"
    }
}

/** "31.5" -> 3150 paise. Blank or invalid -> null. */
fun parseRupeesToPaise(text: String): Long? {
    val cleaned = normalizeDigits(text).replace(",", "").replace("₹", "").trim()
    if (cleaned.isEmpty()) return null
    val value = cleaned.toDoubleOrNull() ?: return null
    return (value * 100).roundToLong()
}

/** "340.5" -> 340.5. Blank or invalid -> null. */
fun parseKg(text: String): Double? {
    val cleaned = normalizeDigits(text).replace(",", "").trim()
    if (cleaned.isEmpty()) return null
    return cleaned.toDoubleOrNull()
}

/** Weight in kg rounded to one decimal, without a trailing ".0". */
fun formatKgNumber(kg: Double): String {
    val tenths = (kg * 10).roundToLong()
    val whole = tenths / 10
    val frac = abs(tenths % 10)
    val wholeText = if (tenths < 0 && whole == 0L) "-0" else groupIndian(whole)
    return if (frac == 0L) wholeText else "$wholeText.$frac"
}

fun formatKg(kg: Double): String = "${formatKgNumber(kg)} kg"

/** 6,250 kg -> "6.25 t". */
fun formatTons(kg: Double): String {
    val hundredths = (kg / 10.0).roundToLong()
    val whole = hundredths / 100
    val frac = abs(hundredths % 100)
    return "$whole.${frac.toString().padStart(2, '0')} t"
}

fun formatPercent(value: Double): String {
    val tenths = (value * 10).roundToLong()
    val whole = tenths / 10
    val frac = abs(tenths % 10)
    val sign = if (tenths < 0 && whole == 0L) "-" else ""
    return "$sign$whole.$frac%"
}

/** Amount for a line: net kg × rate, rounded to the paisa. */
fun lineAmountPaise(netKg: Double, ratePaise: Long): Long = (netKg * ratePaise).roundToLong()

private val devanagariDigits = "०१२३४५६७८९"
/** Urdu keyboards type the Persian forms; Arabic ones the Arabic-Indic forms. */
private val urduDigits = "۰۱۲۳۴۵۶۷۸۹"
private val arabicDigits = "٠١٢٣٤٥٦٧٨٩"

/** Converts Devanagari (३४०) and Urdu (۳۴۰) digits to ASCII (340) so Hindi and Urdu input parses. */
fun normalizeDigits(text: String): String = buildString(text.length) {
    for (ch in text) {
        val idx = devanagariDigits.indexOf(ch).takeIf { it >= 0 }
            ?: urduDigits.indexOf(ch).takeIf { it >= 0 }
            ?: arabicDigits.indexOf(ch).takeIf { it >= 0 }
        when {
            idx != null -> append('0' + idx)
            ch == '٫' -> append('.') // Arabic decimal separator
            ch == '٬' -> append(',') // Arabic thousands separator
            else -> append(ch)
        }
    }
}
