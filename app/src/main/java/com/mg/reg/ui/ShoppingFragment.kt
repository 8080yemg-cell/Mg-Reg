package com.mg.reg.ui

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Paint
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
import com.mg.reg.MainActivity
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository
import com.mg.reg.models.ShoppingItem
import com.mg.reg.models.ShoppingList
import com.mg.reg.utils.ExportHelper
import java.util.Calendar
import java.util.Locale

class ShoppingFragment : Fragment(), HierarchicalBackHandler {

    private lateinit var repo: LedgerRepository
    private lateinit var layoutOverview: LinearLayout
    private lateinit var layoutDetail: LinearLayout
    private lateinit var tvMonthHeader: TextView
    private lateinit var listsContainer: LinearLayout

    private lateinit var tvDetailTitle: TextView
    private lateinit var tvDetailTotal: TextView
    private lateinit var itemsTable: TableLayout

    private var currentYear = 0
    private var currentMonth = 0
    private var selectedList: ShoppingList? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_shopping, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        val now = Calendar.getInstance()
        currentYear = now.get(Calendar.YEAR)
        currentMonth = now.get(Calendar.MONTH) + 1

        layoutOverview = view.findViewById(R.id.layoutShoppingListOverview)
        layoutDetail = view.findViewById(R.id.layoutShoppingDetail)
        tvMonthHeader = view.findViewById(R.id.tvShoppingMonthHeader)
        listsContainer = view.findViewById(R.id.shoppingListsContainer)

        tvDetailTitle = view.findViewById(R.id.tvShoppingDetailTitle)
        tvDetailTotal = view.findViewById(R.id.tvShoppingDetailTotal)
        itemsTable = view.findViewById(R.id.shoppingItemsTable)

