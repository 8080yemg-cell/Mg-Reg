package com.mg.reg.ui

import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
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
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.Transaction
import java.util.Calendar

class DailyEntryFragment : Fragment() {

    private lateinit var repo: LedgerRepository
    private lateinit var tvMonthYear: TextView
    private lateinit var tvSelectedDayTitle: TextView
    private lateinit var daysContainer: LinearLayout
    private lateinit var dailyTable: TableLayout

    private var currentYear = 0
    private var currentMonth = 0
    private var selectedDay = 1

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_daily_entry, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        tvMonthYear = view.findViewById(R.id.tvMonthYear)
        tvSelectedDayTitle = view.findViewById(R.id.tvSelectedDayTitle)
        daysContainer = view.findViewById(R.id.daysColumnsContainer)
        dailyTable = view.findViewById(R.id.dailyTable)

        val now = Calendar.getInstance()
        currentYear = now.get(Calendar.YEAR)
        currentMonth = now.get(Calendar.MONTH) + 1
        selectedDay = now.get(Calendar.DAY_OF_MONTH)

        view.findViewById<Button>(R.id.btnPrevMonth).setOnClickListener {
            if (currentMonth == 1) {
                currentMonth = 12
                currentYear--
            } else {
                currentMonth--
            }
            clampDayAndRefresh()
        }

        view.findViewById<Button>(R.id.btnNextMonth).setOnClickListener {
            if (currentMonth == 12) {
                currentMonth = 1
                currentYear++
            } else {
                currentMonth++
            }
            clampDayAndRefresh()
        }

        view.findViewById<Button>(R.id.btnAddRow).setOnClickListener {
            val existing = repo.getTransactionsForDay(currentYear, currentMonth, selectedDay)
            val nextRowIndex = (existing.maxOfOrNull { it.rowIndex } ?: 0) + 1
            openTransactionDialog(rowIndex = nextRowIndex, existing = null)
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
        tvMonthYear.text = "الشهر: $currentMonth / $currentYear ($maxDay يوم)"
        buildDayColumns(maxDay)
        renderDayTable()
    }

    private fun buildDayColumns(maxDay: Int) {
        daysContainer.removeAllViews()
        for (day in 1..maxDay) {
            val btn = Button(requireContext()).apply {
                text = day.toString()
                minWidth = 110
                setPadding(16, 8, 16, 8)
                if (day == selectedDay) {
                    setBackgroundColor(Color.parseColor("#1E3A8A"))
                    setTextColor(Color.WHITE)
                } else {
                    setBackgroundColor(Color.parseColor("#E2E8F0"))
                    setTextColor(Color.BLACK)
                }
                setOnClickListener {
                    selectedDay = day
                    refreshAll()
                }
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = 8
            }
            daysContainer.addView(btn, params)
        }
    }

    private fun renderDayTable() {
        tvSelectedDayTitle.text = "اليوم المختار: $selectedDay / $currentMonth / $currentYear"
        dailyTable.removeAllViews()

        val headers = listOf(
            "م",
            "نوع العملية",
            "من",
            "إلى",
            "المبلغ",
            "تاريخ العملية",
            "وقت التسجيل الآلي"
        )

        val headerRow = TableRow(requireContext()).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
        }
        headers.forEach { title ->
            headerRow.addView(makeCell(title, isHeader = true, textColor = Color.WHITE))
        }
        dailyTable.addView(headerRow)

        val dayItems = repo.getTransactionsForDay(currentYear, currentMonth, selectedDay)
        val rowsToShow = if (dayItems.isEmpty()) {
            (1..4).map { idx ->
                Transaction(
                    id = 0L,
                    year = currentYear,
                    month = currentMonth,
                    day = selectedDay,
                    rowIndex = idx,
                    opType = "",
                    fromParty = "",
                    toParty = "",
                    amount = 0.0,
                    operationDate = "$selectedDay/$currentMonth/$currentYear",
                    recordedAt = ""
                )
            }
        } else {
            dayItems
        }

        rowsToShow.forEach { tx ->
            val row = TableRow(requireContext()).apply {
                setBackgroundColor(
                    if (tx.rowIndex % 2 == 0) Color.parseColor("#F8FAFC") else Color.WHITE
                )
                setOnClickListener {
                    openTransactionDialog(
                        rowIndex = tx.rowIndex,
                        existing = if (tx.id == 0L) null else tx
                    )
                }
            }

            row.addView(makeCell(tx.rowIndex.toString()))
            row.addView(makeCell(tx.opType.ifBlank { "اضغط للإدخال" }))
            row.addView(makeCell(tx.fromParty))
            row.addView(makeCell(tx.toParty))
            row.addView(
                makeCell(
                    if (tx.id == 0L && tx.amount == 0.0) "" else tx.amount.toString()
                )
            )
            row.addView(makeCell(tx.operationDate))
            row.addView(makeCell(tx.recordedAt))

            dailyTable.addView(row)
        }
    }

    private fun makeCell(
        text: String,
        isHeader: Boolean = false,
        textColor: Int = Color.BLACK
    ): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            this.textColor = textColor
            textSize = if (isHeader) 14f else 13f
            if (isHeader) {
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            gravity = Gravity.CENTER
            minWidth = 150
            setPadding(14, 14, 14, 14)
        }
    }

    private fun openTransactionDialog(rowIndex: Int, existing: Transaction?) {
        val dialogView = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }

        val etType = EditText(requireContext()).apply {
            hint = "نوع العملية"
            setText(existing?.opType ?: "")
        }
        val etFrom = EditText(requireContext()).apply {
            hint = "من"
            setText(existing?.fromParty ?: "")
        }
        val etTo = EditText(requireContext()).apply {
            hint = "إلى"
            setText(existing?.toParty ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            hint = "المبلغ (مثال: -150 أو 500)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_SIGNED or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null) existing.amount.toString() else "")
        }
        val etOpDate = EditText(requireContext()).apply {
            hint = "تاريخ العملية (يدوي)"
            setText(existing?.operationDate ?: "$selectedDay/$currentMonth/$currentYear")
        }

        dialogView.addView(etType)
        dialogView.addView(etFrom)
        dialogView.addView(etTo)
        dialogView.addView(etAmount)
        dialogView.addView(etOpDate)

        val builder = AlertDialog.Builder(requireContext())
            .setTitle("صف رقم $rowIndex — يوم $selectedDay/$currentMonth")
            .setView(dialogView)
            .setPositiveButton("حفظ") { _, _ ->
                val amountVal = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                val tx = Transaction(
                    id = existing?.id ?: System.currentTimeMillis(),
                    year = currentYear,
                    month = currentMonth,
                    day = selectedDay,
                    rowIndex = rowIndex,
                    opType = etType.text.toString().trim(),
                    fromParty = etFrom.text.toString().trim(),
                    toParty = etTo.text.toString().trim(),
                    amount = amountVal,
                    operationDate = etOpDate.text.toString().trim(),
                    recordedAt = existing?.recordedAt ?: repo.getCurrentSystemTimestamp()
                )
                repo.upsertTransaction(tx)
                renderDayTable()
                Toast.makeText(requireContext(), "تم حفظ العملية", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)

        if (existing != null) {
            builder.setNeutralButton("حذف") { _, _ ->
                repo.deleteTransaction(existing.id)
                renderDayTable()
            }
        }

        builder.show()
    }
}
