package com.mg.reg

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.mg.reg.ui.DailyEntryFragment
import com.mg.reg.ui.SummaryExportFragment

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnDaily = findViewById<Button>(R.id.btnTabDaily)
        val btnSummary = findViewById<Button>(R.id.btnTabSummary)

        btnDaily.setOnClickListener { openFragment(DailyEntryFragment()) }
        btnSummary.setOnClickListener { openFragment(SummaryExportFragment()) }

        if (savedInstanceState == null) {
            openFragment(DailyEntryFragment())
        }
    }

    private fun openFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
