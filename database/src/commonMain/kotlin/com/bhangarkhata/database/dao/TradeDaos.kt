package com.bhangarkhata.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.bhangarkhata.database.entity.DayCloseEntity
import com.bhangarkhata.database.entity.ExpenseEntity
import com.bhangarkhata.database.entity.PaymentEntity
import com.bhangarkhata.database.entity.PurchaseEntity
import com.bhangarkhata.database.entity.PurchaseLineEntity
import com.bhangarkhata.database.entity.SaleEntity
import com.bhangarkhata.database.entity.SaleLineEntity
import com.bhangarkhata.database.model.KgAndAmount
import com.bhangarkhata.database.model.PurchaseWithLines
import com.bhangarkhata.database.model.SaleWithLines
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseDao {
    @Transaction
    @Query("SELECT * FROM purchase WHERE day = :day ORDER BY createdAt DESC")
    fun observeByDay(day: String): Flow<List<PurchaseWithLines>>

    @Transaction
    @Query("SELECT * FROM purchase ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PurchaseWithLines>>

    @Transaction
    @Query("SELECT * FROM purchase WHERE day >= :fromDay AND day <= :toDay ORDER BY day")
    fun observeBetween(fromDay: String, toDay: String): Flow<List<PurchaseWithLines>>

    @Transaction
    @Query("SELECT * FROM purchase WHERE id = :id")
    fun observe(id: String): Flow<PurchaseWithLines?>

    @Transaction
    @Query("SELECT * FROM purchase WHERE id = :id")
    suspend fun get(id: String): PurchaseWithLines?

    @Query("SELECT * FROM purchase WHERE partyId = :partyId ORDER BY createdAt DESC")
    fun observeByParty(partyId: String): Flow<List<PurchaseEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(l.netKg), 0.0) AS kg, COALESCE(SUM(l.amountPaise), 0) AS amountPaise
        FROM purchase_line l INNER JOIN purchase p ON p.id = l.purchaseId
        WHERE p.day = :day
        """
    )
    fun observeDayTotals(day: String): Flow<KgAndAmount>

    @Query("SELECT COUNT(*) FROM purchase WHERE day = :day")
    fun observeDayCount(day: String): Flow<Int>

    @Query("SELECT COALESCE(MAX(slipNo), 0) + 1 FROM purchase")
    suspend fun nextSlipNo(): Long

    @Upsert
    suspend fun upsertPurchase(purchase: PurchaseEntity)

    @Insert
    suspend fun insertLines(lines: List<PurchaseLineEntity>)

    @Insert
    suspend fun insertPayment(payment: PaymentEntity)

    @Query("DELETE FROM purchase_line WHERE purchaseId = :purchaseId")
    suspend fun deleteLines(purchaseId: String)

    @Query("DELETE FROM payment WHERE purchaseId = :purchaseId")
    suspend fun deleteLinkedPayments(purchaseId: String)

    @Query("DELETE FROM purchase WHERE id = :purchaseId")
    suspend fun deletePurchase(purchaseId: String)

    /** Saves the slip, replaces its lines, and keeps its "paid now" payment in step. */
    @Transaction
    suspend fun save(purchase: PurchaseEntity, lines: List<PurchaseLineEntity>, paidNow: PaymentEntity?) {
        upsertPurchase(purchase)
        deleteLines(purchase.id)
        insertLines(lines)
        deleteLinkedPayments(purchase.id)
        if (paidNow != null) insertPayment(paidNow)
    }

    @Transaction
    suspend fun deleteFully(purchaseId: String) {
        deleteLinkedPayments(purchaseId)
        deleteLines(purchaseId)
        deletePurchase(purchaseId)
    }
}

@Dao
interface SaleDao {
    @Transaction
    @Query("SELECT * FROM sale ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<SaleWithLines>>

    @Transaction
    @Query("SELECT * FROM sale WHERE day >= :fromDay AND day <= :toDay ORDER BY day")
    fun observeBetween(fromDay: String, toDay: String): Flow<List<SaleWithLines>>

    @Transaction
    @Query("SELECT * FROM sale WHERE kind = 'TRUCK' ORDER BY createdAt DESC")
    fun observeTrucks(): Flow<List<SaleWithLines>>

    @Transaction
    @Query("SELECT * FROM sale WHERE id = :id")
    fun observe(id: String): Flow<SaleWithLines?>

    @Transaction
    @Query("SELECT * FROM sale WHERE id = :id")
    suspend fun get(id: String): SaleWithLines?

    @Query("SELECT * FROM sale WHERE partyId = :partyId ORDER BY createdAt DESC")
    fun observeByParty(partyId: String): Flow<List<SaleEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(l.netKg), 0.0) AS kg, COALESCE(SUM(s.totalPaise), 0) AS amountPaise
        FROM sale s LEFT JOIN (SELECT saleId, SUM(netKg) AS netKg FROM sale_line GROUP BY saleId) l
          ON l.saleId = s.id
        WHERE s.day = :day
        """
    )
    fun observeDayTotals(day: String): Flow<KgAndAmount>

    @Query("SELECT COALESCE(MAX(slipNo), 0) + 1 FROM sale WHERE kind = :kind")
    suspend fun nextSlipNo(kind: String): Long

    @Upsert
    suspend fun upsertSale(sale: SaleEntity)

    @Insert
    suspend fun insertLines(lines: List<SaleLineEntity>)

    @Insert
    suspend fun insertPayment(payment: PaymentEntity)

    @Query("DELETE FROM sale_line WHERE saleId = :saleId")
    suspend fun deleteLines(saleId: String)

    @Query("DELETE FROM payment WHERE saleId = :saleId")
    suspend fun deleteLinkedPayments(saleId: String)

    @Query("DELETE FROM sale WHERE id = :saleId")
    suspend fun deleteSale(saleId: String)

    @Transaction
    suspend fun save(sale: SaleEntity, lines: List<SaleLineEntity>, paidNow: PaymentEntity?) {
        upsertSale(sale)
        deleteLines(sale.id)
        insertLines(lines)
        deleteLinkedPayments(sale.id)
        if (paidNow != null) insertPayment(paidNow)
    }

    /** Saves a truck and its load, leaving payments from the mill untouched. */
    @Transaction
    suspend fun saveKeepingPayments(sale: SaleEntity, lines: List<SaleLineEntity>) {
        upsertSale(sale)
        deleteLines(sale.id)
        insertLines(lines)
    }

    @Transaction
    suspend fun deleteFully(saleId: String) {
        deleteLinkedPayments(saleId)
        deleteLines(saleId)
        deleteSale(saleId)
    }
}

