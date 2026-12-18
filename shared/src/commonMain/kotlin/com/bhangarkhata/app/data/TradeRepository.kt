package com.bhangarkhata.app.data

import com.bhangarkhata.app.core.lineAmountPaise
import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.nowMillis
import com.bhangarkhata.app.domain.Direction
import com.bhangarkhata.app.domain.EntrySource
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.app.domain.SaleKind
import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.database.dao.PurchaseDao
import com.bhangarkhata.database.dao.SaleDao
import com.bhangarkhata.database.entity.PaymentEntity
import com.bhangarkhata.database.entity.PurchaseEntity
import com.bhangarkhata.database.entity.PurchaseLineEntity
import com.bhangarkhata.database.entity.SaleEntity
import com.bhangarkhata.database.entity.SaleLineEntity
import com.bhangarkhata.database.model.KgAndAmount
import com.bhangarkhata.database.model.PurchaseWithLines
import com.bhangarkhata.database.model.SaleWithLines
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToLong

data class LineInput(
    val categoryId: String,
    val grossKg: Double,
    val deductionKg: Double,
    val ratePaise: Long
) {
    val netKg: Double get() = (grossKg - deductionKg).coerceAtLeast(0.0)
    val amountPaise: Long get() = lineAmountPaise(netKg, ratePaise)
}

/** A purchase or counter-sale slip as the editor hands it over. */
data class SlipDraft(
    val id: String?,
    val day: String,
    val partyId: String?,
    val partyName: String,
    val lines: List<LineInput>,
    val paidNowPaise: Long,
    val mode: PaymentMode,
    val notes: String,
    val source: EntrySource
) {
    val totalPaise: Long get() = lines.sumOf { it.amountPaise }
}

data class TruckDraft(
    val id: String?,
    val day: String,
    val millId: String?,
    val millName: String,
    val vehicleNo: String,
    val driverName: String,
    /** Category and yard (our kata) weight. Rates are not known until the mill weighs. */
    val lines: List<Pair<String, Double>>,
    val freightPaise: Long,
    val otherCostPaise: Long,
    val notes: String
)

/** What the mill reported after weighing the truck. */
data class MillWeighing(
    val millGrossKg: Double,
    val millDeductionKg: Double,
    val ratePaise: Long,
    val gstPercent: Double,
    val tdsPercent: Double,
    val freightPaise: Long,
    val otherCostPaise: Long
) {
    val netKg: Double get() = (millGrossKg - millDeductionKg).coerceAtLeast(0.0)
    val taxablePaise: Long get() = lineAmountPaise(netKg, ratePaise)
    val gstPaise: Long get() = (taxablePaise * gstPercent / 100.0).roundToLong()
    val tdsPaise: Long get() = (taxablePaise * tdsPercent / 100.0).roundToLong()
    val receivablePaise: Long get() = taxablePaise + gstPaise - tdsPaise
}

