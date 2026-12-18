package com.bhangarkhata.app.data

import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.nowMillis
import com.bhangarkhata.app.domain.PartyType
import com.bhangarkhata.database.dao.PartyDao
import com.bhangarkhata.database.dao.PaymentDao
import com.bhangarkhata.database.dao.PurchaseDao
import com.bhangarkhata.database.dao.SaleDao
import com.bhangarkhata.database.entity.PartyEntity
import com.bhangarkhata.database.model.PartyWithBalance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** One row on a party's statement, newest first. */
data class LedgerEntry(
    val id: String,
    val at: Long,
    val day: String,
    val kind: Kind,
    val title: String,
    /** Positive: the yard owes more after this entry. Negative: the party owes more. */
    val effectPaise: Long,
    val mode: String = "",
    val note: String = "",
    val refId: String? = null,
    /** A payment that belongs to a slip or truck; it is changed there, not deleted from the ledger. */
    val linked: Boolean = false,
    val isTruck: Boolean = false
) {
    enum class Kind { PURCHASE, SALE, PAID_OUT, RECEIVED }
}

class PartyRepository(
    private val partyDao: PartyDao,
    private val purchaseDao: PurchaseDao,
    private val saleDao: SaleDao,
    private val paymentDao: PaymentDao
) {
    val partiesWithBalance: Flow<List<PartyWithBalance>> = partyDao.observeAllWithBalance()
    val allParties: Flow<List<PartyEntity>> = partyDao.observeAll()

    fun party(id: String): Flow<PartyEntity?> = partyDao.observe(id)

    suspend fun get(id: String): PartyEntity? = partyDao.get(id)

    suspend fun getAll(): List<PartyEntity> = partyDao.getAll()

    suspend fun save(
        id: String?,
        name: String,
        phone: String,
        type: PartyType,
        city: String,
        gstin: String,
        notes: String
    ): PartyEntity {
        val existing = id?.let { partyDao.get(it) }
        val entity = PartyEntity(
            id = existing?.id ?: newId(),
            name = name.trim(),
            phone = phone.filter { it.isDigit() || it == '+' },
            type = type.name,
            city = city.trim(),
            gstin = gstin.trim().uppercase(),
            notes = notes.trim(),
            createdAt = existing?.createdAt ?: nowMillis()
        )
        partyDao.upsert(entity)
        return entity
    }

    /** Finds a party by name (case-insensitive) or creates a new one of the given type. */
    suspend fun findOrCreate(name: String, type: PartyType): PartyEntity {
        val trimmed = name.trim()
        partyDao.getAll().firstOrNull { it.name.equals(trimmed, ignoreCase = true) }?.let { return it }
        return save(null, trimmed, "", type, "", "", "")
    }

    suspend fun delete(id: String) = partyDao.delete(id)

    fun ledger(partyId: String): Flow<List<LedgerEntry>> = combine(
        purchaseDao.observeByParty(partyId),
        saleDao.observeByParty(partyId),
        paymentDao.observeByParty(partyId)
    ) { purchases, sales, payments ->
        val entries = buildList {
            purchases.forEach {
                add(
                    LedgerEntry(
                        id = "p-${it.id}", at = it.createdAt, day = it.day,
                        kind = LedgerEntry.Kind.PURCHASE, title = "#${it.slipNo}",
                        effectPaise = it.totalPaise, note = it.notes, refId = it.id
                    )
                )
            }
            sales.forEach {
                add(
                    LedgerEntry(
                        id = "s-${it.id}", at = it.createdAt, day = it.day,
                        kind = LedgerEntry.Kind.SALE, title = "#${it.slipNo}",
                        effectPaise = -it.totalPaise, note = listOf(it.vehicleNo, it.notes).filter { s -> s.isNotBlank() }.joinToString(" · "),
                        refId = it.id, isTruck = it.kind == "TRUCK"
                    )
                )
            }
            payments.forEach {
                val out = it.direction == "OUT"
                add(
                    LedgerEntry(
                        id = "m-${it.id}", at = it.createdAt, day = it.day,
                        kind = if (out) LedgerEntry.Kind.PAID_OUT else LedgerEntry.Kind.RECEIVED,
                        title = "", effectPaise = if (out) -it.amountPaise else it.amountPaise,
                        mode = it.mode, note = it.note, refId = it.id,
                        linked = it.purchaseId != null || it.saleId != null
                    )
                )
            }
        }
        entries.sortedByDescending { it.at }
    }
}
