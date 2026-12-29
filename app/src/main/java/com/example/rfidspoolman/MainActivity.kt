package com.example.rfidspoolman

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Ядро приложения: состояние, жизненный цикл, пересборка UI, настройки и лог.
// Локализация — в MainTexts.kt, действия кнопок — в MainActions.kt,
// потоковая запись — в FlowWrite.kt, сессии NFC — в NfcWrite.kt, диалоги — в MainDialogs.kt.

class MainActivity : AppCompatActivity() {

    internal val prefs by lazy { getSharedPreferences("rfid_spoolman_prefs", Context.MODE_PRIVATE) }
    internal lateinit var nfcManager: NfcSpoolManager
    internal var nfcAdapter: NfcAdapter? = null

    internal val logEntries = mutableListOf<String>()

    // Настройки
    internal var serverUrl: String = ""
    // Режим записи: 0 = 1 метка, 1 = 2 метки подряд, 2 = поток по 1 метке, 3 = поток по 2 метки
    internal var writeMode: Int = 0
    internal var themeMode: Int = 0 // 0=system, 1=dark, 2=light
    internal var showDonate: Boolean = true

    // Расширенные параметры
    internal var advDiameter: Double = 1.75
    internal var advDensity: Double = 1.24
    internal var advSpoolWeight: Int = 200
    internal var advFilamentName: String = ""
    internal var advPrice: Double = 0.0
    internal var advCustomSku: String = ""
    internal var advLocation: String = ""
    internal var advComment: String = ""
    internal var advForceNewFilament: Boolean = false

    // Состояние NFC
    internal enum class NfcMode { IDLE, WRITE, READ }
    internal var nfcMode: NfcMode = NfcMode.IDLE
    internal var pendingData: SpoolData? = null
    internal var pendingSku: String = ""
    internal var pendingSpoolId: Int? = null
    internal var remainingWrites: Int = 0

    // Состояние потоковой записи
    internal var flowActive: Boolean = false
    internal var flowPairSecond: Boolean = false
    internal var flowGroupsDone: Int = 0
    internal var flowBusy: Boolean = false
    internal var flowWriteTags: Boolean = true    // поток пишет метки
    internal var flowCreateSpools: Boolean = true // поток создаёт катушки в Spoolman
    internal var lastWriteTagKey: Int = -1
    internal var lastWriteTime: Long = 0
    internal var nfcDialog: AlertDialog? = null

    // Фото-пикер цвета
    internal var cameraLauncher: ActivityResultLauncher<Uri>? = null
    internal var galleryLauncher: ActivityResultLauncher<String>? = null
    internal var pendingCameraUri: Uri? = null

    // Индикатор состояния сервера (создаются в MainScreenBuilder)
    internal var statusDot: View? = null
    internal var statusText: TextView? = null

    // UI элементы
    internal lateinit var btnClear: Button
    internal lateinit var btnDefaults: Button
    internal lateinit var btnSettings: Button
    internal lateinit var lblFormat: TextView
    internal lateinit var spFormat: Spinner
    internal lateinit var lblVendor: TextView
    internal lateinit var actvVendor: AutoCompleteTextView
    internal lateinit var lblMaterial: TextView
    internal lateinit var spMaterial: Spinner
    internal lateinit var lblWeight: TextView
    internal lateinit var actvWeight: AutoCompleteTextView
    internal lateinit var lblColor: TextView
    internal lateinit var viewColorBox: View
    internal lateinit var etColorHex: EditText
    internal lateinit var btnAdvanced: Button
    internal lateinit var btnPhoto: Button
    internal lateinit var lblNozzle: TextView
    internal lateinit var etNozzleMin: EditText
    internal lateinit var etNozzleMax: EditText
    internal lateinit var lblBed: TextView
    internal lateinit var etBedMin: EditText
    internal lateinit var etBedMax: EditText
    internal lateinit var btnPrimaryAction: Button
    internal lateinit var btnReadTag: Button
    internal lateinit var btnFromSpoolman: Button
    internal lateinit var btnToRfid: Button
    internal lateinit var btnToSpoolman: Button
    internal lateinit var lblWriteMode: TextView
    internal lateinit var spWriteMode: Spinner
    internal lateinit var tvLogBox: TextView
    internal lateinit var btnDonate: Button

