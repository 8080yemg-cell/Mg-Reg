package com.mg.reg

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import com.google.android.material.navigation.NavigationView
import com.mg.reg.data.LedgerRepository
import com.mg.reg.ui.BudgetManagerFragment
import com.mg.reg.ui.CumulativeExpensesFragment
import com.mg.reg.ui.DailyEntryFragment
import com.mg.reg.ui.DebtsFragment
import com.mg.reg.utils.ExportHelper
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var mainContentRoot: LinearLayout
    private lateinit var topAppBar: LinearLayout
    private lateinit var repo: LedgerRepository
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderDate: TextView

    private var isUnlocked = false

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

    private val folderPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                repo.setBackupTreeUri(uri.toString())
                Toast.makeText(this, "تم حفظ مجلد النسخ الاحتياطي المخصص", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        repo = LedgerRepository(this)
        applySavedTheme(repo.getThemeMode())
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        drawerLayout = findViewById(R.id.drawerLayout)
        mainContentRoot = findViewById(R.id.mainContentRoot)
        topAppBar = findViewById(R.id.topAppBar)
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvHeaderDate = findViewById(R.id.tvHeaderDate)
        tvHeaderDate.text = "MG Reg  •  ${repo.getTodayFormatted()}"

        applyAccentColor()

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
            showSettingsMenuDialog()
        }

        navView.setNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_daily -> openScreen(DailyEntryFragment(), "دفتر حسابات اليوم")
                R.id.nav_budgets -> openScreen(BudgetManagerFragment(), "المبالغ المخصصة")
                R.id.nav_expenses -> openScreen(CumulativeExpensesFragment(), "المصروفات التراكمية")
                R.id.nav_debts_owed_to_me -> openScreen(DebtsFragment.newInstance("LENT"), "الديون (لي عند الناس)")
                R.id.nav_debts_i_owe -> openScreen(DebtsFragment.newInstance("BORROWED"), "الالتزامات (ديون عليّ)")
                R.id.nav_settings -> showSettingsMenuDialog()
                R.id.nav_backup -> showBackupOptionsDialog()
                R.id.nav_restore -> restorePickerLauncher.launch(arrayOf("application/json", "*/*"))
                R.id.nav_about -> showAboutDialog()
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        if (savedInstanceState == null) {
            openScreen(DailyEntryFragment(), "دفتر حسابات اليوم")
        }

        checkAppLock()
    }

    private fun checkAppLock() {
        val pin = repo.getAppPin()
        val bio = repo.isBiometricEnabled()
        if (pin.isEmpty() && !bio) {
            isUnlocked = true
            return
        }
        if (isUnlocked) return

        mainContentRoot.visibility = View.INVISIBLE

        if (bio) {
            showBiometricPrompt(fallbackToPin = pin.isNotEmpty())
        } else if (pin.isNotEmpty()) {
            showPinUnlockDialog()
        }
    }

    private fun showBiometricPrompt(fallbackToPin: Boolean) {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    isUnlocked = true
                    mainContentRoot.visibility = View.VISIBLE
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (fallbackToPin) {
                        showPinUnlockDialog()
                    } else {
                        finish()
                    }
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("قفل تطبيق MG Reg")
            .setSubtitle("تحقق بالبصمة أو قفل الجهاز للمتابعة")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private fun showPinUnlockDialog() {
        val etPin = EditText(this).apply {
            hint = "أدخل رمز PIN أو كلمة المرور"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("تطبيق MG Reg مقفل")
            .setView(etPin)
            .setCancelable(false)
            .setPositiveButton("فتح") { _, _ ->
                if (etPin.text.toString() == repo.getAppPin()) {
                    isUnlocked = true
                    mainContentRoot.visibility = View.VISIBLE
                } else {
                    Toast.makeText(this, "رمز المرور غير صحيح", Toast.LENGTH_SHORT).show()
                    showPinUnlockDialog()
                }
            }
            .setNegativeButton("خروج") { _, _ -> finish() }
            .show()
    }

    private fun applyAccentColor() {
        val color = Color.parseColor(repo.getAccentColorHex())
        topAppBar.setBackgroundColor(color)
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

    private fun showSettingsMenuDialog() {
        val items = arrayOf(
            "1. وضع السمة (تلقائي / نهاري / ليلي)",
            "2. تخصيص الألوان (6 ألوان متعددة)",
            "3. تعيين أو إلغاء رمز PIN / كلمة مرور",
            "4. تفعيل أو إيقاف قفل البصمة / قفل الهاتف"
        )
        AlertDialog.Builder(this)
            .setTitle("الضبط والتخصيص والأمان")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showThemeModeDialog()
                    1 -> showColorPaletteDialog()
                    2 -> showConfigurePinDialog()
                    3 -> toggleBiometricLock()
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun showThemeModeDialog() {
        val options = arrayOf("سمة النظام التلقائية (الافتراضي)", "السمة الفاتحة (نهاري)", "السمة الداكنة (ليلي)")
        AlertDialog.Builder(this)
            .setTitle("اختيار وضع السمة")
            .setSingleChoiceItems(options, repo.getThemeMode()) { dialog, which ->
                repo.setThemeMode(which)
                applySavedTheme(which)
                dialog.dismiss()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showColorPaletteDialog() {
        val colorNames = arrayOf(
            "الأزرق الكلاسيكي (الافتراضي)",
            "الأخضر الزمردي",
            "البنفسجي الملكي",
            "العنابي الداكن",
            "البرتقالي المحروق",
            "الرمادي الفحمي"
        )
        val colorHexes = arrayOf(
            "#163A5F",
            "#0F766E",
            "#5B21B6",
            "#881337",
            "#9A3412",
            "#1E293B"
        )
        val currentIdx = colorHexes.indexOf(repo.getAccentColorHex()).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("تخصيص لون الواجهة")
            .setSingleChoiceItems(colorNames, currentIdx) { dialog, which ->
                repo.setAccentColorHex(colorHexes[which])
                applyAccentColor()
                recreate()
                dialog.dismiss()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showConfigurePinDialog() {
        val currentPin = repo.getAppPin()
        val etPin = EditText(this).apply {
            hint = "اكتب رمز PIN جديد (اتركه فارغاً لإلغاء القفل)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(currentPin)
        }
        AlertDialog.Builder(this)
            .setTitle("قفل التطبيق برمز PIN / كلمة مرور")
            .setView(etPin)
            .setPositiveButton("حفظ") { _, _ ->
                val newPin = etPin.text.toString().trim()
                repo.setAppPin(newPin)
                Toast.makeText(
                    this,
                    if (newPin.isEmpty()) "تم إلغاء قفل رمز المرور" else "تم تفعيل قفل التطبيق برمز المرور",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun toggleBiometricLock() {
        val next = !repo.isBiometricEnabled()
        repo.setBiometricEnabled(next)
        Toast.makeText(
            this,
            if (next) "تم تفعيل قفل البصمة / قفل الهاتف" else "تم إيقاف قفل البصمة",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun showBackupOptionsDialog() {
        val options = arrayOf(
            "حفظ مباشر في مجلد التنزيلات (Downloads - الافتراضي)",
            "حفظ في المجلد المخصص المختار",
            "اختيار / تغيير مجلد الحفظ المخصص"
        )
        AlertDialog.Builder(this)
            .setTitle("النسخ الاحتياطي للسجلات")
            .setItems(options) { _, which ->
                val json = repo.exportFullBackupJson()
                val fileName = "MG_Reg_Backup_${System.currentTimeMillis()}.json"
                when (which) {
                    0 -> {
                        val path = ExportHelper.saveBackupToDownloads(this, fileName, json)
                        Toast.makeText(this, "تم الحفظ في: $path", Toast.LENGTH_LONG).show()
                    }
                    1 -> {
                        val customUri = repo.getBackupTreeUri()
                        if (customUri.isBlank()) {
                            Toast.makeText(this, "يرجى اختيار مجلد أولاً من الخيار الثالث", Toast.LENGTH_SHORT).show()
                        } else {
                            val saved = ExportHelper.saveBackupToCustomFolder(this, customUri, fileName, json)
                            Toast.makeText(
                                this,
                                if (saved != null) "تم الحفظ في المجلد المخصص" else "تعذر الحفظ، أعد اختيار المجلد",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    2 -> folderPickerLauncher.launch(null)
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun showAboutDialog() {
        AlertDialog.Builder(this)
            .setTitle("حول تطبيق MG Reg")
            .setMessage("تطبيق MG Reg لإدارة الحسابات اليومية والمبالغ المخصصة والمصروفات والديون.\n\nرقم الإصدار: 3.0\nالمطور: MG")
            .setPositiveButton("موافق", null)
            .show()
    }
}
