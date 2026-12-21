package com.mg.reg.data

import android.content.Context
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class LedgerRepository(context: Context) {

    private val prefs = context.getSharedPreferences("mg_reg_v04_prefs", Context.MODE_PRIVATE)

    fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            String.format(Locale.US, "%.0f", value)
        } else {
            String.format(Locale.US, "%.2f", value)
        }
    }

    // تنسيق موحد في كامل التطبيق: يوم - شهر - سنة (dd-MM-yyyy)
    fun formatDateDMY(year: Int, month: Int, day: Int): String {
        return String.format(Locale.US, "\u200F%02d / %02d / %04d", day, month, year)
    }

    fun getTodayFormatted(): String {
        val sdf = SimpleDateFormat("dd / MM / yyyy", Locale.US)
        return "\u200F${sdf.format(Date())}"
    }

    fun getCurrentSystemTimestamp(): String {
        val sdf = SimpleDateFormat("dd / MM / yyyy  HH:mm", Locale.US)
        return "\u200F${sdf.format(Date())}"
    }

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

    // --- السمات والألوان ---
    fun getThemeMode(): Int = prefs.getInt("theme_mode", 0)
    fun setThemeMode(mode: Int) = prefs.edit().putInt("theme_mode", mode).apply()

    // اللون الافتراضي للمستطيلات هو الأخضر الزمردي (#1E8E6E) ويتغير حسب اختيار المستخدم
    fun getCardColorHex(): String = prefs.getString("card_color", "#1E8E6E") ?: "#1E8E6E"
    fun setCardColorHex(hex: String) = prefs.edit().putString("card_color", hex).apply()

    fun getAccentColorHex(): String = prefs.getString("accent_color", "#163A5F") ?: "#163A5F"
    fun setAccentColorHex(hex: String) = prefs.edit().putString("accent_color", hex).apply()

    // --- القفل والأمان ---
    fun getAppPin(): String = prefs.getString("app_pin", "") ?: ""
    fun setAppPin(pin: String) = prefs.edit().putString("app_pin", pin).apply()

    fun isBiometricEnabled(): Boolean = prefs.getBoolean("biometric_enabled", false)
    fun setBiometricEnabled(enabled: Boolean) = prefs.edit().putBoolean("biometric_enabled", enabled).apply()

    // --- مجلد النسخ الاحتياطي المخصص ---
    fun getBackupTreeUri(): String = prefs.getString("backup_tree_uri", "") ?: ""
    fun setBackupTreeUri(uri: String) = prefs.edit().putString("backup_tree_uri", uri).apply()

    // --- 1. الجدول اليومي ---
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
                    recordedAt = o.optString("recordedAt", ""),
                    editHistory = o.optString("editHistory", ""),
                    isAllDay = o.optBoolean("isAllDay", true),
                    startTime = o.optString("startTime", ""),
                    endTime = o.optString("endTime", ""),
                    reminderOffsetsMinutes = o.optString("reminderOffsetsMinutes", "1440")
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
                put("editHistory", t.editHistory)
                put("isAllDay", t.isAllDay)
                put("startTime", t.startTime)
                put("endTime", t.endTime)
                put("reminderOffsetsMinutes", t.reminderOffsetsMinutes)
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

    // --- 2. مجلدات الأشخاص والمبالغ المخصصة ---
    fun getAllFolders(): MutableList<BudgetFolder> {
        val arr = JSONArray(prefs.getString("folders_json", "[]") ?: "[]")
        val list = mutableListOf<BudgetFolder>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                BudgetFolder(
                    id = o.getLong("id"),
                    category = o.optString("category", "CLOSE"),
                    personName = o.optString("personName", ""),
                    dateText = o.optString("dateText", "")
                )
            )
        }
        return list
    }

    private fun saveAllFolders(list: List<BudgetFolder>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(JSONObject().apply {
                put("id", f.id)
                put("category", f.category)
                put("personName", f.personName)
                put("dateText", f.dateText)
            })
        }
        prefs.edit().putString("folders_json", arr.toString()).apply()
    }

    fun getFoldersByCategory(category: String): List<BudgetFolder> =
        getAllFolders().filter { it.category == category }

    fun addFolder(folder: BudgetFolder) {
        val all = getAllFolders()
        all.add(folder)
        saveAllFolders(all)
    }

    fun addOrUpdateFolder(folder: BudgetFolder) {
        val all = getAllFolders()
        val idx = all.indexOfFirst { it.id == folder.id }
        if (idx >= 0) all[idx] = folder else all.add(folder)
        saveAllFolders(all)
    }

    fun updateFolder(folder: BudgetFolder) = addOrUpdateFolder(folder)

    fun deleteFolder(folderId: Long) {
        saveAllFolders(getAllFolders().filterNot { it.id == folderId })
        val fundsToRemove = getAllFunds().filter { it.folderId == folderId }.map { it.id }.toSet()
        saveAllFunds(getAllFunds().filterNot { it.folderId == folderId })
        saveAllExpenses(getAllExpenses().filterNot { it.fundId in fundsToRemove })
    }

    fun getAllFunds(): MutableList<BudgetFund> {
        val arr = JSONArray(prefs.getString("funds_json", "[]") ?: "[]")
        val list = mutableListOf<BudgetFund>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                BudgetFund(
                    id = o.getLong("id"),
                    category = o.optString("category", "CLOSE"),
                    folderId = o.optLong("folderId", 0L),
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
                put("category", f.category)
                put("folderId", f.folderId)
                put("year", f.year)
                put("month", f.month)
                put("title", f.title)
                put("initialAmount", f.initialAmount)
                put("dateText", f.dateText)
            })
        }
        prefs.edit().putString("funds_json", arr.toString()).apply()
    }

    fun getDirectFunds(category: String, year: Int, month: Int): List<BudgetFund> =
        getAllFunds().filter { it.category == category && it.folderId == 0L && it.year == year && it.month == month }

    fun getFundsInFolder(folderId: Long): List<BudgetFund> =
        getAllFunds().filter { it.folderId == folderId }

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
                    isAddition = o.optBoolean("isAddition", false),
                    dateText = o.optString("dateText", ""),
                    recordedAt = o.optString("recordedAt", ""),
                    editHistory = o.optString("editHistory", "")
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
                put("isAddition", e.isAddition)
                put("dateText", e.dateText)
                put("recordedAt", e.recordedAt)
                put("editHistory", e.editHistory)
            })
        }
        prefs.edit().putString("expenses_json", arr.toString()).apply()
    }

    fun getExpensesForFund(fundId: Long): List<BudgetExpense> =
        getAllExpenses().filter { it.fundId == fundId }

    fun upsertExpense(expense: BudgetExpense) {
        val all = getAllExpenses()
        val idx = all.indexOfFirst { it.id == expense.id }
        val item = if (expense.recordedAt.isBlank()) expense.copy(recordedAt = getCurrentSystemTimestamp()) else expense
        if (idx >= 0) all[idx] = item else all.add(item)
        saveAllExpenses(all)
    }

    fun deleteExpense(expenseId: Long) {
        saveAllExpenses(getAllExpenses().filterNot { it.id == expenseId })
    }

    
    // --- المشتريات ---
    fun getAllShoppingLists(): MutableList<ShoppingList> {
        val arr = JSONArray(prefs.getString("shopping_lists_json", "[]") ?: "[]")
        val list = mutableListOf<ShoppingList>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                ShoppingList(
                    id = o.getLong("id"),
                    year = o.getInt("year"),
                    month = o.getInt("month"),
                    title = o.optString("title", ""),
                    dateText = o.optString("dateText", "")
                )
            )
        }
        return list
    }

    private fun saveAllShoppingLists(list: List<ShoppingList>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("year", s.year)
                put("month", s.month)
                put("title", s.title)
                put("dateText", s.dateText)
            })
        }
        prefs.edit().putString("shopping_lists_json", arr.toString()).apply()
    }

    fun getShoppingListsForMonth(year: Int, month: Int): List<ShoppingList> =
        getAllShoppingLists().filter { it.year == year && it.month == month }

    fun addOrUpdateShoppingList(item: ShoppingList) {
        val all = getAllShoppingLists()
        val idx = all.indexOfFirst { it.id == item.id }
        if (idx >= 0) all[idx] = item else all.add(item)
        saveAllShoppingLists(all)
    }

    fun deleteShoppingList(listId: Long) {
        saveAllShoppingLists(getAllShoppingLists().filterNot { it.id == listId })
        saveAllShoppingItems(getAllShoppingItems().filterNot { it.listId == listId })
    }

    fun getAllShoppingItems(): MutableList<ShoppingItem> {
        val arr = JSONArray(prefs.getString("shopping_items_json", "[]") ?: "[]")
        val list = mutableListOf<ShoppingItem>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                ShoppingItem(
                    id = o.getLong("id"),
                    listId = o.getLong("listId"),
                    name = o.optString("name", ""),
                    amount = o.optDouble("amount", 0.0),
                    isPurchased = o.optBoolean("isPurchased", false),
                    dateText = o.optString("dateText", ""),
                    recordedAt = o.optString("recordedAt", ""),
                    editHistory = o.optString("editHistory", "")
                )
            )
        }
        return list
    }

    private fun saveAllShoppingItems(list: List<ShoppingItem>) {
        val arr = JSONArray()
        list.forEach { it ->
            arr.put(JSONObject().apply {
                put("id", it.id)
                put("listId", it.listId)
                put("name", it.name)
                put("amount", it.amount)
                put("isPurchased", it.isPurchased)
                put("dateText", it.dateText)
                put("recordedAt", it.recordedAt)
                put("editHistory", it.editHistory)
            })
        }
        prefs.edit().putString("shopping_items_json", arr.toString()).apply()
    }

    fun getItemsForShoppingList(listId: Long): List<ShoppingItem> =
        getAllShoppingItems().filter { it.listId == listId }

    fun upsertShoppingItem(item: ShoppingItem) {
        val all = getAllShoppingItems()
        val idx = all.indexOfFirst { it.id == item.id }
        val saved = if (item.recordedAt.isBlank()) item.copy(recordedAt = getCurrentSystemTimestamp()) else item
        if (idx >= 0) all[idx] = saved else all.add(saved)
        saveAllShoppingItems(all)
    }

    fun deleteShoppingItem(itemId: Long) {
        saveAllShoppingItems(getAllShoppingItems().filterNot { it.id == itemId })
    }

    // --- 3. المصروفات التراكمية ---
    fun getAllExpenseGroups(): MutableList<ExpenseGroup> {
        val arr = JSONArray(prefs.getString("exp_groups_json", "[]") ?: "[]")
        val list = mutableListOf<ExpenseGroup>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                ExpenseGroup(
                    id = o.getLong("id"),
                    year = o.getInt("year"),
                    month = o.getInt("month"),
                    title = o.optString("title", ""),
                    dateText = o.optString("dateText", "")
                )
            )
        }
        return list
    }

    private fun saveAllExpenseGroups(list: List<ExpenseGroup>) {
        val arr = JSONArray()
        list.forEach { g ->
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("year", g.year)
                put("month", g.month)
                put("title", g.title)
                put("dateText", g.dateText)
            })
        }
        prefs.edit().putString("exp_groups_json", arr.toString()).apply()
    }

    fun getExpenseGroupsForMonth(year: Int, month: Int): List<ExpenseGroup> =
        getAllExpenseGroups().filter { it.year == year && it.month == month }

    fun addExpenseGroup(group: ExpenseGroup) {
        val all = getAllExpenseGroups()
        all.add(group)
        saveAllExpenseGroups(all)
    }

    fun addOrUpdateExpenseGroup(group: ExpenseGroup) {
        val all = getAllExpenseGroups()
        val idx = all.indexOfFirst { it.id == group.id }
        if (idx >= 0) all[idx] = group else all.add(group)
        saveAllExpenseGroups(all)
    }

    fun updateExpenseGroup(group: ExpenseGroup) = addOrUpdateExpenseGroup(group)

    fun deleteExpenseGroup(groupId: Long) {
        saveAllExpenseGroups(getAllExpenseGroups().filterNot { it.id == groupId })
        saveAllExpenseEntries(getAllExpenseEntries().filterNot { it.groupId == groupId })
    }

    fun getAllExpenseEntries(): MutableList<ExpenseEntry> {
        val arr = JSONArray(prefs.getString("exp_entries_json", "[]") ?: "[]")
        val list = mutableListOf<ExpenseEntry>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                ExpenseEntry(
                    id = o.getLong("id"),
                    groupId = o.getLong("groupId"),
                    title = o.optString("title", ""),
                    amount = o.optDouble("amount", 0.0),
                    dateText = o.optString("dateText", ""),
                    recordedAt = o.optString("recordedAt", ""),
                    editHistory = o.optString("editHistory", "")
                )
            )
        }
        return list
    }

    private fun saveAllExpenseEntries(list: List<ExpenseEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("groupId", e.groupId)
                put("title", e.title)
                put("amount", e.amount)
                put("dateText", e.dateText)
                put("recordedAt", e.recordedAt)
                put("editHistory", e.editHistory)
            })
        }
        prefs.edit().putString("exp_entries_json", arr.toString()).apply()
    }

    fun getEntriesForGroup(groupId: Long): List<ExpenseEntry> =
        getAllExpenseEntries().filter { it.groupId == groupId }

    fun upsertExpenseEntry(entry: ExpenseEntry) {
        val all = getAllExpenseEntries()
        val idx = all.indexOfFirst { it.id == entry.id }
        val item = if (entry.recordedAt.isBlank()) entry.copy(recordedAt = getCurrentSystemTimestamp()) else entry
        if (idx >= 0) all[idx] = item else all.add(item)
        saveAllExpenseEntries(all)
    }

    fun deleteExpenseEntry(entryId: Long) {
        saveAllExpenseEntries(getAllExpenseEntries().filterNot { it.id == entryId })
    }

    // --- 4. الديون والالتزامات ---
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
                    note = o.optString("note", ""),
                    editHistory = o.optString("editHistory", "")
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
                put("editHistory", d.editHistory)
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

    // --- النسخ الاحتياطي والاستعادة ---
    fun exportFullBackupJson(): String {
        val root = JSONObject()
        root.put("app", "Mg Reg")
        root.put("version", "0.11.0")
        root.put("developer", "MagedAlfaqih")
        root.put("exportedAt", getCurrentSystemTimestamp())
        root.put("transactions", JSONArray(prefs.getString("transactions_json", "[]")))
        root.put("folders", JSONArray(prefs.getString("folders_json", "[]")))
        root.put("funds", JSONArray(prefs.getString("funds_json", "[]")))
        root.put("expenses", JSONArray(prefs.getString("expenses_json", "[]")))
        root.put("shopping_lists", JSONArray(prefs.getString("shopping_lists_json", "[]")))
        root.put("shopping_items", JSONArray(prefs.getString("shopping_items_json", "[]")))
        root.put("exp_groups", JSONArray(prefs.getString("exp_groups_json", "[]")))
        root.put("exp_entries", JSONArray(prefs.getString("exp_entries_json", "[]")))
        root.put("debts", JSONArray(prefs.getString("debts_json", "[]")))
        return root.toString(2)
    }

    fun importFullBackupJson(jsonString: String): Boolean {
        return try {
            val root = JSONObject(jsonString)
            prefs.edit()
                .putString("transactions_json", root.optJSONArray("transactions")?.toString() ?: "[]")
                .putString("folders_json", root.optJSONArray("folders")?.toString() ?: "[]")
                .putString("funds_json", root.optJSONArray("funds")?.toString() ?: "[]")
                .putString("expenses_json", root.optJSONArray("expenses")?.toString() ?: "[]")
                .putString("shopping_lists_json", root.optJSONArray("shopping_lists")?.toString() ?: "[]")
                .putString("shopping_items_json", root.optJSONArray("shopping_items")?.toString() ?: "[]")
                .putString("exp_groups_json", root.optJSONArray("exp_groups")?.toString() ?: "[]")
                .putString("exp_entries_json", root.optJSONArray("exp_entries")?.toString() ?: "[]")
                .putString("debts_json", root.optJSONArray("debts")?.toString() ?: "[]")
                .apply()
            true
        } catch (e: Exception) {
            false
        }
    }
}
