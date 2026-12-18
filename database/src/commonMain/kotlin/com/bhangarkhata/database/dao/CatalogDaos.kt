package com.bhangarkhata.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.DailyRateEntity
import com.bhangarkhata.database.entity.LeadEntity
import com.bhangarkhata.database.entity.MarketRateEntity
import com.bhangarkhata.database.entity.PartyEntity
import com.bhangarkhata.database.entity.SyncRowEntity
import com.bhangarkhata.database.model.CategoryStock
import com.bhangarkhata.database.model.PartyWithBalance
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category WHERE isActive = 1 ORDER BY sortOrder")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category ORDER BY sortOrder")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category ORDER BY sortOrder")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM category")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Upsert
    suspend fun upsert(category: CategoryEntity)
}

@Dao
interface RateDao {
    @Query("SELECT * FROM daily_rate WHERE day = :day")
    fun observeForDay(day: String): Flow<List<DailyRateEntity>>

    @Query("SELECT * FROM daily_rate WHERE day = :day")
    suspend fun getForDay(day: String): List<DailyRateEntity>

    @Query("SELECT MAX(day) FROM daily_rate WHERE day < :day")
    suspend fun latestDayBefore(day: String): String?

    @Query("SELECT * FROM daily_rate WHERE day >= :fromDay ORDER BY day")
    fun observeSince(fromDay: String): Flow<List<DailyRateEntity>>

    @Query("SELECT * FROM daily_rate WHERE categoryId = :categoryId ORDER BY day DESC LIMIT :limit")
    fun observeHistory(categoryId: String, limit: Int): Flow<List<DailyRateEntity>>

    @Upsert
    suspend fun upsertAll(rates: List<DailyRateEntity>)
}

@Dao
interface PartyDao {
    @Query(
        """
        SELECT p.*,
          COALESCE((SELECT SUM(totalPaise) FROM purchase WHERE partyId = p.id), 0)
          - COALESCE((SELECT SUM(totalPaise) FROM sale WHERE partyId = p.id), 0)
          - COALESCE((SELECT SUM(amountPaise) FROM payment WHERE partyId = p.id AND direction = 'OUT'), 0)
          + COALESCE((SELECT SUM(amountPaise) FROM payment WHERE partyId = p.id AND direction = 'IN'), 0)
          AS balancePaise,
          MAX(
            COALESCE((SELECT MAX(createdAt) FROM purchase WHERE partyId = p.id), 0),
            COALESCE((SELECT MAX(createdAt) FROM sale WHERE partyId = p.id), 0),
            COALESCE((SELECT MAX(createdAt) FROM payment WHERE partyId = p.id), 0)
          ) AS lastActivityAt
        FROM party p
        ORDER BY lastActivityAt DESC, p.name COLLATE NOCASE
        """
    )
    fun observeAllWithBalance(): Flow<List<PartyWithBalance>>

    @Query("SELECT * FROM party WHERE id = :id")
    fun observe(id: String): Flow<PartyEntity?>

    @Query("SELECT * FROM party WHERE id = :id")
    suspend fun get(id: String): PartyEntity?

    @Query("SELECT * FROM party ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<PartyEntity>

    @Query("SELECT * FROM party ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<PartyEntity>>

    @Upsert
    suspend fun upsert(party: PartyEntity)

    @Query("DELETE FROM party WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface StockDao {
    @Query(
        """
        SELECT c.id AS categoryId,
          COALESCE((SELECT SUM(netKg) FROM purchase_line WHERE categoryId = c.id), 0.0) AS inKg,
          COALESCE((SELECT SUM(netKg) FROM sale_line WHERE categoryId = c.id), 0.0) AS outKg,
          COALESCE((SELECT SUM(amountPaise) FROM purchase_line WHERE categoryId = c.id), 0) AS inAmountPaise
        FROM category c
        ORDER BY c.sortOrder
        """
    )
    fun observeStock(): Flow<List<CategoryStock>>
}

@Dao
interface LeadDao {
    /** Open ones first, soonest due first; then the rest, newest first. */
    @Query(
        """
        SELECT * FROM lead
        ORDER BY CASE WHEN status = 'OPEN' THEN 0 ELSE 1 END,
                 CASE WHEN status = 'OPEN' AND dueDay != '' THEN dueDay ELSE '9999' END,
                 updatedAt DESC
        """
    )
    fun observeAll(): Flow<List<LeadEntity>>

    @Query("SELECT * FROM lead WHERE id = :id")
    suspend fun get(id: String): LeadEntity?

    @Query("SELECT url FROM lead WHERE url != ''")
    fun observeUrls(): Flow<List<String>>

    @Upsert
    suspend fun upsert(lead: LeadEntity)

    @Query("DELETE FROM lead WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface MarketRateDao {
    @Query("SELECT * FROM market_rate ORDER BY day DESC, createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<MarketRateEntity>>

    @Query("SELECT * FROM market_rate WHERE day >= :fromDay ORDER BY day DESC, createdAt DESC")
    suspend fun getSince(fromDay: String): List<MarketRateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rates: List<MarketRateEntity>)

    @Query("DELETE FROM market_rate WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SyncRowDao {
    @Query("SELECT * FROM sync_row WHERE tableName = :table")
    suspend fun forTable(table: String): List<SyncRowEntity>

    @Upsert
    suspend fun upsertAll(rows: List<SyncRowEntity>)

    @Query("DELETE FROM sync_row WHERE tableName = :table AND rowId IN (:ids)")
    suspend fun delete(table: String, ids: List<String>)

    @Query("DELETE FROM sync_row")
    suspend fun clear()
}
