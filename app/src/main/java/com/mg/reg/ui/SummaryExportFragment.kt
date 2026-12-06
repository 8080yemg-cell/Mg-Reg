package com.mg.reg.ui

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.utils.ExportHelper
import java.util.Calendar
import kotlin.math.abs

class SummaryExportFragment : Fragment() {

    private lateinit var repo: LedgerRepository
    private lateinit var etBudget: EditText
    private lateinit var tvTotal: TextView
    private lateinit var tvRemaining: TextView
    private lateinit var tvWithdrawn: TextView
    private lateinit var summaryTable: TableLayout

    private var currentYear = 0
    private var currentMonth = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_summary_export, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        val now = Calendar.getInstance()
        currentYear = now.get(Calendar.YEAR)
        currentMonth = now.get(Calendar.MONTH) + 1

        etBudget = view.findViewById(R.id.etBudgetInput)
        tvTotal = view.findViewById(R.id.tvTotalAmount)
        tvRemaining = view.findViewById(R.id.tvRemainingAmount)
        tvWithdrawn = view.findViewById(R.id.tvWithdrawnAmount)
        summaryTable = view.findViewById(R.id.summaryTable)

        view.findViewById<Button>(R.id.btnSaveBudget).setOnClickListener {
            val valBudget = etBudget.text.toString().trim().toDoubleOrNull() ?: 0.0
            repo.setTotalBudget(currentYear, currentMonth, valBudget)
            refreshSummary()
        }

        view.findViewById<Button>(R.id.btnExportExcel).setOnClickListener {
            val (budget, remaining, withdrawn) = computeTotals()
            val txs = repo.getTransactionsForMonth(currentYear, currentMonth)
            val path = ExportHelper.exportCsv(
                requireContext(),
                "MG_Reg_${currentYear}_${currentMonth}",
                budget,
                remaining,
                withdrawn,
                txs
            )
            Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
        }

        view.findViewById<Button>(R.id.btnExportPdf).setOnClickListener {
            val (budget, remaining, withdrawn) = computeTotals()
            val txs = repo.getTransactionsForMonth(currentYear, currentMonth)
            val path = ExportHelper.exportPdf(
                requireContext(),
                "MG_Reg_${currentYear}_${currentMonth}",
                budget,
                remaining,
                withdrawn,
                txs
            )
            Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
        }

        refreshSummary()
    }

    override fun onResume() {
        super.onResume()
        refreshSummary()
    }

    private fun computeTotals(): Triple<Double, Double, Double> {
        val budget = repo.getTotalBudget(currentYear, currentMonth)
        val txs = repo.getTransactionsForMonth(currentYear, currentMonth)
        val netChange = txs.sumOf { it.amount }
        val withdrawn = txs.filter { it.amount < 0.0 }.sumOf { abs(it.amount) }
        val remaining = budget + netChange
        return Triple(budget, remaining, withdrawn)
    }

    private fun refreshSummary() {
        val (budget, remaining, withdrawn) = computeTotals()
        if (etBudget.text.isEmpty() && budget != 0.0) {
            etBudget.setText(budget.toString())
        }

        tvTotal.text = "المبلغ الإجمالي: $budget"
        tvRemaining.text = "المبلغ المتبقي: $remaining"
        tvRemaining.setTextColor(
            if (remaining < 0.0) Color.parseColor("#DC2626") else Color.parseColor("#15803D")
        )
        tvWithdrawn.text = "المبلغ المسحوب: $withdrawn"

        renderSummaryTable()
    }

    private fun renderSummaryTable() {
        summaryTable.removeAllViews()
        val headers = listOf(
            "نوع العملية",
            "من",
            "إلى",
            "المبلغ",
            "تاريخ العملية",
            "وقت التسجيل"
        )
        val headerRow = TableRow(requireContext()).apply {
            setBackgroundColor(Color.parseColor("#1E293B"))
        }
        headers.forEach { title ->
            headerRow.addView(
                TextView(requireContext()).apply {
                    text = title
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    gravity = Gravity.CENTER
                    minWidth = 150
                    setPadding(12, 12, 12, 12)
                }
            )
        }
        summaryTable.addView(headerRow)

        val txs = repo.getTransactionsForMonth(currentYear, currentMonth)
        txs.forEach { tx ->
            val row = TableRow(requireContext())
            listOf(
                tx.opType,
                tx.fromParty,
                tx.toParty,
                tx.amount.toString(),
                tx.operationDate,
                tx.recordedAt
            ).forEach { cellText ->
                row.addView(
                    TextView(requireContext()).apply {
                        text = cellText
                        setTextColor(Color.BLACK)
                        textSize = 13f
                        gravity = Gravity.CENTER
                        minWidth = 150
                        setPadding(12, 12, 12, 12)
                    }
                )
            }
            summaryTable.addView(row)
        }
    }
}
