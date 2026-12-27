package com.example.rfidspoolman

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var manager: NfcSpoolManager
    private var nfcAdapter: NfcAdapter? = null

    private var isWriteMode = false
    private var remainingTagsToWrite = 1
    private var batchWrittenCount = 0
    private var isSpoolmanOnline = false
    private var isAdvancedExpanded = false

    private var selectedColorHex = "#FF3B30"
    private var customWeightGrams: Int? = null
    private var isUpdatingSpinnersProgrammatically = false

    private val materials = listOf(
        "PLA", "PLA+", "PLA-CF", "PETG", "PETG-CF",
        "ABS", "ASA", "TPU", "PA", "PA-CF", "PC", "HIPS", "PVA"
    )
    private val presetWeights = listOf(250, 500, 750, 1000, 2000, 3000, 5000)

    private lateinit var statusBanner: TextView
    private lateinit var spoolmanStatusBadge: TextView
    private lateinit var btnScanServer: ImageButton
    private lateinit var btnPickSpool: ImageButton
    private lateinit var btnSettings: ImageButton
    private lateinit var btnInfo: ImageButton

    private lateinit var vendorSpinner: Spinner
    private lateinit var materialSpinner: Spinner
    private lateinit var weightSpinner: Spinner

    private lateinit var colorPreviewView: View
    private lateinit var colorHexText: TextView
    private lateinit var btnPalette: Button
    private lateinit var btnPhoto: Button

    private lateinit var nozzleInput: EditText
    private lateinit var bedInput: EditText

    private lateinit var tagCountSpinner: Spinner
    private lateinit var cbSyncSpoolman: CheckBox

    private lateinit var btnToggleAdvanced: Button
    private lateinit var advancedContainer: LinearLayout
    private lateinit var noteInput: EditText
    private lateinit var formatSpinner: Spinner
    private lateinit var btnReset: Button

    private lateinit var btnReadNfc: Button
    private lateinit var btnWriteNfc: Button
    private lateinit var btnOnlySpoolman: Button

    private val pickPhotoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            lifecycleScope.launch {
                val bmp = loadScaledBitmap(uri)
                if (bmp != null) {
                    DialogsHelper.showPhotoEyedropperDialog(this@MainActivity, bmp) { hex ->
                        applyColor(hex)
                    }
                } else {
                    Toast.makeText(this@MainActivity, AppStrings.photoLoadError, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val pickCertLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    manager.saveClientCert(bytes)
                    Toast.makeText(this, AppStrings.certLoadedToast, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, e.message ?: "Error", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        manager = NfcSpoolManager(this)
        AppStrings.currentLang = manager.appLang
        applySavedTheme(manager.appTheme)

        super.onCreate(savedInstanceState)

        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        buildUi()
        bindInitialValues()
        checkSpoolmanHealthAndAutoUpdate()
    }

    override fun onResume() {
        super.onResume()
        enableNfcForegroundDispatch()
    }

    override fun onPause() {
        super.onPause()
        disableNfcForegroundDispatch()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }
        if (tag != null) {
            handleNfcTag(tag)
        }
    }

    private fun applySavedTheme(theme: String) {
        val mode = when (theme) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun getThemeColor(attrId: Int, fallback: Int): Int {
        val tv = TypedValue()
        return if (theme.resolveAttribute(attrId, tv, true)) {
            if (tv.resourceId != 0) ContextCompat.getColor(this, tv.resourceId) else tv.data
        } else {
            fallback
        }
    }

    private fun buildUi() {
        val bgSurface = getThemeColor(com.google.android.material.R.attr.colorSurfaceVariant, Color.parseColor("#1E222A"))
        val textPrimary = getThemeColor(android.R.attr.textColorPrimary, Color.WHITE)
        val textSecondary = getThemeColor(android.R.attr.textColorSecondary, Color.LTGRAY)

        val rootContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(6))
        }

        spoolmanStatusBadge = TextView(this).apply {
            text = AppStrings.statusOffline
            textSize = 13f
            setPadding(dp(10), dp(5), dp(10), dp(5))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#3A2020"))
            }
            setTextColor(Color.parseColor("#FF8A80"))
        }

        fun createTopIconButton(iconRes: Int, contentDesc: String, onClick: () -> Unit): ImageButton {
            return ImageButton(this).apply {
                setImageResource(iconRes)
                contentDescription = contentDesc
                imageTintList = ColorStateList.valueOf(textPrimary)
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(bgSurface)
                }
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginStart = dp(6)
                }
                setOnClickListener { onClick() }
            }
        }

        btnScanServer = createTopIconButton(android.R.drawable.ic_menu_search, AppStrings.btnScanServer) {
            scanLanForSpoolman()
        }
        btnPickSpool = createTopIconButton(android.R.drawable.ic_menu_sort_by_size, AppStrings.btnPickSpool) {
            openSpoolmanList()
        }
        btnSettings = createTopIconButton(android.R.drawable.ic_menu_preferences, AppStrings.btnSettings) {
            openSettingsDialog()
        }
        btnInfo = createTopIconButton(android.R.drawable.ic_menu_info_details, AppStrings.btnInfo) {
            DialogsHelper.showInfoDialog(this, getAppVersionName())
        }

        topBar.addView(spoolmanStatusBadge)
        topBar.addView(btnScanServer)
        topBar.addView(btnPickSpool)
        topBar.addView(btnSettings)
        topBar.addView(btnInfo)
        rootContainer.addView(topBar)

        statusBanner = TextView(this).apply {
            text = AppStrings.promptHoldTagRead
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(12), 0, dp(12), dp(8))
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#1B3B4B"))
            }
            setTextColor(Color.parseColor("#80D8FF"))
        }
        rootContainer.addView(statusBanner)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), dp(12))
        }

        val card1 = createCard(bgSurface)
        card1.addView(createFieldLabel(AppStrings.labelVendor, textSecondary))
        vendorSpinner = Spinner(this)
        card1.addView(vendorSpinner)

        val rowMatWeight = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val colMat = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        colMat.addView(createFieldLabel(AppStrings.labelMaterial, textSecondary))
        materialSpinner = Spinner(this)
        colMat.addView(materialSpinner)

        val colWeight = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        colWeight.addView(createFieldLabel(AppStrings.labelWeight, textSecondary))
        weightSpinner = Spinner(this)
        colWeight.addView(weightSpinner)

        rowMatWeight.addView(colMat)
        rowMatWeight.addView(colWeight)
        card1.addView(rowMatWeight)
        form.addView(card1)

        val cardColor = createCard(bgSurface)
        cardColor.addView(createFieldLabel(AppStrings.labelColor, textSecondary))
        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, 0)
        }

        colorPreviewView = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginEnd = dp(10)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.RED)
                setStroke(dp(2), Color.GRAY)
            }
            setOnClickListener { openColorPicker() }
        }

        colorHexText = TextView(this).apply {
            text = selectedColorHex
            textSize = 15f
            setTextColor(textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { openColorPicker() }
        }

        btnPalette = Button(this).apply {
            text = AppStrings.btnPalettePick
            textSize = 12f
            setOnClickListener { openColorPicker() }
        }

        btnPhoto = Button(this).apply {
            text = AppStrings.btnPhotoPick
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(6)
            }
            setOnClickListener { pickPhotoLauncher.launch("image/*") }
        }

        colorRow.addView(colorPreviewView)
        colorRow.addView(colorHexText)
        colorRow.addView(btnPalette)
        colorRow.addView(btnPhoto)
        cardColor.addView(colorRow)
        form.addView(cardColor)

        val cardTempAndMode = createCard(bgSurface)
        val tempRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val colNozzle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        colNozzle.addView(createFieldLabel(AppStrings.labelTempNozzle, textSecondary))
        nozzleInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("210")
            maxLines = 1
        }
        colNozzle.addView(nozzleInput)

        val colBed = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        colBed.addView(createFieldLabel(AppStrings.labelTempBed, textSecondary))
        bedInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("60")
            maxLines = 1
        }
        colBed.addView(bedInput)

        val colTagMode = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f)
        }
        colTagMode.addView(createFieldLabel(AppStrings.labelTagCountMode, textSecondary))
        tagCountSpinner = Spinner(this)
        colTagMode.addView(tagCountSpinner)

        tempRow.addView(colNozzle)
        tempRow.addView(colBed)
        tempRow.addView(colTagMode)
        cardTempAndMode.addView(tempRow)

        cbSyncSpoolman = CheckBox(this).apply {
            text = AppStrings.cbSyncSpoolman
            textSize = 13f
            isChecked = manager.syncSpoolmanOnWrite
            setOnCheckedChangeListener { _, isChecked ->
                manager.syncSpoolmanOnWrite = isChecked
            }
        }
        cardTempAndMode.addView(cbSyncSpoolman)
        form.addView(cardTempAndMode)

        btnToggleAdvanced = Button(this).apply {
            text = "▼ ${AppStrings.btnExpand}"
            textSize = 12f
            setOnClickListener {
                isAdvancedExpanded = !isAdvancedExpanded
                advancedContainer.visibility = if (isAdvancedExpanded) View.VISIBLE else View.GONE
                text = if (isAdvancedExpanded) "▲ ${AppStrings.btnCollapse}" else "▼ ${AppStrings.btnExpand}"
            }
        }
        form.addView(btnToggleAdvanced)

        advancedContainer = createCard(bgSurface).apply {
            visibility = View.GONE
        }
        advancedContainer.addView(createFieldLabel(AppStrings.labelComment, textSecondary))
        noteInput = EditText(this).apply {
            hint = AppStrings.hintComment
            maxLines = 2
        }
        advancedContainer.addView(noteInput)

        advancedContainer.addView(createFieldLabel(AppStrings.labelFormat, textSecondary))
        formatSpinner = Spinner(this)
        advancedContainer.addView(formatSpinner)

        btnReset = Button(this).apply {
            text = AppStrings.btnReset
            textSize = 12f
            setOnClickListener { resetFormToDefaults() }
        }
        advancedContainer.addView(btnReset)
        form.addView(advancedContainer)

        scroll.addView(form)
        rootContainer.addView(scroll)

        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(6), dp(12), dp(10))
        }

        btnReadNfc = Button(this).apply {
            text = AppStrings.btnRead
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { activateReadMode() }
        }

        btnWriteNfc = Button(this).apply {
            text = AppStrings.btnWriteNfc
            textSize = 13f
            setBackgroundColor(Color.parseColor("#2E7D32"))
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1.3f)
            setOnClickListener { activateWriteMode() }
        }

        btnOnlySpoolman = Button(this).apply {
            text = AppStrings.btnToSpoolman
            textSize = 12f
            setBackgroundColor(Color.parseColor("#1565C0"))
            setTextColor(Color.WHITE)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1.1f).apply {
                marginStart = dp(6)
            }
            setOnClickListener { saveOnlyToSpoolman() }
        }

        bottomBar.addView(btnReadNfc)
        bottomBar.addView(btnWriteNfc)
        bottomBar.addView(btnOnlySpoolman)
        rootContainer.addView(bottomBar)

        setContentView(rootContainer)
    }

    private fun createCard(bgColor: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(bgColor)
            }
        }
    }

    private fun createFieldLabel(text: String, color: Int): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = 12f
            setTextColor(color)
        }
    }

    private fun bindInitialValues() {
        setupVendorSpinner()
        setupMaterialSpinner()
        setupWeightSpinner()
        setupTagCountSpinner()
        setupFormatSpinner()
        applyColor(selectedColorHex)
        checkNfcHardwareState()
    }

    private fun setupVendorSpinner(selectVendor: String? = null) {
        val vendors = VendorManager.getAllVendors(this).toMutableList()
        vendors.add(AppStrings.vendorAddNewItem)

        isUpdatingSpinnersProgrammatically = true
        vendorSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, vendors)
        if (selectVendor != null) {
            val idx = vendors.indexOfFirst { it.equals(selectVendor, ignoreCase = true) }
            if (idx >= 0) vendorSpinner.setSelection(idx)
        }
        isUpdatingSpinnersProgrammatically = false

        vendorSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (isUpdatingSpinnersProgrammatically) return
                if (position == vendors.size - 1) {
                    showAddCustomVendorDialog()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun showAddCustomVendorDialog() {
        val input = EditText(this).apply {
            hint = AppStrings.dialogAddVendorHint
            maxLines = 1
        }
        AlertDialog.Builder(this)
            .setTitle(AppStrings.dialogAddVendorTitle)
            .setView(input)
            .setPositiveButton(AppStrings.btnAdd) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    val added = VendorManager.addCustomVendor(this, name)
                    if (added) {
                        Toast.makeText(this, AppStrings.vendorAdded, Toast.LENGTH_SHORT).show()
                        setupVendorSpinner(name)
                    } else {
                        Toast.makeText(this, AppStrings.vendorExists, Toast.LENGTH_SHORT).show()
                        setupVendorSpinner(name)
                    }
                } else {
                    vendorSpinner.setSelection(0)
                }
            }
            .setNegativeButton(AppStrings.btnCancel) { _, _ ->
                vendorSpinner.setSelection(0)
            }
            .show()
    }

    private fun setupMaterialSpinner() {
        materialSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, materials)
        materialSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (isUpdatingSpinnersProgrammatically) return
                val mat = materials[position]
                applyDefaultTempsForMaterial(mat)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun applyDefaultTempsForMaterial(mat: String) {
        when (mat.uppercase()) {
            "PLA", "PLA+" -> { nozzleInput.setText("210"); bedInput.setText("60") }
            "PLA-CF" -> { nozzleInput.setText("220"); bedInput.setText("60") }
            "PETG", "PETG-CF" -> { nozzleInput.setText("240"); bedInput.setText("80") }
            "ABS", "ASA" -> { nozzleInput.setText("255"); bedInput.setText("100") }
            "TPU" -> { nozzleInput.setText("225"); bedInput.setText("50") }
            "PA", "NYLON", "PA-CF" -> { nozzleInput.setText("270"); bedInput.setText("100") }
            "PC" -> { nozzleInput.setText("275"); bedInput.setText("110") }
            else -> { nozzleInput.setText("210"); bedInput.setText("60") }
        }
    }

    private fun setupWeightSpinner(selectGrams: Int = 1000) {
        val items = presetWeights.map { "${it} г" }.toMutableList()
        if (customWeightGrams != null && !presetWeights.contains(customWeightGrams)) {
            items.add("${customWeightGrams} г")
        }
        items.add(AppStrings.weightCustom)

        isUpdatingSpinnersProgrammatically = true
        weightSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
        val targetLabel = "${selectGrams} г"
        val idx = items.indexOf(targetLabel)
        if (idx >= 0) {
            weightSpinner.setSelection(idx)
        } else {
            weightSpinner.setSelection(presetWeights.indexOf(1000).coerceAtLeast(0))
        }
        isUpdatingSpinnersProgrammatically = false

        weightSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (isUpdatingSpinnersProgrammatically) return
                if (position == items.size - 1) {
                    showCustomWeightDialog()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun showCustomWeightDialog() {
        val input = EditText(this).apply {
            hint = AppStrings.customWeightHint
            inputType = InputType.TYPE_CLASS_NUMBER
            maxLines = 1
        }
        AlertDialog.Builder(this)
            .setTitle(AppStrings.labelWeight)
            .setView(input)
            .setPositiveButton(AppStrings.btnApply) { _, _ ->
                val grams = input.text.toString().toIntOrNull()
                if (grams != null && grams > 0) {
                    customWeightGrams = grams
                    setupWeightSpinner(grams)
                } else {
                    setupWeightSpinner(1000)
                }
            }
            .setNegativeButton(AppStrings.btnCancel) { _, _ ->
                setupWeightSpinner(1000)
            }
            .show()
    }

    private fun setupTagCountSpinner() {
        val modes = listOf(AppStrings.tagCount1, AppStrings.tagCount2, AppStrings.tagCountBatch)
        tagCountSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, modes)
        tagCountSpinner.setSelection(manager.tagWriteMode.coerceIn(0, 2))
        tagCountSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                manager.tagWriteMode = position
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun setupFormatSpinner() {
        val formats = listOf("Snapmaker U1 / ACE Pro", "OpenSpool (JSON)")
        formatSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, formats)
        formatSpinner.setSelection(manager.selectedFormatIndex.coerceIn(0, 1))
        formatSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                manager.selectedFormatIndex = position
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun openColorPicker() {
        DialogsHelper.showColorPickerDialog(this, selectedColorHex) { hex ->
            applyColor(hex)
        }
    }

    private fun applyColor(hex: String) {
        val normalized = if (hex.startsWith("#")) hex.uppercase() else "#${hex.uppercase()}"
        selectedColorHex = normalized
        colorHexText.text = normalized
        val parsed = try {
            Color.parseColor(normalized)
        } catch (_: Exception) {
            Color.RED
        }
        (colorPreviewView.background as? GradientDrawable)?.setColor(parsed)
    }

    private fun collectCurrentFormData(): SpoolTagData {
        val vendorRaw = vendorSpinner.selectedItem?.toString() ?: "Generic"
        val vendor = if (vendorRaw == AppStrings.vendorAddNewItem) "Generic" else vendorRaw
        val material = materialSpinner.selectedItem?.toString() ?: "PLA"
        val weightStr = weightSpinner.selectedItem?.toString()?.replace(" г", "")?.trim()
        val weight = weightStr?.toIntOrNull() ?: customWeightGrams ?: 1000
        val nozzle = nozzleInput.text.toString().toIntOrNull() ?: 210
        val bed = bedInput.text.toString().toIntOrNull() ?: 60
        val note = noteInput.text.toString().trim()
        val formatIdx = formatSpinner.selectedItemPosition.coerceIn(0, 1)

        return SpoolTagData(
            vendor = vendor,
            material = material,
            colorHex = selectedColorHex,
            weightGrams = weight,
            nozzleTemp = nozzle,
            bedTemp = bed,
            note = note,
            formatIndex = formatIdx
        )
    }

    private fun fillFormFromData(data: SpoolTagData) {
        val vendors = VendorManager.getAllVendors(this)
        if (!vendors.any { it.equals(data.vendor, ignoreCase = true) }) {
            VendorManager.addCustomVendor(this, data.vendor)
        }
        setupVendorSpinner(data.vendor)

        isUpdatingSpinnersProgrammatically = true
        val matIdx = materials.indexOfFirst { it.equals(data.material, ignoreCase = true) }
        if (matIdx >= 0) materialSpinner.setSelection(matIdx)
        isUpdatingSpinnersProgrammatically = false

        if (!presetWeights.contains(data.weightGrams)) {
            customWeightGrams = data.weightGrams
        }
        setupWeightSpinner(data.weightGrams)

        applyColor(data.colorHex)
        nozzleInput.setText(data.nozzleTemp.toString())
        bedInput.setText(data.bedTemp.toString())
        noteInput.setText(data.note)
    }

    private fun resetFormToDefaults() {
        customWeightGrams = null
        setupVendorSpinner("Generic")
        materialSpinner.setSelection(0)
        setupWeightSpinner(1000)
        applyColor("#FF3B30")
        nozzleInput.setText("210")
        bedInput.setText("60")
        noteInput.setText("")
        activateReadMode()
    }

    private fun checkNfcHardwareState() {
        val adapter = nfcAdapter
        if (adapter == null) {
            setStatusBanner(AppStrings.statusNoNfc, "#4A1C1C", "#FF8A80")
        } else if (!adapter.isEnabled) {
            setStatusBanner(AppStrings.statusNfcDisabled, "#4A351C", "#FFD180")
        } else {
            activateReadMode()
        }
    }

    private fun activateReadMode() {
        isWriteMode = false
        remainingTagsToWrite = 1
        batchWrittenCount = 0
        setStatusBanner(AppStrings.promptHoldTagRead, "#1B3B4B", "#80D8FF")
    }

    private fun activateWriteMode() {
        isWriteMode = true
        batchWrittenCount = 0
        when (manager.tagWriteMode) {
            0 -> {
                remainingTagsToWrite = 1
                setStatusBanner(AppStrings.promptHoldTagWrite, "#1B4B27", "#B9F6CA")
            }
            1 -> {
                remainingTagsToWrite = 2
                setStatusBanner(AppStrings.promptHoldTagMulti(1, 2), "#1B4B27", "#B9F6CA")
            }
            else -> {
                remainingTagsToWrite = Int.MAX_VALUE
                setStatusBanner(AppStrings.promptHoldTagStream, "#1B4B27", "#B9F6CA")
            }
        }
    }

    private fun setStatusBanner(text: String, bgHex: String, textHex: String) {
        statusBanner.text = text
        (statusBanner.background as? GradientDrawable)?.setColor(Color.parseColor(bgHex))
        statusBanner.setTextColor(Color.parseColor(textHex))
    }

    private fun handleNfcTag(tag: Tag) {
        if (!isWriteMode) {
            val readData = manager.readTag(tag)
            if (readData != null) {
                fillFormFromData(readData)
                setStatusBanner(AppStrings.statusTagReadOk, "#1B4B27", "#B9F6CA")
                Toast.makeText(this, AppStrings.statusTagReadOk, Toast.LENGTH_SHORT).show()
            } else {
                setStatusBanner(AppStrings.statusTagReadEmpty, "#4A351C", "#FFD180")
                Toast.makeText(this, AppStrings.statusTagReadEmpty, Toast.LENGTH_SHORT).show()
            }
            return
        }

        val formData = collectCurrentFormData()
        when (val res = manager.writeTag(tag, formData)) {
            is NfcWriteResult.Success -> {
                val mode = manager.tagWriteMode
                if (mode == 0) {
                    isWriteMode = false
                    setStatusBanner(AppStrings.statusTagWriteOk, "#1B4B27", "#B9F6CA")
                    Toast.makeText(this, AppStrings.statusTagWriteOk, Toast.LENGTH_SHORT).show()
                    if (cbSyncSpoolman.isChecked && isSpoolmanOnline) {
                        syncSpoolToServer(formData)
                    }
                } else if (mode == 1) {
                    remainingTagsToWrite--
                    if (remainingTagsToWrite > 0) {
                        setStatusBanner(
                            "${AppStrings.statusTagWriteProgress(1, 2)} • ${AppStrings.promptHoldTagMulti(2, 2)}",
                            "#1B4B27",
                            "#B9F6CA"
                        )
                    } else {
                        isWriteMode = false
                        setStatusBanner(AppStrings.statusTagWriteProgress(2, 2), "#1B4B27", "#B9F6CA")
                        Toast.makeText(this, AppStrings.statusTagWriteProgress(2, 2), Toast.LENGTH_SHORT).show()
                        if (cbSyncSpoolman.isChecked && isSpoolmanOnline) {
                            syncSpoolToServer(formData)
                        }
                    }
                } else {
                    batchWrittenCount++
                    setStatusBanner(
                        "${AppStrings.statusTagWriteStreamCount(batchWrittenCount)} • ${AppStrings.promptHoldTagStream}",
                        "#1B4B27",
                        "#B9F6CA"
                    )
                    if (cbSyncSpoolman.isChecked && isSpoolmanOnline) {
                        syncSpoolToServer(formData)
                    }
                }
            }
            is NfcWriteResult.TagTooSmall -> {
                setStatusBanner(AppStrings.statusTagTooSmall, "#4A1C1C", "#FF8A80")
                Toast.makeText(this, AppStrings.statusTagTooSmall, Toast.LENGTH_LONG).show()
            }
            is NfcWriteResult.Error -> {
                setStatusBanner("${AppStrings.statusTagWriteError} (${res.message})", "#4A1C1C", "#FF8A80")
                Toast.makeText(this, AppStrings.statusTagWriteError, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun enableNfcForegroundDispatch() {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return
        val intent = Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, flags)
        val filters = arrayOf(IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED))
        try {
            adapter.enableForegroundDispatch(this, pendingIntent, filters, null)
        } catch (_: Exception) {}
    }

    private fun disableNfcForegroundDispatch() {
        try {
            nfcAdapter?.disableForegroundDispatch(this)
        } catch (_: Exception) {}
    }

    private fun updateSpoolmanOnlineUi(online: Boolean) {
        isSpoolmanOnline = online
        if (online) {
            spoolmanStatusBadge.text = AppStrings.statusOnline
            (spoolmanStatusBadge.background as? GradientDrawable)?.setColor(Color.parseColor("#1B4B27"))
            spoolmanStatusBadge.setTextColor(Color.parseColor("#B9F6CA"))
            btnOnlySpoolman.visibility = View.VISIBLE
        } else {
            spoolmanStatusBadge.text = AppStrings.statusOffline
            (spoolmanStatusBadge.background as? GradientDrawable)?.setColor(Color.parseColor("#3A2020"))
            spoolmanStatusBadge.setTextColor(Color.parseColor("#FF8A80"))
            btnOnlySpoolman.visibility = View.GONE
        }
    }

    private fun checkSpoolmanHealthAndAutoUpdate() {
        lifecycleScope.launch {
            val online = manager.pingSpoolman()
            updateSpoolmanOnlineUi(online)

            val res = manager.checkGitHubUpdate(getAppVersionName())
            res.onSuccess { info ->
                if (info.isNewer) {
                    DialogsHelper.showUpdateAvailableDialog(this@MainActivity, info)
                }
            }
        }
    }

    private fun scanLanForSpoolman() {
        Toast.makeText(this, AppStrings.searchingServer, Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val foundUrl = manager.scanForSpoolmanServer()
            if (foundUrl != null) {
                manager.spoolmanUrl = foundUrl
                val ok = manager.pingSpoolman()
                updateSpoolmanOnlineUi(ok)
                Toast.makeText(this@MainActivity, AppStrings.serverFound(foundUrl), Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this@MainActivity, AppStrings.serverNotFound, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun saveOnlyToSpoolman() {
        val data = collectCurrentFormData()
        syncSpoolToServer(data)
    }

    private fun syncSpoolToServer(data: SpoolTagData) {
        lifecycleScope.launch {
            val res = manager.createSpoolInSpoolman(data)
            res.onSuccess { newId ->
                Toast.makeText(
                    this@MainActivity,
                    "${AppStrings.spoolmanSavedOk} (#$newId)",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    this@MainActivity,
                    AppStrings.spoolmanError(err.message ?: "Error"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun openSpoolmanList() {
        lifecycleScope.launch {
            val res = manager.fetchSpoolmanSpools()
            res.onSuccess { spools ->
                updateSpoolmanOnlineUi(true)
                DialogsHelper.showSpoolmanListDialog(
                    context = this@MainActivity,
                    spools = spools,
                    onSpoolSelected = { selected ->
                        fillFormFromData(
                            SpoolTagData(
                                vendor = selected.vendor,
                                material = selected.material,
                                colorHex = selected.colorHex,
                                weightGrams = selected.remainingWeight,
                                nozzleTemp = selected.nozzleTemp,
                                bedTemp = selected.bedTemp,
                                note = selected.comment,
                                formatIndex = manager.selectedFormatIndex
                            )
                        )
                    },
                    onSpoolDeleted = { spoolToDelete, onRemovedFromList ->
                        lifecycleScope.launch {
                            val delRes = manager.deleteSpoolInSpoolman(spoolToDelete.id)
                            delRes.onSuccess {
                                onRemovedFromList()
                                Toast.makeText(this@MainActivity, AppStrings.spoolmanDeletedOk, Toast.LENGTH_SHORT).show()
                            }.onFailure { e ->
                                Toast.makeText(
                                    this@MainActivity,
                                    AppStrings.spoolmanError(e.message ?: "Delete error"),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                )
            }.onFailure { err ->
                updateSpoolmanOnlineUi(false)
                Toast.makeText(
                    this@MainActivity,
                    AppStrings.spoolmanError(err.message ?: "Connection failed"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun openSettingsDialog() {
        DialogsHelper.showSettingsDialog(
            context = this,
            manager = manager,
            currentVersion = getAppVersionName(),
            onPickCertClicked = { pickCertLauncher.launch("*/*") },
            onCheckUpdateClicked = {
                Toast.makeText(this, AppStrings.updateChecking, Toast.LENGTH_SHORT).show()
                lifecycleScope.launch {
                    val res = manager.checkGitHubUpdate(getAppVersionName())
                    res.onSuccess { info ->
                        if (info.isNewer) {
                            DialogsHelper.showUpdateAvailableDialog(this@MainActivity, info)
                        } else {
                            Toast.makeText(this@MainActivity, AppStrings.updateUpToDate, Toast.LENGTH_SHORT).show()
                        }
                    }.onFailure {
                        Toast.makeText(this@MainActivity, AppStrings.updateError, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onSettingsSaved = {
                applySavedTheme(manager.appTheme)
                recreate()
            }
        )
    }

    private suspend fun loadScaledBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            var sample = 1
            while (boundsOpts.outWidth / sample > 1280 || boundsOpts.outHeight / sample > 1280) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getAppVersionName(): String {
        return try {
            val pInfo = packageManager.getPackageInfo(packageName, 0)
            pInfo.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }
}
