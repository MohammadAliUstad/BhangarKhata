package com.bhangarkhata.app.data

import com.bhangarkhata.app.core.newId
import com.bhangarkhata.app.core.nowMillis
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.domain.CategoryKind
import com.bhangarkhata.database.dao.CategoryDao
import com.bhangarkhata.database.dao.RateDao
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.DailyRateEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

data class RatePair(val buyPaise: Long, val sellPaise: Long)

class CatalogRepository(
    private val categoryDao: CategoryDao,
    private val rateDao: RateDao
) {
    val activeCategories: Flow<List<CategoryEntity>> = categoryDao.observeActive()
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAll()

    private val _carriedFromDay = MutableStateFlow<String?>(null)

    /** When today's rates were copied from an earlier day at startup, that day; otherwise null. */
    val carriedFromDay: StateFlow<String?> = _carriedFromDay.asStateFlow()

    suspend fun getAllCategories(): List<CategoryEntity> = categoryDao.getAll()

    /**
     * First launch: put the standard grades in. Later launches: add any new default grade, and give
     * the standard grades seeded before Urdu came in their Urdu names and spoken words.
     */
    suspend fun ensureSeeded() {
        categoryDao.insertAll(defaultCategories)
        val defaults = defaultCategories.associateBy { it.id }
        categoryDao.getAll()
            .filter { it.nameUr.isBlank() && it.id in defaults }
            .forEach { c ->
                val d = defaults.getValue(c.id)
                val words = (c.keywords.split(",") + d.keywords.split(","))
                    .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
                categoryDao.upsert(c.copy(nameUr = d.nameUr, keywords = words))
            }
    }

    /**
     * Rates rarely change much overnight, so the morning starts with yesterday's board. The home
     * screen then nudges whoever opens the app to check it.
     */
    suspend fun carryRatesForwardIfNeeded() {
        val day = today()
        if (rateDao.getForDay(day).isNotEmpty()) return
        val previous = rateDao.latestDayBefore(day) ?: return
        val now = nowMillis()
        val copied = rateDao.getForDay(previous).map { it.copy(day = day, updatedAt = now) }
        if (copied.isEmpty()) return
        rateDao.upsertAll(copied)
        _carriedFromDay.value = previous
    }

    fun clearCarriedNotice() {
        _carriedFromDay.value = null
    }

    fun ratesForDay(day: String): Flow<Map<String, RatePair>> =
        rateDao.observeForDay(day).map { list ->
            list.associate { it.categoryId to RatePair(it.buyRatePaise, it.sellRatePaise) }
        }

    suspend fun saveRates(day: String, rates: Map<String, RatePair>) {
        val now = nowMillis()
        rateDao.upsertAll(
            rates.map { (categoryId, pair) ->
                DailyRateEntity(
                    day = day,
                    categoryId = categoryId,
                    buyRatePaise = pair.buyPaise,
                    sellRatePaise = pair.sellPaise,
                    updatedAt = now
                )
            }
        )
        if (day == today()) _carriedFromDay.value = null
    }

    /** Every grade's rates from [fromDay] on, oldest first. */
    fun ratesSince(fromDay: String): Flow<List<DailyRateEntity>> = rateDao.observeSince(fromDay)

    fun rateHistory(categoryId: String, limit: Int = 30): Flow<List<DailyRateEntity>> =
        rateDao.observeHistory(categoryId, limit)

    suspend fun addCategory(nameEn: String, nameHi: String, nameUr: String, kind: CategoryKind) {
        val order = categoryDao.maxSortOrder() + 1
        categoryDao.upsert(
            CategoryEntity(
                id = newId(),
                nameEn = nameEn.trim().ifBlank { nameHi.trim().ifBlank { nameUr.trim() } },
                nameMr = "",
                nameHi = nameHi.trim(),
                nameUr = nameUr.trim(),
                kind = kind.name,
                sortOrder = order,
                keywords = listOf(nameEn, nameHi, nameUr).filter { it.isNotBlank() }
                    .joinToString(",") { it.trim().lowercase() }
            )
        )
    }

    suspend fun setCategoryActive(category: CategoryEntity, active: Boolean) {
        categoryDao.upsert(category.copy(isActive = active))
    }
}