@Dao
interface PaymentDao {
    @Insert
    suspend fun insert(payment: PaymentEntity)

    @Query("DELETE FROM payment WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM payment WHERE partyId = :partyId ORDER BY createdAt DESC")
    fun observeByParty(partyId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payment WHERE day = :day ORDER BY createdAt DESC")
    fun observeByDay(day: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payment WHERE saleId = :saleId ORDER BY createdAt DESC")
    fun observeBySale(saleId: String): Flow<List<PaymentEntity>>
}

@Dao
interface ExpenseDao {
    @Insert
    suspend fun insert(expense: ExpenseEntity)

    @Query("DELETE FROM expense WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM expense WHERE day = :day ORDER BY createdAt DESC")
    fun observeByDay(day: String): Flow<List<ExpenseEntity>>

    @Query("SELECT COALESCE(SUM(amountPaise), 0) FROM expense WHERE day >= :fromDay AND day <= :toDay")
    fun observeTotalBetween(fromDay: String, toDay: String): Flow<Long>
}

@Dao
interface DayCloseDao {
    @Query("SELECT * FROM day_close WHERE day = :day")
    fun observe(day: String): Flow<DayCloseEntity?>

    @Query("SELECT * FROM day_close WHERE day < :day ORDER BY day DESC LIMIT 1")
    suspend fun latestBefore(day: String): DayCloseEntity?

    @Upsert
    suspend fun upsert(entity: DayCloseEntity)
}
