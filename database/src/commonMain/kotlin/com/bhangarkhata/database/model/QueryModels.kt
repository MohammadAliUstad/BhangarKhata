package com.bhangarkhata.database.model

import androidx.room.Embedded
import androidx.room.Relation
import com.bhangarkhata.database.entity.PartyEntity
import com.bhangarkhata.database.entity.PurchaseEntity
import com.bhangarkhata.database.entity.PurchaseLineEntity
import com.bhangarkhata.database.entity.SaleEntity
import com.bhangarkhata.database.entity.SaleLineEntity

data class PurchaseWithLines(
    @Embedded val purchase: PurchaseEntity,
    @Relation(parentColumn = "id", entityColumn = "purchaseId")
    val lines: List<PurchaseLineEntity>
)

data class SaleWithLines(
    @Embedded val sale: SaleEntity,
    @Relation(parentColumn = "id", entityColumn = "saleId")
    val lines: List<SaleLineEntity>
)

/** balancePaise > 0: the yard owes this party. balancePaise < 0: the party owes the yard. */
data class PartyWithBalance(
    @Embedded val party: PartyEntity,
    val balancePaise: Long,
    val lastActivityAt: Long?
)

data class KgAndAmount(
    val kg: Double,
    val amountPaise: Long
)

data class CategoryStock(
    val categoryId: String,
    val inKg: Double,
    val outKg: Double,
    val inAmountPaise: Long
)

data class CategoryTotal(
    val categoryId: String,
    val kg: Double,
    val amountPaise: Long
)