class TradeRepository(
    private val purchaseDao: PurchaseDao,
    private val saleDao: SaleDao
) {
    // ---- Purchases ---------------------------------------------------------------------------

    fun purchasesForDay(day: String): Flow<List<PurchaseWithLines>> = purchaseDao.observeByDay(day)
    fun purchasesBetween(fromDay: String, toDay: String): Flow<List<PurchaseWithLines>> = purchaseDao.observeBetween(fromDay, toDay)
    fun salesBetween(fromDay: String, toDay: String): Flow<List<SaleWithLines>> = saleDao.observeBetween(fromDay, toDay)
    fun recentPurchases(limit: Int = 300): Flow<List<PurchaseWithLines>> = purchaseDao.observeRecent(limit)
    fun purchase(id: String): Flow<PurchaseWithLines?> = purchaseDao.observe(id)
    suspend fun getPurchase(id: String): PurchaseWithLines? = purchaseDao.get(id)
    fun purchaseDayTotals(day: String): Flow<KgAndAmount> = purchaseDao.observeDayTotals(day)
    fun purchaseDayCount(day: String): Flow<Int> = purchaseDao.observeDayCount(day)

    /** Saves the slip and returns its id. "Paid now" becomes an OUT payment linked to the slip. */
    suspend fun savePurchase(draft: SlipDraft): String {
        val existing = draft.id?.let { purchaseDao.get(it) }?.purchase
        val id = existing?.id ?: newId()
        val now = nowMillis()
        val purchase = PurchaseEntity(
            id = id,
            slipNo = existing?.slipNo ?: purchaseDao.nextSlipNo(),
            partyId = draft.partyId,
            partyName = draft.partyName.trim(),
            day = existing?.day ?: draft.day,
            createdAt = existing?.createdAt ?: now,
            totalPaise = draft.totalPaise,
            paidNowPaise = draft.paidNowPaise,
            paymentMode = draft.mode.name,
            notes = draft.notes.trim(),
            source = draft.source.name
        )
        val lines = draft.lines.map {
            PurchaseLineEntity(
                id = newId(),
                purchaseId = id,
                categoryId = it.categoryId,
                grossKg = it.grossKg,
                deductionKg = it.deductionKg,
                netKg = it.netKg,
                ratePaise = it.ratePaise,
                amountPaise = it.amountPaise
            )
        }
        val payment = draft.paidNowPaise.takeIf { it > 0 }?.let {
            PaymentEntity(
                id = newId(),
                partyId = draft.partyId,
                partyName = purchase.partyName,
                day = purchase.day,
                createdAt = purchase.createdAt,
                amountPaise = it,
                direction = Direction.OUT.name,
                mode = draft.mode.name,
                purchaseId = id
            )
        }
        purchaseDao.save(purchase, lines, payment)
        return id
    }

    suspend fun deletePurchase(id: String) = purchaseDao.deleteFully(id)

    // ---- Sales -------------------------------------------------------------------------------

    fun recentSales(limit: Int = 300): Flow<List<SaleWithLines>> = saleDao.observeRecent(limit)
    fun trucks(): Flow<List<SaleWithLines>> = saleDao.observeTrucks()
    fun sale(id: String): Flow<SaleWithLines?> = saleDao.observe(id)
    suspend fun getSale(id: String): SaleWithLines? = saleDao.get(id)
    fun saleDayTotals(day: String): Flow<KgAndAmount> = saleDao.observeDayTotals(day)

    suspend fun saveCounterSale(draft: SlipDraft): String {
        val existing = draft.id?.let { saleDao.get(it) }?.sale
        val id = existing?.id ?: newId()
        val now = nowMillis()
        val sale = SaleEntity(
            id = id,
            slipNo = existing?.slipNo ?: saleDao.nextSlipNo(SaleKind.COUNTER.name),
            kind = SaleKind.COUNTER.name,
            partyId = draft.partyId,
            partyName = draft.partyName.trim(),
            day = existing?.day ?: draft.day,
            createdAt = existing?.createdAt ?: now,
            totalPaise = draft.totalPaise,
            paidNowPaise = draft.paidNowPaise,
            paymentMode = draft.mode.name,
            notes = draft.notes.trim()
        )
        val lines = draft.lines.map {
            SaleLineEntity(
                id = newId(),
                saleId = id,
                categoryId = it.categoryId,
                grossKg = it.grossKg,
                deductionKg = it.deductionKg,
                netKg = it.netKg,
                ratePaise = it.ratePaise,
                amountPaise = it.amountPaise
            )
        }
        val payment = draft.paidNowPaise.takeIf { it > 0 }?.let {
            PaymentEntity(
                id = newId(),
                partyId = draft.partyId,
                partyName = sale.partyName,
                day = sale.day,
                createdAt = sale.createdAt,
                amountPaise = it,
                direction = Direction.IN.name,
                mode = draft.mode.name,
                saleId = id
            )
        }
        saleDao.save(sale, lines, payment)
        return id
    }

    suspend fun saveTruck(draft: TruckDraft): String {
        val existing = draft.id?.let { saleDao.get(it) }?.sale
        val id = existing?.id ?: newId()
        val now = nowMillis()
        val sale = (existing ?: SaleEntity(
            id = id,
            slipNo = saleDao.nextSlipNo(SaleKind.TRUCK.name),
            kind = SaleKind.TRUCK.name,
            partyId = draft.millId,
            partyName = draft.millName,
            day = draft.day,
            createdAt = now,
            totalPaise = 0,
            paidNowPaise = 0,
            paymentMode = PaymentMode.BANK.name,
            truckStatus = TruckStatus.LOADED.name
        )).copy(
            partyId = draft.millId,
            partyName = draft.millName.trim(),
            vehicleNo = draft.vehicleNo.trim().uppercase(),
            driverName = draft.driverName.trim(),
            freightPaise = draft.freightPaise,
            otherCostPaise = draft.otherCostPaise,
            notes = draft.notes.trim()
        )
        val lines = draft.lines.map { (categoryId, kg) ->
            SaleLineEntity(
                id = newId(),
                saleId = id,
                categoryId = categoryId,
                grossKg = kg,
                deductionKg = 0.0,
                netKg = kg,
                ratePaise = 0,
                amountPaise = 0
            )
        }
        // Payments received from the mill are kept; they're entered separately against the truck.
        saleDao.saveKeepingPayments(sale, lines)
        return id
    }

    suspend fun recordMillWeighing(saleId: String, weighing: MillWeighing) {
        val sale = saleDao.get(saleId)?.sale ?: return
        saleDao.upsertSale(
            sale.copy(
                millGrossKg = weighing.millGrossKg,
                millDeductionKg = weighing.millDeductionKg,
                millRatePaise = weighing.ratePaise,
                taxablePaise = weighing.taxablePaise,
                gstPaise = weighing.gstPaise,
                tdsPaise = weighing.tdsPaise,
                freightPaise = weighing.freightPaise,
                otherCostPaise = weighing.otherCostPaise,
                totalPaise = weighing.receivablePaise,
                truckStatus = if (sale.truckStatus == TruckStatus.PAID.name) sale.truckStatus else TruckStatus.WEIGHED.name,
                weighedAt = nowMillis()
            )
        )
    }

    suspend fun setTruckStatus(saleId: String, status: TruckStatus) {
        val sale = saleDao.get(saleId)?.sale ?: return
        saleDao.upsertSale(sale.copy(truckStatus = status.name))
    }

    suspend fun deleteSale(id: String) = saleDao.deleteFully(id)
}
