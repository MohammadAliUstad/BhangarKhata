package com.bhangarkhata.app.ai

import com.bhangarkhata.app.core.normalizeDigits
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.PartyEntity

/**
 * On-device parser for kata speech such as
 *   "Ramesh bhau jada 340 kilo 31 rupaye, patra 120 kilo 5 kilo kat, cash"
 *   "रमेश भाऊ जाडा ३४० किलो ३१ रुपये रोख"
 * It handles the common patterns well and works with no internet. The AI server does better on
 * messy speech; when it can't be reached, this keeps voice entry working.
 */
class LocalVoiceParser {

    private data class Token(val raw: String, val lower: String, val number: Double?)

    private data class Draft(
        var categoryId: String? = null,
        var kg: Double? = null,
        var deduction: Double? = null,
        var rate: Double? = null
    )

    fun parse(
        transcript: String,
        categories: List<CategoryEntity>,
        parties: List<PartyEntity>
    ): ParsedEntry {
        val text = normalizeDigits(transcript)
            .replace(Regex("(?<=\\d),(?=\\d{3})"), "")
        val tokens = TOKEN.findAll(text).map {
            val raw = it.value
            Token(raw, raw.lowercase(), raw.toDoubleOrNull())
        }.toList()

        val keywordMap = buildKeywordMap(categories)
        val lines = mutableListOf<Draft>()
        var current: Draft? = null
        var paid: Double? = null
        var mode: String? = null
        var firstContentIndex = tokens.size

        fun startNew(): Draft = Draft().also { lines += it; current = it }

        for ((i, token) in tokens.withIndex()) {
            val prev = tokens.getOrNull(i - 1)?.lower.orEmpty()
            val next = tokens.getOrNull(i + 1)?.lower.orEmpty()

            modeOf(token.lower)?.let { mode = it }

            val categoryId = matchCategory(token.lower, keywordMap)
            if (categoryId != null) {
                if (i < firstContentIndex) firstContentIndex = i
                val c = current
                current = if (c != null && c.categoryId == null) {
                    c.also { it.categoryId = categoryId }
                } else {
                    startNew().also { it.categoryId = categoryId }
                }
                continue
            }

            val n = token.number ?: continue
            if (i < firstContentIndex) firstContentIndex = i
            when {
                next in PAID_WORDS || (modeOf(next) != null && tokens.getOrNull(i + 2)?.lower in PAID_WORDS) ||
                    prev in PAID_WORDS -> paid = n
                isDeductionWord(prev) || isDeductionWord(next) ||
                    (next in KG_WORDS && isDeductionWord(tokens.getOrNull(i + 2)?.lower.orEmpty())) ->
                    (current ?: startNew()).deduction = n
                isRateWord(prev) || isRateWord(next) -> {
                    val c = current ?: startNew()
                    if (c.rate == null) c.rate = n else startNew().rate = n
                }
                else -> {
                    val c = current ?: startNew()
                    when {
                        c.kg == null -> c.kg = n
                        c.rate == null -> c.rate = n
                        else -> startNew().kg = n
                    }
                }
            }
        }

        val parsedLines = lines.mapNotNull { d ->
            val id = d.categoryId ?: return@mapNotNull null
            val kg = d.kg ?: return@mapNotNull null
            if (kg <= 0) return@mapNotNull null
            ParsedLine(
                categoryId = id,
                grossKg = kg,
                deductionKg = d.deduction ?: 0.0,
                ratePerKg = d.rate
            )
        }

        return ParsedEntry(
            partyName = findParty(text, tokens.take(firstContentIndex), parties),
            lines = parsedLines,
            paidAmount = if (mode == "CREDIT") 0.0 else paid,
            paymentMode = mode,
            engine = "local"
        )
    }

