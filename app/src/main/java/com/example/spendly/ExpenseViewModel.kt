package com.example.spendly

import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface ExpenseUiState {
    data object Loading : ExpenseUiState
    data object Error : ExpenseUiState
    data class Success(val expenses: List<Expense>) : ExpenseUiState
}

// A one-time snackbar message. "undo" is the expense to send back.
data class Message(@StringRes val text: Int, val undo: Expense? = null)

class ExpenseViewModel : ViewModel() {
    private val repository = ExpenseRepository()

    var uiState by mutableStateOf<ExpenseUiState>(ExpenseUiState.Loading)
        private set

    private val channel = Channel<Message>(Channel.BUFFERED)
    val messages = channel.receiveAsFlow()

    private val expenses: List<Expense>
        get() = (uiState as? ExpenseUiState.Success)?.expenses.orEmpty()

    init { load() }

    fun load() {
        uiState = ExpenseUiState.Loading
        viewModelScope.launch {
            uiState = try {
                ExpenseUiState.Success(repository.getAll())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Load failed", e)
                ExpenseUiState.Error
            }
        }
    }

    fun save(e: Expense) = change(Message(R.string.expense_saved)) {
        val isEdit = expenses.any { it.id == e.id }
        if (isEdit) repository.update(e) else repository.add(e)
        uiState = ExpenseUiState.Success(
            if (isEdit) expenses.map { if (it.id == e.id) e else it } else expenses + e
        )
    }

    fun delete(e: Expense, canUndo: Boolean) =
        change(Message(R.string.expense_deleted, if (canUndo) e else null)) {
            repository.delete(e.id)
            uiState = ExpenseUiState.Success(expenses.filterNot { it.id == e.id })
        }

    fun undo(e: Expense) = change(null) {
        repository.add(e)
        uiState = ExpenseUiState.Success(expenses + e)
    }

    private fun change(done: Message?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                done?.let { channel.send(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Change failed", e)
                channel.send(Message(R.string.change_failed))
            }
        }
    }
}
