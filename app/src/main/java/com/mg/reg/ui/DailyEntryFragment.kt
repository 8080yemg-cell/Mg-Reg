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
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.Transaction
import com.mg.reg.utils.ExportHelper
import java.util.Calendar
import java.util.Locale

class DailyEntryFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository
    private lateinit var tvMonthYear: TextView
    private lateinit var tvSelectedDayTitle: TextView
    private lateinit var daysScrollView: HorizontalScrollView
    private lateinit var daysContainer: LinearLayout
    private lateinit var dailyTable: TableLayout

    private var currentYear = 0
    private var currentMonth = 0
    private var selectedDay = 1

    override fun handleHierarchicalBack(): Boolean = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_daily_entry, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        tvMonthYear = view.findViewById(R.id.tvMonthYear)
        tvSelectedDayTitle = view.findViewById(R.id.tvSelectedDayTitle)
        daysScrollView = view.findViewById(R.id.daysScrollView)
        daysContainer = view.findViewById(R.id.daysColumnsContainer)
        dailyTable = view.findViewById(R.id.dailyTable)

        val now = Calendar.getInstance()
        currentYear = now.get(Calendar.YEAR)
        currentMonth = now.get(Calendar.MONTH) + 1
        selectedDay = now.get(Calendar.DAY_OF_MONTH)

        val accent = Color.parseColor(repo.getAccentColorHex())
        view.findViewById<Button>(R.id.btnPrevMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 1) { currentMonth = 12; currentYear-- } else currentMonth--
                clampDayAndRefresh()
            }
        }

        view.findViewById<Button>(R.id.btnNextMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 12) { currentMonth = 1; currentYear++ } else currentMonth++
                clampDayAndRefresh()
            }
        }

        view.findViewById<Button>(R.id.btnAddRow).setOnClickListener {
            val existing = repo.getTransactionsForDay(currentYear, currentMonth, selectedDay)
            val nextRowIndex = (existing.maxOfOrNull { it.rowIndex } ?: 0) + 1
            openTransactionDialog(rowIndex = nextRowIndex, existing = null)
        }

        view.findViewById<Button>(R.id.btnDailyExportExcel).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                try {
                    val dateLabel = repo.formatDateDMY(currentYear, currentMonth, selectedDay)
                    val items = repo.getTransactionsForDay(currentYear, currentMonth, selectedDay)
                    val path = ExportHelper.exportDailyXlsx(requireContext(), repo, dateLabel, items)
                    Toast.makeText(requireContext(), "تم حفظ ملف Excel (.xlsx) في: $path", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "تعذر حفظ Excel: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        view.findViewById<Button>(R.id.btnDailyExportPdf).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                try {
                    val dateLabel = repo.formatDateDMY(currentYear, currentMonth, selectedDay)
                    val items = repo.getTransactionsForDay(currentYear, currentMonth, selectedDay)
                    val path = ExportHelper.exportDailyPdf(requireContext(), repo, dateLabel, items)
                    Toast.makeText(requireContext(), "تم حفظ ملف PDF في: $path", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(requireContext(), "تعذر حفظ PDF: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

        refreshAll()
    }

    private fun clampDayAndRefresh() {
        val maxDay = repo.getDaysInMonth(currentYear, currentMonth)
        if (selectedDay > maxDay) selectedDay = maxDay
        refreshAll()
    }

    private fun refreshAll() {
        val maxDay = repo.getDaysInMonth(currentYear, currentMonth)
        val monthName = repo.getArabicMonthName(currentMonth)
        tvMonthYear.text = String.format(Locale.US, "%s %d (%d يوم)", monthName, currentYear, maxDay)
        val isLight = repo.getThemeMode() == 1 || (repo.getThemeMode() == 0 && (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_NO)
        val fg = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        tvMonthYear.setTextColor(fg)
        tvSelectedDayTitle.setTextColor(fg)
        buildDayColumns(maxDay)
        renderDayTable()
    }

    private fun buildDayColumns(maxDay: Int) {
        daysContainer.removeAllViews()
        val accent = Color.parseColor(repo.getAccentColorHex())
        var selectedBtn: Button? = null

        for (day in 1..maxDay) {
            val btn = Button(requireContext()).apply {
                text = String.format(Locale.US, "%d", day)
                minWidth = 105
                setPadding(12, 6, 12, 6)
                if (day == selectedDay) {
                    setBackgroundColor(accent)
                    setTextColor(Color.WHITE)
                    selectedBtn = this
                } else {
                    setBackgroundColor(Color.parseColor("#1E293B"))
                    setTextColor(Color.WHITE)
                }
                setOnClickListener {
                    selectedDay = day
                    refreshAll()
                }
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = 6 }
            daysContainer.addView(btn, params)
        }

        selectedBtn?.let { target ->
            daysScrollView.post {
                val scrollX = target.left - (daysScrollView.width / 2) + (target.width / 2)
                daysScrollView.smoothScrollTo(scrollX.coerceAtLeast(0), 0)
            }
        }
    }

    private fun renderDayTable() {
        val formattedSelectedDate = repo.formatDateDMY(currentYear, currentMonth, selectedDay)
        tvSelectedDayTitle.text = "اليوم المختار: $formattedSelectedDate"
        dailyTable.removeAllViews()

        val dayItems = repo.getTransactionsForDay(currentYear, currentMonth, selectedDay)
        val showFromCol = dayItems.any { it.fromParty.isNotBlank() }
        val showToCol = dayItems.any { it.toParty.isNotBlank() }

        val headers = mutableListOf("م", "اسم العملية", "المبلغ")
        if (showFromCol) headers.add("من")
        if (showToCol) headers.add("إلى")
        headers.add("تاريخ العملية")
        headers.add("وقت التسجيل")

        val headerRow = TableRow(requireContext()).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor(repo.getAccentColorHex()))
        }
        headers.forEach { title ->
            headerRow.addView(makeCell(title, isHeader = true, textColor = Color.WHITE))
        }
        dailyTable.addView(headerRow)

        val rowsToShow = if (dayItems.isEmpty()) {
            (1..4).map { idx ->
                Transaction(0L, currentYear, currentMonth, selectedDay, idx, "", "", "", 0.0, formattedSelectedDate, "")
            }
        } else {
            dayItems
        }

        rowsToShow.forEach { tx ->
            val row = TableRow(requireContext()).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setBackgroundColor(if (tx.rowIndex % 2 == 0) Color.parseColor("#162436") else Color.parseColor("#0F172A"))
                setOnClickListener {
                    openTransactionDialog(tx.rowIndex, if (tx.id == 0L) null else tx)
                }
                setOnLongClickListener {
                    if (tx.id != 0L) {
                        openTransactionDialog(tx.rowIndex, tx)
                    }
                    true
                }
            }
            val displayTitle = if (tx.id == 0L && tx.amount == 0.0 && tx.opType.isBlank()) {
                "اضغط للإدخال"
            } else {
                tx.opType.ifBlank { String.format(Locale.US, "%d", tx.rowIndex) }
            }
            row.addView(makeCell(String.format(Locale.US, "%d", tx.rowIndex)))
            row.addView(makeCell(displayTitle))
            row.addView(makeCell(if (tx.id == 0L && tx.amount == 0.0) "" else repo.formatNumber(tx.amount)))
            if (showFromCol) row.addView(makeCell(tx.fromParty))
            if (showToCol) row.addView(makeCell(tx.toParty))
            row.addView(makeCell(tx.operationDate))
            row.addView(makeCell(tx.recordedAt))
            dailyTable.addView(row)
        }
    }

    private fun makeCell(text: String, isHeader: Boolean = false, textColor: Int = Color.WHITE): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            setTextColor(textColor)
            textSize = if (isHeader) 14f else 13f
            if (isHeader) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = 125
            setPadding(12, 12, 12, 12)
        }
    }

    private fun openTransactionDialog(rowIndex: Int, existing: Transaction?) {
        val defaultDate = repo.formatDateDMY(currentYear, currentMonth, selectedDay)
        val dialogView = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }

        val etType = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم / نوع العملية (اختياري - يرقّم تلقائياً)"
            setText(existing?.opType ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "المبلغ"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null && existing.amount != 0.0) repo.formatNumber(existing.amount) else "")
        }
        val etOpDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "تاريخ العملية (DD / MM / YYYY)"
            setText(existing?.operationDate?.ifBlank { defaultDate } ?: defaultDate)
        }
        val etFrom = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "من (اختياري)"
            setText(existing?.fromParty ?: "")
        }
        val etTo = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "إلى (اختياري)"
            setText(existing?.toParty ?: "")
        }

        dialogView.addView(etType)
        dialogView.addView(etAmount)
        dialogView.addView(etOpDate)
        dialogView.addView(etFrom)
        dialogView.addView(etTo)

        if (existing != null && existing.editHistory.isNotBlank()) {
            dialogView.addView(TextView(requireContext()).apply {
                text = "سجل التعديلات:\n${existing.editHistory}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 14, 0, 0)
            })
        }

        val builder = AlertDialog.Builder(requireContext())
            .setTitle(String.format(Locale.US, "عملية رقم %d — %s", rowIndex, defaultDate))
            .setView(dialogView)
            .setPositiveButton("حفظ") { _, _ ->
                val rawType = etType.text.toString().trim()
                val newType = if (rawType.isBlank()) String.format(Locale.US, "%d", rowIndex) else rawType
                val amountVal = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                val nowStamp = repo.getCurrentSystemTimestamp()

                val updatedHistory = if (existing != null) {
                    val logLine = "• تعديل ($nowStamp): [${existing.opType}: ${repo.formatNumber(existing.amount)}] ← [$newType: ${repo.formatNumber(amountVal)}]"
                    if (existing.editHistory.isBlank()) logLine else "${existing.editHistory}\n$logLine"
                } else {
                    ""
                }

                val tx = Transaction(
                    id = existing?.id ?: System.currentTimeMillis(),
                    year = currentYear,
                    month = currentMonth,
                    day = selectedDay,
                    rowIndex = rowIndex,
                    opType = newType,
                    fromParty = etFrom.text.toString().trim(),
                    toParty = etTo.text.toString().trim(),
                    amount = amountVal,
                    operationDate = etOpDate.text.toString().trim().ifBlank { defaultDate },
                    recordedAt = existing?.recordedAt ?: nowStamp,
                    editHistory = updatedHistory
                )
                repo.upsertTransaction(tx)
                renderDayTable()
                Toast.makeText(requireContext(), "تم الحفظ", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)

        if (existing != null) {
            builder.setNeutralButton("حذف") { _, _ ->
                repo.deleteTransaction(existing.id)
                renderDayTable()
            }
        }
        builder.create().apply {
            setOnShowListener {
                getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
                getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.WHITE)
            }
            show()
        }
    }
}
