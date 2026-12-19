package com.mg.reg.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.mg.reg.MainActivity
import com.mg.reg.R
import com.mg.reg.data.LedgerRepository

class HomeFragment : Fragment() {

    private lateinit var repo: LedgerRepository

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = LedgerRepository(requireContext())

        val main = activity as? MainActivity
        main?.setToolbarTitle("")

        val isLight = repo.getThemeMode() == 1 ||
            (repo.getThemeMode() == 0 &&
                (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_NO)

        val titleId = resources.getIdentifier("tvHomeAppTitle", "id", requireContext().packageName)
        if (titleId != 0) {
            view.findViewById<TextView>(titleId)?.apply {
                text = "Mg Reg"
                setTextColor(if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
            }
        }

        val cardColor = Color.parseColor(repo.getCardColorHex())

        fun findViewByName(vararg names: String): View? {
            for (name in names) {
                val id = resources.getIdentifier(name, "id", requireContext().packageName)
                if (id != 0) {
                    val found = view.findViewById<View>(id)
                    if (found != null) return found
                }
            }
            return null
        }

        fun styleCard(cardView: View?, title: String, onClick: () -> Unit) {
            if (cardView == null) return
            cardView.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 48f
                setColor(cardColor)
            }
            when (cardView) {
                is Button -> cardView.text = title
                is TextView -> cardView.text = title
                is ViewGroup -> {
                    for (i in 0 until cardView.childCount) {
                        val child = cardView.getChildAt(i)
                        if (child is TextView) {
                            child.text = title
                            child.setTextColor(Color.WHITE)
                            break
                        }
                    }
                }
            }
            cardView.setOnClickListener { onClick() }
        }

        val dailyCard = findViewByName("cardDailyEntry", "btnDailyEntry", "cardDaily", "btnDaily")
        val budgetsCard = findViewByName("cardBudgets", "btnBudgets", "cardBudget", "btnBudget")
        val shoppingCard = findViewByName("cardShopping", "btnShopping")
        val expensesCard = findViewByName("cardExpenses", "btnExpenses")
        val debtsCard = findViewByName("cardDebts", "btnDebts")

        styleCard(dailyCard, "المهام اليومية") {
            main?.navigateToSection(DailyEntryFragment(), "المهام اليومية")
        }
        styleCard(budgetsCard, "المبالغ المخصصة") {
            main?.navigateToSection(BudgetManagerFragment(), "المبالغ المخصصة")
        }
        styleCard(shoppingCard, "المشتريات") {
            main?.navigateToSection(ShoppingFragment(), "المشتريات")
        }
        styleCard(expensesCard, "المصروفات") {
            main?.navigateToSection(CumulativeExpensesFragment(), "المصروفات")
        }
        styleCard(debtsCard, "الديون") {
            main?.navigateToSection(DebtsFragment(), "الديون")
        }

        (view as? LinearLayout)?.let { root ->
            clearLegacyVersionText(root)
        }
    }

    private fun clearLegacyVersionText(group: ViewGroup) {
        for (i in 0 until group.childCount) {
            val child = group.getChildAt(i)
            if (child is TextView && child.text?.contains("0.10.0") == true) {
                child.text = child.text.toString().replace("0.10.0", "").trim()
            } else if (child is ViewGroup) {
                clearLegacyVersionText(child)
            }
        }
    }
}
