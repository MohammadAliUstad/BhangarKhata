package com.bhangarkhata.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Money is always stored in paise (Long) and weight in kilograms (Double), so sums never
// pick up floating-point drift on the money side. Enum-like columns hold the enum's name.

/** Anyone the yard deals with: walk-in sellers, regular merchants, mills, counter buyers. */
@Entity(tableName = "party", indices = [Index("name")])
data class PartyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String = "",
    val type: String,
    val city: String = "",
    val gstin: String = "",
    val notes: String = "",
    val createdAt: Long
)

/** A scrap grade the yard buys and sells: Jada, Katran, Patra, Engine, Copper… */
@Entity(tableName = "category")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val nameEn: String,
    val nameMr: String,
    val nameHi: String,
    val kind: String,
    val sortOrder: Int,
    val isActive: Boolean = true,
    /** Extra spoken words for this grade, comma separated, used by the voice parser. */
    val keywords: String = "",
    /** Name in Urdu script. Added in database version 2; empty for grades added before. */
    @ColumnInfo(defaultValue = "")
    val nameUr: String = ""
)

/** The rate board for one day: what the yard pays and what it asks, per kg. */
@Entity(tableName = "daily_rate", primaryKeys = ["day", "categoryId"])
data class DailyRateEntity(
    val day: String,
    val categoryId: String,
    val buyRatePaise: Long,
    val sellRatePaise: Long,
    val updatedAt: Long
)

/** One kata parchi: scrap bought from a seller. */
@Entity(tableName = "purchase", indices = [Index("day"), Index("partyId")])
data class PurchaseEntity(
    @PrimaryKey val id: String,
    val slipNo: Long,
    val partyId: String?,
    val partyName: String,
    val day: String,
    val createdAt: Long,
    val totalPaise: Long,
    val paidNowPaise: Long,
    val paymentMode: String,
    val notes: String = "",
    val source: String = "MANUAL"
)

@Entity(
    tableName = "purchase_line",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("purchaseId"), Index("categoryId")]
)
data class PurchaseLineEntity(
    @PrimaryKey val id: String,
    val purchaseId: String,
    val categoryId: String,
    val grossKg: Double,
    val deductionKg: Double,
    val netKg: Double,
    val ratePaise: Long,
    val amountPaise: Long
)

/**
 * Scrap leaving the yard. A COUNTER sale is a customer picking pieces off the heap; a TRUCK is a
 * load sent to a mill, whose money is only known after the mill weighs it.
 */
@Entity(tableName = "sale", indices = [Index("day"), Index("partyId"), Index("kind")])
data class SaleEntity(
    @PrimaryKey val id: String,
    val slipNo: Long,
    val kind: String,
    val partyId: String?,
    val partyName: String,
    val day: String,
    val createdAt: Long,
    /** What the party owes the yard for this sale (for a truck: after mill deductions, GST and TDS). */
    val totalPaise: Long,
    val paidNowPaise: Long,
    val paymentMode: String,
    val notes: String = "",
    val vehicleNo: String = "",
    val driverName: String = "",
    val truckStatus: String = "",
    val millGrossKg: Double = 0.0,
    val millDeductionKg: Double = 0.0,
    val millRatePaise: Long = 0,
    val taxablePaise: Long = 0,
    val gstPaise: Long = 0,
    val tdsPaise: Long = 0,
    val freightPaise: Long = 0,
    val otherCostPaise: Long = 0,
    val weighedAt: Long? = null
)

@Entity(
    tableName = "sale_line",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("saleId"), Index("categoryId")]
)
data class SaleLineEntity(
    @PrimaryKey val id: String,
    val saleId: String,
    val categoryId: String,
    val grossKg: Double,
    val deductionKg: Double,
    val netKg: Double,
    val ratePaise: Long,
    val amountPaise: Long
)

/** Money moving: OUT is the yard paying someone, IN is someone paying the yard. */
@Entity(
    tableName = "payment",
    indices = [Index("partyId"), Index("day"), Index("purchaseId"), Index("saleId")]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    val partyId: String?,
    val partyName: String,
    val day: String,
    val createdAt: Long,
    val amountPaise: Long,
    val direction: String,
    val mode: String,
    val note: String = "",
    val purchaseId: String? = null,
    val saleId: String? = null
)

/** Running costs: labour, diesel, tea, hamali… */
@Entity(tableName = "expense", indices = [Index("day")])
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val day: String,
    val createdAt: Long,
    val kind: String,
    val amountPaise: Long,
    val mode: String,
    val note: String = ""
)

/** The evening cash count. */
@Entity(tableName = "day_close")
data class DayCloseEntity(
    @PrimaryKey val day: String,
    val openingPaise: Long,
    val countedPaise: Long?,
    val closedAt: Long?
)

/**
 * A rate a mill or broker quoted, read from a rate card the yard forwarded. Kept per kg so it
 * lines up with the yard's own board; [categoryId] is the yard grade it matched, if any.
 */
@Entity(tableName = "market_rate", indices = [Index("day"), Index("categoryId")])
data class MarketRateEntity(
    @PrimaryKey val id: String,
    val day: String,
    val source: String,
    val label: String,
    val categoryId: String?,
    val ratePaise: Long,
    val note: String = "",
    val createdAt: Long
)

/**
 * Someone to follow up for business: an auction to bid in, a factory selling old machinery, a
 * vehicle scrapper, a new buyer. From the market page or written in by hand; shared by the family.
 * [kind]: AUCTION, VEHICLE_SCRAPPING, FACTORY, BUYER, PROJECT, POLICY, OTHER.
 * [status]: OPEN, WON, LOST, DROPPED. [dueDay] is when to act by (an auction's closing day), or "".
 */
@Entity(tableName = "lead", indices = [Index("status"), Index("dueDay")])
data class LeadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val kind: String,
    val place: String = "",
    val contact: String = "",
    val note: String = "",
    val url: String = "",
    val dueDay: String = "",
    val status: String = "OPEN",
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * What a row looked like when it last went to (or came from) the family's shared khata, as a
 * hash. A row whose hash differs has changed on this phone and goes up; a remembered row that's
 * gone was deleted here. Not synced itself.
 */
@Entity(tableName = "sync_row", primaryKeys = ["tableName", "rowId"])
data class SyncRowEntity(
    val tableName: String,
    val rowId: String,
    val hash: Long
)
