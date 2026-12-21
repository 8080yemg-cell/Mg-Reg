package com.mg.reg.ui

import android.app.AlertDialog
import android.content.res.ColorStateList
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
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.DebtRecord
import com.mg.reg.utils.ExportHelper
import java.util.Locale

class DebtsFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository
    private lateinit var rootLayout: LinearLayout
    private lateinit var tvSummary: TextView
    private lateinit var personsContainer: LinearLayout
    private lateinit var detailContainer: LinearLayout
    private lateinit var tvDetailTitle: TextView
    private lateinit var detailTable: TableLayout
    private lateinit var btnBackToPersons: Button
    private lateinit var btnExportPersonExcel: Button
    private lateinit var btnExportPersonPdf: Button

    private var selectedPerson: String? = null

    override fun handleHierarchicalBack(): Boolean {
        return if (selectedPerson != null) {
            selectedPerson = null
            refresh()
            true
        } else {
            false
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        repo = LedgerRepository(requireContext())
        val accent = Color.parseColor(repo.getAccentColorHex())
        val cardColor = Color.parseColor(repo.getCardColorHex())

        rootLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 24)
        }

        val topButtons = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val btnAddDebt = Button(requireContext()).apply {
            text = "+ إضافة دين جديد"
            setBackgroundColor(accent)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 6
            }
            setOnClickListener { openAddDebtDialog() }
        }

        topButtons.addView(btnAddDebt)
        rootLayout.addView(topButtons)

        tvSummary = TextView(requireContext()).apply {
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(8, 14, 8, 12)
        }
        rootLayout.addView(tvSummary)

        personsContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
        }
        rootLayout.addView(personsContainer)

        detailContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        tvDetailTitle = TextView(requireContext()).apply {
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(4, 8, 4, 10)
        }
        detailContainer.addView(tvDetailTitle)

        val detailActions = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 10)
        }

        btnBackToPersons = Button(requireContext()).apply {
            text = "← قائمة الأشخاص"
            setBackgroundColor(Color.parseColor("#334155"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 6
            }
            setOnClickListener {
                selectedPerson = null
                refresh()
            }
        }

        btnExportPersonExcel = Button(requireContext()).apply {
            text = "Excel"
            setBackgroundColor(cardColor)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 6
            }
            setOnClickListener { exportSelectedPersonExcel() }
        }

        btnExportPersonPdf = Button(requireContext()).apply {
            text = "PDF"
            setBackgroundColor(accent)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { exportSelectedPersonPdf() }
        }

        detailActions.addView(btnBackToPersons)
        detailActions.addView(btnExportPersonExcel)
        detailActions.addView(btnExportPersonPdf)
        detailContainer.addView(detailActions)

        detailTable = TableLayout(requireContext()).apply {
            isStretchAllColumns = true
        }
        detailContainer.addView(detailTable)

        rootLayout.addView(detailContainer)

        refresh()
        return rootLayout
    }

    private fun refresh() {
        val all = repo.getAllDebts()
        val lentRem = all.filter { it.category == "LENT" }.sumOf { it.remainingAmount }
        val owedRem = all.filter { it.category == "OWED" }.sumOf { it.remainingAmount }
        val fg = resolveForegroundColor()

        tvSummary.setTextColor(fg)
        tvDetailTitle.setTextColor(fg)
        tvSummary.text =
            "إجمالي لنا: ${repo.formatNumber(lentRem)}  |  إجمالي علينا: ${repo.formatNumber(owedRem)}"

        val person = selectedPerson
        if (person == null) {
            detailContainer.visibility = View.GONE
            personsContainer.visibility = View.VISIBLE
            renderPersonsList(all)
        } else {
            personsContainer.visibility = View.GONE
            detailContainer.visibility = View.VISIBLE
            renderPersonDetails(person, all.filter { it.personName == person })
        }
    }

    private fun renderPersonsList(all: List<DebtRecord>) {
        personsContainer.removeAllViews()
        val grouped = all.groupBy { it.personName.trim().ifBlank { "بدون اسم" } }
        val cardColor = Color.parseColor(repo.getCardColorHex())

        if (grouped.isEmpty()) {
            personsContainer.addView(TextView(requireContext()).apply {
                text = "لا توجد سجلات ديون بعد."
                setTextColor(resolveForegroundColor())
                setPadding(8, 16, 8, 16)
            })
            return
        }

        grouped.forEach { (person, records) ->
            val orig = records.sumOf { it.originalAmount }
            val paid = records.sumOf { it.paidAmount }
            val rem = records.sumOf { it.remainingAmount }

            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(cardColor)
                setPadding(18, 14, 18, 14)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 10 }
                layoutParams = lp
                setOnClickListener {
                    selectedPerson = person
                    refresh()
                }
            }

            card.addView(TextView(requireContext()).apply {
                text = person
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
            })

            card.addView(TextView(requireContext()).apply {
                text =
                    "الأصلي: ${repo.formatNumber(orig)} | المسدد: ${repo.formatNumber(paid)} | المتبقي: ${repo.formatNumber(rem)}"
                textSize = 13f
                setTextColor(Color.parseColor("#E2E8F0"))
                setPadding(0, 4, 0, 0)
            })

            personsContainer.addView(card)
        }
    }

    private fun renderPersonDetails(person: String, records: List<DebtRecord>) {
        tvDetailTitle.text = "كشف حساب: $person"
        detailTable.removeAllViews()

        val accent = Color.parseColor(repo.getAccentColorHex())
        val headers = listOf("الفئة", "الأصلي", "المسدد", "المتبقي", "التاريخ", "إجراء")

        val headerRow = TableRow(requireContext()).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(accent)
        }
        headers.forEach { h -> headerRow.addView(makeCell(h, isHeader = true)) }
        detailTable.addView(headerRow)

        records.forEachIndexed { idx, rec ->
            val row = TableRow(requireContext()).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setBackgroundColor(
                    if (idx % 2 == 0) Color.parseColor("#0F172A") else Color.parseColor("#162436")
                )
            }
            val catLabel = if (rec.category == "LENT") "لنا" else "علينا"
            row.addView(makeCell(catLabel))
            row.addView(makeCell(repo.formatNumber(rec.originalAmount)))
            row.addView(makeCell(repo.formatNumber(rec.paidAmount)))
            row.addView(makeCell(repo.formatNumber(rec.remainingAmount)))
            row.addView(makeCell(rec.dateText))

            val btnPay = Button(requireContext()).apply {
                text = "تسديد"
                textSize = 12f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#1E8E6E"))
                setOnClickListener { openPayInstallmentDialog(rec) }
            }
            row.addView(btnPay)
            detailTable.addView(row)

            val historyText = buildString {
                if (rec.note.isNotBlank()) append("ملاحظة: ${rec.note}")
                if (rec.editHistory.isNotBlank()) {
                    if (isNotEmpty()) append("\n")
                    append(rec.editHistory)
                }
            }
            if (historyText.isNotBlank()) {
                val noteRow = TableRow(requireContext()).apply {
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    setBackgroundColor(Color.parseColor("#1E293B"))
                }
                val noteTv = TextView(requireContext()).apply {
                    text = historyText
                    textSize = 12f
                    setTextColor(Color.parseColor("#CBD5E1"))
                    setPadding(14, 10, 14, 12)
                }
                val lp = TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT).apply {
                    span = headers.size
                }
                noteRow.addView(noteTv, lp)
                detailTable.addView(noteRow)
            }
        }
    }

    private fun openAddDebtDialog() {
        val ctx = requireContext()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 8)
        }

        val etPerson = EditText(ctx).apply {
            hint = "اسم الشخص"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        val etAmount = EditText(ctx).apply {
            hint = "المبلغ الأصلي"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        val etNote = EditText(ctx).apply {
            hint = "ملاحظة (اختياري)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        val rgCat = RadioGroup(ctx).apply {
            orientation = RadioGroup.HORIZONTAL
        }
        val rbLent = RadioButton(ctx).apply {
            id = View.generateViewId()
            text = "لنا"
            isChecked = true
            setTextColor(Color.WHITE)
            buttonTintList = ColorStateList.valueOf(Color.WHITE)
        }
        val rbOwed = RadioButton(ctx).apply {
            id = View.generateViewId()
            text = "علينا"
            setTextColor(Color.WHITE)
            buttonTintList = ColorStateList.valueOf(Color.WHITE)
        }
        rgCat.addView(rbLent)
        rgCat.addView(rbOwed)

        layout.addView(etPerson)
        layout.addView(etAmount)
        layout.addView(etNote)
        layout.addView(rgCat)

        AlertDialog.Builder(ctx)
            .setTitle("إضافة دين جديد")
            .setView(layout)
            .setPositiveButton("حفظ") { _, _ ->
                val person = etPerson.text.toString().trim()
                val amount = etAmount.text.toString().toDoubleOrNull() ?: 0.0
                if (person.isEmpty() || amount <= 0.0) {
                    Toast.makeText(ctx, "أدخل اسم الشخص ومبلغاً صحيحاً", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val note = etNote.text.toString().trim()
                val category = if (rbOwed.isChecked) "OWED" else "LENT"
                val stamp = repo.getCurrentSystemTimestamp()
                val initialHistory = if (note.isNotEmpty()) "• إنشاء الدين ($stamp) — ملاحظة: $note" else "• إنشاء الدين ($stamp)"

                val newRecord = DebtRecord(
                    id = System.currentTimeMillis(),
                    personName = person,
                    category = category,
                    originalAmount = amount,
                    paidAmount = 0.0,
                    dateText = repo.getTodayFormatted(),
                    note = note,
                    editHistory = initialHistory
                )
                val updated = repo.getAllDebts().toMutableList().apply { add(newRecord) }
                repo.saveDebtsList(updated)
                refresh()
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

    private fun openPayInstallmentDialog(record: DebtRecord) {
        val ctx = requireContext()
        val etPaymentAmount = EditText(ctx).apply {
            hint = "مبلغ الدفعة (المتبقي: ${repo.formatNumber(record.remainingAmount)})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        val etPaymentNote = EditText(ctx).apply {
            hint = "ملاحظة عند السداد (اختياري)"
            inputType = InputType.TYPE_CLASS_TEXT
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }

        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 8)
            addView(etPaymentAmount)
            addView(etPaymentNote)
        }

        AlertDialog.Builder(ctx)
            .setTitle("تسديد دفعة — ${record.personName}")
            .setView(layout)
            .setPositiveButton("تأكيد السداد") { _, _ ->
                val amount = etPaymentAmount.text.toString().toDoubleOrNull() ?: 0.0
                if (amount <= 0.0) {
                    Toast.makeText(ctx, "أدخل مبلغاً صحيحاً", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val noteText = etPaymentNote.text.toString().trim()
                val stamp = repo.getCurrentSystemTimestamp()
                val notePart = if (noteText.isNotEmpty()) " — ملاحظة: $noteText" else ""
                val paymentLog = "• سداد دفعة (${repo.formatNumber(amount)}) في $stamp$notePart"

                val updatedHistory = if (record.editHistory.isBlank()) {
                    paymentLog
                } else {
                    "${record.editHistory}\n$paymentLog"
                }

                val updatedNote = when {
                    noteText.isEmpty() -> record.note
                    record.note.isBlank() -> noteText
                    else -> "${record.note} | $noteText"
                }

                val updatedRecord = record.copy(
                    paidAmount = record.paidAmount + amount,
                    note = updatedNote,
                    editHistory = updatedHistory
                )

                val list = repo.getAllDebts().map { if (it.id == record.id) updatedRecord else it }
                repo.saveDebtsList(list)
                refresh()
                Toast.makeText(ctx, "تم تسجيل الدفعة وتحديث السجل", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                    etPaymentAmount.requestFocus()
                }
                show()
            }
    }

    private fun exportSelectedPersonExcel() {
        val person = selectedPerson ?: return
        val records = repo.getAllDebts().filter { it.personName == person }
        try {
            val path = ExportHelper.exportDebtPersonXlsx(requireContext(), repo, person, records)
            Toast.makeText(requireContext(), "تم حفظ Excel: $path", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "تعذر حفظ Excel: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun exportSelectedPersonPdf() {
        val person = selectedPerson ?: return
        val records = repo.getAllDebts().filter { it.personName == person }
        try {
            val path = ExportHelper.exportDebtPersonPdf(requireContext(), repo, person, records)
            Toast.makeText(requireContext(), "تم حفظ PDF: $path", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "تعذر حفظ PDF: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun makeCell(text: String, isHeader: Boolean = false): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = if (isHeader) 13f else 12.5f
            if (isHeader) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(8, 10, 8, 10)
        }
    }

    private fun resolveForegroundColor(): Int {
        val isLight = repo.getThemeMode() == 1 ||
            (repo.getThemeMode() == 0 &&
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_NO)
        return if (isLight) Color.parseColor("#0F172A") else Color.WHITE
    }
}
