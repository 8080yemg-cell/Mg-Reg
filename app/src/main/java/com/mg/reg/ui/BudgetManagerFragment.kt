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
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.mg.reg.MainActivity
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.BudgetExpense
import com.mg.reg.models.BudgetFolder
import com.mg.reg.models.BudgetFund
import com.mg.reg.utils.ExportHelper
import java.util.Calendar
import java.util.Locale

class BudgetManagerFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository

    private lateinit var layoutCategoryTabs: LinearLayout
    private lateinit var layoutList: LinearLayout
    private lateinit var layoutFolderItems: LinearLayout
    private lateinit var layoutDetail: LinearLayout

    private lateinit var tvMonthHeader: TextView
    private lateinit var cardsContainer: LinearLayout
    private lateinit var tvFolderPersonHeader: TextView
    private lateinit var folderFundsContainer: LinearLayout

    private lateinit var tvDetailTitle: TextView
    private lateinit var tvDetailDate: TextView
    private lateinit var tvDetailTotal: TextView
    private lateinit var tvDetailRemaining: TextView
    private lateinit var boxDetailRemaining: LinearLayout
    private lateinit var expensesTable: TableLayout

    private var currentYear = 0
    private var currentMonth = 0
    private var selectedCategory: String? = null // "CLOSE" or "REGULAR"
    private var selectedFolder: BudgetFolder? = null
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

        layoutCategoryTabs = view.findViewById(R.id.layoutBudgetCategoryTabs)
        layoutList = view.findViewById(R.id.layoutBudgetList)
        layoutFolderItems = view.findViewById(R.id.layoutBudgetFolderItems)
        layoutDetail = view.findViewById(R.id.layoutBudgetDetail)

        tvMonthHeader = view.findViewById(R.id.tvBudgetMonthHeader)
        cardsContainer = view.findViewById(R.id.fundsCardsContainer)
        tvFolderPersonHeader = view.findViewById(R.id.tvFolderPersonHeader)
        folderFundsContainer = view.findViewById(R.id.folderFundsContainer)

        tvDetailTitle = view.findViewById(R.id.tvDetailFundTitle)
        tvDetailDate = view.findViewById(R.id.tvDetailFundDate)
        tvDetailTotal = view.findViewById(R.id.tvDetailTotalAmount)
        tvDetailRemaining = view.findViewById(R.id.tvDetailRemainingAmount)
        boxDetailRemaining = view.findViewById(R.id.boxDetailRemaining)
        expensesTable = view.findViewById(R.id.fundExpensesTable)

        val cardColor = Color.parseColor(repo.getCardColorHex())
        val accent = Color.parseColor(repo.getAccentColorHex())

        listOf(
            view.findViewById<LinearLayout>(R.id.cardTabClosePeople),
            view.findViewById<LinearLayout>(R.id.cardTabRegularPeople)
        ).forEach { card ->
            card.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 48f
                setColor(cardColor)
            }
        }

        view.findViewById<LinearLayout>(R.id.cardTabClosePeople).setOnClickListener {
            selectedCategory = "CLOSE"
            showLevel2CategoryList()
        }

        view.findViewById<LinearLayout>(R.id.cardTabRegularPeople).setOnClickListener {
            selectedCategory = "REGULAR"
            showLevel2CategoryList()
        }

        view.findViewById<Button>(R.id.btnBudgetPrevMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 1) { currentMonth = 12; currentYear-- } else currentMonth--
                renderCategoryList()
            }
        }

        view.findViewById<Button>(R.id.btnBudgetNextMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 12) { currentMonth = 1; currentYear++ } else currentMonth++
                renderCategoryList()
            }
        }

        view.findViewById<Button>(R.id.btnCreateFolderPerson).apply {
            setBackgroundColor(accent)
            setOnClickListener { openCreateFolderDialog() }
        }

        view.findViewById<Button>(R.id.btnCreateBudgetFund).setOnClickListener {
            openCreateOrEditFundDialog(existing = null, folderId = 0L)
        }

        view.findViewById<Button>(R.id.btnAddFundInsideFolder).setOnClickListener {
            val folder = selectedFolder ?: return@setOnClickListener
            openCreateOrEditFundDialog(existing = null, folderId = folder.id)
        }

        view.findViewById<Button>(R.id.btnEditFund).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedFund?.let { openCreateOrEditFundDialog(existing = it, folderId = it.folderId) }
            }
        }

        view.findViewById<Button>(R.id.btnAddExpenseToFund).setOnClickListener {
            selectedFund?.let { openAddOrEditOperationDialog(it, existingOp = null) }
        }

        view.findViewById<Button>(R.id.btnFundExportExcel).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedFund?.let { fund ->
                    val expenses = repo.getExpensesForFund(fund.id)
                    val remaining = calculateRemaining(fund, expenses)
                    val path = try {
                        ExportHelper.exportFundExcel(requireContext(), repo, fund, remaining, expenses)
                    } catch (e: Exception) {
                        Toast.makeText(requireContext(), "تعذر التصدير: ${e.message}", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        view.findViewById<Button>(R.id.btnFundExportPdf).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedFund?.let { fund ->
                    val expenses = repo.getExpensesForFund(fund.id)
                    val remaining = calculateRemaining(fund, expenses)
                    val path = try {
                        ExportHelper.exportFundPdf(requireContext(), repo, fund, remaining, expenses)
                    } catch (e: Exception) {
                        Toast.makeText(requireContext(), "تعذر التصدير: ${e.message}", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    Toast.makeText(requireContext(), "تم الحفظ: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        showLevel1Tabs()
    }

    // الرجوع الهرمي الصارم:
    // تفاصيل المخصص -> (مجلد الشخص إن وجد) -> قائمة التبويب -> تبويبات المبالغ المخصصة -> الواجهة الرئيسية
    override fun handleHierarchicalBack(): Boolean {
        return when {
            selectedFund != null -> {
                selectedFund = null
                if (selectedFolder != null) {
                    showLevel3FolderItems()
                } else {
                    showLevel2CategoryList()
                }
                true
            }
            selectedFolder != null -> {
                selectedFolder = null
                showLevel2CategoryList()
                true
            }
            selectedCategory != null -> {
                selectedCategory = null
                showLevel1Tabs()
                true
            }
            else -> false
        }
    }

    private fun updateTitle(title: String) {
        (activity as? MainActivity)?.setToolbarTitle(title)
    }

    private fun showLevel1Tabs() {
        layoutCategoryTabs.visibility = View.VISIBLE
        layoutList.visibility = View.GONE
        layoutFolderItems.visibility = View.GONE
        layoutDetail.visibility = View.GONE
        updateTitle("المبالغ المخصصة")
    }

    private fun showLevel2CategoryList() {
        layoutCategoryTabs.visibility = View.GONE
        layoutList.visibility = View.VISIBLE
        layoutFolderItems.visibility = View.GONE
        layoutDetail.visibility = View.GONE
        val catTitle = if (selectedCategory == "CLOSE") "أشخاص مقربين" else "أشخاص عاديين"
        updateTitle("المبالغ المخصصة • $catTitle")
        renderCategoryList()
    }

    private fun showLevel3FolderItems() {
        val folder = selectedFolder ?: return
        layoutCategoryTabs.visibility = View.GONE
        layoutList.visibility = View.GONE
        layoutFolderItems.visibility = View.VISIBLE
        layoutDetail.visibility = View.GONE
        updateTitle("مجلد: ${folder.personName}")
        renderFolderItems(folder)
    }

    private fun showLevel4FundDetail(fund: BudgetFund) {
        selectedFund = fund
        layoutCategoryTabs.visibility = View.GONE
        layoutList.visibility = View.GONE
        layoutFolderItems.visibility = View.GONE
        layoutDetail.visibility = View.VISIBLE
        updateTitle(fund.title)
        refreshFundDetails()
    }

    private fun calculateRemaining(fund: BudgetFund, ops: List<BudgetExpense>): Double {
        val additions = ops.filter { it.isAddition }.sumOf { it.amount }
        val deductions = ops.filter { !it.isAddition }.sumOf { it.amount }
        return fund.initialAmount + additions - deductions
    }

    private fun renderCategoryList() {
        val cat = selectedCategory ?: return
        val catLabel = if (cat == "CLOSE") "أشخاص مقربين" else "أشخاص عاديين"
        val monthName = repo.getArabicMonthName(currentMonth)
        tvMonthHeader.text = String.format(Locale.US, "%s — %s %d", catLabel, monthName, currentYear)
        val isLight = repo.getThemeMode() == 1 || (
            repo.getThemeMode() == 0 &&
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_NO
            )
        tvMonthHeader.setTextColor(if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
        cardsContainer.removeAllViews()

        val folders = repo.getFoldersByCategory(cat)
        val directFunds = repo.getDirectFunds(cat, currentYear, currentMonth)

        if (folders.isEmpty() && directFunds.isEmpty()) {
            cardsContainer.addView(TextView(requireContext()).apply {
                text = "لا توجد مجلدات أشخاص أو مبالغ مخصصة هنا بعد.\nأضف (مجلد شخص) لتجميع مخصصاته، أو أضف (مبلغ مخصص) مباشرة."
                gravity = Gravity.CENTER
                setPadding(20, 48, 20, 20)
                setTextColor(Color.parseColor("#CBD5E1"))
            })
            return
        }

        // عرض مجلدات الأشخاص أولاً
        folders.forEach { folder ->
            val folderFunds = repo.getFundsInFolder(folder.id)
            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#1E293B"))
                setPadding(24, 20, 24, 20)
                setOnClickListener {
                    selectedFolder = folder
                    showLevel3FolderItems()
                }
                setOnLongClickListener {
                    AlertDialog.Builder(requireContext())
                        .setTitle("حذف مجلد (${folder.personName})؟")
                        .setMessage("سيتم حذف المجلد وجميع المبالغ المخصصة بداخله.")
                        .setPositiveButton("حذف") { _, _ ->
                            repo.deleteFolder(folder.id)
                            renderCategoryList()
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
                    true
                }
            }

            val leftCol = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            leftCol.addView(TextView(requireContext()).apply {
                text = "📁  ${folder.personName}"
                textSize = 18f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#FFFFFF"))
            })
            leftCol.addView(TextView(requireContext()).apply {
                text = String.format(Locale.US, "عدد المخصصات داخل المجلد: %d", folderFunds.size)
                textSize = 13f
                setTextColor(Color.parseColor("#CBD5E1"))
            })

            card.addView(leftCol)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
            cardsContainer.addView(card, params)
        }

        // عرض المبالغ المخصصة المباشرة (غير التابعة لمجلد)
        directFunds.forEach { fund ->
            cardsContainer.addView(
                buildFundCard(fund),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 12 }
            )
        }
    }

    private fun renderFolderItems(folder: BudgetFolder) {
        tvFolderPersonHeader.text = "📁 مجلد: ${folder.personName} (تاريخ الإنشاء: ${folder.dateText})"
        folderFundsContainer.removeAllViews()

        val funds = repo.getFundsInFolder(folder.id)
        if (funds.isEmpty()) {
            folderFundsContainer.addView(TextView(requireContext()).apply {
                text = "لا توجد مبالغ مخصصة داخل مجلد (${folder.personName}) حتى الآن."
                gravity = Gravity.CENTER
                setPadding(20, 48, 20, 20)
                setTextColor(Color.parseColor("#CBD5E1"))
            })
            return
        }

        funds.forEach { fund ->
            folderFundsContainer.addView(
                buildFundCard(fund),
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 12 }
            )
        }
    }

    private fun buildFundCard(fund: BudgetFund): LinearLayout {
        val ops = repo.getExpensesForFund(fund.id)
        val remaining = calculateRemaining(fund, ops)

        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1E293B"))
            setPadding(24, 20, 24, 20)
            setOnClickListener { showLevel4FundDetail(fund) }
            setOnLongClickListener {
                openCreateOrEditFundDialog(existing = fund, folderId = fund.folderId)
                true
            }

            val topRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(TextView(requireContext()).apply {
                text = fund.title
                textSize = 18f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#FFFFFF"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            topRow.addView(TextView(requireContext()).apply {
                text = fund.dateText
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
            })

            val numbersRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 10, 0, 0)
            }
            numbersRow.addView(TextView(requireContext()).apply {
                text = "الأساسي: ${repo.formatNumber(fund.initialAmount)}"
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#6EE7B7"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            numbersRow.addView(TextView(requireContext()).apply {
                text = "المتبقي: ${repo.formatNumber(remaining)}"
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (remaining < 0) Color.parseColor("#FCA5A5") else Color.parseColor("#93C5FD"))
            })

            addView(topRow)
            addView(numbersRow)
        }
    }

    private fun refreshFundDetails() {
        val current = selectedFund ?: return
        val fund = repo.getAllFunds().firstOrNull { it.id == current.id } ?: current
        selectedFund = fund

        val ops = repo.getExpensesForFund(fund.id)
        val remaining = calculateRemaining(fund, ops)

        val isLight = repo.getThemeMode() == 1 || (
            repo.getThemeMode() == 0 &&
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_NO
            )
        val fg = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        tvDetailTitle.text = fund.title
        tvDetailTitle.setTextColor(fg)
        tvDetailDate.text = "التاريخ: ${fund.dateText}"
        tvDetailDate.setTextColor(if (isLight) Color.parseColor("#334155") else Color.parseColor("#E2E8F0"))
        tvDetailTotal.text = repo.formatNumber(fund.initialAmount)
        tvDetailRemaining.text = repo.formatNumber(remaining)

        boxDetailRemaining.setBackgroundColor(
            if (remaining < 0) Color.parseColor("#C94A4A") else Color.parseColor(repo.getAccentColorHex())
        )

        expensesTable.removeAllViews()
        val headers = listOf("م", "اسم العملية", "المبلغ", "التاريخ", "وقت التسجيل", "حذف")
        val headerRow = TableRow(requireContext()).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor(repo.getAccentColorHex()))
        }
        headers.forEach { h ->
            headerRow.addView(makeCell(h, isHeader = true, color = Color.WHITE))
        }
        expensesTable.addView(headerRow)

        ops.forEachIndexed { idx, op ->
            val row = TableRow(requireContext()).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setBackgroundColor(if (idx % 2 == 0) Color.parseColor("#162436") else Color.parseColor("#0F172A"))
                setOnLongClickListener {
                    openAddOrEditOperationDialog(fund, existingOp = op)
                    true
                }
            }
            val sign = if (op.isAddition) "+" else "-"
            val amtColor = if (op.isAddition) Color.parseColor("#4ADE80") else Color.parseColor("#F87171")

            row.addView(makeCell(String.format(Locale.US, "%d", idx + 1)))
            row.addView(makeCell(op.title))
            row.addView(makeCell("$sign${repo.formatNumber(op.amount)}", color = amtColor))
            row.addView(makeCell(op.dateText))
            row.addView(makeCell(op.recordedAt))

            val delBtn = TextView(requireContext()).apply {
                text = "✕"
                setTextColor(Color.parseColor("#F87171"))
                gravity = Gravity.CENTER
                setPadding(16, 12, 16, 12)
                setOnClickListener {
                    repo.deleteExpense(op.id)
                    refreshFundDetails()
                }
            }
            row.addView(delBtn)
            expensesTable.addView(row)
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

    private fun openCreateFolderDialog() {
        val cat = selectedCategory ?: return
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etPersonName = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم الشخص (مثال: الوالد / أحمد)"
        }
        box.addView(etPersonName)

        AlertDialog.Builder(requireContext())
            .setTitle("إنشاء مجلد شخص جديد")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val name = etPersonName.text.toString().trim()
                if (name.isNotEmpty()) {
                    repo.addFolder(
                        BudgetFolder(
                            id = System.currentTimeMillis(),
                            category = cat,
                            personName = name,
                            dateText = repo.getTodayFormatted()
                        )
                    )
                    renderCategoryList()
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

    private fun openCreateOrEditFundDialog(existing: BudgetFund?, folderId: Long) {
        val cat = selectedCategory ?: "CLOSE"
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم المخصص (مثال: مصروف الشهر)"
            setText(existing?.title ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "المبلغ المخصص (اختياري — الافتراضي 0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null && existing.initialAmount != 0.0) repo.formatNumber(existing.initialAmount) else "")
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(existing?.dateText ?: repo.getTodayFormatted())
        }
        box.addView(etTitle)
        box.addView(etAmount)
        box.addView(etDate)

        val builder = AlertDialog.Builder(requireContext())
            .setTitle(if (existing == null) "إضافة مبلغ مخصص" else "تعديل بيانات المخصص")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val title = etTitle.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (title.isNotEmpty()) {
                    val updated = BudgetFund(
                        id = existing?.id ?: System.currentTimeMillis(),
                        category = existing?.category ?: cat,
                        folderId = existing?.folderId ?: folderId,
                        year = existing?.year ?: currentYear,
                        month = existing?.month ?: currentMonth,
                        title = title,
                        initialAmount = amount,
                        dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() }
                    )
                    repo.addOrUpdateFund(updated)
                    when {
                        selectedFund != null -> {
                            selectedFund = updated
                            refreshFundDetails()
                        }
                        selectedFolder != null -> renderFolderItems(selectedFolder!!)
                        else -> renderCategoryList()
                    }
                }
            }
            .setNegativeButton("إلغاء", null)

        if (existing != null) {
            builder.setNeutralButton("حذف") { _, _ ->
                repo.deleteFund(existing.id)
                selectedFund = null
                if (selectedFolder != null) showLevel3FolderItems() else showLevel2CategoryList()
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

    // نافذة واحدة تدعم الإضافة والخصم معاً، وتعديل العمليات السابقة مع سجل التعديلات
    private fun openAddOrEditOperationDialog(fund: BudgetFund, existingOp: BudgetExpense?) {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }

        val radioGroup = RadioGroup(requireContext()).apply {
            orientation = RadioGroup.HORIZONTAL
            setPadding(0, 0, 0, 12)
        }
        val rbDeduct = RadioButton(requireContext()).apply {
            setTextColor(Color.WHITE)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            text = "خصم (-)"
            id = View.generateViewId()
        }
        val rbAdd = RadioButton(requireContext()).apply {
            setTextColor(Color.WHITE)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            text = "إضافة (+)"
            id = View.generateViewId()
        }
        radioGroup.addView(rbDeduct)
        radioGroup.addView(rbAdd)
        if (existingOp?.isAddition == true) rbAdd.isChecked = true else rbDeduct.isChecked = true

        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم العملية (اختياري - يرقّم تلقائياً)"
            setText(existingOp?.title ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "المبلغ"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existingOp != null) repo.formatNumber(existingOp.amount) else "")
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(existingOp?.dateText ?: repo.getTodayFormatted())
        }

        box.addView(radioGroup)
        box.addView(etTitle)
        box.addView(etAmount)
        box.addView(etDate)

        if (existingOp != null && existingOp.editHistory.isNotBlank()) {
            box.addView(TextView(requireContext()).apply {
                text = "سجل التعديلات:\n${existingOp.editHistory}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 14, 0, 0)
            })
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (existingOp == null) "إضافة / خصم في (${fund.title})" else "تعديل العملية")
            .setView(box)
            .setPositiveButton("حفظ وإغلاق", null)
            .setNeutralButton(if (existingOp == null) "حفظ + عملية أخرى" else "حذف", null)
            .setNegativeButton("إلغاء", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.WHITE)
            fun saveOp(): Boolean {
                val rawTitle = etTitle.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                val isAdd = rbAdd.isChecked
                if (amount <= 0.0) {
                    Toast.makeText(requireContext(), "أدخل المبلغ", Toast.LENGTH_SHORT).show()
                    return false
                }
                val currentOpsCount = repo.getExpensesForFund(fund.id).size
                val title = if (rawTitle.isEmpty()) "${currentOpsCount + 1}" else rawTitle
                val nowStamp = repo.getCurrentSystemTimestamp()
                val updatedHistory = if (existingOp != null) {
                    val oldType = if (existingOp.isAddition) "+" else "-"
                    val newType = if (isAdd) "+" else "-"
                    val logLine = "• تعديل ($nowStamp): [${existingOp.title}: $oldType${repo.formatNumber(existingOp.amount)}] ← [$title: $newType${repo.formatNumber(amount)}]"
                    if (existingOp.editHistory.isBlank()) logLine else "${existingOp.editHistory}\n$logLine"
                } else {
                    ""
                }

                repo.upsertExpense(
                    BudgetExpense(
                        id = existingOp?.id ?: System.currentTimeMillis(),
                        fundId = fund.id,
                        title = title,
                        amount = amount,
                        isAddition = isAdd,
                        dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() },
                        recordedAt = existingOp?.recordedAt ?: nowStamp,
                        editHistory = updatedHistory
                    )
                )
                refreshFundDetails()
                return true
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (saveOp()) dialog.dismiss()
            }

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                if (existingOp == null) {
                    if (saveOp()) {
                        etTitle.text.clear()
                        etAmount.text.clear()
                        etTitle.requestFocus()
                        Toast.makeText(requireContext(), "تم الحفظ — أضف العملية التالية", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    repo.deleteExpense(existingOp.id)
                    refreshFundDetails()
                    dialog.dismiss()
                }
            }
        }

        dialog.setOnShowListener {
            etAmount.requestFocus()
            val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.showSoftInput(etAmount, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
        dialog.show()
    }
}
