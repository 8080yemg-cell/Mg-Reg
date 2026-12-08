package com.mg.reg.models

data class Transaction(
    val id: Long,
    val year: Int,
    val month: Int,
    val day: Int,
    val rowIndex: Int,
    val opType: String,
    val fromParty: String,
    val toParty: String,
    val amount: Double,
    val operationDate: String,
    val recordedAt: String
)

data class BudgetFund(
    val id: Long,
    val year: Int,
    val month: Int,
    val title: String,
    val initialAmount: Double,
    val dateText: String
)

data class BudgetExpense(
    val id: Long,
    val fundId: Long,
    val title: String,
    val amount: Double,
    val dateText: String,
    val recordedAt: String
)

data class DebtRecord(
    val id: Long,
    val category: String, // "LENT" (قمت بتديينهم) أو "BORROWED" (أنا مدين لهم)
    val personName: String,
    val originalAmount: Double,
    val paidAmount: Double,
    val dateText: String,
    val note: String
) {
    val remainingAmount: Double
        get() = originalAmount - paidAmount
}
