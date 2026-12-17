package com.mg.reg.ui

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.mg.reg.MainActivity
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.ExpenseEntry
import com.mg.reg.models.ExpenseGroup
import com.mg.reg.utils.ExportHelper
import java.util.Calendar
import java.util.Locale

class CumulativeExpensesFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository
    private lateinit var layoutList: LinearLayout
    private lateinit var layoutDetail: LinearLayout
    private lateinit var tvMonthHeader: TextView
    private lateinit var cardsContainer: LinearLayout

    private lateinit var tvDetailTitle: TextView
    private lateinit var tvDetailTotal: TextView
    private lateinit var itemsTable: TableLayout

    private var currentYear = 0
    private var currentMonth = 0
    private var selectedGroup: ExpenseGroup? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_cumulative_expenses, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        val now = Calendar.getInstance()
        currentYear = now.get(Calendar.YEAR)
        currentMonth = now.get(Calendar.MONTH) + 1

        layoutList = view.findViewById(R.id.layoutExpList)
        layoutDetail = view.findViewById(R.id.layoutExpDetail)
        tvMonthHeader = view.findViewById(R.id.tvExpMonthHeader)
        cardsContainer = view.findViewById(R.id.expCardsContainer)

        tvDetailTitle = view.findViewById(R.id.tvExpDetailTitle)
        tvDetailTotal = view.findViewById(R.id.tvExpDetailTotal)
        itemsTable = view.findViewById(R.id.expItemsTable)

        val accent = Color.parseColor(repo.getAccentColorHex())
        view.findViewById<Button>(R.id.btnExpPrevMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 1) { currentMonth = 12; currentYear-- } else currentMonth--
                renderGroupsList()
            }
        }

        view.findViewById<Button>(R.id.btnExpNextMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 12) { currentMonth = 1; currentYear++ } else currentMonth++
                renderGroupsList()
            }
        }

        view.findViewById<Button>(R.id.btnCreateExpGroup).setOnClickListener {
            openCreateGroupDialog()
        }

        view.findViewById<Button>(R.id.btnAddCumulativeItem).setOnClickListener {
            selectedGroup?.let { openContinuousAddOrEditDialog(it, existingEntry = null) }
        }

        view.findViewById<Button>(R.id.btnExpExportExcel).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedGroup?.let { group ->
                    val entries = repo.getEntriesForGroup(group.id)
                    val total = entries.sumOf { it.amount }
                    val path = try { ExportHelper.exportExpenseGroupExcel(requireContext(), repo, group, total, entries) } catch (e: Exception) { Toast.makeText(requireContext(), "تعذر التصدير: ${e.message}", Toast.LENGTH_LONG).show(); return@setOnClickListener }
                    Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        view.findViewById<Button>(R.id.btnExpExportPdf).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedGroup?.let { group ->
                    val entries = repo.getEntriesForGroup(group.id)
                    val total = entries.sumOf { it.amount }
                    val path = try { ExportHelper.exportExpenseGroupPdf(requireContext(), repo, group, total, entries) } catch (e: Exception) { Toast.makeText(requireContext(), "تعذر التصدير: ${e.message}", Toast.LENGTH_LONG).show(); return@setOnClickListener }
                    Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        renderGroupsList()
    }

    override fun handleHierarchicalBack(): Boolean {
        if (selectedGroup != null) {
            selectedGroup = null
            layoutDetail.visibility = View.GONE
            layoutList.visibility = View.VISIBLE
            (activity as? MainActivity)?.setToolbarTitle("المصروفات")
            renderGroupsList()
            return true
        }
        return false
    }

    private fun renderGroupsList() {
        val monthName = repo.getArabicMonthName(currentMonth)
        tvMonthHeader.text = String.format(Locale.US, "المصروفات — %s %d", monthName, currentYear)
        val isLight = repo.getThemeMode() == 1 || (repo.getThemeMode() == 0 && (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_NO)
        tvMonthHeader.setTextColor(if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
        cardsContainer.removeAllViews()

        val groups = repo.getExpenseGroupsForMonth(currentYear, currentMonth)
        if (groups.isEmpty()) {
            cardsContainer.addView(
                TextView(requireContext()).apply {
                    text = "لا توجد بنود مصروفات في شهر $monthName.\nأضف بنداً مثل (احتياجات المنزل الشهرية) وسيبدأ من 0.0 ويتزايد مع كل عملية."
                    gravity = Gravity.CENTER
                    setPadding(20, 48, 20, 20)
                    setTextColor(Color.parseColor("#CBD5E1"))
                }
            )
            return
        }

        groups.forEach { group ->
            val entries = repo.getEntriesForGroup(group.id)
            val total = entries.sumOf { it.amount }

            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#1E293B"))
                setPadding(24, 22, 24, 22)
                setOnClickListener { openGroupDetails(group) }
                setOnLongClickListener {
                    openEditGroupDialog(group)
                    true
                }
            }

            val leftCol = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            leftCol.addView(TextView(requireContext()).apply {
                text = group.title
                textSize = 17f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#FFFFFF"))
            })
            leftCol.addView(TextView(requireContext()).apply {
                text = String.format(Locale.US, "عدد العمليات: %d  |  %s", entries.size, group.dateText)
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
            })

            val totalTv = TextView(requireContext()).apply {
                text = repo.formatNumber(total)
                textSize = 19f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#F87171"))
            }

            card.addView(leftCol)
            card.addView(totalTv)

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
            cardsContainer.addView(card, params)
        }
    }

    private fun openGroupDetails(group: ExpenseGroup) {
        selectedGroup = group
        layoutList.visibility = View.GONE
        layoutDetail.visibility = View.VISIBLE
        (activity as? MainActivity)?.setToolbarTitle(group.title)
        refreshGroupDetails()
    }

    private fun refreshGroupDetails() {
        val group = selectedGroup ?: return
        val entries = repo.getEntriesForGroup(group.id)
        val total = entries.sumOf { it.amount }

        tvDetailTitle.text = group.title
        tvDetailTotal.text = repo.formatNumber(total)

        itemsTable.removeAllViews()
        val headers = listOf("م", "اسم العملية", "المبلغ", "التاريخ", "وقت التسجيل", "حذف")
        val headerRow = TableRow(requireContext()).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor(repo.getAccentColorHex()))
        }
        headers.forEach { h ->
            headerRow.addView(makeCell(h, isHeader = true, color = Color.WHITE))
        }
        itemsTable.addView(headerRow)

        entries.forEachIndexed { idx, entry ->
            val row = TableRow(requireContext()).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setBackgroundColor(if (idx % 2 == 0) Color.parseColor("#162436") else Color.parseColor("#0F172A"))
                setOnLongClickListener {
                    openContinuousAddOrEditDialog(group, existingEntry = entry)
                    true
                }
            }
            row.addView(makeCell(String.format(Locale.US, "%d", idx + 1)))
            row.addView(makeCell(entry.title))
            row.addView(makeCell(repo.formatNumber(entry.amount), color = Color.parseColor("#C94A4A")))
            row.addView(makeCell(entry.dateText))
            row.addView(makeCell(entry.recordedAt))

            val delBtn = TextView(requireContext()).apply {
                text = "✕"
                setTextColor(Color.parseColor("#F87171"))
                gravity = Gravity.CENTER
                setPadding(16, 12, 16, 12)
                setOnClickListener {
                    repo.deleteExpenseEntry(entry.id)
                    refreshGroupDetails()
                }
            }
            row.addView(delBtn)
            itemsTable.addView(row)
        }
    }

    private fun makeCell(text: String, isHeader: Boolean = false, color: Int = Color.WHITE): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            setTextColor(color)
            textSize = if (isHeader) 14f else 13f
            if (isHeader) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = 125
            setPadding(12, 12, 12, 12)
        }
    }

    private fun openCreateGroupDialog() {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم البند (مثال: احتياجات المنزل الشهرية)"
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(repo.getTodayFormatted())
        }
        box.addView(etTitle)
        box.addView(etDate)

        AlertDialog.Builder(requireContext())
            .setTitle("إنشاء بند مصروفات (يبدأ من 0.0)")
            .setView(box)
            .setPositiveButton("إنشاء") { _, _ ->
                val title = etTitle.text.toString().trim()
                if (title.isNotEmpty()) {
                    repo.addExpenseGroup(
                        ExpenseGroup(
                            id = System.currentTimeMillis(),
                            year = currentYear,
                            month = currentMonth,
                            title = title,
                            dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() }
                        )
                    )
                    renderGroupsList()
                }
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.WHITE)
                }
                show()
            }
    }

    private fun openEditGroupDialog(group: ExpenseGroup) {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم البند"
            setText(group.title)
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(group.dateText)
        }
        box.addView(etTitle)
        box.addView(etDate)

        AlertDialog.Builder(requireContext())
            .setTitle("تعديل بند المصروفات")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val newTitle = etTitle.text.toString().trim()
                if (newTitle.isNotEmpty()) {
                    val updated = group.copy(
                        title = newTitle,
                        dateText = etDate.text.toString().trim().ifBlank { group.dateText }
                    )
                    repo.updateExpenseGroup(updated)
                    if (selectedGroup?.id == group.id) {
                        selectedGroup = updated
                        tvDetailTitle.text = updated.title
                        (activity as? MainActivity)?.setToolbarTitle(updated.title)
                    }
                    renderGroupsList()
                }
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                }
                show()
            }
    }

    private fun openContinuousAddOrEditDialog(group: ExpenseGroup, existingEntry: ExpenseEntry?) {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }

        val tvLiveSum = TextView(requireContext()).apply {
            val sum = repo.getEntriesForGroup(group.id).sumOf { it.amount }
            text = "الإجمالي الحالي للبند: ${repo.formatNumber(sum)}"
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#6EE7B7"))
            setPadding(0, 0, 0, 12)
        }

        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم العملية (اختياري - يرقّم تلقائياً)"
            setText(existingEntry?.title ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "المبلغ"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existingEntry != null) repo.formatNumber(existingEntry.amount) else "")
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(existingEntry?.dateText ?: repo.getTodayFormatted())
        }

        box.addView(tvLiveSum)
        box.addView(etTitle)
        box.addView(etAmount)
        box.addView(etDate)

        if (existingEntry != null && existingEntry.editHistory.isNotBlank()) {
            box.addView(TextView(requireContext()).apply {
                text = "سجل التعديلات:\n${existingEntry.editHistory}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 14, 0, 0)
            })
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (existingEntry == null) "إضافة عمليات إلى (${group.title})" else "تعديل العملية")
            .setView(box)
            .setPositiveButton("حفظ وإغلاق", null)
            .setNeutralButton(if (existingEntry == null) "حفظ + عملية أخرى" else "حذف", null)
            .setNegativeButton("إغلاق", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.WHITE)
            fun saveCurrentInput(): Boolean {
                val rawTitle = etTitle.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (amount <= 0.0) {
                    Toast.makeText(requireContext(), "أدخل المبلغ", Toast.LENGTH_SHORT).show()
                    return false
                }
                val currentEntriesCount = repo.getEntriesForGroup(group.id).size
                val title = if (rawTitle.isEmpty()) "${currentEntriesCount + 1}" else rawTitle
                val nowStamp = repo.getCurrentSystemTimestamp()
                val updatedHistory = if (existingEntry != null) {
                    val logLine = "• تعديل ($nowStamp): [${existingEntry.title}: ${repo.formatNumber(existingEntry.amount)}] ← [$title: ${repo.formatNumber(amount)}]"
                    if (existingEntry.editHistory.isBlank()) logLine else "${existingEntry.editHistory}\n$logLine"
                } else {
                    ""
                }

                repo.upsertExpenseEntry(
                    ExpenseEntry(
                        id = existingEntry?.id ?: System.currentTimeMillis(),
                        groupId = group.id,
                        title = title,
                        amount = amount,
                        dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() },
                        recordedAt = existingEntry?.recordedAt ?: nowStamp,
                        editHistory = updatedHistory
                    )
                )
                refreshGroupDetails()
                return true
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (saveCurrentInput()) dialog.dismiss()
            }

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                if (existingEntry == null) {
                    if (saveCurrentInput()) {
                        etTitle.text.clear()
                        etAmount.text.clear()
                        etTitle.requestFocus()
                        val newSum = repo.getEntriesForGroup(group.id).sumOf { it.amount }
                        tvLiveSum.text = "الإجمالي الحالي للبند: ${repo.formatNumber(newSum)}"
                        Toast.makeText(requireContext(), "تمت الإضافة — اكتب العملية التالية", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    repo.deleteExpenseEntry(existingEntry.id)
                    refreshGroupDetails()
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }
}
