package com.mg.reg.ui

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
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
import com.mg.reg.utils.TaskReminderScheduler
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
                if (currentMonth == 1) {
                    currentMonth = 12
                    currentYear--
                } else {
                    currentMonth--
                }
                clampDayAndRefresh()
            }
        }

        view.findViewById<Button>(R.id.btnNextMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 12) {
                    currentMonth = 1
                    currentYear++
                } else {
                    currentMonth++
                }
                clampDayAndRefresh()
            }
        }

        view.findViewById<Button>(R.id.btnAddRow).apply {
            text = "+ مهمة جديدة"
            setOnClickListener {
                val existing = repo.getTransactionsForDay(currentYear, currentMonth, selectedDay)
                val nextRowIndex = (existing.maxOfOrNull { it.rowIndex } ?: 0) + 1
                openTaskDialog(rowIndex = nextRowIndex, existing = null)
            }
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
        val isLight = repo.getThemeMode() == 1 ||
            (repo.getThemeMode() == 0 &&
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_NO)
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
        val showTimeCol = dayItems.any { !it.isAllDay || it.startTime.isNotBlank() || it.endTime.isNotBlank() }
        val showAmountCol = dayItems.any { it.amount != 0.0 }
        val showFromCol = dayItems.any { it.fromParty.isNotBlank() }
        val showToCol = dayItems.any { it.toParty.isNotBlank() }

        val headers = mutableListOf("م", "المهمة")
        if (showTimeCol) headers.add("الوقت")
        if (showAmountCol) headers.add("المبلغ")
        if (showFromCol) headers.add("من")
        if (showToCol) headers.add("إلى")
        headers.add("التاريخ")
        headers.add("التنبيهات")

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
                    openTaskDialog(tx.rowIndex, if (tx.id == 0L) null else tx)
                }
                setOnLongClickListener {
                    if (tx.id != 0L) {
                        openRenameTaskDialog(tx)
                    }
                    true
                }
            }

            val displayTitle = if (tx.id == 0L && tx.amount == 0.0 && tx.opType.isBlank()) {
                "اضغط لإضافة مهمة"
            } else {
                tx.opType.ifBlank { String.format(Locale.US, "%d", tx.rowIndex) }
            }

            val timeLabel = when {
                tx.isAllDay && tx.startTime.isBlank() -> "طوال اليوم"
                tx.endTime.isNotBlank() -> "${tx.startTime} - ${tx.endTime}"
                else -> tx.startTime
            }

            val remindersSummary = if (tx.id == 0L) "" else formatRemindersSummary(tx.reminderOffsetsMinutes)

            row.addView(makeCell(String.format(Locale.US, "%d", tx.rowIndex)))
            row.addView(makeCell(displayTitle))
            if (showTimeCol) row.addView(makeCell(timeLabel))
            if (showAmountCol) row.addView(makeCell(if (tx.amount == 0.0) "" else repo.formatNumber(tx.amount)))
            if (showFromCol) row.addView(makeCell(tx.fromParty))
            if (showToCol) row.addView(makeCell(tx.toParty))
            row.addView(makeCell(tx.operationDate))
            row.addView(makeCell(remindersSummary))
            dailyTable.addView(row)
        }
    }

    private fun formatRemindersSummary(offsetsCsv: String): String {
        val offsets = TaskReminderScheduler.parseOffsets(offsetsCsv)
        return offsets.joinToString("، ") { m ->
            when {
                m == 1440 -> "قبل بيوم"
                m >= 60 && m % 60 == 0 -> "قبل ${m / 60}س"
                m > 0 -> "قبل ${m}د"
                else -> "في الموعد"
            }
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

    private fun openRenameTaskDialog(tx: Transaction) {
        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم المهمة الجديد"
            setText(tx.opType)
            setSelection(tx.opType.length)
        }

        AlertDialog.Builder(requireContext())
            .setTitle("تعديل اسم المهمة")
            .setView(etTitle)
            .setPositiveButton("حفظ") { _, _ ->
                val newTitle = etTitle.text.toString().trim()
                if (newTitle.isNotEmpty() && newTitle != tx.opType) {
                    val nowStamp = repo.getCurrentSystemTimestamp()
                    val logLine = "• تعديل الاسم ($nowStamp): [${tx.opType}] ← [$newTitle]"
                    val updatedHistory = if (tx.editHistory.isBlank()) logLine else "${tx.editHistory}\n$logLine"
                    val updated = tx.copy(opType = newTitle, editHistory = updatedHistory)
                    repo.upsertTransaction(updated)
                    TaskReminderScheduler.scheduleForTask(requireContext(), updated)
                    renderDayTable()
                    Toast.makeText(requireContext(), "تم تعديل اسم المهمة", Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton("تعديل كامل") { _, _ ->
                openTaskDialog(tx.rowIndex, tx)
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                }
                show()
            }
    }

    private fun openTaskDialog(rowIndex: Int, existing: Transaction?) {
        var targetYear = existing?.year ?: currentYear
        var targetMonth = existing?.month ?: currentMonth
        var targetDay = existing?.day ?: selectedDay

        val defaultDate = repo.formatDateDMY(targetYear, targetMonth, targetDay)

        val dialogView = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }

        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "عنوان المهمة (اختياري - يرقّم تلقائياً)"
            setText(existing?.opType ?: "")
        }

        val cbAllDay = CheckBox(requireContext()).apply {
            text = "دخول اليوم / طوال اليوم (بدون وقت محدد)"
            setTextColor(Color.WHITE)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            isChecked = existing?.isAllDay ?: true
        }

        val timeRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 6, 0, 6)
        }

        val btnStartTime = Button(requireContext()).apply {
            text = existing?.startTime?.ifBlank { "من (اختياري)" } ?: "من (اختياري)"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 6
            }
        }

        val btnEndTime = Button(requireContext()).apply {
            text = existing?.endTime?.ifBlank { "إلى (اختياري)" } ?: "إلى (اختياري)"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 6
            }
        }

        var selectedStartTime = existing?.startTime ?: ""
        var selectedEndTime = existing?.endTime ?: ""

        fun pickTime(initial: String, onPicked: (String) -> Unit) {
            val parts = initial.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 9
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            TimePickerDialog(requireContext(), { _, hourOfDay, minute ->
                onPicked(String.format(Locale.US, "%02d:%02d", hourOfDay, minute))
            }, h, m, true).show()
        }

        btnStartTime.setOnClickListener {
            cbAllDay.isChecked = false
            pickTime(selectedStartTime) { picked ->
                selectedStartTime = picked
                btnStartTime.text = "من: $picked"
            }
        }

        btnEndTime.setOnClickListener {
            cbAllDay.isChecked = false
            pickTime(selectedEndTime) { picked ->
                selectedEndTime = picked
                btnEndTime.text = "إلى: $picked"
            }
        }

        timeRow.addView(btnStartTime)
        timeRow.addView(btnEndTime)

        val etAmount = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "المبلغ (اختياري)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null && existing.amount != 0.0) repo.formatNumber(existing.amount) else "")
        }

        val btnDatePicker = Button(requireContext()).apply {
            text = "التاريخ: ${existing?.operationDate?.ifBlank { defaultDate } ?: defaultDate}"
            setOnClickListener {
                DatePickerDialog(requireContext(), { _, y, m, d ->
                    targetYear = y
                    targetMonth = m + 1
                    targetDay = d
                    text = "التاريخ: ${repo.formatDateDMY(targetYear, targetMonth, targetDay)}"
                }, targetYear, targetMonth - 1, targetDay).show()
            }
        }

        // التذكيرات المتعددة (افتراضي: قبل بيوم 1440 دقيقة)
        val reminderOffsets = TaskReminderScheduler.parseOffsets(
            existing?.reminderOffsetsMinutes ?: "1440"
        ).toMutableList()

        val tvReminders = TextView(requireContext()).apply {
            setTextColor(Color.parseColor("#93C5FD"))
            textSize = 13f
            setPadding(0, 8, 0, 4)
            text = "التنبيهات: ${formatRemindersSummary(reminderOffsets.joinToString(","))}"
        }

        val btnAddReminder = Button(requireContext()).apply {
            text = "+ إضافة تذكير مخصص"
            setOnClickListener {
                val labels = arrayOf(
                    "قبل الموعد بيوم (1440 د)",
                    "قبل 3 ساعات (180 د)",
                    "قبل ساعة (60 د)",
                    "قبل 15 دقيقة (15 د)",
                    "في وقت المهمة (0 د)"
                )
                val values = intArrayOf(1440, 180, 60, 15, 0)
                AlertDialog.Builder(requireContext())
                    .setTitle("اختر وقت التذكير")
                    .setItems(labels) { _, which ->
                        val v = values[which]
                        if (!reminderOffsets.contains(v)) {
                            reminderOffsets.add(v)
                            tvReminders.text = "التنبيهات: ${formatRemindersSummary(reminderOffsets.joinToString(","))}"
                        }
                    }
                    .setNegativeButton("إلغاء", null)
                    .show()
            }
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

        dialogView.addView(etTitle)
        dialogView.addView(cbAllDay)
        dialogView.addView(timeRow)
        dialogView.addView(etAmount)
        dialogView.addView(btnDatePicker)
        dialogView.addView(tvReminders)
        val cbSystemAlarm = CheckBox(requireContext()).apply {
            text = "ضبط منبه حقيقي في تطبيق الساعة (اختياري)"
            isChecked = false
            setTextColor(Color.WHITE)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
        }
        dialogView.addView(btnAddReminder)
        dialogView.addView(cbSystemAlarm)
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
            .setTitle(String.format(Locale.US, "مهمة رقم %d — %s", rowIndex, defaultDate))
            .setView(dialogView)
            .setPositiveButton("حفظ") { _, _ ->
                val rawTitle = etTitle.text.toString().trim()
                val newTitle = if (rawTitle.isBlank()) String.format(Locale.US, "%d", rowIndex) else rawTitle
                val amountVal = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                val nowStamp = repo.getCurrentSystemTimestamp()
                val finalDate = repo.formatDateDMY(targetYear, targetMonth, targetDay)

                val allDay = cbAllDay.isChecked || (selectedStartTime.isBlank() && selectedEndTime.isBlank())
                val offsetsCsv = reminderOffsets.distinct().joinToString(",").ifBlank { "1440" }

                val updatedHistory = if (existing != null) {
                    val logLine = "• تعديل ($nowStamp): [${existing.opType}: ${repo.formatNumber(existing.amount)}] ← [$newTitle: ${repo.formatNumber(amountVal)}]"
                    if (existing.editHistory.isBlank()) logLine else "${existing.editHistory}\n$logLine"
                } else {
                    ""
                }

                val tx = Transaction(
                    id = existing?.id ?: System.currentTimeMillis(),
                    year = targetYear,
                    month = targetMonth,
                    day = targetDay,
                    rowIndex = rowIndex,
                    opType = newTitle,
                    fromParty = etFrom.text.toString().trim(),
                    toParty = etTo.text.toString().trim(),
                    amount = amountVal,
                    operationDate = finalDate,
                    recordedAt = existing?.recordedAt ?: nowStamp,
                    editHistory = updatedHistory,
                    isAllDay = allDay,
                    startTime = if (allDay) "" else selectedStartTime,
                    endTime = if (allDay) "" else selectedEndTime,
                    reminderOffsetsMinutes = offsetsCsv
                )
                repo.upsertTransaction(tx)
                TaskReminderScheduler.scheduleForTask(requireContext(), tx)
                if (cbSystemAlarm.isChecked) {
                    val launched = TaskReminderScheduler.launchSystemAlarm(requireContext(), tx)
                    if (!launched) {
                        Toast.makeText(
                            requireContext(),
                            "تعذر فتح تطبيق المنبه على هذا الجهاز",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                currentYear = targetYear
                currentMonth = targetMonth
                selectedDay = targetDay
                refreshAll()
                Toast.makeText(requireContext(), "تم حفظ المهمة وجدولة التنبيهات", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)

        if (existing != null) {
            builder.setNeutralButton("حذف") { _, _ ->
                AlertDialog.Builder(requireContext())
                    .setTitle("تأكيد الحذف")
                    .setMessage("هل تريد حذف المهمة (${existing.opType})؟")
                    .setPositiveButton("حذف") { _, _ ->
                        TaskReminderScheduler.cancelForTask(requireContext(), existing.id)
                        repo.deleteTransaction(existing.id)
                        renderDayTable()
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