    private fun buildKeywordMap(categories: List<CategoryEntity>): List<Pair<String, String>> =
        categories.filter { it.isActive }.flatMap { c ->
            val words = (c.keywords.split(",") + c.nameEn.substringBefore(" (") + c.nameMr + c.nameHi + c.nameUr)
                .map { it.trim().lowercase() }
                .filter { it.length >= 2 }
                .distinct()
            words.map { it to c.id }
        }.sortedByDescending { it.first.length }

    private fun matchCategory(word: String, keywords: List<Pair<String, String>>): String? {
        if (word.length < 2 || word.first().isDigit()) return null
        keywords.firstOrNull { (kw, _) -> word == kw }?.let { return it.second }
        // Spoken Marathi/Hindi adds endings ("जाड्याचा", "patre"): accept a keyword as a prefix.
        return keywords.firstOrNull { (kw, _) -> kw.length >= 4 && word.startsWith(kw) }?.second
    }

    private fun findParty(text: String, leading: List<Token>, parties: List<PartyEntity>): String? {
        val lower = text.lowercase()
        parties.sortedByDescending { it.name.length }.firstOrNull { p ->
            val name = p.name.lowercase().trim()
            name.length >= 3 && (lower.contains(name) || lower.contains(name.substringBefore(" ")).let { hit ->
                hit && name.substringBefore(" ").length >= 4
            })
        }?.let { return it.name }

        val words = leading.filter { it.number == null && it.lower !in FILLER_WORDS && modeOf(it.lower) == null }
            .map { it.raw }
        return words.take(3).joinToString(" ").takeIf { it.isNotBlank() }
    }

    private fun modeOf(word: String): String? = when (word) {
        in CASH_WORDS -> "CASH"
        in UPI_WORDS -> "UPI"
        in CREDIT_WORDS -> "CREDIT"
        in BANK_WORDS -> "BANK"
        else -> null
    }

    private fun isRateWord(word: String) = word in RATE_WORDS
    private fun isDeductionWord(word: String) = word in DEDUCTION_WORDS

    private companion object {
        val TOKEN = Regex("[0-9]+(?:\\.[0-9]+)?|[\\p{L}\\p{M}₹]+")

        val KG_WORDS = setOf("kg", "kilo", "kilos", "kgs", "किलो", "kilogram")
        val RATE_WORDS = setOf(
            "rupaye", "rupay", "rupees", "rupee", "rs", "₹", "rate", "bhav", "bhaav", "dar",
            "रुपये", "रुपए", "रुपया", "रुपयांनी", "रेट", "भाव", "दर", "दराने"
        )
        val DEDUCTION_WORDS = setOf(
            "kat", "katt", "ghat", "cut", "minus", "less", "deduction", "kami", "vaja",
            "कट", "घट", "वजा", "कमी", "काट", "माइनस"
        )
        val PAID_WORDS = setOf(
            "diye", "dile", "dila", "paid", "jama", "advance", "diya",
            "दिले", "दिए", "दिया", "जमा", "दिला", "एडवांस", "ॲडव्हान्स"
        )
        val CASH_WORDS = setOf("cash", "nagad", "nakad", "rokh", "rokad", "नगद", "नकद", "रोख", "रोकड", "कॅश", "कैश")
        val UPI_WORDS = setOf("upi", "phonepe", "gpay", "googlepay", "paytm", "फोनपे", "यूपीआय", "यूपीआई", "गुगलपे")
        val CREDIT_WORDS = setOf("udhaar", "udhar", "baki", "baaki", "credit", "उधार", "बाकी", "उधारी")
        val BANK_WORDS = setOf("bank", "neft", "rtgs", "बँक", "बैंक")
        val FILLER_WORDS = setOf(
            "from", "se", "ka", "ki", "ke", "che", "cha", "chi", "kadun", "kade", "bhau", "bhai", "seth", "sheth",
            "saheb", "ji", "aur", "ani", "and", "kilo", "kg",
            "कडून", "कडे", "से", "का", "की", "के", "चे", "चा", "ची", "भाऊ", "भाई", "शेठ", "सेठ", "साहेब", "जी",
            "और", "आणि", "किलो"
        )
    }
}
