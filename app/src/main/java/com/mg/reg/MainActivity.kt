package com.mg.reg

import android.app.AlertDialog
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import com.google.android.material.navigation.NavigationView
import com.mg.reg.data.LedgerRepository
import com.mg.reg.ui.BudgetManagerFragment
import com.mg.reg.ui.DailyEntryFragment
import com.mg.reg.ui.DebtsFragment
import com.mg.reg.utils.ExportHelper
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var repo: LedgerRepository
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderDate: TextView

    private val restorePickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    val input = contentResolver.openInputStream(uri)
                    val text = BufferedReader(InputStreamReader(input)).use { it.readText() }
                    if (repo.importFullBackupJson(text)) {
                        Toast.makeText(this, "تمت استعادة النسخة الاحتياطية بنجاح", Toast.LENGTH_LONG).show()
                        openScreen(DailyEntryFragment(), "دفتر حسابات اليوم")
                    } else {
                        Toast.makeText(this, "ملف النسخة الاحتياطية غير صالح", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this, "خطأ أثناء الاستعادة: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        repo = LedgerRepository(this)
        applySavedTheme(repo.getThemeMode())
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        drawerLayout = findViewById(R.id.drawerLayout)
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvHeaderDate = findViewById(R.id.tvHeaderDate)
        tvHeaderDate.text = "MG Reg  •  ${repo.getTodayFormatted()}"

        // ضبط أبعاد الواجهة أسفل شريط الحالة وفوق شريط التنقل (لحل تداخل الشريط العلوي)
        val mainContentRoot = findViewById<LinearLayout>(R.id.mainContentRoot)
        val navView = findViewById<NavigationView>(R.id.navigationView)

        ViewCompat.setOnApplyWindowInsetsListener(mainContentRoot) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            windowInsets
        }

        ViewCompat.setOnApplyWindowInsetsListener(navView) { view, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, insets.top, 0, insets.bottom)
            windowInsets
        }

        findViewById<Button>(R.id.btnOpenDrawer).setOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

        findViewById<Button>(R.id.btnQuickSettings).setOnClickListener {
            showSettingsDialog()
        }

        navView.setNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_daily -> openScreen(DailyEntryFragment(), "دفتر حسابات اليوم")
                R.id.nav_budgets -> openScreen(BudgetManagerFragment(), "المبالغ المخصصة والمصروفات")
                R.id.nav_debts_owed_to_me -> openScreen(DebtsFragment.newInstance("LENT"), "الديون (لي عند الناس)")
                R.id.nav_debts_i_owe -> openScreen(DebtsFragment.newInstance("BORROWED"), "الالتزامات (ديون عليّ)")
                R.id.nav_settings -> showSettingsDialog()
                R.id.nav_backup -> performBackup()
                R.id.nav_restore -> restorePickerLauncher.launch(arrayOf("application/json", "*/*"))
                R.id.nav_about -> showAboutDialog()
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        if (savedInstanceState == null) {
            openScreen(DailyEntryFragment(), "دفتر حسابات اليوم")
        }
    }

    private fun openScreen(fragment: Fragment, title: String) {
        tvHeaderTitle.text = title
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    private fun applySavedTheme(mode: Int) {
        when (mode) {
            1 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            2 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
    }

    private fun showSettingsDialog() {
        val options = arrayOf("سمة النظام التلقائية", "السمة الفاتحة (نهاري)", "السمة الداكنة (ليلي)")
        AlertDialog.Builder(this)
            .setTitle("الضبط والسمات")
            .setSingleChoiceItems(options, repo.getThemeMode()) { dialog, which ->
                repo.setThemeMode(which)
                applySavedTheme(which)
                dialog.dismiss()
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun performBackup() {
        try {
            val json = repo.exportFullBackupJson()
            val fileName = "MG_Reg_Backup_${System.currentTimeMillis()}.json"
            val path = ExportHelper.saveBackupToDownloads(this, fileName, json)
            Toast.makeText(this, "تم حفظ النسخة الاحتياطية في: $path", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "فشل النسخ الاحتياطي: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun showAboutDialog() {
        AlertDialog.Builder(this)
            .setTitle("حول تطبيق MG Reg")
            .setMessage("تطبيق MG Reg لإدارة الحسابات اليومية والميزانيات والديون.\n\nرقم الإصدار: 2.0\nالمطور: MG")
            .setPositiveButton("موافق", null)
            .show()
    }
}
