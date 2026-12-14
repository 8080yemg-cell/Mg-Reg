package com.mg.reg.ui

import android.graphics.Color
import android.graphics.Typeface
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

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val repo = LedgerRepository(requireContext())
        val cardColor = Color.parseColor(repo.getCardColorHex())

        val devSig = view.findViewById<TextView>(R.id.tvDeveloperSignature)
        devSig.typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC)

        val cards = listOf(
            view.findViewById<LinearLayout>(R.id.cardHomeDaily),
            view.findViewById<LinearLayout>(R.id.cardHomeBudgets),
            view.findViewById<LinearLayout>(R.id.cardHomeExpenses),
            view.findViewById<LinearLayout>(R.id.cardHomeDebts)
        )

        cards.forEach { card ->
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 56f
                setColor(cardColor)
            }
            card.background = bg
        }

        val activity = requireActivity() as MainActivity
        view.findViewById<LinearLayout>(R.id.cardHomeDaily).setOnClickListener {
            activity.navigateToSection(DailyEntryFragment(), "الإدخال اليومي")
        }
        view.findViewById<LinearLayout>(R.id.cardHomeBudgets).setOnClickListener {
            activity.navigateToSection(BudgetManagerFragment(), "المبالغ المخصصة")
        }
        view.findViewById<LinearLayout>(R.id.cardHomeExpenses).setOnClickListener {
            activity.navigateToSection(CumulativeExpensesFragment(), "المصروفات")
        }
        view.findViewById<LinearLayout>(R.id.cardHomeDebts).setOnClickListener {
            activity.navigateToSection(DebtsFragment(), "الديون")
        }
    }
}
