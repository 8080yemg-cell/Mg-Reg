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
    val recordedAt: String,
    val editHistory: String = "",
    val isAllDay: Boolean = true,
    val startTime: String = "",
    val endTime: String = "",
    val reminderOffsetsMinutes: String = "1440"
)

data class BudgetFolder(
    val id: Long,
    val category: String, // "CLOSE" or "REGULAR"
    val personName: String,
    val dateText: String
)

data class BudgetFund(
    val id: Long,
    val category: String, // "CLOSE" or "REGULAR"
    val folderId: Long,   // 0L if direct standalone item, >0 if inside a person folder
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
    val isAddition: Boolean = false,
    val dateText: String,
    val recordedAt: String,
    val editHistory: String = "",
    val isAllDay: Boolean = true,
    val startTime: String = "",
    val endTime: String = "",
    val reminderOffsetsMinutes: String = "1440"
)

data class ShoppingList(
    val id: Long,
    val year: Int,
    val month: Int,
    val title: String,
    val dateText: String
)

data class ShoppingItem(
    val id: Long,
    val listId: Long,
    val name: String,
    val amount: Double,
    val isPurchased: Boolean = false,
    val dateText: String,
    val recordedAt: String,
    val editHistory: String = "",
    val isAllDay: Boolean = true,
    val startTime: String = "",
    val endTime: String = "",
    val reminderOffsetsMinutes: String = "1440"
)

data class ExpenseGroup(
    val id: Long,
    val year: Int,
    val month: Int,
    val title: String,
    val dateText: String
)

data class ExpenseEntry(
    val id: Long,
    val groupId: Long,
    val title: String,
    val amount: Double,
    val dateText: String,
    val recordedAt: String,
    val editHistory: String = "",
    val isAllDay: Boolean = true,
    val startTime: String = "",
    val endTime: String = "",
    val reminderOffsetsMinutes: String = "1440"
)

data class DebtRecord(
    val id: Long,
    val category: String, // "LENT" or "BORROWED"
    val personName: String,
    val originalAmount: Double,
    val paidAmount: Double,
    val dateText: String,
    val note: String,
    val editHistory: String = "",
    val isAllDay: Boolean = true,
    val startTime: String = "",
    val endTime: String = "",
    val reminderOffsetsMinutes: String = "1440"
) {
    val remainingAmount: Double
        get() = originalAmount - paidAmount
}
