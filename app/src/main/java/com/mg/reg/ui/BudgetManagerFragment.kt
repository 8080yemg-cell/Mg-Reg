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
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.BudgetExpense
import com.mg.reg.models.BudgetFund
import com.mg.reg.utils.ExportHelper
import java.util.Calendar
import java.util.Locale

class BudgetManagerFragment : Fragment() {

    private lateinit var repo: LedgerRepository
    private lateinit var layoutList: LinearLayout
    private lateinit var layoutDetail: LinearLayout
    private lateinit var tvMonthHeader: TextView
    private lateinit var cardsContainer: LinearLayout

    private lateinit var tvDetailTitle: TextView
    private lateinit var tvDetailDate: TextView
    private lateinit var tvDetailTotal: TextView
    private lateinit var tvDetailRemaining: TextView
    private lateinit var boxDetailRemaining: LinearLayout
    private lateinit var expensesTable: TableLayout

    private var currentYear = 0
    private var currentMonth = 0
    private var selectedFund: BudgetFund? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_budget_manager, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        val now = Calendar.getInstance()
        currentYear = now.get(Calendar.YEAR)
        currentMonth = now.get(Calendar.MONTH) + 1

        layoutList = view.findViewById(R.id.layoutBudgetList)
        layoutDetail = view.findViewById(R.id.layoutBudgetDetail)
        tvMonthHeader = view.findViewById(R.id.tvBudgetMonthHeader)
        cardsContainer = view.findViewById(R.id.fundsCardsContainer)

        tvDetailTitle = view.findViewById(R.id.tvDetailFundTitle)
        tvDetailDate = view.findViewById(R.id.tvDetailFundDate)
        tvDetailTotal = view.findViewById(R.id.tvDetailTotalAmount)
        tvDetailRemaining = view.findViewById(R.id.tvDetailRemainingAmount)
        boxDetailRemaining = view.findViewById(R.id.boxDetailRemaining)
        expensesTable = view.findViewById(R.id.fundExpensesTable)

