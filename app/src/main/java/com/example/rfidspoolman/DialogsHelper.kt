package com.example.rfidspoolman

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

object DialogsHelper {

    data class SettingsState(
        val serverUrl: String,
        val writeRfid: Boolean,
        val writeSpoolman: Boolean,
        val tagCount: Int,
        val themeMode: Int,
        val defaultVendor: String,
        val showDonate: Boolean = true
    )

    data class AdvancedState(
        val diameter: Double,
        val density: Double,
        val spoolWeight: Int,
        val filamentName: String,
        val price: Double,
        val customSku: String,
        val location: String,
        val comment: String,
        val forceNewFilament: Boolean
    )

    private fun isDarkMode(ctx: Context): Boolean {
        val p = ctx.getSharedPreferences("rfid_spoolman_prefs", Context.MODE_PRIVATE)
        return when (p.getInt("theme_mode", 0)) {
            1 -> true
            2 -> false
            else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    @Suppress("DEPRECATION")
    private fun themedBuilder(ctx: Context): AlertDialog.Builder {
        val themeRes = if (isDarkMode(ctx)) {
            AlertDialog.THEME_DEVICE_DEFAULT_DARK
        } else {
            AlertDialog.THEME_DEVICE_DEFAULT_LIGHT
        }
        return AlertDialog.Builder(ctx, themeRes)
    }

    private fun styleDialogWindow(dialog: AlertDialog, dark: Boolean) {
        val bg = GradientDrawable().apply {
            cornerRadius = 28f
            setColor(if (dark) Color.parseColor("#0F172A") else Color.WHITE)
            setStroke(2, if (dark) Color.parseColor("#334155") else Color.parseColor("#CBD5E1"))
        }
        dialog.window?.setBackgroundDrawable(bg)
        val btnColor = if (dark) Color.parseColor("#60A5FA") else Color.parseColor("#2563EB")
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(btnColor)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(btnColor)
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(btnColor)
    }

    private fun makeThemedSpinnerAdapter(ctx: Context, items: List<String>, dark: Boolean): ArrayAdapter<String> {
        val textColor = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val bgColor = if (dark) Color.parseColor("#1E293B") else Color.WHITE
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        return object : ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(textColor)
                v.textSize = 14f
                v.setPadding(dp(6), dp(8), dp(24), dp(8))
                return v
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setTextColor(textColor)
                v.setBackgroundColor(bgColor)
                v.setPadding(dp(12), dp(10), dp(12), dp(10))
                return v
            }
        }
    }

    fun showSettingsDialog(
        ctx: Context,
        current: SettingsState,
        nfcManager: NfcSpoolManager,
        onLanguageChanged: () -> Unit,
        onSave: (SettingsState) -> Unit
    ) {
        val dark = isDarkMode(ctx)
        val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val cSubText = if (dark) Color.parseColor("#CBD5E1") else Color.parseColor("#334155")

        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val scroll = ScrollView(ctx)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
        }
        scroll.addView(root)

        fun addSectionTitle(text: String): TextView {
            return TextView(ctx).apply {
                this.text = text
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(cSubText)
                setPadding(0, dp(10), 0, dp(4))
                root.addView(this)
            }
        }