        val accent = Color.parseColor(repo.getAccentColorHex())
        view.findViewById<Button>(R.id.btnShoppingPrevMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 1) { currentMonth = 12; currentYear-- } else currentMonth--
                renderListsOverview()
            }
        }

        view.findViewById<Button>(R.id.btnShoppingNextMonth).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                if (currentMonth == 12) { currentMonth = 1; currentYear++ } else currentMonth++
                renderListsOverview()
            }
        }

        view.findViewById<Button>(R.id.btnCreateShoppingList).setOnClickListener {
            openCreateListDialog()
        }

        view.findViewById<Button>(R.id.btnAddShoppingItem).setOnClickListener {
            selectedList?.let { openAddOrEditItemDialog(it, existingItem = null) }
        }

        view.findViewById<Button>(R.id.btnShoppingExportExcel).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedList?.let { list ->
                    val items = repo.getItemsForShoppingList(list.id)
                    val total = items.sumOf { it.amount }
                    val path = try {
                        ExportHelper.exportShoppingListExcel(requireContext(), repo, list, total, items)
                    } catch (e: Exception) {
                        Toast.makeText(requireContext(), "تعذر التصدير: ${e.message}", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    Toast.makeText(requireContext(), "تم الحفظ في: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        view.findViewById<Button>(R.id.btnShoppingExportPdf).apply {
            setBackgroundColor(accent)
            setOnClickListener {
                selectedList?.let { list ->
                    val items = repo.getItemsForShoppingList(list.id)
                    val total = items.sumOf { it.amount }
                    val path = try {
                        ExportHelper.exportShoppingListPdf(requireContext(), repo, list, total, items)
                    } catch (e: Exception) {
                        Toast.makeText(requireContext(), "تعذر التصدير: ${e.message}", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    Toast.makeText(requireContext(), "تم الحفظ في: $path", Toast.LENGTH_LONG).show()
                }
            }
        }

        renderListsOverview()
    }

    override fun handleHierarchicalBack(): Boolean {
        if (selectedList != null) {
            selectedList = null
            layoutDetail.visibility = View.GONE
            layoutOverview.visibility = View.VISIBLE
            (activity as? MainActivity)?.setToolbarTitle("المشتريات")
            renderListsOverview()
            return true
        }
        return false
    }

    private fun isLightModeActive(): Boolean {
        val mode = repo.getThemeMode()
        return mode == 1 || (mode == 0 && (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_NO)
    }

    private fun renderListsOverview() {
        val monthName = repo.getArabicMonthName(currentMonth)
        tvMonthHeader.text = String.format(Locale.US, "المشتريات — %s %d", monthName, currentYear)
        tvMonthHeader.setTextColor(if (isLightModeActive()) Color.parseColor("#0F172A") else Color.WHITE)
        listsContainer.removeAllViews()

        val lists = repo.getShoppingListsForMonth(currentYear, currentMonth)
        if (lists.isEmpty()) {
            listsContainer.addView(
                TextView(requireContext()).apply {
                    text = "لا توجد قوائم مشتريات في شهر $monthName.\nاضغط (+ أضف قائمة مشتريات جديدة) لكتابة طلبات البيت أو فاتورة مشتريات."
                    gravity = Gravity.CENTER
                    setPadding(20, 48, 20, 20)
                    setTextColor(if (isLightModeActive()) Color.parseColor("#1E293B") else Color.WHITE)
                }
            )
            return
        }

        lists.forEach { list ->
            val items = repo.getItemsForShoppingList(list.id)
            val total = items.sumOf { it.amount }
            val boughtCount = items.count { it.isPurchased }

            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#1E293B"))
                setPadding(24, 22, 24, 22)
                setOnClickListener { openListDetail(list) }
                setOnLongClickListener {
                    openEditListDialog(list)
                    true
                }
            }

            val leftCol = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            leftCol.addView(TextView(requireContext()).apply {
                text = list.title
                textSize = 18f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
            })
            leftCol.addView(TextView(requireContext()).apply {
                text = String.format(Locale.US, "الأصناف: %d (تم شراء %d)  |  %s", items.size, boughtCount, list.dateText)
                textSize = 12f
                setTextColor(Color.parseColor("#E2E8F0"))
            })

            val totalTv = TextView(requireContext()).apply {
                text = repo.formatNumber(total)
                textSize = 19f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#6EE7B7"))
            }

            card.addView(leftCol)
            card.addView(totalTv)

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 12 }
            listsContainer.addView(card, params)
        }
    }

    private fun openListDetail(list: ShoppingList) {
        selectedList = list
        layoutOverview.visibility = View.GONE
        layoutDetail.visibility = View.VISIBLE
        (activity as? MainActivity)?.setToolbarTitle(list.title)
        refreshListDetail()
    }

    private fun refreshListDetail() {
        val list = selectedList ?: return
        val items = repo.getItemsForShoppingList(list.id)
        val total = items.sumOf { it.amount }

        tvDetailTitle.text = "${list.title} (${list.dateText})"
        tvDetailTitle.setTextColor(if (isLightModeActive()) Color.parseColor("#0F172A") else Color.WHITE)
        tvDetailTotal.text = repo.formatNumber(total)

        itemsTable.removeAllViews()
        val headers = listOf("م", "الصنف / المشتريات", "المبلغ", "الحالة", "التاريخ", "حذف")
        val headerRow = TableRow(requireContext()).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(Color.parseColor(repo.getAccentColorHex()))
        }
        headers.forEach { h ->
            headerRow.addView(makeCell(h, isHeader = true, color = Color.WHITE))
        }
        itemsTable.addView(headerRow)

        items.forEachIndexed { idx, item ->
            val row = TableRow(requireContext()).apply {
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                setBackgroundColor(if (idx % 2 == 0) Color.parseColor("#162436") else Color.parseColor("#0F172A"))
                setOnClickListener {
                    repo.upsertShoppingItem(item.copy(isPurchased = !item.isPurchased))
                    refreshListDetail()
                }
                setOnLongClickListener {
                    openAddOrEditItemDialog(list, existingItem = item)
                    true
                }
            }
            val nameCell = makeCell(item.name, color = if (item.isPurchased) Color.parseColor("#94A3B8") else Color.WHITE)
            if (item.isPurchased) {
                nameCell.paintFlags = nameCell.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
            val statusText = if (item.isPurchased) "✓ تم" else "مطلوب"
            val statusColor = if (item.isPurchased) Color.parseColor("#4ADE80") else Color.parseColor("#FBBF24")

            row.addView(makeCell(String.format(Locale.US, "%d", idx + 1)))
            row.addView(nameCell)
            row.addView(makeCell(if (item.amount > 0.0) repo.formatNumber(item.amount) else "0", color = Color.parseColor("#6EE7B7")))
            row.addView(makeCell(statusText, color = statusColor))
            row.addView(makeCell(item.dateText))

            val delBtn = TextView(requireContext()).apply {
                text = "✕"
                setTextColor(Color.parseColor("#F87171"))
                gravity = Gravity.CENTER
                setPadding(16, 12, 16, 12)
                setOnClickListener {
                    repo.deleteShoppingItem(item.id)
                    refreshListDetail()
                }
            }
            row.addView(delBtn)
            itemsTable.addView(row)
        }
    }

    private fun makeCell(text: String, isHeader: Boolean = false, color: Int = Color.WHITE): TextView {
        return TextView(requireContext()).apply {
            this.text = text
            setTextColor(color)
            textSize = if (isHeader) 14f else 13f
            if (isHeader) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            minWidth = 120
            setPadding(12, 12, 12, 12)
        }
    }

    private fun openCreateListDialog() {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم القائمة (مثال: طلبات البيت / فاتورة السوبرماركت)"
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(repo.getTodayFormatted())
        }
        box.addView(etTitle)
        box.addView(etDate)

        AlertDialog.Builder(requireContext())
            .setTitle("إضافة قائمة مشتريات جديدة")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val raw = etTitle.text.toString().trim()
                val title = if (raw.isEmpty()) "قائمة مشتريات ${repo.getShoppingListsForMonth(currentYear, currentMonth).size + 1}" else raw
                val created = ShoppingList(
                    id = System.currentTimeMillis(),
                    year = currentYear,
                    month = currentMonth,
                    title = title,
                    dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() }
                )
                repo.addOrUpdateShoppingList(created)
                openListDetail(created)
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

    private fun openEditListDialog(list: ShoppingList) {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }
        val etTitle = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم القائمة"
            setText(list.title)
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(list.dateText)
        }
        box.addView(etTitle)
        box.addView(etDate)

        AlertDialog.Builder(requireContext())
            .setTitle("تعديل قائمة المشتريات")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val newTitle = etTitle.text.toString().trim()
                if (newTitle.isNotEmpty()) {
                    val updated = list.copy(
                        title = newTitle,
                        dateText = etDate.text.toString().trim().ifBlank { list.dateText }
                    )
                    repo.addOrUpdateShoppingList(updated)
                    if (selectedList?.id == list.id) {
                        selectedList = updated
                        (activity as? MainActivity)?.setToolbarTitle(updated.title)
                        refreshListDetail()
                    }
                    renderListsOverview()
                }
            }
            .setNeutralButton("حذف القائمة") { _, _ ->
                repo.deleteShoppingList(list.id)
                if (selectedList?.id == list.id) {
                    selectedList = null
                    layoutDetail.visibility = View.GONE
                    layoutOverview.visibility = View.VISIBLE
                }
                renderListsOverview()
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

    private fun openAddOrEditItemDialog(list: ShoppingList, existingItem: ShoppingItem?) {
        val box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 16)
        }

        val etName = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "اسم الصنف / المشتريات (اختياري - يرقّم تلقائياً)"
            setText(existingItem?.name ?: "")
        }
        val etAmount = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "المبلغ (اختياري — الافتراضي 0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (existingItem != null && existingItem.amount > 0.0) repo.formatNumber(existingItem.amount) else "")
        }
        val etDate = EditText(requireContext()).apply {
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            hint = "التاريخ (DD / MM / YYYY)"
            setText(existingItem?.dateText ?: repo.getTodayFormatted())
        }

        box.addView(etName)
        box.addView(etAmount)
        box.addView(etDate)

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (existingItem == null) "إضافة مشتريات إلى (${list.title})" else "تعديل الصنف")
            .setView(box)
            .setPositiveButton("حفظ وإغلاق", null)
            .setNeutralButton(if (existingItem == null) "حفظ + إضافة" else "حذف", null)
            .setNegativeButton("إلغاء", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.WHITE)

            fun saveCurrent(): Boolean {
                val rawName = etName.text.toString().trim()
                val amount = etAmount.text.toString().trim().toDoubleOrNull() ?: 0.0
                if (rawName.isEmpty() && amount <= 0.0) {
                    Toast.makeText(requireContext(), "اكتب اسم الصنف أو المبلغ", Toast.LENGTH_SHORT).show()
                    return false
                }
                val currentCount = repo.getItemsForShoppingList(list.id).size
                val finalName = if (rawName.isEmpty()) "${currentCount + 1}" else rawName
                val nowStamp = repo.getCurrentSystemTimestamp()

                repo.upsertShoppingItem(
                    ShoppingItem(
                        id = existingItem?.id ?: System.currentTimeMillis(),
                        listId = list.id,
                        name = finalName,
                        amount = amount,
                        isPurchased = existingItem?.isPurchased ?: false,
                        dateText = etDate.text.toString().trim().ifBlank { repo.getTodayFormatted() },
                        recordedAt = existingItem?.recordedAt ?: nowStamp
                    )
                )
                refreshListDetail()
                return true
            }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (saveCurrent()) dialog.dismiss()
            }

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                if (existingItem == null) {
                    if (saveCurrent()) {
                        etName.text.clear()
                        etAmount.text.clear()
                        etName.requestFocus()
                        Toast.makeText(requireContext(), "تمت الإضافة — أضف الصنف التالي", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    repo.deleteShoppingItem(existingItem.id)
                    refreshListDetail()
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }
}