        val accent = Color.parseColor(repo.getAccentColorHex())
        view.findViewById<Button>(R.id.btnBudgetPrevMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 1) { currentMonth = 12; currentYear-- } else currentMonth--
                renderFundsList()
            }
        }

        view.findViewById<Button>(R.id.btnBudgetNextMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 12) { currentMonth = 1; currentYear++ } else currentMonth++
                renderFundsList()
            }
        }

        view.findViewById<Button>(R.id.btnCreateBudgetFund).setOnClickListener {
            openCreateOrEditFundDialog(null)
        }

        view.findViewById<Button>(R.id.btnBackToFunds).setOnClickListener {
            selectedFund = null
            layoutDetail.visibility = View.GONE
            layoutList.visibility = View.VISIBLE
            renderFundsList()
        }

        view.findViewById<Button>(R.id.btnEditFund).setOnClickListener {
            selectedFund?.let { openCreateOrEditFundDialog(it) }
        }

        view.findViewById<Button>(R.id.btnAddExpenseToFund).setOnClickListener {
            selectedFund?.let { openAddExpenseDialog(it) }
        }

        view.findViewById<Button>(R.id.btnFundExportExcel).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedFund?.let { fund ->
                    val expenses = repo.getExpensesForFund(fund.id)
                    val remaining = fund.initialAmount - expenses.sumOf { it.amount }
                    val path = ExportHelper.exportFundCsv(requireContext(), repo, fund, remaining, expenses)
                    Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        view.findViewById<Button>(R.id.btnFundExportPdf).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedFund?.let { fund ->
                    val expenses = repo.getExpensesForFund(fund.id)
                    val remaining = fund.initialAmount - expenses.sumOf { it.amount }
                    val path = ExportHelper.exportFundPdf(requireContext(), repo, fund, remaining, expenses)
                    Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        renderFundsList()
    }

    private fun renderFundsList() {
        val monthName = repo.getArabicMonthName(currentMonth)
        tvMonthHeader.text = String.format(Locale.US, "المبالغ المخصصة — %s %d", monthName, currentYear)
        cardsContainer.removeAllViews()

        val funds = repo.getFundsForMonth(currentYear, currentMonth)
        if (funds.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "لا توجد مبالغ مخصصة في شهر $monthName.\nيمكنك إضافة اسم الآن وتحديد المبلغ لاحقاً أو تعديله في أي وقت."
                gravity = Gravity.CENTER
                setPadding(20, 48, 20, 20)
                setTextColor(Color.parseColor("#64748B"))
            }
            cardsContainer.addView(emptyTv)
            return
        }

        funds.forEach { fund ->
            val expenses = repo.getExpensesForFund(fund.id)
            val spent = expenses.sumOf { it.amount }
            val remaining = fund.initialAmount - spent

            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#F8FAFC"))
                setPadding(24, 20, 24, 20)
                setOnClickListener { openFundDetails(fund) }
            }

            val topRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val titleTv = TextView(requireContext()).apply {
                text = fund.title
                textSize = 18f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val dateTv = TextView(requireContext()).apply {
                text = fund.dateText
                textSize = 12f
                setTextColor(Color.parseColor("#64748B"))
            }
            topRow.addView(titleTv)
            topRow.addView(dateTv)

            val numbersRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 12, 0, 0)
            }

            val totalTv = TextView(requireContext()).apply {
                text = "المخصص: ${repo.formatNumber(fund.initialAmount)}"
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#1E8E6E"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val remTv = TextView(requireContext()).apply {
                text = "المتبقي: ${repo.formatNumber(remaining)}"
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (remaining < 0) Color.parseColor("#DC2626") else Color.parseColor("#163A5F"))
            }
            numbersRow.addView(totalTv)
            numbersRow.addView(remTv)

            card.addView(topRow)
            card.addView(numbersRow)

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 14 }
            cardsContainer.addView(card, params)
        }
    }

    private fun openFundDetails(fund: BudgetFund) {
        selectedFund = fund
        layoutList.visibility = View.GONE
        layoutDetail.visibility = View.VISIBLE
        refreshFundDetails()
    }

    private fun refreshFundDetails() {
        val current = selectedFund ?: return
        val fund = repo.getAllFunds().firstOrNull { it.id == current.id } ?: current
        selectedFund = fund

        val expenses = repo.getExpensesForFund(fund.id)
        val spent = expenses.sumOf { it.amount }
        val remaining = fund.initialAmount - spent

        tvDetailTitle.text = fund.title
        tvDetailDate.text = "التاريخ: ${fund.dateText}  |  إجمالي المسحوب: ${repo.formatNumber(spent)}"
        tvDetailTotal.text = repo.formatNumber(fund.initialAmount)
        tvDetailRemaining.text = repo.formatNumber(remaining)

        boxDetailRemaining.setBackgroundColor(
            if (remaining < 0) Color.parseColor("#C94A4A") else Color.parseColor(repo.getAccentColorHex())
        )

        expensesTable.removeAllViews()
        val headers = listOf("م", "العملية", "المبلغ المخصوم", "التاريخ", "وقت التسجيل", "حذف")
        val headerRow = TableRow(requireContext()).apply {
            setBackgroundColor(Color.parseColor(repo.getAccentColorHex()))
        }
        headers.forEach { h ->
            headerRow.addView(makeCell(h, isHeader = true, color = Color.WHITE))
        }
        expensesTable.addView(headerRow)

        expenses.forEachIndexed { idx, exp ->
            val row = TableRow(requireContext()).apply {
                setBackgroundColor(if (idx % 2 == 0) Color.WHITE else Color.parseColor("#F1F5F9"))
            }
            row.addView(makeCell(String.format(Locale.US, "%d", idx + 1)))
            row.addView(makeCell(exp.title))
            row.addView(makeCell("-${repo.formatNumber(exp.amount)}", color = Color.parseColor("#DC2626")))
            row.addView(makeCell(exp.dateText))
            row.addView(makeCell(exp.recordedAt))

            val delBtn = TextView(requireContext()).apply {
                text = "✕"
                setTextColor(Color.RED)
                gravity = Gravity.CENTER
                setPadding(16, 12, 16, 12)
                setOnClickListener {
                    repo.deleteExpense(exp.id)
                    refreshFundDetails()
                }
            }
            row.addView(delBtn)
            expensesTable.addView(row)
        }
    }

    private fun makeCell(text: String, isHeader: Boolean = false, color: Int = Color.BLACK): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            setTextColor(color)
            textSize = if (isHeader) 14f else 13f
            if (isHeader) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = 135
            setPadding(12, 12, 12, 12)
        }
    }

    private fun openCreateOrEditFundDialog(existing: BudgetFund?) {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etTitle = EditText(requireContext()).apply {
            hint = "اسم المخصص (مثال: مشتريات البيت)"
            setText(existing?.title ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            hint = "المبلغ المخصص (اختياري — الافتراضي 0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null && existing.initialAmount != 0.0) repo.formatNumber(existing.initialAmount) else "")
        }
        val etDate = EditText(requireContext()).apply {
            hint = "التاريخ (YYYY-MM-DD)"
            setText(existing?.dateText ?: repo.getTodayFormatted())
        }
        box.addView(etTitle)
        box.addView(etAmount)
        box.addView(etDate)

        val builder = AlertDialog.Builder(requireContext())
            .setTitle(if (existing == null) "إضافة مبلغ مخصص جديد" else "تعديل بيانات المخصص")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val title = etTitle.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (title.isNotEmpty()) {
                    val updated = BudgetFund(
                        id = existing?.id ?: System.currentTimeMillis(),
                        year = existing?.year ?: currentYear,
                        month = existing?.month ?: currentMonth,
                        title = title,
                        initialAmount = amount,
                        dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() }
                    )
                    repo.addOrUpdateFund(updated)
                    if (selectedFund != null) {
                        selectedFund = updated
                        refreshFundDetails()
                    } else {
                        renderFundsList()
                    }
                } else {
                    Toast.makeText(requireContext(), "يرجى كتابة العنوان أولاً", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("إلغاء", null)

        if (existing != null) {
            builder.setNeutralButton("حذف البند") { _, _ ->
                repo.deleteFund(existing.id)
                selectedFund = null
                layoutDetail.visibility = View.GONE
                layoutList.visibility = View.VISIBLE
                renderFundsList()
            }
        }
        builder.show()
    }

    private fun openAddExpenseDialog(fund: BudgetFund) {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etTitle = EditText(requireContext()).apply { hint = "اسم العملية (مثال: تسديد النت)" }
        val etAmount = EditText(requireContext()).apply {
            hint = "المبلغ المراد تنقيصه (مثال: 5000)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val etDate = EditText(requireContext()).apply {
            hint = "تاريخ العملية"
            setText(repo.getTodayFormatted())
        }
        box.addView(etTitle)
        box.addView(etAmount)
        box.addView(etDate)

        AlertDialog.Builder(requireContext())
            .setTitle("إضافة عملية خصم من (${fund.title})")
            .setView(box)
            .setPositiveButton("تنقيص وحفظ") { _, _ ->
                val title = etTitle.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (title.isNotEmpty() && amount > 0) {
                    repo.addExpense(
                        BudgetExpense(
                            id = System.currentTimeMillis(),
                            fundId = fund.id,
                            title = title,
                            amount = amount,
                            dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() },
                            recordedAt = repo.getCurrentSystemTimestamp()
                        )
                    )
                    refreshFundDetails()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
