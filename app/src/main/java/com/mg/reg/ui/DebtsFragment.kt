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
import com.mg.reg.utils.DialogThemeHelper

class DebtsFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository
    private var selectedCategory: String? = null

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
                }
            )
            return
        }

        records.forEach { rec ->
            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#F8FAFC"))
                setPadding(20, 18, 20, 18)
                setOnLongClickListener {
                    openAddOrEditDebtDialog(existing = rec)
                    true
                }
            }

            val nameTv = TextView(requireContext()).apply {
                text = "الاسم: ${rec.personName}   (${repo.normalizeDateToDMY(rec.dateText)})"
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

            val btnEdit = Button(requireContext()).apply {
                text = "تعديل"
                setOnClickListener { openAddOrEditDebtDialog(rec) }
            }

            val btnDelete = Button(requireContext()).apply {
                text = "حذف"
                setOnClickListener {
                    repo.deleteDebt(rec.id)
                    renderList()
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
                    setTextColor(Color.DKGRAY)
                })
            }
            card.addView(actionsRow)

            listContainer.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 })
        }
    }

    private fun openAddOrEditDebtDialog(existing: DebtRecord?) {
        val cat = selectedCategory ?: return
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etName = EditText(requireContext()).apply {
            hint = "اسم الشخص"
            setText(existing?.personName ?: "")
            DialogThemeHelper.styleEditText(this)
        }
        val etAmount = EditText(requireContext()).apply {
            hint = "المبلغ"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null) repo.formatNumber(existing.originalAmount) else "")
            DialogThemeHelper.styleEditText(this)
        }
        val etDate = EditText(requireContext()).apply {
            hint = "التاريخ (يوم-شهر-سنة)"
            setText(repo.normalizeDateToDMY(existing?.dateText ?: repo.getTodayFormatted()))
            DialogThemeHelper.styleEditText(this)
        }
        val etNote = EditText(requireContext()).apply {
            hint = "ملاحظة (اختياري)"
            setText(existing?.note ?: "")
            DialogThemeHelper.styleEditText(this)
        }

        box.addView(etName)
        box.addView(etAmount)
        box.addView(etDate)
        box.addView(etNote)

        if (existing != null && existing.editHistory.isNotBlank()) {
            box.addView(TextView(requireContext()).apply {
                text = "سجل التعديلات:\n${existing.editHistory}"
                textSize = 12f
                setTextColor(Color.WHITE)
                setPadding(0, 14, 0, 0)
            })
        }

        val d = AlertDialog.Builder(requireContext())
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
                            dateText = repo.normalizeDateToDMY(etDate.text.toString().ifBlank { repo.getTodayFormatted() }),
                            note = etNote.text.toString().trim(),
                            editHistory = updatedHistory
                        )
                    )
                    renderList()
                }
            }
            .setNegativeButton("إلغاء", null)
            .create()
        d.setOnShowListener { DialogThemeHelper.styleDialog(d, requireContext()) }
        d.show()
    }

    private fun openPaymentDialog(record: DebtRecord) {
        val etPay = EditText(requireContext()).apply {
            hint = "مبلغ الدفعة (المتبقي: ${repo.formatNumber(record.remainingAmount)})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            DialogThemeHelper.styleEditText(this)
        }
        val d = AlertDialog.Builder(requireContext())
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
            .create()
        d.setOnShowListener { DialogThemeHelper.styleDialog(d, requireContext()) }
        d.show()
    }
}
