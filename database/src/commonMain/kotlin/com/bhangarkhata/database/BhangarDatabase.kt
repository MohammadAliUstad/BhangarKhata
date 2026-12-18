package com.bhangarkhata.database

import androidx.room.AutoMigration
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import com.bhangarkhata.database.dao.CategoryDao
import com.bhangarkhata.database.dao.DayCloseDao
import com.bhangarkhata.database.dao.ExpenseDao
import com.bhangarkhata.database.dao.LeadDao
import com.bhangarkhata.database.dao.MarketRateDao
import com.bhangarkhata.database.dao.PartyDao
import com.bhangarkhata.database.dao.PaymentDao
import com.bhangarkhata.database.dao.PurchaseDao
import com.bhangarkhata.database.dao.RateDao
import com.bhangarkhata.database.dao.SaleDao
import com.bhangarkhata.database.dao.SyncRowDao
import com.bhangarkhata.database.dao.StockDao
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.entity.DailyRateEntity
import com.bhangarkhata.database.entity.DayCloseEntity
import com.bhangarkhata.database.entity.ExpenseEntity
import com.bhangarkhata.database.entity.LeadEntity
import com.bhangarkhata.database.entity.MarketRateEntity
import com.bhangarkhata.database.entity.PartyEntity
import com.bhangarkhata.database.entity.PaymentEntity
import com.bhangarkhata.database.entity.PurchaseEntity
import com.bhangarkhata.database.entity.PurchaseLineEntity
import com.bhangarkhata.database.entity.SaleEntity
import com.bhangarkhata.database.entity.SaleLineEntity
import com.bhangarkhata.database.entity.SyncRowEntity

@Database(
    entities = [
        PartyEntity::class,
        CategoryEntity::class,
        DailyRateEntity::class,
        PurchaseEntity::class,
        PurchaseLineEntity::class,
        SaleEntity::class,
        SaleLineEntity::class,
        PaymentEntity::class,
        ExpenseEntity::class,
        DayCloseEntity::class,
        MarketRateEntity::class,
        SyncRowEntity::class,
        LeadEntity::class
    ],
    version = 2,
    // 2: market_rate (rates read from mills' and brokers' rate cards), category.nameUr, sync_row, lead.
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
@ConstructedBy(BhangarDatabaseConstructor::class)
abstract class BhangarDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun rateDao(): RateDao
    abstract fun partyDao(): PartyDao
    abstract fun stockDao(): StockDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun saleDao(): SaleDao
    abstract fun paymentDao(): PaymentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun dayCloseDao(): DayCloseDao
    abstract fun marketRateDao(): MarketRateDao
    abstract fun syncRowDao(): SyncRowDao
    abstract fun leadDao(): LeadDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object BhangarDatabaseConstructor : RoomDatabaseConstructor<BhangarDatabase> {
    override fun initialize(): BhangarDatabase
}
