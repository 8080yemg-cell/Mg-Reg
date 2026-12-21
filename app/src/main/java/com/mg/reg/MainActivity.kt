package com.mg.reg

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.text.Spannable
import android.text.SpannableString
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import androidx.core.content.res.ResourcesCompat
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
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
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.material.navigation.NavigationView
import com.mg.reg.data.LedgerRepository
import com.mg.reg.ui.BudgetManagerFragment
import com.mg.reg.ui.CumulativeExpensesFragment
import com.mg.reg.ui.DailyEntryFragment
import com.mg.reg.ui.DebtsFragment
import com.mg.reg.ui.HierarchicalBackHandler
import com.mg.reg.ui.HomeFragment
import com.mg.reg.ui.ShoppingFragment
import com.mg.reg.utils.ExportHelper
import com.mg.reg.utils.GoogleDriveSyncHelper
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var mainContentRoot: LinearLayout
    private lateinit var topAppBar: LinearLayout
    private lateinit var repo: LedgerRepository
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderDate: TextView
    private lateinit var btnBottomBack: Button
    private lateinit var tvBottomHint: TextView

    private lateinit var googleSignInClient: GoogleSignInClient
    private var isUnlocked = false

    private val googleSignInLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                Toast.makeText(this, "تم تسجيل الدخول: ${account.email}", Toast.LENGTH_LONG).show()
                showGoogleSyncDialog()
            } catch (e: ApiException) {
                Toast.makeText(
                    this,
                    "تعذر تسجيل الدخول بـ Google (رمز ${e.statusCode}). تأكد من إضافة SHA-1 و Google Drive API.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    private val restorePickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    val input = contentResolver.openInputStream(uri)
                    val text = BufferedReader(InputStreamReader(input)).use { it.readText() }
                    if (repo.importFullBackupJson(text)) {
                        Toast.makeText(this, "تمت استعادة النسخة الاحتياطية بنجاح", Toast.LENGTH_LONG).show()
                        navigateToHome()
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
        val prefs = getSharedPreferences("mg_reg_theme_prefs", MODE_PRIVATE)
        val isInitialized = prefs.getBoolean("theme_initialized_v0100", false)
        val activeMode = if (!isInitialized) {
            prefs.edit().putBoolean("theme_initialized_v0100", true).apply()
            val defaultMode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) 0 else 2
            repo.setThemeMode(defaultMode)
            defaultMode
        } else {
            repo.getThemeMode()
        }
        applySavedTheme(activeMode)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(GoogleDriveSyncHelper.DRIVE_APPDATA_SCOPE))
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        drawerLayout = findViewById(R.id.drawerLayout)
        mainContentRoot = findViewById(R.id.mainContentRoot)
        topAppBar = findViewById(R.id.topAppBar)
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvHeaderDate = findViewById(R.id.tvHeaderDate)
        btnBottomBack = findViewById(R.id.btnBottomBack)
        tvBottomHint = findViewById(R.id.tvBottomHint)

        tvHeaderDate.text = repo.getTodayFormatted()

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

        btnBottomBack.setOnClickListener {
            performHierarchicalBack()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    performHierarchicalBack()
                }
            }
        })

        navView.setNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> navigateToHome()
                R.id.nav_daily -> navigateToSection(DailyEntryFragment(), "المهام اليومية")
                R.id.nav_budgets -> navigateToSection(BudgetManagerFragment(), "المبالغ المخصصة")
                R.id.nav_shopping -> navigateToSection(ShoppingFragment(), "المشتريات")
                R.id.nav_expenses -> navigateToSection(CumulativeExpensesFragment(), "المصروفات")
                R.id.nav_debts -> navigateToSection(DebtsFragment(), "الديون")
                R.id.nav_save_folder -> showSaveFolderDialog()
                R.id.nav_google_sync -> showGoogleSyncDialog()
                R.id.nav_settings -> showSettingsMenuDialog()
                R.id.nav_backup -> showBackupOptionsDialog()
                R.id.nav_restore -> restorePickerLauncher.launch(arrayOf("application/json", "*/*"))
                R.id.nav_about -> showAboutDialog()
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        if (savedInstanceState == null) {
            navigateToHome()
        }

        checkAppLock()
    }

    fun setToolbarTitle(title: String) {
        tvHeaderTitle.text = title
        tvBottomHint.text = title
    }

    fun navigateToHome() {
        tvHeaderTitle.text = ""
        tvBottomHint.text = "الرئيسية — اضغط رجوع للخروج"
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, HomeFragment())
            .commit()
    }

    fun navigateToSection(fragment: Fragment, title: String) {
        tvHeaderTitle.text = title
        tvBottomHint.text = "$title — رجوع إلى الرئيسية"
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    private fun performHierarchicalBack() {
        val currentFragment = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        if (currentFragment is HomeFragment) {
            finish()
            return
        }
        if (currentFragment is HierarchicalBackHandler) {
            val handledInside = currentFragment.handleHierarchicalBack()
            if (handledInside) return
        }
        navigateToHome()
    }

    private fun AlertDialog.Builder.showWhiteButtons(): AlertDialog {
        val dlg = this.create()
        dlg.setOnShowListener {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.WHITE)
            dlg.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.WHITE)
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(Color.WHITE)
        }
        dlg.show()
        return dlg
    }

    private fun showGoogleSyncDialog() {
        val account = GoogleSignIn.getLastSignedInAccount(this)
        if (account == null) {
            AlertDialog.Builder(this)
                .setTitle("المزامنة السحابية عبر Google")
                .setMessage("سجّل الدخول بحساب Google لحفظ واستعادة سجل عملياتك في مساحة التطبيق السحابية الخاصة على Google Drive.")
                .setPositiveButton("تسجيل الدخول بحساب Google") { _, _ ->
                    googleSignInLauncher.launch(googleSignInClient.signInIntent)
                }
                .setNegativeButton("إلغاء", null)
                .showWhiteButtons()
        } else {
            val options = arrayOf(
                "رفع وحفظ السجلات الآن إلى Google Drive",
                "استعادة السجلات من Google Drive",
                "تسجيل الخروج (${account.email})"
            )
            AlertDialog.Builder(this)
                .setTitle("حساب Google المتصل: ${account.email}")
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> {
                            Thread {
                                try {
                                    val json = repo.exportFullBackupJson()
                                    val msg = GoogleDriveSyncHelper.uploadBackup(this, account, json)
                                    runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
                                } catch (e: Exception) {
                                    runOnUiThread { Toast.makeText(this, e.message, Toast.LENGTH_LONG).show() }
                                }
                            }.start()
                        }
                        1 -> {
                            Thread {
                                try {
                                    val json = GoogleDriveSyncHelper.downloadBackup(this, account)
                                    val ok = repo.importFullBackupJson(json)
                                    runOnUiThread {
                                        if (ok) {
                                            Toast.makeText(this, "تمت استعادة البيانات من Google Drive بنجاح", Toast.LENGTH_LONG).show()
                                            navigateToHome()
                                        } else {
                                            Toast.makeText(this, "تعذر قراءة النسخة السحابية", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                } catch (e: Exception) {
                                    runOnUiThread { Toast.makeText(this, e.message, Toast.LENGTH_LONG).show() }
                                }
                            }.start()
                        }
                        2 -> {
                            googleSignInClient.signOut().addOnCompleteListener {
                                Toast.makeText(this, "تم تسجيل الخروج من Google", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                .setNegativeButton("إغلاق", null)
                .showWhiteButtons()
        }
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
                    if (fallbackToPin) showPinUnlockDialog() else finish()
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("قفل تطبيق Mg Reg")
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
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        AlertDialog.Builder(this)
            .setTitle("تطبيق Mg Reg مقفل")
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
            .showWhiteButtons()
    }

    private fun applyAccentColor() {
        val color = Color.parseColor(repo.getAccentColorHex())
        topAppBar.setBackgroundColor(color)
    }

    private fun applySavedTheme(mode: Int) {
        when (mode) {
            0 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            1 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            2 -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
    }

    private fun showSettingsMenuDialog() {
        val items = arrayOf(
            "1. وضع السمة (تلقائي / نهاري / ليلي)",
            "2. تخصيص لون المستطيلات والأقسام",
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
            .showWhiteButtons()
    }

    private fun showThemeModeDialog() {
        val options = arrayOf("السمة التلقائية (مع النظام)", "السمة الفاتحة (نهاري)", "السمة الداكنة (ليلي)")
        AlertDialog.Builder(this)
            .setTitle("اختيار وضع السمة")
            .setSingleChoiceItems(options, repo.getThemeMode()) { dialog, which ->
                repo.setThemeMode(which)
                applySavedTheme(which)
                dialog.dismiss()
            }
            .setNegativeButton("إلغاء", null)
            .showWhiteButtons()
    }

    private fun showColorPaletteDialog() {
        val colorNames = arrayOf(
            "الأخضر الزمردي (الافتراضي للمستطيلات)",
            "الأخضر الغابي الداكن",
            "الأزرق الملكي",
            "البنفسجي الداكن",
            "العنابي",
            "الرمادي الفحمي"
        )
        val cardHexes = arrayOf(
            "#1E8E6E",
            "#15803D",
            "#1D4ED8",
            "#6D28D9",
            "#9F1239",
            "#334155"
        )
        val topHexes = arrayOf(
            "#163A5F",
            "#14532D",
            "#1E3A8A",
            "#4C1D95",
            "#881337",
            "#0F172A"
        )
        val currentIdx = cardHexes.indexOf(repo.getCardColorHex()).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("تخصيص ألوان الواجهة والمستطيلات")
            .setSingleChoiceItems(colorNames, currentIdx) { dialog, which ->
                repo.setCardColorHex(cardHexes[which])
                repo.setAccentColorHex(topHexes[which])
                applyAccentColor()
                recreate()
                dialog.dismiss()
            }
            .setNegativeButton("إلغاء", null)
            .showWhiteButtons()
    }

    private fun showConfigurePinDialog() {
        val currentPin = repo.getAppPin()
        val etPin = EditText(this).apply {
            hint = "اكتب رمز PIN جديد (اتركه فارغاً لإلغاء القفل)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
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
            .showWhiteButtons()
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


    private fun showSaveFolderDialog() {
        val currentUri = repo.getBackupTreeUri()
        val currentLabel = if (currentUri.isBlank()) {
            "التنزيلات (Download — الافتراضي)"
        } else {
            "مجلد مخصص مختار"
        }
        val tv = TextView(this).apply {
            text = "مجلد الحفظ الحالي للتقارير (PDF / Excel) والنسخ الاحتياطية:\n\n$currentLabel"
            setPadding(48, 28, 48, 12)
            textSize = 15f
            setTextColor(Color.WHITE)
        }
        AlertDialog.Builder(this)
            .setTitle("مجلد الحفظ")
            .setView(tv)
            .setPositiveButton("تغيير المجلد") { _, _ ->
                folderPickerLauncher.launch(null)
            }
            .setNeutralButton("إعادة إلى التنزيلات") { _, _ ->
                repo.setBackupTreeUri("")
                Toast.makeText(this, "تم ضبط مجلد الحفظ على التنزيلات (Download)", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إغلاق", null)
            .showWhiteButtons()
    }

    private fun showBackupOptionsDialog() {
        val options = arrayOf(
            "حفظ مباشر في مجلد التنزيلات (Downloads - الافتراضي)",
            "حفظ في المجلد المخصص المختار",
            "اختيار / تغيير مجلد الحفظ المخصص"
        )
        AlertDialog.Builder(this)
            .setTitle("النسخ الاحتياطي المحلي للسجلات")
            .setItems(options) { _, which ->
                val json = repo.exportFullBackupJson()
                val fileName = "MG_Reg_0.12.0_Backup_${System.currentTimeMillis()}.json"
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
            .showWhiteButtons()
    }

    private class CustomTypefaceSpan(private val customTypeface: Typeface) :
    android.text.style.MetricAffectingSpan() {
    override fun updateDrawState(tp: android.text.TextPaint) {
        apply(tp)
    }

    override fun updateMeasureState(tp: android.text.TextPaint) {
        apply(tp)
    }

    private fun apply(paint: android.text.TextPaint) {
        val oldStyle = paint.typeface?.style ?: Typeface.NORMAL
        val fake = oldStyle and customTypeface.style.inv()
        if (fake and Typeface.BOLD != 0) paint.isFakeBoldText = true
        if (fake and Typeface.ITALIC != 0) paint.textSkewX = -0.25f
        paint.typeface = customTypeface
    }
}

private fun loadLaurenTypeface(): Typeface {
    val fromRes = try {
        val resId = resources.getIdentifier("lauren", "font", packageName)
        if (resId != 0) androidx.core.content.res.ResourcesCompat.getFont(this, resId) else null
    } catch (_: Exception) {
        null
    }
    if (fromRes != null) return fromRes

    return try {
        Typeface.createFromAsset(assets, "fonts/lauren.ttf")
    } catch (_: Exception) {
        Typeface.create("cursive", Typeface.BOLD_ITALIC)
    }
}

private fun applyLaurenSpan(spannable: SpannableString, target: String, laurenFace: Typeface) {
    var start = spannable.toString().indexOf(target)
    while (start >= 0) {
        val end = start + target.length
        spannable.setSpan(
            CustomTypefaceSpan(laurenFace),
            start,
            end,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        start = spannable.toString().indexOf(target, end)
    }
}

private class CustomTypefaceSpan(private val customTypeface: Typeface) : MetricAffectingSpan() {
        override fun updateDrawState(tp: TextPaint) {
            apply(tp)
        }

        override fun updateMeasureState(tp: TextPaint) {
            apply(tp)
        }

        private fun apply(paint: TextPaint) {
            val oldStyle = paint.typeface?.style ?: Typeface.NORMAL
            val fake = oldStyle and customTypeface.style.inv()
            if (fake and Typeface.BOLD != 0) paint.isFakeBoldText = true
            if (fake and Typeface.ITALIC != 0) paint.textSkewX = -0.25f
            paint.typeface = customTypeface
        }
    }

    private fun loadLaurenTypeface(): Typeface {
        val fromRes = try {
            val resId = resources.getIdentifier("lauren", "font", packageName)
            if (resId != 0) ResourcesCompat.getFont(this, resId) else null
        } catch (_: Exception) {
            null
        }
        if (fromRes != null) return fromRes

        return try {
            Typeface.createFromAsset(assets, "fonts/lauren.ttf")
        } catch (_: Exception) {
            Typeface.create("cursive", Typeface.BOLD_ITALIC)
        }
    }

    private fun applyLaurenSpan(spannable: SpannableString, target: String, laurenFace: Typeface) {
        var start = spannable.toString().indexOf(target)
        while (start >= 0) {
            val end = start + target.length
            spannable.setSpan(
                CustomTypefaceSpan(laurenFace),
                start,
                end,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            start = spannable.toString().indexOf(target, end)
        }
    }

    private fun showAboutDialog() {
        val fullText =
            "تطبيق Mg Reg لإدارة الحسابات اليومية والمبالغ المخصصة والمشتريات والمصروفات والديون.\n\nرقم الإصدار: 0.12.6\nالمطور: MagedAlfaqih"
        val spannable = SpannableString(fullText)
        val laurenFace = loadLaurenTypeface()
        applyLaurenSpan(spannable, "Mg Reg", laurenFace)
        applyLaurenSpan(spannable, "MagedAlfaqih", laurenFace)

        val tvMsg = TextView(this).apply {
            text = spannable
            setPadding(48, 28, 48, 12)
            textSize = 15f
            setTextColor(Color.WHITE)
        }
        AlertDialog.Builder(this)
            .setTitle("حول تطبيق Mg Reg")
            .setView(tvMsg)
            .setPositiveButton("موافق", null)
            .showWhiteButtons()
    }
}
