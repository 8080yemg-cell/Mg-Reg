package com.mg.reg.data

import android.content.Context
import com.mg.reg.models.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class LedgerRepository(context: Context) {

    private val prefs = context.getSharedPreferences("mg_reg_prefs", Context.MODE_PRIVATE)

    fun getDaysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun getCurrentSystemTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(Date())
    }

    fun getTotalBudget(year: Int, month: Int): Double {
        return prefs.getFloat("budget_${year}_$month", 0f).toDouble()
    }

    fun setTotalBudget(year: Int, month: Int, amount: Double) {
        prefs.edit().putFloat("budget_${year}_$month", amount.toFloat()).apply()
    }

    fun getAllTransactions(): MutableList<Transaction> {
        val raw = prefs.getString("transactions_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val list = mutableListOf<Transaction>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                Transaction(
                    id = obj.getLong("id"),
                    year = obj.getInt("year"),
                    month = obj.getInt("month"),
                    day = obj.getInt("day"),
                    rowIndex = obj.getInt("rowIndex"),
                    opType = obj.optString("opType", ""),
                    fromParty = obj.optString("fromParty", ""),
                    toParty = obj.optString("toParty", ""),
                    amount = obj.optDouble("amount", 0.0),
                    operationDate = obj.optString("operationDate", ""),
                    recordedAt = obj.optString("recordedAt", "")
                )
            )
        }
        return list
    }

    private fun saveAllTransactions(list: List<Transaction>) {
        val arr = JSONArray()
        for (t in list) {
            val obj = JSONObject()
            obj.put("id", t.id)
            obj.put("year", t.year)
            obj.put("month", t.month)
            obj.put("day", t.day)
            obj.put("rowIndex", t.rowIndex)
            obj.put("opType", t.opType)
            obj.put("fromParty", t.fromParty)
            obj.put("toParty", t.toParty)
            obj.put("amount", t.amount)
            obj.put("operationDate", t.operationDate)
            obj.put("recordedAt", t.recordedAt)
            arr.put(obj)
        }
        prefs.edit().putString("transactions_json", arr.toString()).apply()
    }

    fun getTransactionsForDay(year: Int, month: Int, day: Int): List<Transaction> {
        return getAllTransactions()
            .filter { it.year == year && it.month == month && it.day == day }
            .sortedBy { it.rowIndex }
    }

    fun getTransactionsForMonth(year: Int, month: Int): List<Transaction> {
        return getAllTransactions()
            .filter { it.year == year && it.month == month }
            .sortedWith(compareBy({ it.day }, { it.rowIndex }))
    }

    fun upsertTransaction(tx: Transaction) {
        val all = getAllTransactions()
        val index = all.indexOfFirst { it.id == tx.id }
        val finalTx = if (tx.recordedAt.isBlank()) {
            tx.copy(recordedAt = getCurrentSystemTimestamp())
        } else {
            tx
        }
        if (index >= 0) {
            all[index] = finalTx
        } else {
            all.add(finalTx)
        }
        saveAllTransactions(all)
    }

    fun deleteTransaction(id: Long) {
        val all = getAllTransactions().filterNot { it.id == id }
        saveAllTransactions(all)
    }
}
