package com.bhangarkhata.app.ui.cash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bhangarkhata.app.core.dayMinus
import com.bhangarkhata.app.core.today
import com.bhangarkhata.app.data.CashRepository
import com.bhangarkhata.app.data.DayBook
import com.bhangarkhata.app.domain.ExpenseKind
import com.bhangarkhata.app.domain.PaymentMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CashBookUiState(
    val day: String = today(),
    val isToday: Boolean = true,
    val book: DayBook? = null
)

class CashBookViewModel(private val cashRepository: CashRepository) : ViewModel() {
    private val day = MutableStateFlow(today())

    val uiState: StateFlow<CashBookUiState> = day.flatMapLatest { d ->
        cashRepository.dayBook(d).map { CashBookUiState(day = d, isToday = d == today(), book = it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CashBookUiState())

    fun previousDay() {
        day.value = dayMinus(day.value, 1)
    }

    fun nextDay() {
        if (day.value < today()) day.value = dayMinus(day.value, -1)
    }

    fun addExpense(kind: ExpenseKind, amountPaise: Long, mode: PaymentMode, note: String) {
        viewModelScope.launch { cashRepository.addExpense(day.value, kind, amountPaise, mode, note) }
    }

    fun deleteExpense(id: String) {
        viewModelScope.launch { cashRepository.deleteExpense(id) }
    }

    fun setOpening(openingPaise: Long) {
        val book = uiState.value.book ?: return
        viewModelScope.launch { cashRepository.setOpening(day.value, openingPaise, book.countedPaise) }
    }

    fun closeDay(countedPaise: Long) {
        val book = uiState.value.book ?: return
        viewModelScope.launch { cashRepository.closeDay(day.value, book.openingPaise, countedPaise) }
    }
}