        // 1. Переключатель языка EN / RU
        val lblLang = addSectionTitle(AppStrings.settingsLanguage)
        val langRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val btnRu = Button(ctx).apply {
            text = "RU"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(6) }
        }
        val btnEn = Button(ctx).apply {
            text = "EN"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
        }

        fun updateLangButtons() {
            val activeBg = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#2563EB"))
            }
            val inactiveBg = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(if (dark) Color.parseColor("#334155") else Color.parseColor("#E2E8F0"))
            }
            val inactiveText = if (dark) Color.parseColor("#CBD5E1") else Color.parseColor("#334155")
            if (AppStrings.isEnglish) {
                btnEn.background = activeBg
                btnEn.setTextColor(Color.WHITE)
                btnRu.background = inactiveBg
                btnRu.setTextColor(inactiveText)
            } else {
                btnRu.background = activeBg
                btnRu.setTextColor(Color.WHITE)
                btnEn.background = inactiveBg
                btnEn.setTextColor(inactiveText)
            }
        }
        updateLangButtons()
        langRow.addView(btnRu)
        langRow.addView(btnEn)
        root.addView(langRow)

        // 2. Адрес сервера Spoolman + статус + Поиск
        val lblUrl = addSectionTitle(AppStrings.settingsServerUrl)
        val statusRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(4))
        }
        val tvStatus = TextView(ctx).apply {
            text = AppStrings.statusChecking
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.GRAY)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnCheck = Button(ctx).apply {
            text = AppStrings.btnCheck
            textSize = 11f
            setPadding(dp(8), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)).apply {
                rightMargin = dp(4)
            }
        }
        val btnScan = Button(ctx).apply {
            text = AppStrings.btnScanNet
            textSize = 11f
            setPadding(dp(8), 0, dp(8), 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32))
        }
        statusRow.addView(tvStatus)
        statusRow.addView(btnCheck)
        statusRow.addView(btnScan)
        root.addView(statusRow)

        val etUrl = EditText(ctx).apply {
            setText(current.serverUrl)
            hint = "http://192.168.1.100:7912"
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
            textSize = 14f
            setTextColor(cText)
        }
        root.addView(etUrl)

        fun runCheck(urlToTest: String) {
            tvStatus.text = AppStrings.statusChecking
            tvStatus.setTextColor(Color.GRAY)
            Thread {
                val ok = nfcManager.checkConnection(urlToTest)
                tvStatus.post {
                    if (ok) {
                        tvStatus.text = AppStrings.statusOnline
                        tvStatus.setTextColor(Color.parseColor("#22C55E"))
                    } else {
                        tvStatus.text = AppStrings.statusOffline
                        tvStatus.setTextColor(Color.parseColor("#EF4444"))
                    }
                }
            }.start()
        }
        runCheck(current.serverUrl)

        btnCheck.setOnClickListener {
            val norm = nfcManager.normalizeSpoolmanUrl(etUrl.text.toString())
            if (norm.isNotEmpty()) etUrl.setText(norm)
            runCheck(norm)
        }

        btnScan.setOnClickListener {
            tvStatus.text = AppStrings.statusScanning
            tvStatus.setTextColor(Color.parseColor("#3B82F6"))
            btnScan.isEnabled = false
            Thread {
                val found = nfcManager.discoverSpoolmanServer()
                tvStatus.post {
                    btnScan.isEnabled = true
                    if (found != null) {
                        etUrl.setText(found)
                        tvStatus.text = AppStrings.statusOnline
                        tvStatus.setTextColor(Color.parseColor("#22C55E"))
                    } else {
                        tvStatus.text = AppStrings.statusOffline
                        tvStatus.setTextColor(Color.parseColor("#EF4444"))
                    }
                }
            }.start()
        }

        // 3. Производитель по умолчанию + "+ Новый..."
        val lblDefVendor = addSectionTitle(AppStrings.settingsDefaultVendor)
        val vendorItems = VendorManager.getSettingsSpinnerList(ctx)
        val spVendor = Spinner(ctx)
        val vendorAdapter = makeThemedSpinnerAdapter(ctx, vendorItems, dark)
        spVendor.adapter = vendorAdapter

        val etNewVendor = EditText(ctx).apply {
            hint = AppStrings.vendorNewHint
            isSingleLine = true
            textSize = 14f
            setTextColor(cText)
            visibility = View.GONE
        }

        val currentIdx = vendorItems.indexOfFirst { it.equals(current.defaultVendor, ignoreCase = true) }
        if (currentIdx >= 1) {
            spVendor.setSelection(currentIdx)
        } else {
            val nitIdx = vendorItems.indexOf("NIT")
            if (nitIdx >= 1) spVendor.setSelection(nitIdx)
        }

        spVendor.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position == 0) {
                    etNewVendor.visibility = View.VISIBLE
                    etNewVendor.setText("")
                    etNewVendor.requestFocus()
                } else {
                    etNewVendor.visibility = View.GONE
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        root.addView(spVendor)
        root.addView(etNewVendor)

        // 4. Писать в...
        val lblWriteTo = addSectionTitle(AppStrings.settingsWriteTo)
        val chkRfid = CheckBox(ctx).apply {
            text = AppStrings.chkWriteRfid
            isChecked = current.writeRfid
            textSize = 14f
            setTextColor(cText)
        }
        val chkSpoolman = CheckBox(ctx).apply {
            text = AppStrings.chkWriteSpoolman
            isChecked = current.writeSpoolman
            textSize = 14f
            setTextColor(cText)
        }
        chkRfid.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked && !chkSpoolman.isChecked) {
                chkRfid.isChecked = true
                Toast.makeText(ctx, AppStrings.warnSelectAtLeastOne, Toast.LENGTH_SHORT).show()
            }
        }
        chkSpoolman.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked && !chkRfid.isChecked) {
                chkSpoolman.isChecked = true
                Toast.makeText(ctx, AppStrings.warnSelectAtLeastOne, Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(chkRfid)
        root.addView(chkSpoolman)

        // 5. Количество меток
        val lblTagCount = addSectionTitle(AppStrings.settingsTagCount)
        val rgTags = RadioGroup(ctx).apply { orientation = RadioGroup.HORIZONTAL }
        val rb1 = RadioButton(ctx).apply {
            text = AppStrings.rbOneTag
            setTextColor(cText)
            id = View.generateViewId()
            setPadding(0, 0, dp(16), 0)
        }
        val rb2 = RadioButton(ctx).apply {
            text = AppStrings.rbTwoTags
            setTextColor(cText)
            id = View.generateViewId()
        }
        rgTags.addView(rb1)
        rgTags.addView(rb2)
        if (current.tagCount == 2) rgTags.check(rb2.id) else rgTags.check(rb1.id)
        root.addView(rgTags)

        // 6. Тема оформления
        val lblTheme = addSectionTitle(AppStrings.settingsTheme)
        val rgTheme = RadioGroup(ctx).apply { orientation = RadioGroup.HORIZONTAL }
        val rbSys = RadioButton(ctx).apply { text = AppStrings.themeSystem; setTextColor(cText); id = View.generateViewId() }
        val rbDark = RadioButton(ctx).apply { text = AppStrings.themeDark; setTextColor(cText); id = View.generateViewId() }
        val rbLight = RadioButton(ctx).apply { text = AppStrings.themeLight; setTextColor(cText); id = View.generateViewId() }
        rgTheme.addView(rbSys)
        rgTheme.addView(rbDark)
        rgTheme.addView(rbLight)
        when (current.themeMode) {
            1 -> rgTheme.check(rbDark.id)
            2 -> rgTheme.check(rbLight.id)
            else -> rgTheme.check(rbSys.id)
        }
        root.addView(rgTheme)

        // 7. Чекбокс отображения кнопки донатов
        val chkShowDonate = CheckBox(ctx).apply {
            text = AppStrings.settingsShowDonate
            isChecked = current.showDonate
            textSize = 14f
            setTextColor(cText)
            setPadding(0, dp(10), 0, 0)
        }
        root.addView(chkShowDonate)

        val dialog = themedBuilder(ctx)
            .setTitle(AppStrings.settingsTitle)
            .setView(scroll)
            .setPositiveButton(AppStrings.btnSave, null)
            .setNegativeButton(AppStrings.btnCancel, null)
            .create()

        fun refreshTextsOnLangToggle() {
            dialog.setTitle(AppStrings.settingsTitle)
            lblLang.text = AppStrings.settingsLanguage
            lblUrl.text = AppStrings.settingsServerUrl
            btnCheck.text = AppStrings.btnCheck
            btnScan.text = AppStrings.btnScanNet
            lblDefVendor.text = AppStrings.settingsDefaultVendor
            etNewVendor.hint = AppStrings.vendorNewHint
            lblWriteTo.text = AppStrings.settingsWriteTo
            chkRfid.text = AppStrings.chkWriteRfid
            chkSpoolman.text = AppStrings.chkWriteSpoolman
            lblTagCount.text = AppStrings.settingsTagCount
            rb1.text = AppStrings.rbOneTag
            rb2.text = AppStrings.rbTwoTags
            lblTheme.text = AppStrings.settingsTheme
            rbSys.text = AppStrings.themeSystem
            rbDark.text = AppStrings.themeDark
            rbLight.text = AppStrings.themeLight
            chkShowDonate.text = AppStrings.settingsShowDonate
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.text = AppStrings.btnSave
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.text = AppStrings.btnCancel

            val prevSel = spVendor.selectedItemPosition
            val updatedVendors = VendorManager.getSettingsSpinnerList(ctx)
            vendorAdapter.clear()
            vendorAdapter.addAll(updatedVendors)
            vendorAdapter.notifyDataSetChanged()
            if (prevSel in updatedVendors.indices) spVendor.setSelection(prevSel)
        }

        btnRu.setOnClickListener {
            if (AppStrings.isEnglish) {
                AppStrings.isEnglish = false
                updateLangButtons()
                refreshTextsOnLangToggle()
                onLanguageChanged()
            }
        }
        btnEn.setOnClickListener {
            if (!AppStrings.isEnglish) {
                AppStrings.isEnglish = true
                updateLangButtons()
                refreshTextsOnLangToggle()
                onLanguageChanged()
            }
        }

        dialog.show()
        styleDialogWindow(dialog, dark)

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
            var chosenVendor = current.defaultVendor
            if (spVendor.selectedItemPosition == 0) {
                val typed = etNewVendor.text.toString().trim()
                if (typed.isNotEmpty()) {
                    VendorManager.addCustomVendor(ctx, typed)
                    chosenVendor = typed
                }
            } else {
                val sel = spVendor.selectedItem?.toString()
                if (!sel.isNullOrBlank()) chosenVendor = sel
            }
            VendorManager.setDefaultVendor(ctx, chosenVendor)

            val newTheme = when (rgTheme.checkedRadioButtonId) {
                rbDark.id -> 1
                rbLight.id -> 2
                else -> 0
            }
            val newTagCount = if (rgTags.checkedRadioButtonId == rb2.id) 2 else 1
            val normUrl = nfcManager.normalizeSpoolmanUrl(etUrl.text.toString())

            onSave(
                SettingsState(
                    serverUrl = normUrl,
                    writeRfid = chkRfid.isChecked,
                    writeSpoolman = chkSpoolman.isChecked,
                    tagCount = newTagCount,
                    themeMode = newTheme,
                    defaultVendor = chosenVendor,
                    showDonate = chkShowDonate.isChecked
                )
            )
            dialog.dismiss()
        }
    }

    fun showDonateDialog(ctx: Context) {
        val dark = isDarkMode(ctx)
        val isEn = AppStrings.isEnglish
        val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val cSubText = if (dark) Color.parseColor("#CBD5E1") else Color.parseColor("#475569")
        val cCardBg = if (dark) Color.parseColor("#1E293B") else Color.parseColor("#F1F5F9")
        val cCardStroke = if (dark) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")

        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val scroll = ScrollView(ctx)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
        }
        scroll.addView(root)

        val tvIntro = TextView(ctx).apply {
            text = if (isEn) {
                "If RFID+Spoolman saves you time and makes 3D printing easier, you can support the author:"
            } else {
                "Если приложение RFID+Spoolman экономит ваше время и помогает в 3D-печати, вы можете поддержать автора:"
            }
            textSize = 13.5f
            setTextColor(cText)
            setLineSpacing(0f, 1.15f)
            setPadding(0, 0, 0, dp(12))
        }
        root.addView(tvIntro)

        // 1. Кнопка CloudTips (РФ: карты / СБП)
        val btnCloudTips = Button(ctx).apply {
            text = if (isEn) "☕ CloudTips (RU Cards / SBP)" else "☕ Поддержать через CloudTips (Карты РФ / СБП)"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            isAllCaps = false
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#2563EB"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
            setOnClickListener {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://pay.cloudtips.ru/p/0073a8ba"))
                    ctx.startActivity(intent)
                } catch (_: Exception) {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("CloudTips", "https://pay.cloudtips.ru/p/0073a8ba"))
                    Toast.makeText(
                        ctx,
                        if (isEn) "Link copied to clipboard" else "Ссылка скопирована в буфер обмена",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        root.addView(btnCloudTips)

        val tvCryptoHeader = TextView(ctx).apply {
            text = if (isEn) "Crypto wallets (tap Copy):" else "Криптокошельки (нажмите «Копировать»):"
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(cSubText)
            setPadding(0, 0, 0, dp(6))
        }
        root.addView(tvCryptoHeader)

        fun addWalletCard(networkLabel: String, address: String) {
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(cCardBg)
                    setStroke(dp(1), cCardStroke)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            val topRow = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val tvNet = TextView(ctx).apply {
                text = networkLabel
                textSize = 13f
                setTypeface(null, Typeface.BOLD)
                setTextColor(cText)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val btnCopy = Button(ctx).apply {
                text = if (isEn) "Copy" else "Копировать"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                isAllCaps = false
                setTextColor(if (dark) Color.parseColor("#93C5FD") else Color.parseColor("#1D4ED8"))
                setPadding(dp(10), 0, dp(10), 0)
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(if (dark) Color.parseColor("#0F172A") else Color.WHITE)
                    setStroke(dp(1), if (dark) Color.parseColor("#3B82F6") else Color.parseColor("#93C5FD"))
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32))
                setOnClickListener {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(networkLabel, address))
                    Toast.makeText(
                        ctx,
                        if (isEn) "$networkLabel address copied!" else "Адрес $networkLabel скопирован!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            topRow.addView(tvNet)
            topRow.addView(btnCopy)

            val tvAddr = TextView(ctx).apply {
                text = address
                textSize = 11.5f
                setTypeface(Typeface.MONOSPACE, Typeface.NORMAL)
                setTextColor(cSubText)
                setPadding(0, dp(6), 0, 0)
            }

            card.addView(topRow)
            card.addView(tvAddr)
            root.addView(card)
        }

        addWalletCard("TON / USDT (TON)", "UQAk5QEGWm6qDhobXIP8T2J8tOj75IGtrdBPqpu0xshQ5kmX")
        addWalletCard("USDT (TRC-20)", "TUW3ynPb3ZK3s2EXZPW4WqdZmg752m7zk4")
        addWalletCard("ETH / EVM (Arbitrum, Base)", "0x1f3441e149490430532f22228aca295303d1375d")

        val tvFooter = TextView(ctx).apply {
            text = "© 2026 WaaNNDDeeR • github.com/WaaNNDDeeR/RFID-Spoolman"
            textSize = 11.5f
            gravity = Gravity.CENTER
            setTextColor(cSubText)
            setPadding(0, dp(8), 0, 0)
            setOnClickListener {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/WaaNNDDeeR/RFID-Spoolman")))
                } catch (_: Exception) { }
            }
        }
        root.addView(tvFooter)

        val dialog = themedBuilder(ctx)
            .setTitle(AppStrings.donateTitle)
            .setView(scroll)
            .setPositiveButton(AppStrings.btnClose, null)
            .create()
        dialog.show()
        styleDialogWindow(dialog, dark)
    }

    fun showAdvancedDialog(
        ctx: Context,
        current: AdvancedState,
        onSave: (AdvancedState) -> Unit
    ) {
        val dark = isDarkMode(ctx)
        val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val cSubText = if (dark) Color.parseColor("#CBD5E1") else Color.parseColor("#334155")

        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val scroll = ScrollView(ctx)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
        }
        scroll.addView(root)

        fun addField(label: String, initialValue: String, inputType: Int): EditText {
            val tv = TextView(ctx).apply {
                text = label
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(cSubText)
                setPadding(0, dp(8), 0, dp(2))
            }
            val et = EditText(ctx).apply {
                setText(initialValue)
                this.inputType = inputType
                isSingleLine = true
                textSize = 14f
                setTextColor(cText)
            }
            root.addView(tv)
            root.addView(et)
            return et
        }

        val etDiam = addField(
            AppStrings.advDiameter,
            current.diameter.toString(),
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        )
        val etDens = addField(
            AppStrings.advDensity,
            current.density.toString(),
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        )
        val etSpoolW = addField(
            AppStrings.advSpoolWeight,
            current.spoolWeight.toString(),
            InputType.TYPE_CLASS_NUMBER
        )
        val etFilName = addField(
            AppStrings.advFilamentName,
            current.filamentName,
            InputType.TYPE_CLASS_TEXT
        )
        val etPrice = addField(
            AppStrings.advPrice,
            if (current.price > 0.0) current.price.toString() else "0",
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        )
        val etSku = addField(
            AppStrings.advSku,
            current.customSku,
            InputType.TYPE_CLASS_TEXT
        )
        val etLoc = addField(
            AppStrings.advLocation,
            current.location,
            InputType.TYPE_CLASS_TEXT
        )
        val etComm = addField(
            AppStrings.advComment,
            current.comment,
            InputType.TYPE_CLASS_TEXT
        )

        val chkForceNew = CheckBox(ctx).apply {
            text = AppStrings.advForceNew
            isChecked = current.forceNewFilament
            textSize = 13f
            setTextColor(cText)
            setPadding(0, dp(8), 0, 0)
        }
        root.addView(chkForceNew)

        val dialog = themedBuilder(ctx)
            .setTitle(AppStrings.advTitle)
            .setView(scroll)
            .setPositiveButton(AppStrings.btnSave) { _, _ ->
                val d = etDiam.text.toString().replace(',', '.').toDoubleOrNull() ?: 1.75
                val dens = etDens.text.toString().replace(',', '.').toDoubleOrNull() ?: 1.24
                val sw = etSpoolW.text.toString().toIntOrNull() ?: 200
                val pr = etPrice.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(
                    AdvancedState(
                        diameter = d,
                        density = dens,
                        spoolWeight = sw,
                        filamentName = etFilName.text.toString().trim(),
                        price = pr,
                        customSku = etSku.text.toString().trim(),
                        location = etLoc.text.toString().trim(),
                        comment = etComm.text.toString().trim(),
                        forceNewFilament = chkForceNew.isChecked
                    )
                )
            }
            .setNegativeButton(AppStrings.btnCancel, null)
            .create()
        dialog.show()
        styleDialogWindow(dialog, dark)
    }

    fun showSpoolmanPickerDialog(
        ctx: Context,
        serverUrl: String,
        nfcManager: NfcSpoolManager,
        onSpoolSelected: (SpoolmanSpoolItem) -> Unit
    ) {
        val dark = isDarkMode(ctx)
        val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val cSubText = if (dark) Color.parseColor("#CBD5E1") else Color.parseColor("#475569")
        val cHint = if (dark) Color.parseColor("#94A3B8") else Color.parseColor("#64748B")
        val cItemBg = if (dark) Color.parseColor("#1E293B") else Color.parseColor("#F1F5F9")
        val cItemStroke = if (dark) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")

        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }

        val etSearch = EditText(ctx).apply {
            hint = AppStrings.spoolmanSearchHint
            setHintTextColor(cHint)
            isSingleLine = true
            textSize = 14f
            setTextColor(cText)
        }
        root.addView(etSearch)

        val tvStatus = TextView(ctx).apply {
            text = AppStrings.spoolmanLoading
            textSize = 13f
            setTextColor(cSubText)
            setPadding(0, dp(10), 0, dp(10))
        }
        root.addView(tvStatus)

        val maxListHeight = (ctx.resources.displayMetrics.heightPixels * 0.55).toInt()
        val scroll = object : ScrollView(ctx) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val limited = MeasureSpec.makeMeasureSpec(maxListHeight, MeasureSpec.AT_MOST)
                super.onMeasure(widthMeasureSpec, limited)
            }
        }
        val listContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        val dialog = themedBuilder(ctx)
            .setTitle(AppStrings.spoolmanListTitle)
            .setView(root)
            .setNegativeButton(AppStrings.btnClose, null)
            .create()

        var allSpools: MutableList<SpoolmanSpoolItem> = mutableListOf()

        fun renderList(query: String) {
            listContainer.removeAllViews()
            val q = query.trim().lowercase(Locale.US)
            val filtered = if (q.isEmpty()) {
                allSpools
            } else {
                allSpools.filter { item ->
                    item.id.toString().contains(q) ||
                        item.vendor.lowercase(Locale.US).contains(q) ||
                        item.material.lowercase(Locale.US).contains(q) ||
                        item.filamentName.lowercase(Locale.US).contains(q) ||
                        item.sku.lowercase(Locale.US).contains(q) ||
                        item.colorHex.lowercase(Locale.US).contains(q)
                }
            }

            if (filtered.isEmpty()) {
                tvStatus.visibility = View.VISIBLE
                tvStatus.text = AppStrings.spoolmanEmpty
                return
            }
            tvStatus.visibility = View.GONE

            for (item in filtered) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(10), dp(8), dp(10))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(cItemBg)
                        setStroke(dp(1), cItemStroke)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                }

                val colorCircle = View(ctx).apply {
                    val parsed = try {
                        Color.parseColor("#${item.colorHex.take(6).padStart(6, '0')}")
                    } catch (_: Exception) {
                        Color.WHITE
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(parsed)
                        setStroke(dp(1), Color.parseColor("#94A3B8"))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                        rightMargin = dp(10)
                    }
                }

                val textCol = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        rightMargin = dp(6)
                    }
                }

                val titleStr = "#${item.id} • ${item.vendor} ${item.material}"
                val titleLine = TextView(ctx).apply {
                    val subName = if (item.filamentName.isNotBlank() && !item.filamentName.equals("${item.vendor} ${item.material}", ignoreCase = true)) {
                        " (${item.filamentName})"
                    } else ""
                    text = "$titleStr$subName"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(cText)
                }

                val infoLine = TextView(ctx).apply {
                    val skuPart = if (item.sku.isNotBlank()) " • SKU: ${item.sku}" else ""
                    text = "${AppStrings.spoolmanRemaining(item.remainingGrams)} • #${item.colorHex}$skuPart"
                    textSize = 12f
                    setTextColor(cSubText)
                }

                textCol.addView(titleLine)
                textCol.addView(infoLine)

                val btnDel = Button(ctx).apply {
                    text = "✕"
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(0, 0, 0, 0)
                    setTextColor(Color.parseColor("#EF4444"))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(if (dark) Color.parseColor("#2A151B") else Color.parseColor("#FEE2E2"))
                        setStroke(dp(1), Color.parseColor("#EF4444"))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                    setOnClickListener {
                        val confirmDlg = themedBuilder(ctx)
                            .setTitle(AppStrings.deleteSpoolTitle)
                            .setMessage(AppStrings.deleteSpoolConfirm(item.id, "${item.vendor} ${item.material}"))
                            .setPositiveButton(AppStrings.btnDelete) { _, _ ->
                                isEnabled = false
                                Thread {
                                    val delRes = nfcManager.deleteSpoolFromSpoolman(serverUrl, item.id)
                                    root.post {
                                        isEnabled = true
                                        delRes.onSuccess {
                                            allSpools.removeAll { it.id == item.id }
                                            renderList(etSearch.text.toString())
                                        }.onFailure { err ->
                                            Toast.makeText(ctx, err.message ?: "Error", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }.start()
                            }
                            .setNegativeButton(AppStrings.btnCancel, null)
                            .create()
                        confirmDlg.show()
                        styleDialogWindow(confirmDlg, dark)
                    }
                }

                row.addView(colorCircle)
                row.addView(textCol)
                row.addView(btnDel)

                row.setOnClickListener {
                    onSpoolSelected(item)
                    dialog.dismiss()
                }
                listContainer.addView(row)
            }
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderList(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        dialog.show()
        styleDialogWindow(dialog, dark)

        Thread {
            val res = nfcManager.fetchSpoolmanSpools(serverUrl)
            root.post {
                res.onSuccess { list ->
                    allSpools = list.toMutableList()
                    renderList(etSearch.text.toString())
                }.onFailure { err ->
                    tvStatus.visibility = View.VISIBLE
                    tvStatus.text = err.message ?: AppStrings.statusOffline
                    tvStatus.setTextColor(Color.parseColor("#EF4444"))
                }
            }
        }.start()
    }

    fun showColorPickerDialog(
        ctx: Context,
        initialHex: String,
        onColorPicked: (String) -> Unit
    ) {
        val dark = isDarkMode(ctx)
        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        var selectedHex = initialHex.replace("#", "").uppercase(Locale.US).padStart(6, '0').take(6)

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(14), dp(16), dp(8))
        }

        val preview = TextView(ctx).apply {
            text = "#$selectedHex"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            val cInt = try { Color.parseColor("#$selectedHex") } catch (_: Exception) { Color.WHITE }
            setBackgroundColor(cInt)
            setTextColor(if (isColorDark(cInt)) Color.WHITE else Color.BLACK)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply {
                bottomMargin = dp(12)
            }
        }

        val wheel = ColorWheelView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(260), dp(290))
            onColorSelected = { color ->
                selectedHex = "%06X".format(0xFFFFFF and color)
                preview.text = "#$selectedHex"
                preview.setBackgroundColor(color)
                preview.setTextColor(if (isColorDark(color)) Color.WHITE else Color.BLACK)
            }
        }

        container.addView(preview)
        container.addView(wheel)

        val dialog = themedBuilder(ctx)
            .setTitle(AppStrings.colorPickerTitle)
            .setView(container)
            .setPositiveButton(AppStrings.btnSave) { _, _ ->
                onColorPicked(selectedHex)
            }
            .setNegativeButton(AppStrings.btnCancel, null)
            .create()
        dialog.show()
        styleDialogWindow(dialog, dark)
    }

    fun showFullLogDialog(
        ctx: Context,
        logEntries: MutableList<String>,
        onCleared: () -> Unit
    ) {
        val dark = isDarkMode(ctx)
        val cText = if (dark) Color.parseColor("#38BDF8") else Color.parseColor("#0F172A")

        val density = ctx.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val maxScrollHeight = (ctx.resources.displayMetrics.heightPixels * 0.58).toInt()
        val scroll = object : ScrollView(ctx) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val limitedHeight = MeasureSpec.makeMeasureSpec(maxScrollHeight, MeasureSpec.AT_MOST)
                super.onMeasure(widthMeasureSpec, limitedHeight)
            }
        }.apply {
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }

        val tvFull = TextView(ctx).apply {
            text = if (logEntries.isEmpty()) AppStrings.logEmpty else logEntries.joinToString("\n")
            textSize = 12f
            setTextColor(cText)
            setTypeface(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        scroll.addView(tvFull)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }

        val dialog = themedBuilder(ctx)
            .setTitle("${AppStrings.logHistoryTitle} (${logEntries.size})")
            .setView(scroll)
            .setPositiveButton(AppStrings.btnClose, null)
            .setNeutralButton(AppStrings.btnLogClear) { _, _ ->
                onCleared()
            }
            .setNegativeButton(AppStrings.btnLogCopy) { _, _ ->
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("RFID+Spooler Log", logEntries.joinToString("\n")))
                Toast.makeText(ctx, AppStrings.toastLogCopied, Toast.LENGTH_SHORT).show()
            }
            .create()
        dialog.show()
        styleDialogWindow(dialog, dark)
    }

    private fun isColorDark(color: Int): Boolean {
        val darkness = 1 - (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255
        return darkness >= 0.5
    }
}
