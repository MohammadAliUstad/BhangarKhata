package com.bhangarkhata.app.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.InsightsReport
import com.bhangarkhata.app.data.InsightsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/** The periods the analysis can look back over, in days. */
val INSIGHT_PERIODS = listOf(7, 30, 90)

class InsightsViewModel(private val repository: InsightsRepository) : ViewModel() {
    private val period = MutableStateFlow(INSIGHT_PERIODS[1])
    val days: StateFlow<Int> = period

    @OptIn(ExperimentalCoroutinesApi::class)
    val report: StateFlow<InsightsReport?> = period
        .flatMapLatest { repository.report(today(), it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDays(days: Int) {
        period.value = days
    }
}
