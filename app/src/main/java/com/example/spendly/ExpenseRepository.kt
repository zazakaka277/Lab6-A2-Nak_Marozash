package com.example.spendly

import retrofit2.HttpException
import retrofit2.Response

class ExpenseRepository(private val api: ExpenseApi = createExpenseApi()) {
    suspend fun getAll(): List<Expense> = api.getAll().map { it.toExpense() }
    suspend fun add(e: Expense) = api.create(e.toDto()).check()
    suspend fun update(e: Expense) = api.update(e.id, e.toDto()).check()
    suspend fun delete(id: String) = api.delete(id).check()

    private fun Response<Unit>.check() {
        if (!isSuccessful) throw HttpException(this)
    }
}
