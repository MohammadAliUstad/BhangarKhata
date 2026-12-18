package com.bhangarkhata.app.domain

import com.bhangarkhata.database.entity.CategoryEntity

enum class PartyType { SELLER, MERCHANT, MILL, BUYER;
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: SELLER }
}

enum class PaymentMode { CASH, UPI, BANK, CHEQUE, CREDIT;
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: CASH }
}

enum class Direction { IN, OUT }

enum class SaleKind { COUNTER, TRUCK }

/** LOADED: left the yard. WEIGHED: mill has given weight and rate. PAID: mill has paid in full. */
enum class TruckStatus { LOADED, WEIGHED, PAID;
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: LOADED }
}

enum class CategoryKind { FERROUS, PART, NON_FERROUS;
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: FERROUS }
}

enum class ExpenseKind { LABOUR, DIESEL, TRANSPORT, FOOD, RENT, ELECTRICITY, OTHER;
    companion object { fun of(name: String) = entries.firstOrNull { it.name == name } ?: OTHER }
}

enum class EntrySource { MANUAL, VOICE }

/** Category name in the app's current language ("hi", "ur", anything else is English). */
fun CategoryEntity.displayName(language: String): String = when (language) {
    "hi" -> nameHi.ifBlank { nameEn }
    "ur" -> nameUr.ifBlank { nameEn }
    else -> nameEn
}

/** An editable line on a purchase or counter-sale slip, before it is saved. */
data class SlipLine(
    val key: String,
    val categoryId: String,
    val grossKgText: String = "",
    val deductionKgText: String = "",
    val rateText: String = "",
    /** True when the AI/voice parser filled this line and nobody has touched it yet. */
    val fromVoice: Boolean = false
)
