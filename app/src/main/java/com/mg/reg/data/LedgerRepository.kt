package com.mg.reg.data

import android.content.Context
import android.content.SharedPreferences
import com.mg.reg.models.BudgetExpense
import com.mg.reg.models.BudgetFolder
import com.mg.reg.models.BudgetFund
import com.mg.reg.models.DebtRecord
import com.mg.reg.models.ExpenseEntry
import com.mg.reg.models.ExpenseGroup
import com.mg.reg.models.ShoppingItem
import com.mg.reg.models.ShoppingList
import com.mg.reg.models.Transaction
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class LedgerRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("mg_reg_ledger_prefs", Context.MODE_PRIVATE)

    // --- الإعدادات والمظهر ---
    fun getThemeMode(): Int = prefs.getInt("theme_mode", 0) // 0: نظام، 1: فاتح، 2: داكن
    fun setThemeMode(mode: Int) = prefs.edit().putInt("theme_mode", mode).apply()

    fun getAccentColorHex(): String = prefs.getString("accent_color_hex", "#1E8E6E") ?: "#1E8E6E"
    fun setAccentColorHex(hex: String) = prefs.edit().putString("accent_color_hex", hex).apply()

    fun getCardColorHex(): String = prefs.getString("card_color_hex", "#1E293B") ?: "#1E293B"
    fun setCardColorHex(hex: String) = prefs.edit().putString("card_color_hex", hex).apply()

    fun getBackupTreeUri(): String = prefs.getString("backup_tree_uri", "") ?: ""
    fun setBackupTreeUri(uri: String) = prefs.edit().putString("backup_tree_uri", uri).apply()

    // --- قفل التطبيق والبصمة ---
    fun isBiometricEnabled(): Boolean = prefs.getBoolean("biometric_enabled", false)
    fun setBiometricEnabled(enabled: Boolean) = prefs.edit().putBoolean("biometric_enabled", enabled).apply()

    fun getAppPin(): String = prefs.getString("app_pin", "") ?: ""
    fun setAppPin(pin: String) = prefs.edit().putString("app_pin", pin).apply()

    fun exportFullBackupJson(): String = exportBackupJson()
    
    // --- تنسيق الأرقام والتواريخ ---
    fun formatNumber(value: Double): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = if (value % 1.0 == 0.0) {
            DecimalFormat("#,##0", symbols)
        } else {
            DecimalFormat("#,##0.##", symbols)
        }
        return df.format(value)
    }

    fun formatDateDMY(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%02d / %02d / %04d", day, month, year)

    fun getTodayFormatted(): String {
        val cal = Calendar.getInstance()
        return formatDateDMY(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun getCurrentSystemTimestamp(): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date())

    fun getDaysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun getArabicMonthName(month: Int): String = when (month) {
        1 -> "يناير"
        2 -> "فبراير"
        3 -> "مارس"
        4 -> "أبريل"
        5 -> "مايو"
        6 -> "يونيو"
        7 -> "يوليو"
        8 -> "أغسطس"
        9 -> "سبتمبر"
        10 -> "أكتوبر"
        11 -> "نوفمبر"
        12 -> "ديسمبر"
        else -> ""
    }

    // --- المهام / العمليات اليومية ---
    fun getAllTransactions(): List<Transaction> =
        readJsonArray("transactions").map { o ->
            Transaction(
                id = o.optLong("id"),
                year = o.optInt("year"),
                month = o.optInt("month"),
                day = o.optInt("day"),
                rowIndex = o.optInt("rowIndex"),
                opType = o.optString("opType"),
                fromParty = o.optString("fromParty"),
                toParty = o.optString("toParty"),
                amount = o.optDouble("amount", 0.0),
                operationDate = o.optString("operationDate"),
                recordedAt = o.optString("recordedAt"),
                editHistory = o.optString("editHistory"),
                isAllDay = o.optBoolean("isAllDay", true),
                startTime = o.optString("startTime"),
                endTime = o.optString("endTime"),
                reminderOffsetsMinutes = o.optString("reminderOffsetsMinutes", "1440")
            )
        }

    fun getTransactionsForDay(year: Int, month: Int, day: Int): List<Transaction> =
        getAllTransactions()
            .filter { it.year == year && it.month == month && it.day == day }
            .sortedBy { it.rowIndex }

    fun upsertTransaction(tx: Transaction) {
        val list = getAllTransactions().filterNot { it.id == tx.id }.toMutableList()
        list.add(tx)
        saveTransactionsList(list)
    }

    fun deleteTransaction(id: Long) {
        saveTransactionsList(getAllTransactions().filterNot { it.id == id })
    }

    private fun saveTransactionsList(list: List<Transaction>) {
        writeJsonArray("transactions", JSONArray().apply {
            list.forEach { t ->
                put(JSONObject().apply {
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
                    put("editHistory", t.editHistory)
                    put("isAllDay", t.isAllDay)
                    put("startTime", t.startTime)
                    put("endTime", t.endTime)
                    put("reminderOffsetsMinutes", t.reminderOffsetsMinutes)
                })
            }
        })
    }

    // --- المبالغ المخصصة والمجلدات ---
    fun getFoldersByCategory(category: String): List<BudgetFolder> =
        readJsonArray("budget_folders").map { o ->
            BudgetFolder(
                id = o.optLong("id"),
                category = o.optString("category"),
                personName = o.optString("personName"),
                dateText = o.optString("dateText")
            )
        }.filter { it.category == category }

    fun addFolder(folder: BudgetFolder) {
        val arr = readJsonArray("budget_folders")
        arr.put(JSONObject().apply {
            put("id", folder.id)
            put("category", folder.category)
            put("personName", folder.personName)
            put("dateText", folder.dateText)
        })
        writeJsonArray("budget_folders", arr)
    }

    fun deleteFolder(folderId: Long) {
        val remainingFolders = readJsonArray("budget_folders").toObjects().filter { it.optLong("id") != folderId }
        writeJsonArray("budget_folders", JSONArray(remainingFolders))
        val fundsToDelete = getAllFunds().filter { it.folderId == folderId }.map { it.id }.toSet()
        saveFundsList(getAllFunds().filterNot { it.id in fundsToDelete })
    }

    fun getAllFunds(): List<BudgetFund> =
        readJsonArray("budget_funds").map { o ->
            BudgetFund(
                id = o.optLong("id"),
                category = o.optString("category"),
                folderId = o.optLong("folderId", 0L),
                year = o.optInt("year"),
                month = o.optInt("month"),
                title = o.optString("title"),
                initialAmount = o.optDouble("initialAmount", 0.0),
                dateText = o.optString("dateText")
            )
        }

    fun getDirectFunds(category: String, year: Int, month: Int): List<BudgetFund> =
        getAllFunds().filter {
            it.category == category && it.folderId == 0L && it.year == year && it.month == month
        }

    fun getFundsInFolder(folderId: Long): List<BudgetFund> =
        getAllFunds().filter { it.folderId == folderId }

    fun addOrUpdateFund(fund: BudgetFund) {
        val updated = getAllFunds().filterNot { it.id == fund.id }.toMutableList().apply { add(fund) }
        saveFundsList(updated)
    }

    fun deleteFund(fundId: Long) {
        saveFundsList(getAllFunds().filterNot { it.id == fundId })
        val ops = readJsonArray("budget_expenses").toObjects().filter { it.optLong("fundId") != fundId }
        writeJsonArray("budget_expenses", JSONArray(ops))
    }

    private fun saveFundsList(funds: List<BudgetFund>) {
        writeJsonArray("budget_funds", JSONArray().apply {
            funds.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id)
                    put("category", f.category)
                    put("folderId", f.folderId)
                    put("year", f.year)
                    put("month", f.month)
                    put("title", f.title)
                    put("initialAmount", f.initialAmount)
                    put("dateText", f.dateText)
                })
            }
        })
    }

    fun getExpensesForFund(fundId: Long): List<BudgetExpense> =
        readJsonArray("budget_expenses").map { o ->
            BudgetExpense(
                id = o.optLong("id"),
                fundId = o.optLong("fundId"),
                title = o.optString("title"),
                amount = o.optDouble("amount", 0.0),
                isAddition = o.optBoolean("isAddition", false),
                dateText = o.optString("dateText"),
                recordedAt = o.optString("recordedAt"),
                editHistory = o.optString("editHistory")
            )
        }.filter { it.fundId == fundId }

    fun upsertExpense(op: BudgetExpense) {
        val list = readJsonArray("budget_expenses").toObjects()
            .filterNot { it.optLong("id") == op.id }
            .toMutableList()
            .apply {
                add(JSONObject().apply {
                    put("id", op.id)
                    put("fundId", op.fundId)
                    put("title", op.title)
                    put("amount", op.amount)
                    put("isAddition", op.isAddition)
                    put("dateText", op.dateText)
                    put("recordedAt", op.recordedAt)
                    put("editHistory", op.editHistory)
                })
            }
        writeJsonArray("budget_expenses", JSONArray(list))
    }

    fun deleteExpense(id: Long) {
        val list = readJsonArray("budget_expenses").toObjects().filterNot { it.optLong("id") == id }
        writeJsonArray("budget_expenses", JSONArray(list))
    }

    // --- المصروفات التراكمية ---
    fun getExpenseGroupsForMonth(year: Int, month: Int): List<ExpenseGroup> =
        readJsonArray("expense_groups").map { o ->
            ExpenseGroup(
                id = o.optLong("id"),
                year = o.optInt("year"),
                month = o.optInt("month"),
                title = o.optString("title"),
                dateText = o.optString("dateText")
            )
        }.filter { it.year == year && it.month == month }

    fun addExpenseGroup(group: ExpenseGroup) {
        val arr = readJsonArray("expense_groups")
        arr.put(JSONObject().apply {
            put("id", group.id)
            put("year", group.year)
            put("month", group.month)
            put("title", group.title)
            put("dateText", group.dateText)
        })
        writeJsonArray("expense_groups", arr)
    }

    fun getEntriesForGroup(groupId: Long): List<ExpenseEntry> =
        readJsonArray("expense_entries").map { o ->
            ExpenseEntry(
                id = o.optLong("id"),
                groupId = o.optLong("groupId"),
                title = o.optString("title"),
                amount = o.optDouble("amount", 0.0),
                dateText = o.optString("dateText"),
                recordedAt = o.optString("recordedAt"),
                editHistory = o.optString("editHistory")
            )
        }.filter { it.groupId == groupId }

    fun upsertExpenseEntry(entry: ExpenseEntry) {
        val list = readJsonArray("expense_entries").toObjects()
            .filterNot { it.optLong("id") == entry.id }
            .toMutableList()
            .apply {
                add(JSONObject().apply {
                    put("id", entry.id)
                    put("groupId", entry.groupId)
                    put("title", entry.title)
                    put("amount", entry.amount)
                    put("dateText", entry.dateText)
                    put("recordedAt", entry.recordedAt)
                    put("editHistory", entry.editHistory)
                })
            }
        writeJsonArray("expense_entries", JSONArray(list))
    }

    fun deleteExpenseEntry(id: Long) {
        val list = readJsonArray("expense_entries").toObjects().filterNot { it.optLong("id") == id }
        writeJsonArray("expense_entries", JSONArray(list))
    }

    // --- قوائم المشتريات ---
    fun getShoppingListsForMonth(year: Int, month: Int): List<ShoppingList> =
        readJsonArray("shopping_lists").map { o ->
            ShoppingList(
                id = o.optLong("id"),
                year = o.optInt("year"),
                month = o.optInt("month"),
                title = o.optString("title"),
                dateText = o.optString("dateText")
            )
        }.filter { it.year == year && it.month == month }

    fun addOrUpdateShoppingList(list: ShoppingList) {
        val updated = readJsonArray("shopping_lists").toObjects()
            .filterNot { it.optLong("id") == list.id }
            .toMutableList()
            .apply {
                add(JSONObject().apply {
                    put("id", list.id)
                    put("year", list.year)
                    put("month", list.month)
                    put("title", list.title)
                    put("dateText", list.dateText)
                })
            }
        writeJsonArray("shopping_lists", JSONArray(updated))
    }

    fun deleteShoppingList(listId: Long) {
        val lists = readJsonArray("shopping_lists").toObjects().filterNot { it.optLong("id") == listId }
        writeJsonArray("shopping_lists", JSONArray(lists))
        val items = readJsonArray("shopping_items").toObjects().filterNot { it.optLong("listId") == listId }
        writeJsonArray("shopping_items", JSONArray(items))
    }

    fun getItemsForShoppingList(listId: Long): List<ShoppingItem> =
        readJsonArray("shopping_items").map { o ->
            ShoppingItem(
                id = o.optLong("id"),
                listId = o.optLong("listId"),
                name = o.optString("name"),
                amount = o.optDouble("amount", 0.0),
                isPurchased = o.optBoolean("isPurchased", false),
                dateText = o.optString("dateText"),
                recordedAt = o.optString("recordedAt"),
                editHistory = o.optString("editHistory")
            )
        }.filter { it.listId == listId }

    fun upsertShoppingItem(item: ShoppingItem) {
        val updated = readJsonArray("shopping_items").toObjects()
            .filterNot { it.optLong("id") == item.id }
            .toMutableList()
            .apply {
                add(JSONObject().apply {
                    put("id", item.id)
                    put("listId", item.listId)
                    put("name", item.name)
                    put("amount", item.amount)
                    put("isPurchased", item.isPurchased)
                    put("dateText", item.dateText)
                    put("recordedAt", item.recordedAt)
                    put("editHistory", item.editHistory)
                })
            }
        writeJsonArray("shopping_items", JSONArray(updated))
    }

    fun deleteShoppingItem(id: Long) {
        val updated = readJsonArray("shopping_items").toObjects().filterNot { it.optLong("id") == id }
        writeJsonArray("shopping_items", JSONArray(updated))
    }

    // --- الديون والالتزامات ---
    fun getAllDebts(): List<DebtRecord> =
        readJsonArray("debts").map { o ->
            DebtRecord(
                id = o.optLong("id"),
                category = o.optString("category"),
                personName = o.optString("personName"),
                originalAmount = o.optDouble("originalAmount", 0.0),
                paidAmount = o.optDouble("paidAmount", 0.0),
                dateText = o.optString("dateText"),
                note = o.optString("note"),
                editHistory = o.optString("editHistory")
            )
        }

    fun getDebtsByCategory(category: String): List<DebtRecord> =
        getAllDebts().filter { it.category == category }

    fun upsertDebt(record: DebtRecord) {
        val updated = getAllDebts().filterNot { it.id == record.id }.toMutableList().apply { add(record) }
        saveDebtsList(updated)
    }

    fun deleteDebt(id: Long) {
        saveDebtsList(getAllDebts().filterNot { it.id == id })
    }

    private fun saveDebtsList(debts: List<DebtRecord>) {
        writeJsonArray("debts", JSONArray().apply {
            debts.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("category", r.category)
                    put("personName", r.personName)
                    put("originalAmount", r.originalAmount)
                    put("paidAmount", r.paidAmount)
                    put("dateText", r.dateText)
                    put("note", r.note)
                    put("editHistory", r.editHistory)
                })
            }
        })
    }

    // --- النسخ الاحتياطي والاستعادة ---
    fun exportBackupJson(): String = JSONObject().apply {
        put("transactions", readJsonArray("transactions"))
        put("budget_folders", readJsonArray("budget_folders"))
        put("budget_funds", readJsonArray("budget_funds"))
        put("budget_expenses", readJsonArray("budget_expenses"))
        put("expense_groups", readJsonArray("expense_groups"))
        put("expense_entries", readJsonArray("expense_entries"))
        put("shopping_lists", readJsonArray("shopping_lists"))
        put("shopping_items", readJsonArray("shopping_items"))
        put("debts", readJsonArray("debts"))
    }.toString(2)

    fun importBackupJson(jsonText: String): Boolean = try {
        val root = JSONObject(jsonText)
        listOf(
            "transactions", "budget_folders", "budget_funds",
            "budget_expenses", "expense_groups", "expense_entries",
            "shopping_lists", "shopping_items", "debts"
        ).forEach { key ->
            if (root.has(key)) writeJsonArray(key, root.getJSONArray(key))
        }
        true
    } catch (_: Exception) {
        false
    }

    // --- أدوات JSON الداخلية ---
    private fun readJsonArray(key: String): JSONArray {
        val raw = prefs.getString(key, "[]") ?: "[]"
        return try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    }

    private fun writeJsonArray(key: String, array: JSONArray) {
        prefs.edit().putString(key, array.toString()).apply()
    }

    private fun <T> JSONArray.map(transform: (JSONObject) -> T): List<T> =
        List(length()) { i -> transform(getJSONObject(i)) }

    private fun JSONArray.toObjects(): List<JSONObject> = map { it }
}
