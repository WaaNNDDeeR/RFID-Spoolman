package com.example.rfidspoolman

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("rfid_spoolman_prefs", Context.MODE_PRIVATE) }
    private lateinit var nfcManager: NfcSpoolManager
    private var nfcAdapter: NfcAdapter? = null

    private val logEntries = mutableListOf<String>()

    // Настройки
    private var serverUrl: String = ""
    private var writeRfid: Boolean = true
    private var writeSpoolman: Boolean = true
    private var tagCount: Int = 1
    private var themeMode: Int = 0 // 0=system, 1=dark, 2=light
    private var showDonate: Boolean = true

    // Расширенные параметры
    private var advDiameter: Double = 1.75
    private var advDensity: Double = 1.24
    private var advSpoolWeight: Int = 200
    private var advFilamentName: String = ""
    private var advPrice: Double = 0.0
    private var advCustomSku: String = ""
    private var advLocation: String = ""
    private var advComment: String = ""
    private var advForceNewFilament: Boolean = false

    // Состояние NFC
    private enum class NfcMode { IDLE, WRITE, READ }
    private var nfcMode: NfcMode = NfcMode.IDLE
    private var pendingData: SpoolData? = null
    private var pendingSku: String = ""
    private var pendingSpoolId: Int? = null
    private var remainingWrites: Int = 0
    private var nfcDialog: AlertDialog? = null

    // UI элементы
    private lateinit var btnClear: Button
    private lateinit var btnDefaults: Button
    private lateinit var btnSettings: Button
    private lateinit var lblFormat: TextView
    private lateinit var spFormat: Spinner
    private lateinit var lblVendor: TextView
    private lateinit var actvVendor: AutoCompleteTextView
    private lateinit var lblMaterial: TextView
    private lateinit var spMaterial: Spinner
    private lateinit var lblWeight: TextView
    private lateinit var actvWeight: AutoCompleteTextView
    private lateinit var lblColor: TextView
    private lateinit var viewColorBox: View
    private lateinit var etColorHex: EditText
    private lateinit var btnAdvanced: Button
    private lateinit var lblNozzle: TextView
    private lateinit var etNozzleMin: EditText
    private lateinit var etNozzleMax: EditText
    private lateinit var lblBed: TextView
    private lateinit var etBedMin: EditText
    private lateinit var etBedMax: EditText
    private lateinit var btnPrimaryAction: Button
    private lateinit var btnReadTag: Button
    private lateinit var btnFromSpoolman: Button
    private lateinit var tvLogBox: TextView
    private lateinit var btnDonate: Button

    private val formats = listOf("Anycubic ACE", "OpenSpool", "OpenTag3D", "Flashforge (AD5X)")
    private val materials = listOf("PLA", "PETG", "ABS", "ASA", "TPU", "PA", "PC", "HIPS", "PVA")

    private val materialPresets = mapOf(
        "PLA" to listOf(200, 220, 55, 65),
        "PETG" to listOf(230, 250, 70, 85),
        "ABS" to listOf(240, 260, 95, 110),
        "ASA" to listOf(245, 265, 95, 110),
        "TPU" to listOf(210, 230, 40, 60),
        "PA" to listOf(255, 285, 80, 100),
        "PC" to listOf(260, 290, 100, 120),
        "HIPS" to listOf(230, 250, 90, 110),
        "PVA" to listOf(190, 210, 45, 60)
    )

    private val materialDensities = mapOf(
        "PLA" to 1.24,
        "PETG" to 1.27,
        "ABS" to 1.04,
        "ASA" to 1.07,
        "TPU" to 1.21,
        "PA" to 1.14,
        "PC" to 1.20,
        "HIPS" to 1.04,
        "PVA" to 1.19
    )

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

        // Сохраняем стектрейс при любом непредвиденном сбое на новых прошивках
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val trace = android.util.Log.getStackTraceString(throwable)
                getSharedPreferences("rfid_spoolman_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putString("last_crash_log", "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) - ${Build.MODEL}\n\n$trace")
                    .commit()
            } catch (_: Exception) {
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }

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

            buildMainUi()
            applyDefaults(silentLog = true)
            appendLog(AppStrings.logAppStarted)

            checkPreviousCrashLog()
        } catch (e: Exception) {
            showCrashErrorScreen("Startup error: ${android.util.Log.getStackTraceString(e)}")
        }
    }

    private fun checkPreviousCrashLog() {
        val lastCrash = prefs.getString("last_crash_log", null) ?: return
        prefs.edit().remove("last_crash_log").apply()
        AlertDialog.Builder(this)
            .setTitle(if (AppStrings.isEnglish) "Previous Crash Report" else "Отчёт о прошлом сбое")
            .setMessage(lastCrash.take(1500))
            .setPositiveButton(if (AppStrings.isEnglish) "Copy log" else "Скопировать лог") { _, _ ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Crash Log", lastCrash))
                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("OK", null)
            .show()
    }

    private fun showCrashErrorScreen(errorText: String) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(16))
            setBackgroundColor(Color.parseColor("#0F172A"))
        }
        val tv = TextView(this).apply {
            text = "RFID+Spoolman Error:\n\n$errorText"
            setTextColor(Color.WHITE)
            textSize = 12f
        }
        val btn = Button(this).apply {
            text = "Copy Error Log"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Error", errorText))
                Toast.makeText(this@MainActivity, "Copied", Toast.LENGTH_SHORT).show()
            }
        }
        box.addView(btn)
        box.addView(tv)
        setContentView(box)
    }

    private fun loadPrefs() {
        AppStrings.isEnglish = prefs.getBoolean("is_english", false)
        serverUrl = prefs.getString("server_url", "") ?: ""
        writeRfid = prefs.getBoolean("write_rfid", true)
        writeSpoolman = prefs.getBoolean("write_spoolman", true)
        tagCount = prefs.getInt("tag_count", 1)
        themeMode = prefs.getInt("theme_mode", 0)
        showDonate = prefs.getBoolean("show_donate", true)
        if (!writeRfid && !writeSpoolman) writeRfid = true
    }

    private fun savePrefs() {
        prefs.edit()
            .putBoolean("is_english", AppStrings.isEnglish)
            .putString("server_url", serverUrl)
            .putBoolean("write_rfid", writeRfid)
            .putBoolean("write_spoolman", writeSpoolman)
            .putInt("tag_count", tagCount)
            .putInt("theme_mode", themeMode)
            .putBoolean("show_donate", showDonate)
            .apply()
    }

    private fun isDarkTheme(): Boolean {
        return when (themeMode) {
            1 -> true
            2 -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun buildMainUi() {
        val dark = isDarkTheme()
        val cBg = if (dark) Color.parseColor("#0B1120") else Color.parseColor("#F1F5F9")
        val cCard = if (dark) Color.parseColor("#1E293B") else Color.WHITE
        val cCardStroke = if (dark) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")
        val cInputBg = if (dark) Color.parseColor("#0F172A") else Color.parseColor("#F8FAFC")
        val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val cSubText = if (dark) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
        val cLogBg = if (dark) Color.parseColor("#020617") else Color.parseColor("#E2E8F0")
        val cLogText = if (dark) Color.parseColor("#38BDF8") else Color.parseColor("#0F172A")

        window.statusBarColor = cBg
        window.navigationBarColor = cBg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cBg)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        fun makeCard(strokeColor: Int = cCardStroke): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), dp(8), dp(10), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(cCard)
                    setStroke(dp(1), strokeColor)
                }
            }
        }

        fun makeLabel(text: String): TextView {
            return TextView(this).apply {
                this.text = text
                textSize = 11f
                isSingleLine = true
                setTypeface(null, Typeface.BOLD)
                setTextColor(cSubText)
                setPadding(dp(2), 0, 0, dp(3))
            }
        }

        fun styleInputBox(v: View, strokeColor: Int = cCardStroke) {
            v.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(cInputBg)
                setStroke(dp(1), strokeColor)
            }
        }

        fun makeThemedSpinnerAdapter(items: List<String>): ArrayAdapter<String> {
            return object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val v = super.getView(position, convertView, parent) as TextView
                    v.setTextColor(cText)
                    v.textSize = 13.5f
                    v.setPadding(dp(8), 0, dp(24), 0)
                    return v
                }
                override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val v = super.getDropDownView(position, convertView, parent) as TextView
                    v.setTextColor(cText)
                    v.setBackgroundColor(cCard)
                    v.setPadding(dp(12), dp(10), dp(12), dp(10))
                    return v
                }
            }
        }

        // 1. Верхняя панель кнопок: Очистить ✕ | По умолч. ↺ | Настройка ⚙
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        fun makeTopBtn(title: String): Button {
            return Button(this).apply {
                text = title
                textSize = 12f
                isAllCaps = false
                isSingleLine = true
                setTextColor(cText)
                setPadding(dp(4), 0, dp(4), 0)
                background = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat()
                    setColor(cCard)
                    setStroke(dp(1), cCardStroke)
                }
            }
        }

        btnClear = makeTopBtn(AppStrings.btnClear).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { clearFields() }
        }
        btnDefaults = makeTopBtn(AppStrings.btnDefaults).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { applyDefaults(silentLog = false) }
        }
        btnSettings = makeTopBtn(AppStrings.btnSettings).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
            setOnClickListener { openSettings() }
        }

        topBar.addView(btnClear)
        topBar.addView(btnDefaults)
        topBar.addView(btnSettings)
        root.addView(topBar)

        // 2. Главная карточка параметров
        val cardMain = makeCard().apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        // Строка Формат RFID
        lblFormat = makeLabel(AppStrings.labelFormat)
        cardMain.addView(lblFormat)

        spFormat = Spinner(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply { bottomMargin = dp(8) }
        }
        styleInputBox(spFormat)
        spFormat.adapter = makeThemedSpinnerAdapter(formats)
        cardMain.addView(spFormat)

        // Объединённая строка: Производ. + Материал + Вес (г)
        val rowSpecs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        // Колонка Производ.
        val colVendor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.25f).apply {
                rightMargin = dp(6)
            }
        }
        lblVendor = makeLabel(AppStrings.labelVendor)
        colVendor.addView(lblVendor)

        val vendorBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
        }
        styleInputBox(vendorBox)

        actvVendor = AutoCompleteTextView(this).apply {
            textSize = 13.5f
            isSingleLine = true
            setTextColor(cText)
            setHintTextColor(cSubText)
            hint = "NIT"
            background = null
            threshold = 1
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(2), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        refreshVendorDropdownAdapter()

        val btnVendorDrop = TextView(this).apply {
            text = "▼"
            textSize = 10f
            setTextColor(cSubText)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(22), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener {
                refreshVendorDropdownAdapter()
                actvVendor.showDropDown()
            }
        }
        vendorBox.addView(actvVendor)
        vendorBox.addView(btnVendorDrop)
        colVendor.addView(vendorBox)
        rowSpecs.addView(colVendor)

        // Колонка Материал
        val colMat = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.05f).apply {
                rightMargin = dp(6)
            }
        }
        lblMaterial = makeLabel(AppStrings.labelMaterial)
        colMat.addView(lblMaterial)

        spMaterial = Spinner(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
        }
        styleInputBox(spMaterial)
        spMaterial.adapter = makeThemedSpinnerAdapter(materials)
        spMaterial.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val mat = materials[position]
                materialPresets[mat]?.let { temps ->
                    etNozzleMin.setText(temps[0].toString())
                    etNozzleMax.setText(temps[1].toString())
                    etBedMin.setText(temps[2].toString())
                    etBedMax.setText(temps[3].toString())
                }
                materialDensities[mat]?.let { d ->
                    advDensity = d
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        colMat.addView(spMaterial)
        rowSpecs.addView(colMat)

        // Колонка Вес (г)
        val colWeight = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.95f)
        }
        lblWeight = makeLabel(AppStrings.labelWeight)
        colWeight.addView(lblWeight)

        val weightBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
        }
        styleInputBox(weightBox)

        val weightOptions = listOf("250", "500", "750", "1000", "2000", "3000", "5000")
        actvWeight = AutoCompleteTextView(this).apply {
            textSize = 13.5f
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(cText)
            setHintTextColor(cSubText)
            hint = "1000"
            background = null
            threshold = 1
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(2), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setAdapter(ArrayAdapter(this@MainActivity, android.R.layout.simple_dropdown_item_1line, weightOptions))
        }
        val btnWeightDrop = TextView(this).apply {
            text = "▼"
            textSize = 10f
            setTextColor(cSubText)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(22), ViewGroup.LayoutParams.MATCH_PARENT)
            setOnClickListener { actvWeight.showDropDown() }
        }
        weightBox.addView(actvWeight)
        weightBox.addView(btnWeightDrop)
        colWeight.addView(weightBox)
        rowSpecs.addView(colWeight)

        cardMain.addView(rowSpecs)

        // Строка Цвет пластика + кнопка Расширенные
        lblColor = makeLabel(AppStrings.labelColor)
        cardMain.addView(lblColor)

        val rowColor = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        val colorCapsule = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1.35f).apply {
                rightMargin = dp(8)
            }
        }
        styleInputBox(colorCapsule)

        viewColorBox = View(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(6).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(1), cCardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                rightMargin = dp(8)
            }
            setOnClickListener { openColorWheel() }
        }

        val tvHash = TextView(this).apply {
            text = "#"
            textSize = 14f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(cSubText)
            gravity = Gravity.CENTER_VERTICAL
        }

        etColorHex = EditText(this).apply {
            textSize = 14f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(cText)
            isSingleLine = true
            background = null
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), 0)
            filters = arrayOf(InputFilter.LengthFilter(6), InputFilter.AllCaps())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    updateColorPreview(s?.toString() ?: "")
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }

        val btnWheelIcon = TextView(this).apply {
            text = "🎨"
            textSize = 17f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(30))
            setOnClickListener { openColorWheel() }
        }

        colorCapsule.addView(viewColorBox)
        colorCapsule.addView(tvHash)
        colorCapsule.addView(etColorHex)
        colorCapsule.addView(btnWheelIcon)

        btnAdvanced = Button(this).apply {
            text = AppStrings.btnAdvanced
            textSize = 12.5f
            isAllCaps = false
            isSingleLine = true
            setTextColor(cText)
            setPadding(dp(8), 0, dp(8), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(cInputBg)
                setStroke(dp(1), cCardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
            setOnClickListener { openAdvancedDialog() }
        }

        rowColor.addView(colorCapsule)
        rowColor.addView(btnAdvanced)
        cardMain.addView(rowColor)

        // Быстрая палитра из 16 цветов
        val ctx = this
        val quickColors = listOf(
            "FFFFFF", "D1D5DB", "6B7280", "111827", "EF4444", "F97316", "FACC15", "84CC16",
            "22C55E", "06B6D4", "3B82F6", "6366F1", "A855F7", "EC4899", "92400E", "D4AF37"
        )
        val paletteContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        quickColors.chunked(8).forEachIndexed { rowIndex, rowColors ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIndex > 0) topMargin = dp(6)
                }
            }
            rowColors.forEach { hex ->
                val cell = FrameLayout(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(30), 1f)
                }
                val dot = View(ctx).apply {
                    val colorInt = Color.parseColor("#$hex")
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(colorInt)
                        setStroke(dp(1), cCardStroke)
                    }
                    layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
                    setOnClickListener {
                        etColorHex.setText(hex)
                    }
                }
                cell.addView(dot)
                row.addView(cell)
            }
            paletteContainer.addView(row)
        }
        cardMain.addView(paletteContainer)

        root.addView(cardMain)

        // 3. Карточки температур
        val tempRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        fun makeTempCard(titleText: String, accentColor: Int, outFields: MutableList<EditText>): Pair<LinearLayout, TextView> {
            val card = makeCard(accentColor).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val title = TextView(this).apply {
                text = titleText
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(accentColor)
                setPadding(0, 0, 0, dp(4))
            }
            card.addView(title)

            val pairRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            fun makeTempInput(hintStr: String): EditText {
                return EditText(this).apply {
                    hint = hintStr
                    textSize = 13.5f
                    gravity = Gravity.CENTER
                    inputType = InputType.TYPE_CLASS_NUMBER
                    isSingleLine = true
                    setTextColor(cText)
                    setHintTextColor(cSubText)
                    setPadding(0, 0, 0, 0)
                    styleInputBox(this)
                    layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
                }
            }

            val etMin = makeTempInput(AppStrings.hintMin)
            val dash = TextView(this).apply {
                text = "–"
                textSize = 14f
                setTextColor(cSubText)
                setPadding(dp(5), 0, dp(5), 0)
            }
            val etMax = makeTempInput(AppStrings.hintMax)

            outFields.add(etMin)
            outFields.add(etMax)

            pairRow.addView(etMin)
            pairRow.addView(dash)
            pairRow.addView(etMax)
            card.addView(pairRow)
            return Pair(card, title)
        }

        val nozzleFields = mutableListOf<EditText>()
        val (nozzleCard, nozzleTitle) = makeTempCard(AppStrings.labelNozzle, Color.parseColor("#F97316"), nozzleFields)
        lblNozzle = nozzleTitle
        etNozzleMin = nozzleFields[0]
        etNozzleMax = nozzleFields[1]
        (nozzleCard.layoutParams as LinearLayout.LayoutParams).rightMargin = dp(8)

        val bedFields = mutableListOf<EditText>()
        val (bedCard, bedTitle) = makeTempCard(AppStrings.labelBed, Color.parseColor("#3B82F6"), bedFields)
        lblBed = bedTitle
        etBedMin = bedFields[0]
        etBedMax = bedFields[1]

        tempRow.addView(nozzleCard)
        tempRow.addView(bedCard)
        root.addView(tempRow)

        // 4. Главная синяя кнопка
        btnPrimaryAction = Button(this).apply {
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            isSingleLine = false
            maxLines = 2
            setPadding(dp(12), dp(4), dp(12), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#2563EB"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply { bottomMargin = dp(6) }
            setOnClickListener { startPrimaryAction() }
        }
        root.addView(btnPrimaryAction)

        // 5. Второй ряд действий: Считать метку | Из Spoolman
        val secondaryActionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        btnReadTag = Button(this).apply {
            text = AppStrings.btnReadTag
            textSize = 12.5f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(cText)
            gravity = Gravity.CENTER
            isSingleLine = true
            setPadding(dp(8), 0, dp(8), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(cCard)
                setStroke(dp(1), cCardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { startReadTag() }
        }

        btnFromSpoolman = Button(this).apply {
            text = AppStrings.btnFromSpoolman
            textSize = 12.5f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(cText)
            gravity = Gravity.CENTER
            isSingleLine = true
            setPadding(dp(8), 0, dp(8), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(cCard)
                setStroke(dp(1), Color.parseColor("#3B82F6"))
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
            setOnClickListener { openSpoolmanPicker() }
        }

        secondaryActionsRow.addView(btnReadTag)
        secondaryActionsRow.addView(btnFromSpoolman)
        root.addView(secondaryActionsRow)

        // 6. Окно живого лога
        val logContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(cLogBg)
                setStroke(dp(1), cCardStroke)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setOnClickListener {
                DialogsHelper.showFullLogDialog(this@MainActivity, logEntries) {
                    logEntries.clear()
                    tvLogBox.text = ""
                    appendLog(AppStrings.logCleared)
                }
            }
        }

        tvLogBox = TextView(this).apply {
            textSize = 11f
            setTypeface(Typeface.MONOSPACE, Typeface.NORMAL)
            setTextColor(cLogText)
            gravity = Gravity.BOTTOM
            setLineSpacing(0f, 1.05f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        logContainer.addView(tvLogBox)
        root.addView(logContainer)

        // 7. Кнопка донатов под логами
        btnDonate = Button(this).apply {
            text = AppStrings.btnDonate
            textSize = 12f
            isAllCaps = false
            isSingleLine = true
            setTextColor(cSubText)
            setPadding(dp(8), 0, dp(8), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(cCard)
                setStroke(dp(1), cCardStroke)
            }
            visibility = if (showDonate) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(34)
            ).apply { topMargin = dp(6) }
            setOnClickListener {
                DialogsHelper.showDonateDialog(this@MainActivity)
            }
        }
        root.addView(btnDonate)

        setContentView(root)
        updatePrimaryButtonText()
        if (logEntries.isNotEmpty()) {
            tvLogBox.text = logEntries.takeLast(20).joinToString("\n")
        }
    }

    private fun refreshVendorDropdownAdapter() {
        val list = VendorManager.getAllVendors(this)
        actvVendor.setAdapter(ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, list))
    }

    private fun refreshAllTextsOnLanguageChange() {
        btnClear.text = AppStrings.btnClear
        btnDefaults.text = AppStrings.btnDefaults
        btnSettings.text = AppStrings.btnSettings
        lblFormat.text = AppStrings.labelFormat
        lblVendor.text = AppStrings.labelVendor
        lblMaterial.text = AppStrings.labelMaterial
        lblWeight.text = AppStrings.labelWeight
        lblColor.text = AppStrings.labelColor
        btnAdvanced.text = AppStrings.btnAdvanced
        lblNozzle.text = AppStrings.labelNozzle
        lblBed.text = AppStrings.labelBed
        etNozzleMin.hint = AppStrings.hintMin
        etNozzleMax.hint = AppStrings.hintMax
        etBedMin.hint = AppStrings.hintMin
        etBedMax.hint = AppStrings.hintMax
        btnReadTag.text = AppStrings.btnReadTag
        btnFromSpoolman.text = AppStrings.btnFromSpoolman
        btnDonate.text = AppStrings.btnDonate
        updatePrimaryButtonText()
    }

    private fun updatePrimaryButtonText() {
        btnPrimaryAction.text = AppStrings.primaryActionText(writeSpoolman, writeRfid, tagCount)
    }

    private fun updateColorPreview(hexRaw: String) {
        val clean = hexRaw.replace("#", "").trim()
        val parsed = try {
            if (clean.length == 6) Color.parseColor("#$clean") else Color.WHITE
        } catch (_: Exception) {
            Color.WHITE
        }
        val bg = viewColorBox.background as? GradientDrawable
        bg?.setColor(parsed)
    }

    private fun clearFields() {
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

    private fun applyDefaults(silentLog: Boolean) {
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

    private fun collectSpoolData(): SpoolData {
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

    private fun openSettings() {
        val currentState = DialogsHelper.SettingsState(
            serverUrl = serverUrl,
            writeRfid = writeRfid,
            writeSpoolman = writeSpoolman,
            tagCount = tagCount,
            themeMode = themeMode,
            defaultVendor = VendorManager.getDefaultVendor(this),
            showDonate = showDonate
        )
        DialogsHelper.showSettingsDialog(
            ctx = this,
            current = currentState,
            nfcManager = nfcManager,
            onLanguageChanged = {
                savePrefs()
                refreshAllTextsOnLanguageChange()
            },
            onSave = { updated ->
                val themeChanged = updated.themeMode != themeMode
                serverUrl = updated.serverUrl
                writeRfid = updated.writeRfid
                writeSpoolman = updated.writeSpoolman
                tagCount = updated.tagCount
                themeMode = updated.themeMode
                showDonate = updated.showDonate
                savePrefs()
                refreshVendorDropdownAdapter()
                btnDonate.visibility = if (showDonate) View.VISIBLE else View.GONE
                updatePrimaryButtonText()
                appendLog(AppStrings.logSettingsSaved)
                if (themeChanged) {
                    buildMainUi()
                }
            }
        )
    }

    private fun openAdvancedDialog() {
        val current = DialogsHelper.AdvancedState(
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
        DialogsHelper.showAdvancedDialog(this, current) { updated ->
            advDiameter = updated.diameter
            advDensity = updated.density
            advSpoolWeight = updated.spoolWeight
            advFilamentName = updated.filamentName
            advPrice = updated.price
            advCustomSku = updated.customSku
            advLocation = updated.location
            advComment = updated.comment
            advForceNewFilament = updated.forceNewFilament
            appendLog(AppStrings.logAdvSaved)
        }
    }

    private fun openSpoolmanPicker() {
        if (serverUrl.isBlank()) {
            Toast.makeText(this, if (AppStrings.isEnglish) "Set Spoolman URL in Settings first" else "Сначала укажите адрес Spoolman в Настройках", Toast.LENGTH_SHORT).show()
            openSettings()
            return
        }
        DialogsHelper.showSpoolmanPickerDialog(this, serverUrl, nfcManager) { item ->
            actvVendor.setText(item.vendor)
            val matIdx = materials.indexOfFirst { it.equals(item.material, ignoreCase = true) }
            if (matIdx >= 0) {
                spMaterial.setSelection(matIdx, false)
            }
            actvWeight.setText(item.remainingGrams.toString())
            etColorHex.setText(item.colorHex)

            etNozzleMin.post {
                val nMin = (item.nozzleTemp - 10).coerceAtLeast(150)
                val nMax = (item.nozzleTemp + 10).coerceAtMost(350)
                val bMin = (item.bedTemp - 5).coerceAtLeast(0)
                val bMax = (item.bedTemp + 5).coerceAtMost(150)
                etNozzleMin.setText(nMin.toString())
                etNozzleMax.setText(nMax.toString())
                etBedMin.setText(bMin.toString())
                etBedMax.setText(bMax.toString())
            }

            advDiameter = item.diameter
            advDensity = item.density
            advSpoolWeight = item.spoolWeight
            advFilamentName = item.filamentName
            advCustomSku = item.sku
            advLocation = item.location
            advComment = item.comment
            pendingSpoolId = item.id

            writeSpoolman = false
            writeRfid = true
            savePrefs()
            updatePrimaryButtonText()

            appendLog(AppStrings.logLoadedFromSpoolman(item.id, item.remainingGrams))
        }
    }

    private fun openColorWheel() {
        val currentHex = etColorHex.text.toString().trim().ifEmpty { "FFFFFF" }
        DialogsHelper.showColorPickerDialog(this, currentHex) { pickedHex ->
            etColorHex.setText(pickedHex)
        }
    }

    private fun startPrimaryAction() {
        val data = collectSpoolData()
        val sku = nfcManager.generateSku(data.customSku)
        appendLog("--- SKU: $sku ---")

        if (writeSpoolman) {
            btnPrimaryAction.isEnabled = false
            Thread {
                val res = nfcManager.createSpoolInSpoolman(serverUrl, data, sku)
                runOnUiThread {
                    btnPrimaryAction.isEnabled = true
                    res.onSuccess { createdId ->
                        if (writeRfid) {
                            beginNfcWriteSession(data, sku, createdId)
                        } else {
                            Toast.makeText(this, "Spool #$createdId OK", Toast.LENGTH_SHORT).show()
                        }
                    }.onFailure { err ->
                        Toast.makeText(this, "Spoolman: ${err.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        } else if (writeRfid) {
            beginNfcWriteSession(data, sku, pendingSpoolId)
        }
    }

    private fun beginNfcWriteSession(data: SpoolData, sku: String, spoolId: Int?) {
        if (nfcAdapter == null || nfcAdapter?.isEnabled != true) {
            val msg = if (AppStrings.isEnglish) "NFC is disabled on this phone" else "NFC выключен или не поддерживается на телефоне"
            appendLog("NFC: $msg")
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            return
        }
        pendingData = data
        pendingSku = sku
        pendingSpoolId = spoolId
        remainingWrites = tagCount
        nfcMode = NfcMode.WRITE

        nfcDialog?.dismiss()
        nfcDialog = AlertDialog.Builder(this)
            .setTitle(AppStrings.nfcWaitWriteTitle)
            .setMessage(AppStrings.nfcWaitWriteMsg(1, tagCount))
            .setCancelable(false)
            .setNegativeButton(AppStrings.btnCancel) { _, _ ->
                nfcMode = NfcMode.IDLE
                remainingWrites = 0
            }
            .show()
    }

    private fun startReadTag() {
        if (nfcAdapter == null || nfcAdapter?.isEnabled != true) {
            val msg = if (AppStrings.isEnglish) "NFC is disabled on this phone" else "NFC выключен или не поддерживается на телефоне"
            appendLog("NFC: $msg")
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            return
        }
        nfcMode = NfcMode.READ
        nfcDialog?.dismiss()
        nfcDialog = AlertDialog.Builder(this)
            .setTitle(AppStrings.nfcWaitReadTitle)
            .setMessage(AppStrings.nfcWaitReadMsg)
            .setCancelable(false)
            .setNegativeButton(AppStrings.btnCancel) { _, _ ->
                nfcMode = NfcMode.IDLE
            }
            .show()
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

        when (nfcMode) {
            NfcMode.WRITE -> {
                val data = pendingData ?: return
                Thread {
                    try {
                        nfcManager.writeTag(tag, data, pendingSku, pendingSpoolId)
                        runOnUiThread {
                            remainingWrites--
                            if (remainingWrites > 0) {
                                nfcDialog?.setMessage(AppStrings.nfcStep1Done())
                            } else {
                                nfcMode = NfcMode.IDLE
                                nfcDialog?.dismiss()
                                Toast.makeText(this, "RFID OK!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            appendLog("NFC error: ${e.message}")
                            nfcDialog?.setMessage(AppStrings.nfcWriteError(e.message ?: "unknown"))
                        }
                    }
                }.start()
            }
            NfcMode.READ -> {
                Thread {
                    try {
                        val readData = nfcManager.readTag(tag)
                        runOnUiThread {
                            nfcMode = NfcMode.IDLE
                            nfcDialog?.dismiss()
                            if (readData != null) {
                                applyReadDataToUi(readData)
                                Toast.makeText(this, "RFID OK!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this, if (AppStrings.isEnglish) "Empty or unknown tag" else "Пустая или неизвестная метка", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            nfcMode = NfcMode.IDLE
                            nfcDialog?.dismiss()
                            appendLog("NFC read error: ${e.message}")
                        }
                    }
                }.start()
            }
            NfcMode.IDLE -> {}
        }
    }

    private fun applyReadDataToUi(data: SpoolData) {
        val fmtIdx = formats.indexOfFirst { it.equals(data.format, ignoreCase = true) }
        if (fmtIdx >= 0) spFormat.setSelection(fmtIdx)

        actvVendor.setText(data.vendor)
        val matIdx = materials.indexOfFirst { it.equals(data.material, ignoreCase = true) }
        if (matIdx >= 0) spMaterial.setSelection(matIdx, false)

        actvWeight.setText(data.weightGrams.toString())
        etColorHex.setText(data.colorHex)
        etNozzleMin.post {
            etNozzleMin.setText(data.nozzleMin.toString())
            etNozzleMax.setText(data.nozzleMax.toString())
            etBedMin.setText(data.bedMin.toString())
            etBedMax.setText(data.bedMax.toString())
        }
        advDiameter = data.diameter
        if (data.customSku.isNotBlank()) {
            advCustomSku = data.customSku
        }
    }

    private fun appendLog(message: String) {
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
