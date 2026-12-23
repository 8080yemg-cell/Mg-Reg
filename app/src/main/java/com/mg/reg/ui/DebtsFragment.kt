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
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.mg.reg.MainActivity
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.DebtRecord
import com.mg.reg.utils.ExportHelper

class DebtsFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository
    private lateinit var rootLayout: LinearLayout

    private lateinit var sectionPickerContainer: LinearLayout
    private lateinit var sectionListContainer: LinearLayout
    private lateinit var detailContainer: LinearLayout

    private lateinit var tvSectionTitle: TextView
    private lateinit var tvSectionTotal: TextView
    private lateinit var personsContainer: LinearLayout

    private lateinit var tvDetailTitle: TextView
    private lateinit var detailTable: TableLayout

    private var selectedCategory: String? = null // "LENT" or "OWED"
    private var selectedPerson: String? = null

    override fun handleHierarchicalBack(): Boolean {
        return when {
            selectedPerson != null -> {
                selectedPerson = null
                refresh()
                true
            }
            selectedCategory != null -> {
                selectedCategory = null
                refresh()
                true
            }
            else -> false
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        repo = LedgerRepository(requireContext())
        val accent = Color.parseColor(repo.getAccentColorHex())

        rootLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 24)
        }

        buildSectionPicker()
        buildSectionList(accent)
        buildDetailView(accent)

        rootLayout.addView(sectionPickerContainer)
        rootLayout.addView(sectionListContainer)
        rootLayout.addView(detailContainer)

        refresh()
        return rootLayout
    }

    private fun buildSectionPicker() {
        sectionPickerContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 28, 8, 16)
        }

        sectionPickerContainer.addView(TextView(requireContext()).apply {
            text = "اختر قسم الديون"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(resolveForegroundColor())
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        })

        sectionPickerContainer.addView(
            makePickerCard(
                title = "ديون (أشخاص قمت بتديينهم)",
                subtitle = "مبالغ مالية لك عند الآخرين",
                bgColor = Color.parseColor("#1E8E6E"),
                strokeColor = Color.parseColor("#6EE7B7")
            ).apply {
                setOnClickListener {
                    selectedCategory = "LENT"
                    selectedPerson = null
                    refresh()
                }
            }
        )

        sectionPickerContainer.addView(
            makePickerCard(
                title = "الالتزامات (أشخاص أنا مدين لهم)",
                subtitle = "مبالغ مالية مستحقة عليك للآخرين",
                bgColor = Color.parseColor("#C94A4A"),
                strokeColor = Color.parseColor("#FCA5A5")
            ).apply {
                setOnClickListener {
                    selectedCategory = "OWED"
                    selectedPerson = null
                    refresh()
                }
            }
        )
    }

    private fun makePickerCard(
        title: String,
        subtitle: String,
        bgColor: Int,
        strokeColor: Int
    ): LinearLayout {
        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 36, 24, 36)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 40f
                setColor(bgColor)
                setStroke(3, strokeColor)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 }

            addView(TextView(requireContext()).apply {
                text = title
                textSize = 19f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })
            addView(TextView(requireContext()).apply {
                text = subtitle
                textSize = 14f
                setTextColor(Color.parseColor("#F1F5F9"))
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 0)
            })
        }
    }

    private fun buildSectionList(accent: Int) {
        sectionListContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        tvSectionTitle = TextView(requireContext()).apply {
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(4, 4, 4, 12)
        }
        sectionListContainer.addView(tvSectionTitle)

        tvSectionTotal = TextView(requireContext()).apply {
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(22, 20, 22, 20)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 14 }
        }
        sectionListContainer.addView(tvSectionTotal)

        val btnAddPerson = Button(requireContext()).apply {
            text = "+ إضافة شخص / سجل جديد"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(16, 22, 16, 22)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 48f
                setColor(Color.parseColor("#1E8E6E"))
                setStroke(3, Color.parseColor("#6EE7B7"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            setOnClickListener {
                selectedCategory?.let { cat -> openAddOrEditDebtDialog(existing = null, defaultCategory = cat) }
            }
        }
        sectionListContainer.addView(btnAddPerson)

        personsContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
        }
        sectionListContainer.addView(personsContainer)

        val btnSwitchSection = Button(requireContext()).apply {
            text = "تبديل القسم"
            setBackgroundColor(accent)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10 }
            setOnClickListener {
                selectedCategory = null
                refresh()
            }
        }
        sectionListContainer.addView(btnSwitchSection)
    }

    private fun buildDetailView(accent: Int) {
        detailContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        tvDetailTitle = TextView(requireContext()).apply {
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(4, 8, 4, 10)
        }
        detailContainer.addView(tvDetailTitle)

        val detailActions = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 12)
        }

        val btnBackToPersons = Button(requireContext()).apply {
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

        val btnExportPersonExcel = Button(requireContext()).apply {
            text = "EXCEL"
            setBackgroundColor(Color.parseColor("#1E8E6E"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = 6
            }
            setOnClickListener { exportSelectedPersonExcel() }
        }

        val btnExportPersonPdf = Button(requireContext()).apply {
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
            isStretchAllColumns = false
            isShrinkAllColumns = false
        }

        val tableScroll = HorizontalScrollView(requireContext()).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = true
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            addView(detailTable)
        }
        detailContainer.addView(tableScroll)
    }

    private fun refresh() {
        val fg = resolveForegroundColor()
        val all = repo.getAllDebts()
        val cat = selectedCategory

        if (cat == null) {
            sectionPickerContainer.visibility = View.VISIBLE
            sectionListContainer.visibility = View.GONE
            detailContainer.visibility = View.GONE
            (activity as? MainActivity)?.setToolbarTitle("الديون")
            return
        }

        val isLent = cat == "LENT"
        val sectionLabel = if (isLent) {
            "ديون (أشخاص قمت بتديينهم)"
        } else {
            "الالتزامات (أشخاص أنا مدين لهم)"
        }
        val totalLabel = if (isLent) "إجمالي الديون التي لك:" else "إجمالي الديون التي عليك:"
        val sectionColor = if (isLent) Color.parseColor("#1E8E6E") else Color.parseColor("#C94A4A")
        val borderColor = if (isLent) Color.parseColor("#6EE7B7") else Color.parseColor("#FCA5A5")

        val sectionRecords = all.filter { it.category == cat }
        val totalRem = sectionRecords.sumOf { it.remainingAmount }

        tvSectionTitle.text = sectionLabel
        tvSectionTitle.setTextColor(fg)
        tvSectionTotal.text = "$totalLabel   ${repo.formatNumber(totalRem)}"
        tvSectionTotal.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18f
            setColor(sectionColor)
            setStroke(3, borderColor)
        }

        (activity as? MainActivity)?.setToolbarTitle(sectionLabel)

        val person = selectedPerson
        if (person == null) {
            sectionPickerContainer.visibility = View.GONE
            sectionListContainer.visibility = View.VISIBLE
            detailContainer.visibility = View.GONE
            renderPersonsList(sectionRecords, borderColor)
        } else {
            sectionPickerContainer.visibility = View.GONE
            sectionListContainer.visibility = View.GONE
            detailContainer.visibility = View.VISIBLE
            tvDetailTitle.setTextColor(fg)
            renderPersonDetails(person, sectionRecords.filter { it.personName == person })
        }
    }

    private fun renderPersonsList(records: List<DebtRecord>, borderColor: Int) {
        personsContainer.removeAllViews()
        val grouped = records.groupBy { it.personName.trim().ifBlank { "بدون اسم" } }

        if (grouped.isEmpty()) {
            personsContainer.addView(TextView(requireContext()).apply {
                text = "لا توجد سجلات في هذا القسم بعد."
                setTextColor(resolveForegroundColor())
                setPadding(8, 16, 8, 16)
            })
            return
        }

        grouped.forEach { (person, personRecords) ->
            val orig = personRecords.sumOf { it.originalAmount }
            val paid = personRecords.sumOf { it.paidAmount }
            val rem = personRecords.sumOf { it.remainingAmount }
            val latestDate = personRecords.firstOrNull()?.dateText ?: ""

            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(20, 16, 20, 16)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 16f
                    setColor(Color.parseColor("#1E293B"))
                    setStroke(3, borderColor)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 12 }
                setOnClickListener {
                    selectedPerson = person
                    refresh()
                }
            }

            card.addView(TextView(requireContext()).apply {
                text = if (latestDate.isNotBlank()) "الاسم: $person ($latestDate)" else "الاسم: $person"
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
            })

            card.addView(TextView(requireContext()).apply {
                text = "الأصلي: ${repo.formatNumber(orig)} | المسدد: ${repo.formatNumber(paid)} | المتبقي: ${repo.formatNumber(rem)}"
                textSize = 13.5f
                setTextColor(Color.parseColor("#E2E8F0"))
                setPadding(0, 6, 0, 12)
            })

            val actionsRow = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val btnPay = Button(requireContext()).apply {
                text = "تسجيل دفعة سداد"
                textSize = 12.5f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#1E8E6E"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = 6
                }
                setOnClickListener {
                    personRecords.firstOrNull()?.let { openPayInstallmentDialog(it) }
                }
            }

            val btnEdit = Button(requireContext()).apply {
                text = "تعديل"
                textSize = 12.5f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#2563EB"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = 6
                }
                setOnClickListener {
                    personRecords.firstOrNull()?.let { openAddOrEditDebtDialog(existing = it, defaultCategory = it.category) }
                }
            }

            val btnDelete = Button(requireContext()).apply {
                text = "حذف"
                textSize = 12.5f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#B91C1C"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    confirmDeletePersonRecords(person, personRecords)
                }
            }

            actionsRow.addView(btnPay)
            actionsRow.addView(btnEdit)
            actionsRow.addView(btnDelete)
            card.addView(actionsRow)

            personsContainer.addView(card)
        }
    }

    private fun makeCompactActionButton(
        label: String,
        bgColorHex: String,
        marginEndPx: Int = 4,
        onClick: () -> Unit
    ): TextView {
        return TextView(requireContext()).apply {
            text = label
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 10f
                setColor(Color.parseColor(bgColorHex))
            }
            setPadding(14, 10, 14, 10)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = marginEndPx }
            setOnClickListener { onClick() }
        }
    }

    private fun renderPersonDetails(person: String, records: List<DebtRecord>) {
        tvDetailTitle.text = "كشف حساب: $person"
        detailTable.removeAllViews()

        val isLent = selectedCategory == "LENT"
        val headerColor = if (isLent) Color.parseColor("#1E8E6E") else Color.parseColor("#C94A4A")
        val borderColor = if (isLent) Color.parseColor("#6EE7B7") else Color.parseColor("#FCA5A5")
        val headers = listOf("الفئة", "الأصلي", "المسدد", "المتبقي", "التاريخ", "إجراء")

        val headerRow = TableRow(requireContext()).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(headerColor)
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

            val opsBox = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(6, 6, 6, 6)
            }
            opsBox.addView(makeCompactActionButton("تسديد", "#1E8E6E") { openPayInstallmentDialog(rec) })
            opsBox.addView(makeCompactActionButton("تعديل", "#2563EB") {
                openAddOrEditDebtDialog(existing = rec, defaultCategory = rec.category)
            })
            opsBox.addView(makeCompactActionButton("حذف", "#B91C1C", marginEndPx = 0) {
                confirmDeleteSingleRecord(rec)
            })
            row.addView(opsBox)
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
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#1E293B"))
                        setStroke(2, borderColor)
                    }
                }
                val noteTv = TextView(requireContext()).apply {
                    text = historyText
                    textSize = 12f
                    setTextColor(Color.parseColor("#CBD5E1"))
                    setPadding(14, 10, 14, 12)
                }
                val lp = TableRow.LayoutParams(
                    TableRow.LayoutParams.MATCH_PARENT,
                    TableRow.LayoutParams.WRAP_CONTENT
                ).apply { span = headers.size }
                noteRow.addView(noteTv, lp)
                detailTable.addView(noteRow)
            }

            val btnEditHistory = Button(requireContext()).apply {
                text = "تعديل الملاحظات وسجل السداد"
                textSize = 12.5f
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 12f
                    setColor(Color.parseColor("#334155"))
                    setStroke(2, borderColor)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 4; bottomMargin = 12 }
                setOnClickListener { openEditNoteAndHistoryDialog(rec) }
            }
            detailTable.addView(btnEditHistory)
        }
    }

    private fun openAddOrEditDebtDialog(existing: DebtRecord?, defaultCategory: String) {
        val ctx = requireContext()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 8)
        }

        val etPerson = EditText(ctx).apply {
            hint = "اسم الشخص"
            setText(existing?.personName ?: "")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        val etAmount = EditText(ctx).apply {
            hint = "المبلغ الأصلي"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existing != null) repo.formatNumber(existing.originalAmount) else "")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        val etNote = EditText(ctx).apply {
            hint = "ملاحظة (اختياري)"
            setText(existing?.note ?: "")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }

        layout.addView(etPerson)
        layout.addView(etAmount)
        layout.addView(etNote)

        AlertDialog.Builder(ctx)
            .setTitle(if (existing == null) "إضافة شخص / سجل جديد" else "تعديل سجل (${existing.personName})")
            .setView(layout)
            .setPositiveButton("حفظ") { _, _ ->
                val person = etPerson.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (person.isEmpty() || amount <= 0.0) {
                    Toast.makeText(ctx, "أدخل اسم الشخص ومبلغاً صحيحاً", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val note = etNote.text.toString().trim()
                val stamp = repo.getCurrentSystemTimestamp()

                val updatedRecord = if (existing == null) {
                    val initialHistory = if (note.isNotEmpty()) {
                        "• إنشاء الدين ($stamp) — ملاحظة: $note"
                    } else {
                        "• إنشاء الدين ($stamp)"
                    }
                    DebtRecord(
                        id = System.currentTimeMillis(),
                        personName = person,
                        category = defaultCategory,
                        originalAmount = amount,
                        paidAmount = 0.0,
                        dateText = repo.getTodayFormatted(),
                        note = note,
                        editHistory = initialHistory
                    )
                } else {
                    val logLine = "• تعديل السجل ($stamp): [${existing.personName}: ${repo.formatNumber(existing.originalAmount)}] ← [$person: ${repo.formatNumber(amount)}]"
                    val nextHistory = if (existing.editHistory.isBlank()) logLine else "${existing.editHistory}\n$logLine"
                    existing.copy(
                        personName = person,
                        originalAmount = amount,
                        note = note,
                        editHistory = nextHistory
                    )
                }

                repo.upsertDebt(updatedRecord)
                if (selectedPerson != null) selectedPerson = person
                refresh()
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                    etPerson.requestFocus()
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
                val amount = etPaymentAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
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

                repo.upsertDebt(updatedRecord)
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

    private fun sumPaymentsFromHistory(historyText: String): Double {
        val regex = Regex("""سداد دفعة\s*\(([^)]+)\)""")
        var total = 0.0
        for (match in regex.findAll(historyText)) {
            val rawNum = match.groupValues[1].replace(",", "").trim()
            val v = rawNum.toDoubleOrNull()
            if (v != null && v > 0.0) total += v
        }
        return total
    }

    private fun openEditNoteAndHistoryDialog(record: DebtRecord) {
        val ctx = requireContext()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 20, 36, 8)
        }

        val etNote = EditText(ctx).apply {
            hint = "الملاحظة العامة للسجل"
            setText(record.note)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }

        val etHistory = EditText(ctx).apply {
            hint = "سجل السداد والتعديلات (كل سطر يمثل قيداً)"
            setText(record.editHistory)
            minLines = 5
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }

        val tvPaidPreview = TextView(ctx).apply {
            text = "المبلغ المسدد الحالي: ${repo.formatNumber(record.paidAmount)}"
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#6EE7B7"))
            setPadding(0, 10, 0, 6)
        }

        var recalculatedPaid: Double? = null

        val btnRecalcPaid = Button(ctx).apply {
            text = "إعادة حساب المسدد من السجل"
            textSize = 12.5f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E8E6E"))
            setOnClickListener {
                val sum = sumPaymentsFromHistory(etHistory.text.toString())
                recalculatedPaid = sum
                tvPaidPreview.text = "المبلغ المسدد بعد الحساب: ${repo.formatNumber(sum)}"
                Toast.makeText(ctx, "تم احتساب مجموع الدفعات: ${repo.formatNumber(sum)}", Toast.LENGTH_SHORT).show()
            }
        }

        layout.addView(TextView(ctx).apply {
            text = "الملاحظة:"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
        })
        layout.addView(etNote)

        layout.addView(TextView(ctx).apply {
            text = "سجل السداد والتعديلات:"
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
            setPadding(0, 12, 0, 0)
        })
        layout.addView(etHistory)
        layout.addView(tvPaidPreview)
        layout.addView(btnRecalcPaid)

        AlertDialog.Builder(ctx)
            .setTitle("تعديل الملاحظات وسجل السداد — ${record.personName}")
            .setView(layout)
            .setPositiveButton("حفظ") { _, _ ->
                val newNote = etNote.text.toString().trim()
                val rawHistory = etHistory.text.toString().trimEnd()
                val stamp = repo.getCurrentSystemTimestamp()
                val nextPaid = recalculatedPaid ?: record.paidAmount

                val finalHistory = if (rawHistory != record.editHistory.trimEnd() || recalculatedPaid != null) {
                    val auditLine = "• تعديل يدوي للسجل ($stamp) — المسدد: ${repo.formatNumber(nextPaid)}"
                    if (rawHistory.isBlank()) auditLine else "$rawHistory\n$auditLine"
                } else {
                    rawHistory
                }

                val updated = record.copy(
                    paidAmount = nextPaid,
                    note = newNote,
                    editHistory = finalHistory
                )
                repo.upsertDebt(updated)
                refresh()
                Toast.makeText(ctx, "تم تحديث الملاحظات وسجل السداد", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("مسح السجل") { _, _ ->
                val stamp = repo.getCurrentSystemTimestamp()
                val updated = record.copy(
                    editHistory = "• تم مسح سجل السداد السابق ($stamp)"
                )
                repo.upsertDebt(updated)
                refresh()
                Toast.makeText(ctx, "تم مسح سجل السداد", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
                    getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.parseColor("#FCA5A5"))
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                    etNote.requestFocus()
                }
                show()
            }
    }

    private fun confirmDeletePersonRecords(person: String, records: List<DebtRecord>) {
        AlertDialog.Builder(requireContext())
            .setTitle("تأكيد الحذف")
            .setMessage("هل تريد حذف سجل ($person)؟")
            .setPositiveButton("حذف") { _, _ ->
                records.forEach { repo.deleteDebt(it.id) }
                if (selectedPerson == person) selectedPerson = null
                refresh()
                Toast.makeText(requireContext(), "تم حذف سجل $person", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.parseColor("#FCA5A5"))
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                }
                show()
            }
    }

    private fun confirmDeleteSingleRecord(record: DebtRecord) {
        AlertDialog.Builder(requireContext())
            .setTitle("تأكيد الحذف")
            .setMessage("هل تريد حذف سجل (${record.personName})؟")
            .setPositiveButton("حذف") { _, _ ->
                repo.deleteDebt(record.id)
                val remainingForPerson = repo.getAllDebts().none {
                    it.personName == record.personName && it.category == record.category
                }
                if (remainingForPerson) selectedPerson = null
                refresh()
                Toast.makeText(requireContext(), "تم حذف السجل", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.parseColor("#FCA5A5"))
                    getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
                }
                show()
            }
    }

    private fun exportSelectedPersonExcel() {
        val person = selectedPerson ?: return
        val cat = selectedCategory ?: return
        val records = repo.getAllDebts().filter { it.personName == person && it.category == cat }
        try {
            val path = ExportHelper.exportDebtPersonXlsx(requireContext(), repo, person, records)
            Toast.makeText(requireContext(), "تم حفظ Excel: $path", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "تعذر حفظ Excel: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun exportSelectedPersonPdf() {
        val person = selectedPerson ?: return
        val cat = selectedCategory ?: return
        val records = repo.getAllDebts().filter { it.personName == person && it.category == cat }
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
            textSize = if (isHeader) 12.5f else 12f
            if (isHeader) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(10, 10, 10, 10)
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
