package com.bhangarkhata.app.data

import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.nowMillis
import com.bhangarkhata.app.domain.Direction
import com.bhangarkhata.app.domain.ExpenseKind
import com.bhangarkhata.app.domain.PaymentMode
import com.bhangarkhata.database.dao.DayCloseDao
import com.bhangarkhata.database.dao.ExpenseDao
import com.bhangarkhata.database.dao.PaymentDao
import com.bhangarkhata.database.entity.DayCloseEntity
import com.bhangarkhata.database.entity.ExpenseEntity
import com.bhangarkhata.database.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest

data class DayBook(
    val day: String,
    val payments: List<PaymentEntity>,
    val expenses: List<ExpenseEntity>,
    val openingPaise: Long,
    val openingIsCarried: Boolean,
    val countedPaise: Long?
) {
    val cashInPaise: Long = payments
        .filter { it.mode == PaymentMode.CASH.name && it.direction == Direction.IN.name }
        .sumOf { it.amountPaise }
    val cashOutPaise: Long = payments
        .filter { it.mode == PaymentMode.CASH.name && it.direction == Direction.OUT.name }
        .sumOf { it.amountPaise } +
        expenses.filter { it.mode == PaymentMode.CASH.name }.sumOf { it.amountPaise }
    val expensesPaise: Long = expenses.sumOf { it.amountPaise }
    val expectedCashPaise: Long = openingPaise + cashInPaise - cashOutPaise
    val differencePaise: Long? = countedPaise?.let { it - expectedCashPaise }
}

class CashRepository(
    private val paymentDao: PaymentDao,
    private val expenseDao: ExpenseDao,
    private val dayCloseDao: DayCloseDao
) {
    suspend fun addPayment(
        partyId: String?,
        partyName: String,
        day: String,
        amountPaise: Long,
        direction: Direction,
        mode: PaymentMode,
        note: String,
        saleId: String? = null
    ) {
        paymentDao.insert(
            PaymentEntity(
                id = newId(),
                partyId = partyId,
                partyName = partyName,
                day = day,
                createdAt = nowMillis(),
                amountPaise = amountPaise,
                direction = direction.name,
                mode = mode.name,
                note = note.trim(),
                saleId = saleId
            )
        )
    }

    suspend fun deletePayment(id: String) = paymentDao.delete(id)

    fun paymentsForSale(saleId: String): Flow<List<PaymentEntity>> = paymentDao.observeBySale(saleId)

    suspend fun addExpense(day: String, kind: ExpenseKind, amountPaise: Long, mode: PaymentMode, note: String) {
        expenseDao.insert(
            ExpenseEntity(
                id = newId(),
                day = day,
                createdAt = nowMillis(),
                kind = kind.name,
                amountPaise = amountPaise,
                mode = mode.name,
                note = note.trim()
            )
        )
    }

    suspend fun deleteExpense(id: String) = expenseDao.delete(id)

    fun expensesBetween(fromDay: String, toDay: String): Flow<Long> =
        expenseDao.observeTotalBetween(fromDay, toDay)

    /**
     * The day's cash book. Opening cash is what was counted at the end of the last closed day,
     * unless someone set it by hand for this day.
     */
    fun dayBook(day: String): Flow<DayBook> =
        flow { emit(dayCloseDao.latestBefore(day)) }.flatMapLatest { previous ->
            combine(
                paymentDao.observeByDay(day),
                expenseDao.observeByDay(day),
                dayCloseDao.observe(day)
            ) { payments, expenses, close ->
                val carried = previous?.countedPaise ?: 0L
                DayBook(
                    day = day,
                    payments = payments,
                    expenses = expenses,
                    openingPaise = close?.openingPaise ?: carried,
                    openingIsCarried = close == null,
                    countedPaise = close?.countedPaise
                )
            }
        }

    suspend fun setOpening(day: String, openingPaise: Long, countedPaise: Long?) {
        dayCloseDao.upsert(
            DayCloseEntity(day = day, openingPaise = openingPaise, countedPaise = countedPaise, closedAt = null)
        )
    }

    suspend fun closeDay(day: String, openingPaise: Long, countedPaise: Long) {
        dayCloseDao.upsert(
            DayCloseEntity(day = day, openingPaise = openingPaise, countedPaise = countedPaise, closedAt = nowMillis())
        )
    }
}
