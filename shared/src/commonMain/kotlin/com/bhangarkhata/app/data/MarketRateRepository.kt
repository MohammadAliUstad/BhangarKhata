package com.bhangarkhata.app.data

import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.nowMillis
import com.bhangarkhata.database.dao.MarketRateDao
import com.bhangarkhata.database.entity.MarketRateEntity
import kotlinx.coroutines.flow.Flow

/** One rate off a mill's or broker's card, per kg, ready to keep. */
data class MarketRateInput(
    val label: String,
    val categoryId: String?,
    val ratePaise: Long,
    val note: String
)

/** What mills and brokers quoted, as read from the rate cards the yard forwarded. */
class MarketRateRepository(private val dao: MarketRateDao) {
    fun recent(limit: Int = 200): Flow<List<MarketRateEntity>> = dao.observeRecent(limit)

    suspend fun since(fromDay: String): List<MarketRateEntity> = dao.getSince(fromDay)

    suspend fun save(day: String, source: String, rates: List<MarketRateInput>) {
        val now = nowMillis()
        dao.insertAll(
            rates.mapIndexed { i, r ->
                MarketRateEntity(
                    id = newId(),
                    day = day,
                    source = source.trim(),
                    label = r.label.trim(),
                    categoryId = r.categoryId,
                    ratePaise = r.ratePaise,
                    note = r.note.trim(),
                    // Keeps the card's own order when listed newest first.
                    createdAt = now - i
                )
            }
        )
    }

    suspend fun delete(id: String) = dao.delete(id)
}
