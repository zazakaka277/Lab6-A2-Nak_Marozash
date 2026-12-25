package com.example.spendly

import java.time.LocalDate

data class Expense(
    val id: String,           // UUID.randomUUID().toString()
    val amount: Double,
    val currency: String,     // "KHR" or "USD"
    val category: String,     // key: "food", "transport", "study", "fun", "other"
    val date: LocalDate,
    val remark: String? = null
)

// Amount in KHR. 1 USD = USD_TO_KHR KHR (5 USD -> 20,000 KHR).
fun Expense.toKhr(): Double = if (currency == "USD") amount * USD_TO_KHR else amount
