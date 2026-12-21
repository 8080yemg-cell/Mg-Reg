package com.mg.reg.ui

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.mg.reg.MainActivity
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.DebtRecord

class DebtsFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository
    private var selectedCategory: String? = null // "LENT" or "BORROWED"

    private lateinit var layoutCategoryTabs: LinearLayout
    private lateinit var layoutRecordsList: LinearLayout
    private lateinit var tvSubtitle: TextView
    private lateinit var tvTotalLabel: TextView
    private lateinit var tvTotalValue: TextView
    private lateinit var boxSummary: LinearLayout
    private lateinit var listContainer: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_debts, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        layoutCategoryTabs = view.findViewById(R.id.layoutDebtCategoryTabs)
        layoutRecordsList = view.findViewById(R.id.layoutDebtRecordsList)
        tvSubtitle = view.findViewById(R.id.tvDebtScreenSubtitle)
        tvTotalLabel = view.findViewById(R.id.tvDebtTotalLabel)
        tvTotalValue = view.findViewById(R.id.tvDebtTotalValue)
        boxSummary = view.findViewById(R.id.boxDebtSummary)
        listContainer = view.findViewById(R.id.debtsListContainer)

        val cardColor = Color.parseColor(repo.getCardColorHex())
        listOf(
            view.findViewById<LinearLayout>(R.id.cardTabLent),
            view.findViewById<LinearLayout>(R.id.cardTabBorrowed)
        ).forEach { card ->
            card.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 48f
                setColor(cardColor)
            }
        }

        view.findViewById<LinearLayout>(R.id.cardTabLent).setOnClickListener {
            selectedCategory = "LENT"
            showRecordsLevel()
        }

        view.findViewById<LinearLayout>(R.id.cardTabBorrowed).setOnClickListener {
            selectedCategory = "BORROWED"
            showRecordsLevel()
        }

        view.findViewById<Button>(R.id.btnAddDebtRecord).setOnClickListener {
            openAddOrEditDebtDialog(existing = null)
        }

        showTabsLevel()
    }

    override fun handleHierarchicalBack(): Boolean {
        if (selectedCategory != null) {
            selectedCategory = null
            showTabsLevel()
            return true
        }
        return false
    }

    private fun showTabsLevel() {
        layoutCategoryTabs.visibility = View.VISIBLE
        layoutRecordsList.visibility = View.GONE
        (activity as? MainActivity)?.setToolbarTitle("الديون")
    }

    private fun showRecordsLevel() {
        val cat = selectedCategory ?: return
        layoutCategoryTabs.visibility = View.GONE
        layoutRecordsList.visibility = View.VISIBLE

        if (cat == "LENT") {
            (activity as? MainActivity)?.setToolbarTitle("ديون (أشخاص قمت بتديينهم)")
            tvSubtitle.text = "ديون (أشخاص قمت بتديينهم)"
            tvTotalLabel.text = "إجمالي المبالغ التي لك عند الناس:"
            boxSummary.setBackgroundColor(Color.parseColor("#1E8E6E"))
        } else {
            (activity as? MainActivity)?.setToolbarTitle("الالتزامات (أشخاص أنا مدين لهم)")
            tvSubtitle.text = "الالتزامات (أشخاص أنا مدين لهم)"
            tvTotalLabel.text = "إجمالي الديون التي عليك:"
            boxSummary.setBackgroundColor(Color.parseColor("#C94A4A"))
        }
        renderList()
    }

    private fun renderList() {
        val cat = selectedCategory ?: return
        listContainer.removeAllViews()
        val records = repo.getDebtsByCategory(cat)
        val totalRemaining = records.sumOf { it.remainingAmount }
        tvTotalValue.text = repo.formatNumber(totalRemaining)

        if (records.isEmpty()) {
            listContainer.addView(
                TextView(requireContext()).apply {
                    text = "لا توجد سجلات حالياً."
                    gravity = Gravity.CENTER
                    setPadding(16, 40, 16, 16)
                    setTextColor(Color.WHITE)
                }
            )
            return
        }

        records.forEach { rec ->
            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#1E293B"))
                setPadding(20, 18, 20, 18)
                setOnLongClickListener {
                    openAddOrEditDebtDialog(existing = rec)
                    true
                }
            }

            val nameTv = TextView(requireContext()).apply {
                text = "الاسم: ${rec.personName}   (${rec.dateText})"
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
            }

            val detailsTv = TextView(requireContext()).apply {
                text = "الأصلي: ${repo.formatNumber(rec.originalAmount)}  |  المسدد: ${repo.formatNumber(rec.paidAmount)}  |  المتبقي: ${repo.formatNumber(rec.remainingAmount)}"
                textSize = 14f
                setPadding(0, 8, 0, 8)
                setTextColor(Color.parseColor("#FFFFFF"))
            }

            val actionsRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val btnPay = Button(requireContext()).apply {
                text = "تسجيل دفعة سداد"
                setBackgroundColor(Color.parseColor("#1E8E6E"))
                setTextColor(Color.WHITE)
                setOnClickListener { openPaymentDialog(rec) }
            }

            val btnEdit = Button(requireContext()).apply {
                text = "تعديل"
                setBackgroundColor(Color.parseColor("#1D4ED8"))
                setTextColor(Color.WHITE)
                setOnClickListener { openAddOrEditDebtDialog(rec) }
            }

            val btnDelete = Button(requireContext()).apply {
                text = "حذف"
                setBackgroundColor(Color.parseColor("#B91C1C"))
                setTextColor(Color.WHITE)
                setOnClickListener {
                    AlertDialog.Builder(requireContext())
                        .setTitle("تأكيد الحذف")
                        .setMessage("هل تريد حذف سجل (${rec.personName})؟")
                        .setPositiveButton("حذف") { _, _ ->
                            repo.deleteDebt(rec.id)
                            renderList()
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

            actionsRow.addView(btnPay)
            actionsRow.addView(btnEdit)
            actionsRow.addView(btnDelete)

            card.addView(nameTv)
            card.addView(detailsTv)
            if (rec.note.isNotBlank()) {
                card.addView(TextView(requireContext()).apply {
                    text = "ملاحظة: ${rec.note}"
                    textSize = 12f
                    setTextColor(Color.WHITE)
                })
            }
            card.addView(actionsRow)

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
            listContainer.addView(card, params)
        }
    }

    private fun openAddOrEditDebtDialog(existing: DebtRecord?) {
        val cat = selectedCategory ?: return
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etName = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم الشخص"
            setText(existing?.personName ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "المبلغ"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null) repo.formatNumber(existing.originalAmount) else "")
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(existing?.dateText ?: repo.getTodayFormatted())
        }
        val etNote = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "ملاحظة (اختياري)"
            setText(existing?.note ?: "")
        }

        box.addView(etName)
        box.addView(etAmount)
        box.addView(etDate)
        box.addView(etNote)

        if (existing != null && existing.editHistory.isNotBlank()) {
            box.addView(TextView(requireContext()).apply {
                text = "سجل التعديلات:\n${existing.editHistory}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 14, 0, 0)
            })
        }

        AlertDialog.Builder(requireContext())
            .setTitle(if (existing == null) "إضافة سجل جديد" else "تعديل السجل")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val name = etName.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (name.isNotEmpty() && amount > 0) {
                    val nowStamp = repo.getCurrentSystemTimestamp()
                    val updatedHistory = if (existing != null) {
                        val logLine = "• تعديل ($nowStamp): [${existing.personName}: ${repo.formatNumber(existing.originalAmount)}] ← [$name: ${repo.formatNumber(amount)}]"
                        if (existing.editHistory.isBlank()) logLine else "${existing.editHistory}\n$logLine"
                    } else {
                        ""
                    }

                    repo.upsertDebt(
                        DebtRecord(
                            id = existing?.id ?: System.currentTimeMillis(),
                            category = cat,
                            personName = name,
                            originalAmount = amount,
                            paidAmount = existing?.paidAmount ?: 0.0,
                            dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() },
                            note = etNote.text.toString().trim(),
                            editHistory = updatedHistory
                        )
                    )
                    renderList()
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

    private fun openPaymentDialog(record: DebtRecord) {
        val etPay = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "مبلغ الدفعة (المتبقي: ${repo.formatNumber(record.remainingAmount)})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        AlertDialog.Builder(requireContext())
            .setTitle("تسجيل سداد لـ ${record.personName}")
            .setView(etPay)
            .setPositiveButton("تأكيد السداد") { _, _ ->
                val pay = etPay.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (pay > 0) {
                    val nowStamp = repo.getCurrentSystemTimestamp()
                    val logLine = "• سداد ($nowStamp): +${repo.formatNumber(pay)}"
                    val updatedHistory = if (record.editHistory.isBlank()) logLine else "${record.editHistory}\n$logLine"
                    repo.upsertDebt(
                        record.copy(
                            paidAmount = record.paidAmount + pay,
                            editHistory = updatedHistory
                        )
                    )
                    renderList()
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
}

val etPaymentAmount = EditText(requireContext()).apply {
    hint = "مبلغ الدفعة"
    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
    setTextColor(Color.WHITE)
    setHintTextColor(Color.LTGRAY)
}

val etPaymentNote = EditText(requireContext()).apply {
    hint = "ملاحظة عند السداد (اختياري)"
    inputType = InputType.TYPE_CLASS_TEXT
    setTextColor(Color.WHITE)
    setHintTextColor(Color.LTGRAY)
}

val layout = LinearLayout(requireContext()).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(36, 20, 36, 8)
    addView(etPaymentAmount)
    addView(etPaymentNote)
}

// داخل زر التأكيد عند الحفظ:
val amount = etPaymentAmount.text.toString().toDoubleOrNull() ?: 0.0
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
