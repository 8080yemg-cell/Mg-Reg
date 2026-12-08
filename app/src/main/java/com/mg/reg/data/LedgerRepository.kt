package com.mg.reg.data

import android.content.Context
import com.mg.reg.models.BudgetExpense
import com.mg.reg.models.BudgetFund
import com.mg.reg.models.DebtRecord
import com.mg.reg.models.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class LedgerRepository(context: Context) {

    private val prefs = context.getSharedPreferences("mg_reg_v2_prefs", Context.MODE_PRIVATE)

    fun getDaysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun getArabicMonthName(month: Int): String {
        val names = listOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
        )
        return names.getOrElse(month - 1) { month.toString() }
    }

    fun getCurrentSystemTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return sdf.format(Date())
    }

    fun getTodayFormatted(): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return sdf.format(Date())
    }

    // --- السمة المختارة ---
    fun getThemeMode(): Int = prefs.getInt("theme_mode", 0) // 0: تلقائي، 1: فاتح، 2: داكن
    fun setThemeMode(mode: Int) = prefs.edit().putInt("theme_mode", mode).apply()

    // --- 1. العمليات اليومية ---
    fun getAllTransactions(): MutableList<Transaction> {
        val arr = JSONArray(prefs.getString("transactions_json", "[]") ?: "[]")
        val list = mutableListOf<Transaction>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                Transaction(
                    id = o.getLong("id"),
                    year = o.getInt("year"),
                    month = o.getInt("month"),
                    day = o.getInt("day"),
                    rowIndex = o.getInt("rowIndex"),
                    opType = o.optString("opType", ""),
                    fromParty = o.optString("fromParty", ""),
                    toParty = o.optString("toParty", ""),
                    amount = o.optDouble("amount", 0.0),
                    operationDate = o.optString("operationDate", ""),
                    recordedAt = o.optString("recordedAt", "")
                )
            )
        }
        return list
    }

    private fun saveAllTransactions(list: List<Transaction>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("year", t.year)
                put("month", t.month)
                put("day", t.day)
                put("rowIndex", t.rowIndex)
                put("opType", t.opType)
                put("fromParty", t.fromParty)
                put("toParty", t.toParty)
                put("amount", t.amount)
                put("operationDate", t.operationDate)
                put("recordedAt", t.recordedAt)
            })
        }
        prefs.edit().putString("transactions_json", arr.toString()).apply()
    }

    fun getTransactionsForDay(year: Int, month: Int, day: Int): List<Transaction> =
        getAllTransactions().filter { it.year == year && it.month == month && it.day == day }
            .sortedBy { it.rowIndex }

    fun upsertTransaction(tx: Transaction) {
        val all = getAllTransactions()
        val idx = all.indexOfFirst { it.id == tx.id }
        val item = if (tx.recordedAt.isBlank()) tx.copy(recordedAt = getCurrentSystemTimestamp()) else tx
        if (idx >= 0) all[idx] = item else all.add(item)
        saveAllTransactions(all)
    }

    fun deleteTransaction(id: Long) {
        saveAllTransactions(getAllTransactions().filterNot { it.id == id })
    }

    // --- 2. المبالغ المخصصة (البنود) وعمليات الخصم ---
    fun getAllFunds(): MutableList<BudgetFund> {
        val arr = JSONArray(prefs.getString("funds_json", "[]") ?: "[]")
        val list = mutableListOf<BudgetFund>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                BudgetFund(
                    id = o.getLong("id"),
                    year = o.getInt("year"),
                    month = o.getInt("month"),
                    title = o.optString("title", ""),
                    initialAmount = o.optDouble("initialAmount", 0.0),
                    dateText = o.optString("dateText", "")
                )
            )
        }
        return list
    }

    private fun saveAllFunds(list: List<BudgetFund>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(JSONObject().apply {
                put("id", f.id)
                put("year", f.year)
                put("month", f.month)
                put("title", f.title)
                put("initialAmount", f.initialAmount)
                put("dateText", f.dateText)
            })
        }
        prefs.edit().putString("funds_json", arr.toString()).apply()
    }

    fun getFundsForMonth(year: Int, month: Int): List<BudgetFund> =
        getAllFunds().filter { it.year == year && it.month == month }

    fun addOrUpdateFund(fund: BudgetFund) {
        val all = getAllFunds()
        val idx = all.indexOfFirst { it.id == fund.id }
        if (idx >= 0) all[idx] = fund else all.add(fund)
        saveAllFunds(all)
    }

    fun deleteFund(fundId: Long) {
        saveAllFunds(getAllFunds().filterNot { it.id == fundId })
        saveAllExpenses(getAllExpenses().filterNot { it.fundId == fundId })
    }

    fun getAllExpenses(): MutableList<BudgetExpense> {
        val arr = JSONArray(prefs.getString("expenses_json", "[]") ?: "[]")
        val list = mutableListOf<BudgetExpense>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                BudgetExpense(
                    id = o.getLong("id"),
                    fundId = o.getLong("fundId"),
                    title = o.optString("title", ""),
                    amount = o.optDouble("amount", 0.0),
                    dateText = o.optString("dateText", ""),
                    recordedAt = o.optString("recordedAt", "")
                )
            )
        }
        return list
    }

    private fun saveAllExpenses(list: List<BudgetExpense>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("fundId", e.fundId)
                put("title", e.title)
                put("amount", e.amount)
                put("dateText", e.dateText)
                put("recordedAt", e.recordedAt)
            })
        }
        prefs.edit().putString("expenses_json", arr.toString()).apply()
    }

    fun getExpensesForFund(fundId: Long): List<BudgetExpense> =
        getAllExpenses().filter { it.fundId == fundId }

    fun addExpense(expense: BudgetExpense) {
        val all = getAllExpenses()
        val item = if (expense.recordedAt.isBlank()) expense.copy(recordedAt = getCurrentSystemTimestamp()) else expense
        all.add(item)
        saveAllExpenses(all)
    }

    fun deleteExpense(expenseId: Long) {
        saveAllExpenses(getAllExpenses().filterNot { it.id == expenseId })
    }

    // --- 3 & 4. الديون والالتزامات ---
    fun getAllDebts(): MutableList<DebtRecord> {
        val arr = JSONArray(prefs.getString("debts_json", "[]") ?: "[]")
        val list = mutableListOf<DebtRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                DebtRecord(
                    id = o.getLong("id"),
                    category = o.optString("category", "LENT"),
                    personName = o.optString("personName", ""),
                    originalAmount = o.optDouble("originalAmount", 0.0),
                    paidAmount = o.optDouble("paidAmount", 0.0),
                    dateText = o.optString("dateText", ""),
                    note = o.optString("note", "")
                )
            )
        }
        return list
    }

    private fun saveAllDebts(list: List<DebtRecord>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("category", d.category)
                put("personName", d.personName)
                put("originalAmount", d.originalAmount)
                put("paidAmount", d.paidAmount)
                put("dateText", d.dateText)
                put("note", d.note)
            })
        }
        prefs.edit().putString("debts_json", arr.toString()).apply()
    }

    fun getDebtsByCategory(category: String): List<DebtRecord> =
        getAllDebts().filter { it.category == category }

    fun upsertDebt(record: DebtRecord) {
        val all = getAllDebts()
        val idx = all.indexOfFirst { it.id == record.id }
        if (idx >= 0) all[idx] = record else all.add(record)
        saveAllDebts(all)
    }

    fun deleteDebt(id: Long) {
        saveAllDebts(getAllDebts().filterNot { it.id == id })
    }

    // --- النسخ الاحتياطي والاستعادة الشاملة ---
    fun exportFullBackupJson(): String {
        val root = JSONObject()
        root.put("app", "MG Reg")
        root.put("version", "2.0")
        root.put("exportedAt", getCurrentSystemTimestamp())
        root.put("transactions", JSONArray(prefs.getString("transactions_json", "[]")))
        root.put("funds", JSONArray(prefs.getString("funds_json", "[]")))
        root.put("expenses", JSONArray(prefs.getString("expenses_json", "[]")))
        root.put("debts", JSONArray(prefs.getString("debts_json", "[]")))
        return root.toString(2)
    }

    fun importFullBackupJson(jsonString: String): Boolean {
        return try {
            val root = JSONObject(jsonString)
            prefs.edit()
                .putString("transactions_json", root.optJSONArray("transactions")?.toString() ?: "[]")
                .putString("funds_json", root.optJSONArray("funds")?.toString() ?: "[]")
                .putString("expenses_json", root.optJSONArray("expenses")?.toString() ?: "[]")
                .putString("debts_json", root.optJSONArray("debts")?.toString() ?: "[]")
                .apply()
            true
        } catch (e: Exception) {
            false
        }
    }
}
