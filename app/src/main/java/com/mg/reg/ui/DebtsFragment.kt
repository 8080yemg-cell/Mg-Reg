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
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.DebtRecord

class DebtsFragment : Fragment() {

    companion object {
        fun newInstance(category: String): DebtsFragment {
            return DebtsFragment().apply {
                arguments = Bundle().apply { putString("category", category) }
            }
        }
    }

    private lateinit var repo: LedgerRepository
    private var category: String = "LENT"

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
        category = arguments?.getString("category") ?: "LENT"

        tvSubtitle = view.findViewById(R.id.tvDebtScreenSubtitle)
        tvTotalLabel = view.findViewById(R.id.tvDebtTotalLabel)
        tvTotalValue = view.findViewById(R.id.tvDebtTotalValue)
        boxSummary = view.findViewById(R.id.boxDebtSummary)
        listContainer = view.findViewById(R.id.debtsListContainer)

        if (category == "LENT") {
            tvSubtitle.text = "الديون — الأشخاص الذين قمت بتديينهم (مبالغ لي)"
            tvTotalLabel.text = "إجمالي المبالغ التي لك عند الناس:"
            boxSummary.setBackgroundColor(Color.parseColor("#1E8E6E"))
        } else {
            tvSubtitle.text = "الالتزامات — الأشخاص الذين أنا مدين لهم (مبالغ عليّ)"
            tvTotalLabel.text = "إجمالي الديون التي عليك:"
            boxSummary.setBackgroundColor(Color.parseColor("#C94A4A"))
        }

        view.findViewById<Button>(R.id.btnAddDebtRecord).setOnClickListener {
            openAddDebtDialog()
        }

        renderList()
    }

    private fun renderList() {
        listContainer.removeAllViews()
        val records = repo.getDebtsByCategory(category)
        val totalRemaining = records.sumOf { it.remainingAmount }
        tvTotalValue.text = repo.formatNumber(totalRemaining)

        if (records.isEmpty()) {
            listContainer.addView(
                TextView(requireContext()).apply {
                    text = "لا توجد سجلات حالياً."
                    gravity = Gravity.CENTER
                    setPadding(16, 40, 16, 16)
                    setTextColor(Color.GRAY)
                }
            )
            return
        }

        records.forEach { rec ->
            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#F8FAFC"))
                setPadding(20, 18, 20, 18)
            }

            val nameTv = TextView(requireContext()).apply {
                text = "الاسم: ${rec.personName}   (${rec.dateText})"
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.BLACK)
            }

            val detailsTv = TextView(requireContext()).apply {
                text = "الأصلي: ${repo.formatNumber(rec.originalAmount)}  |  المسدد: ${repo.formatNumber(rec.paidAmount)}  |  المتبقي: ${repo.formatNumber(rec.remainingAmount)}"
                textSize = 14f
                setPadding(0, 8, 0, 8)
                setTextColor(Color.parseColor("#1E293B"))
            }

            val actionsRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val btnPay = Button(requireContext()).apply {
                text = "تسجيل دفعة سداد"
                setOnClickListener { openPaymentDialog(rec) }
            }

            val btnDelete = Button(requireContext()).apply {
                text = "حذف"
                setOnClickListener {
                    repo.deleteDebt(rec.id)
                    renderList()
                }
            }

            actionsRow.addView(btnPay)
            actionsRow.addView(btnDelete)

            card.addView(nameTv)
            card.addView(detailsTv)
            if (rec.note.isNotBlank()) {
                card.addView(TextView(requireContext()).apply {
                    text = "ملاحظة: ${rec.note}"
                    textSize = 12f
                    setTextColor(Color.DKGRAY)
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

    private fun openAddDebtDialog() {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etName = EditText(requireContext()).apply { hint = "اسم الشخص" }
        val etAmount = EditText(requireContext()).apply {
            hint = "المبلغ"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etDate = EditText(requireContext()).apply {
            hint = "التاريخ"
            setText(repo.getTodayFormatted())
        }
        val etNote = EditText(requireContext()).apply { hint = "ملاحظة (اختياري)" }

        box.addView(etName)
        box.addView(etAmount)
        box.addView(etDate)
        box.addView(etNote)

        AlertDialog.Builder(requireContext())
            .setTitle("إضافة سجل جديد")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val name = etName.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (name.isNotEmpty() && amount > 0) {
                    repo.upsertDebt(
                        DebtRecord(
                            id = System.currentTimeMillis(),
                            category = category,
                            personName = name,
                            originalAmount = amount,
                            paidAmount = 0.0,
                            dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() },
                            note = etNote.text.toString().trim()
                        )
                    )
                    renderList()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun openPaymentDialog(record: DebtRecord) {
        val etPay = EditText(requireContext()).apply {
            hint = "مبلغ الدفعة (المتبقي: ${repo.formatNumber(record.remainingAmount)})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        AlertDialog.Builder(requireContext())
            .setTitle("تسجيل سداد لـ ${record.personName}")
            .setView(etPay)
            .setPositiveButton("تأكيد السداد") { _, _ ->
                val pay = etPay.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (pay > 0) {
                    repo.upsertDebt(record.copy(paidAmount = record.paidAmount + pay))
                    renderList()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