    internal val formats get() = MaterialsCatalog.formats
    internal val materials get() = MaterialsCatalog.materials
    internal val materialPresets get() = MaterialsCatalog.presets
    internal val materialDensities get() = MaterialsCatalog.densities
    internal var ui: UiFactory = UiFactory(this, false)


    override fun attachBaseContext(newBase: Context) {
        try {
            val config = Configuration(newBase.resources.configuration)
            if (config.fontScale > 1.0f) {
                config.fontScale = 1.0f
            }
            super.attachBaseContext(newBase.createConfigurationContext(config))
        } catch (_: Exception) {
            super.attachBaseContext(newBase)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CrashReporter.install(this)

        try {
            loadPrefs()

            nfcManager = NfcSpoolManager { msg ->
                runOnUiThread { appendLog(msg) }
            }
            nfcAdapter = try {
                NfcAdapter.getDefaultAdapter(this)
            } catch (_: Exception) {
                null
            }

            cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
                if (ok) pendingCameraUri?.let { showPhotoColorDialog(it) }
            }
            galleryLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                uri?.let { showPhotoColorDialog(it) }
            }

            pendingRestore = savedInstanceState
            buildMainUi()
            if (savedInstanceState == null) {
                applyDefaults(silentLog = true)
            }
            appendLog(AppStrings.logAppStarted)

            CrashReporter.showPreviousCrash(this)
        } catch (e: Exception) {
            CrashReporter.showErrorScreen(this, "Startup error: ${android.util.Log.getStackTraceString(e)}")
        }
    }

    internal fun loadPrefs() {
        AppStrings.isEnglish = prefs.getBoolean("is_english", false)
        serverUrl = prefs.getString("server_url", "") ?: ""
        // Миграция со старого "tag_count" на "write_mode"
        val savedMode = prefs.getInt("write_mode", -1)
        writeMode = if (savedMode >= 0) savedMode
        else if (prefs.getInt("tag_count", 1) == 2) 1 else 0
        themeMode = prefs.getInt("theme_mode", 0)
        showDonate = prefs.getBoolean("show_donate", true)
    }

    internal fun savePrefs() {
        prefs.edit()
            .putBoolean("is_english", AppStrings.isEnglish)
            .putString("server_url", serverUrl)
            .putInt("write_mode", writeMode)
            .putInt("theme_mode", themeMode)
            .putBoolean("show_donate", showDonate)
            .apply()
    }

    internal fun isDarkTheme(): Boolean {
        return when (themeMode) {
            1 -> true
            2 -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    internal fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // Состояние полей для восстановления после пересоздания активити (смена системной темы и т.п.)
    internal var pendingRestore: Bundle? = null

    internal fun buildMainUi() {
        val saved = pendingRestore
        pendingRestore = null
        val hasViews = ::etColorHex.isInitialized

        // Снимок значений: с живых вьюх при пересборке внутри той же активити,
        // либо из сохранённого состояния после пересоздания активити системой
        val snapFormat: Int = if (hasViews) spFormat.selectedItemPosition
        else saved?.getInt("f_format", 0) ?: 0
        val snapVendor: String = if (hasViews) actvVendor.text.toString()
        else saved?.getString("f_vendor") ?: ""
        val snapMaterial: Int = if (hasViews) spMaterial.selectedItemPosition
        else saved?.getInt("f_material", 0) ?: 0
        val snapWeight: String = if (hasViews) actvWeight.text.toString()
        else saved?.getString("f_weight") ?: "1000"
        val snapHex: String = if (hasViews) etColorHex.text.toString()
        else saved?.getString("f_hex") ?: ""
        val snapNMin: String = if (hasViews) etNozzleMin.text.toString()
        else saved?.getString("f_nmin") ?: ""
        val snapNMax: String = if (hasViews) etNozzleMax.text.toString()
        else saved?.getString("f_nmax") ?: ""
        val snapBMin: String = if (hasViews) etBedMin.text.toString()
        else saved?.getString("f_bmin") ?: ""
        val snapBMax: String = if (hasViews) etBedMax.text.toString()
        else saved?.getString("f_bmax") ?: ""
        val snapLog: List<String>? = if (hasViews) ArrayList(logEntries)
        else saved?.getStringArrayList("f_log")

        ui = UiFactory(this, isDarkTheme())
        MainScreenBuilder(this, ui).build()
        applyHexFieldTheme()
        checkServerStatus()

        // Возвращаем значения в пересобранные поля
        if (snapFormat in formats.indices) spFormat.setSelection(snapFormat, false)
        actvVendor.setText(snapVendor)
        if (snapMaterial in materials.indices) spMaterial.setSelection(snapMaterial, false)
        actvWeight.setText(snapWeight)
        etColorHex.setText(snapHex)
        updateColorPreview(snapHex)
        etNozzleMin.setText(snapNMin)
        etNozzleMax.setText(snapNMax)
        etBedMin.setText(snapBMin)
        etBedMax.setText(snapBMax)
        spWriteMode.setSelection(writeMode.coerceIn(0, 3), false)
        if (!snapLog.isNullOrEmpty()) {
            logEntries.clear()
            logEntries.addAll(snapLog)
        }
        tvLogBox.text = logEntries.takeLast(20).joinToString("\n")
        refreshVendorDropdownAdapter()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!::etColorHex.isInitialized) return
        outState.putInt("f_format", spFormat.selectedItemPosition)
        outState.putString("f_vendor", actvVendor.text.toString())
        outState.putInt("f_material", spMaterial.selectedItemPosition)
        outState.putString("f_weight", actvWeight.text.toString())
        outState.putString("f_hex", etColorHex.text.toString())
        outState.putString("f_nmin", etNozzleMin.text.toString())
        outState.putString("f_nmax", etNozzleMax.text.toString())
        outState.putString("f_bmin", etBedMin.text.toString())
        outState.putString("f_bmax", etBedMax.text.toString())
        outState.putStringArrayList("f_log", ArrayList(logEntries))
    }

    // Контекст с темой для системных диалогов: тёмный/светлый по текущей теме приложения
    internal fun themedDialogCtx(): Context = ContextThemeWrapper(
        this,
        if (isDarkTheme()) androidx.appcompat.R.style.Theme_AppCompat_Dialog
        else androidx.appcompat.R.style.Theme_AppCompat_Light_Dialog
    )

    // Приводим поле HEX-кода к текущей теме: текст, hint и фон заново
    internal fun applyHexFieldTheme() {
        val dark = isDarkTheme()
        etColorHex.setTextColor(if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A"))
        etColorHex.setHintTextColor(if (dark) Color.parseColor("#64748B") else Color.parseColor("#94A3B8"))
        etColorHex.background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(if (dark) Color.parseColor("#0F172A") else Color.parseColor("#FFFFFF"))
            setStroke(dp(1), if (dark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0"))
        }
    }

    internal fun refreshVendorDropdownAdapter() {
        val list = VendorManager.getAllVendors(this)
        val dark = isDarkTheme()
        val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val cCard = if (dark) Color.parseColor("#1E293B") else Color.WHITE

        actvVendor.setAdapter(object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, list) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = (convertView as? TextView) ?: TextView(this@MainActivity)
                tv.text = getItem(position) ?: ""
                tv.setTextColor(cText)
                tv.setBackgroundColor(cCard)
                tv.textSize = 13.5f
                tv.isSingleLine = true
                tv.minHeight = 0
                tv.minimumHeight = 0
                tv.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                tv.setPadding(dp(10), dp(4), dp(10), dp(4))
                return tv
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                return getView(position, convertView, parent)
            }
        })
    }

    internal fun updateColorPreview(hexRaw: String) {
        val clean = hexRaw.replace("#", "").trim()
        val parsed = try {
            if (clean.length == 6) Color.parseColor("#$clean") else Color.WHITE
        } catch (_: Exception) {
            Color.WHITE
        }
        val bg = viewColorBox.background as? GradientDrawable
        bg?.setColor(parsed)
    }

    internal fun clearFields() {
        actvVendor.setText("")
        spMaterial.setSelection(0, false)
        actvWeight.setText("")
        etColorHex.setText("FFFFFF")
        advDiameter = 1.75
        advDensity = 1.24
        advSpoolWeight = 200
        advFilamentName = ""
        advPrice = 0.0
        advCustomSku = ""
        advLocation = ""
        advComment = ""
        advForceNewFilament = false

        etNozzleMin.post {
            etNozzleMin.setText("")
            etNozzleMax.setText("")
            etBedMin.setText("")
            etBedMax.setText("")
        }
        appendLog(AppStrings.logCleared)
    }

    internal fun applyDefaults(silentLog: Boolean) {
        spFormat.setSelection(0)
        actvVendor.setText(VendorManager.getDefaultVendor(this))
        spMaterial.setSelection(0)
        actvWeight.setText("1000")
        etColorHex.setText("FFFFFF")
        etNozzleMin.setText("200")
        etNozzleMax.setText("220")
        etBedMin.setText("55")
        etBedMax.setText("65")
        advDiameter = 1.75
        advDensity = 1.24
        advSpoolWeight = 200
        advFilamentName = ""
        advPrice = 0.0
        advCustomSku = ""
        advLocation = ""
        advComment = ""
        advForceNewFilament = false
        if (!silentLog) {
            appendLog(AppStrings.logDefaultsApplied)
        }
    }

    internal fun collectSpoolData(): SpoolData {
        val fmt = formats[spFormat.selectedItemPosition]
        val vendor = actvVendor.text.toString().trim().ifEmpty { VendorManager.getDefaultVendor(this) }
        val mat = materials[spMaterial.selectedItemPosition]
        val hex = etColorHex.text.toString().trim().ifEmpty { "FFFFFF" }.padStart(6, '0').take(6)
        val weight = actvWeight.text.toString().trim().toIntOrNull() ?: 1000
        val nMin = etNozzleMin.text.toString().trim().toIntOrNull() ?: 200
        val nMax = etNozzleMax.text.toString().trim().toIntOrNull() ?: 220
        val bMin = etBedMin.text.toString().trim().toIntOrNull() ?: 55
        val bMax = etBedMax.text.toString().trim().toIntOrNull() ?: 65

        return SpoolData(
            format = fmt,
            vendor = vendor,
            material = mat,
            colorHex = hex,
            weightGrams = weight,
            nozzleMin = nMin,
            nozzleMax = nMax,
            bedMin = bMin,
            bedMax = bMax,
            diameter = advDiameter,
            density = advDensity,
            spoolWeight = advSpoolWeight,
            filamentName = advFilamentName,
            price = advPrice,
            customSku = advCustomSku,
            location = advLocation,
            comment = advComment,
            forceNewFilament = advForceNewFilament
        )
    }

    override fun onResume() {
        super.onResume()
        val adapter = nfcAdapter ?: return
        try {
            val intent = Intent(this, MainActivity::class.java).apply {
                setPackage(packageName)
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getActivity(this, 0, intent, flags)
            val filters = arrayOf(IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED))
            adapter.enableForegroundDispatch(this, pendingIntent, filters, null)
        } catch (e: Exception) {
            appendLog("NFC dispatch warning: ${e.message}")
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            nfcAdapter?.disableForegroundDispatch(this)
        } catch (_: Exception) {
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (nfcMode == NfcMode.IDLE) return

        val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        if (tag == null) return

        // Обработка метки — в NfcWrite.kt
        handleNfcTag(tag)
    }

    internal fun appendLog(message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        logEntries.add("[$ts] $message")
        if (logEntries.size > 300) {
            logEntries.removeAt(0)
        }
        if (::tvLogBox.isInitialized) {
            tvLogBox.text = logEntries.takeLast(20).joinToString("\n")
        }
    }
}
