package com.bhangarkhata.app.data

import com.bhangarkhata.app.domain.TruckStatus
import com.bhangarkhata.database.dao.StockDao
import com.bhangarkhata.database.entity.CategoryEntity
import com.bhangarkhata.database.model.SaleWithLines
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.math.roundToLong

data class StockRow(
    val category: CategoryEntity,
    val kg: Double,
    /** Weighted average purchase cost per kg, over every purchase so far. */
    val avgCostPaise: Long,
    val sellRatePaise: Long
) {
    val costValuePaise: Long get() = (kg.coerceAtLeast(0.0) * avgCostPaise).roundToLong()
    val saleValuePaise: Long get() = (kg.coerceAtLeast(0.0) * sellRatePaise).roundToLong()
}

/** Everything worth knowing about one truck once the mill has weighed it. */
data class TruckResult(
    val truck: SaleWithLines,
    val yardKg: Double,
    val millNetKg: Double,
    /** Weight lost between our kata and the mill's kata, before deductions. */
    val weightLossPercent: Double,
    val deductionPercent: Double,
    val costPaise: Long,
    val profitPaise: Long?,
    val netPerKgPaise: Long?
) {
    val isWeighed: Boolean get() = truck.sale.truckStatus != TruckStatus.LOADED.name
}

data class MillScore(
    val millName: String,
    val millId: String?,
    val trucks: Int,
    val totalYardKg: Double,
    val avgWeightLossPercent: Double,
    val avgDeductionPercent: Double,
    /** What a kg from our yard actually earned after loss, deductions, freight and costs. */
    val netPerYardKgPaise: Long,
    val totalProfitPaise: Long
)

class ReportRepository(
    private val stockDao: StockDao,
    private val catalogRepository: CatalogRepository,
    private val tradeRepository: TradeRepository
) {
    fun stock(day: String): Flow<List<StockRow>> = combine(
        stockDao.observeStock(),
        catalogRepository.allCategories,
        catalogRepository.ratesForDay(day)
    ) { stock, categories, rates ->
        val byId = categories.associateBy { it.id }
        stock.mapNotNull { row ->
            val category = byId[row.categoryId] ?: return@mapNotNull null
            val kg = row.inKg - row.outKg
            if (!category.isActive && kg <= 0.0) return@mapNotNull null
            StockRow(
                category = category,
                kg = kg,
                avgCostPaise = if (row.inKg > 0) (row.inAmountPaise / row.inKg).roundToLong() else 0L,
                sellRatePaise = rates[category.id]?.sellPaise ?: 0L
            )
        }
    }

    /** Average purchase cost per category, used to cost a truck's load. */
    private fun avgCosts(): Flow<Map<String, Long>> = stockDao.observeStock().map { rows ->
        rows.associate { it.categoryId to if (it.inKg > 0) (it.inAmountPaise / it.inKg).roundToLong() else 0L }
    }

    fun truckResults(): Flow<List<TruckResult>> = combine(
        tradeRepository.trucks(),
        avgCosts()
    ) { trucks, costs -> trucks.map { analyse(it, costs) } }

    fun truckResult(id: String): Flow<TruckResult?> = combine(
        tradeRepository.sale(id),
        avgCosts()
    ) { truck, costs -> truck?.let { analyse(it, costs) } }

    fun millScores(): Flow<List<MillScore>> = truckResults().map { results ->
        results.filter { it.isWeighed }
            .groupBy { it.truck.sale.partyId ?: it.truck.sale.partyName.lowercase() }
            .map { (_, group) ->
                val yardKg = group.sumOf { it.yardKg }
                val earned = group.sumOf {
                    it.truck.sale.taxablePaise - it.truck.sale.freightPaise - it.truck.sale.otherCostPaise
                }
                MillScore(
                    millName = group.first().truck.sale.partyName,
                    millId = group.first().truck.sale.partyId,
                    trucks = group.size,
                    totalYardKg = yardKg,
                    avgWeightLossPercent = weightedPercent(group) { it.weightLossPercent },
                    avgDeductionPercent = weightedPercent(group) { it.deductionPercent },
                    netPerYardKgPaise = if (yardKg > 0) (earned / yardKg).roundToLong() else 0L,
                    totalProfitPaise = group.sumOf { it.profitPaise ?: 0L }
                )
            }
            .sortedByDescending { it.netPerYardKgPaise }
    }

    private fun weightedPercent(group: List<TruckResult>, value: (TruckResult) -> Double): Double {
        val totalKg = group.sumOf { it.yardKg }
        if (totalKg <= 0) return 0.0
        return group.sumOf { value(it) * it.yardKg } / totalKg
    }

    private fun analyse(truck: SaleWithLines, costs: Map<String, Long>): TruckResult {
        val sale = truck.sale
        val yardKg = truck.lines.sumOf { it.netKg }
        val millNetKg = (sale.millGrossKg - sale.millDeductionKg).coerceAtLeast(0.0)
        val weighed = sale.truckStatus != TruckStatus.LOADED.name
        val loss = if (weighed && yardKg > 0) (yardKg - sale.millGrossKg) / yardKg * 100.0 else 0.0
        val deduction = if (weighed && sale.millGrossKg > 0) sale.millDeductionKg / sale.millGrossKg * 100.0 else 0.0
        val cost = truck.lines.sumOf { (it.netKg * (costs[it.categoryId] ?: 0L)).roundToLong() }
        // GST is collected for the government and TDS comes back as credit, so profit is on taxable value.
        val profit = if (weighed) sale.taxablePaise - cost - sale.freightPaise - sale.otherCostPaise else null
        val netPerKg = if (weighed && yardKg > 0) {
            ((sale.taxablePaise - sale.freightPaise - sale.otherCostPaise) / yardKg).roundToLong()
        } else null
        return TruckResult(
            truck = truck,
            yardKg = yardKg,
            millNetKg = millNetKg,
            weightLossPercent = loss,
            deductionPercent = deduction,
            costPaise = cost,
            profitPaise = profit,
            netPerKgPaise = netPerKg
        )
    }
}
