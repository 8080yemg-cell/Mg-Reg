package com.mg.reg.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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

        view.findViewById<TextView>(R.id.tvHomeAppTitle)?.apply {
            text = "Mg Reg"
            setTextColor(if (isLight) Color.parseColor("#0F172A") else Color.WHITE)
        }

        val cardColor = Color.parseColor(repo.getCardColorHex())

        fun setupCard(cardId: Int, title: String, onClick: () -> Unit) {
            val card = view.findViewById<LinearLayout>(cardId) ?: return
            card.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 48f
                setColor(cardColor)
            }
            for (i in 0 until card.childCount) {
                val child = card.getChildAt(i)
                if (child is TextView) {
                    child.text = title
                    child.setTextColor(Color.WHITE)
                    break
                }
            }
            card.setOnClickListener { onClick() }
        }

        setupCard(R.id.cardHomeDaily, "المهام اليومية") {
            main?.navigateToSection(DailyEntryFragment(), "المهام اليومية")
        }
        setupCard(R.id.cardHomeBudgets, "المبالغ المخصصة") {
            main?.navigateToSection(BudgetManagerFragment(), "المبالغ المخصصة")
        }
        setupCard(R.id.cardHomeShopping, "المشتريات") {
            main?.navigateToSection(ShoppingFragment(), "المشتريات")
        }
        setupCard(R.id.cardHomeExpenses, "المصروفات") {
            main?.navigateToSection(CumulativeExpensesFragment(), "المصروفات")
        }
        setupCard(R.id.cardHomeDebts, "الديون") {
            main?.navigateToSection(DebtsFragment(), "الديون")
        }
    }
}
