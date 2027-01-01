package com.example.rfidspoolman

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.Filter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
Построитель интерфейса главного экрана.
Вынесен из MainActivity, чтобы основной файл оставался компактным.
Все элементы интерфейса через with(act) записываются прямо в поля активити —
остальной код MainActivity продолжает работать без изменений.
*/
class MainScreenBuilder(private val act: MainActivity, private val ui: UiFactory) {
    fun build() {
        with(act) {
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
            WindowCompat.getInsetsController(window, window.decorView)?.apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }

            val basePadH = dp(12)
            val basePadV = dp(10)
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(cBg)
                setPadding(basePadH, basePadV, basePadH, basePadV)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            // Учитываем системные отступы (статус-бар и панель навигации на Android 15/16 Edge-to-Edge)
            ViewCompat.setOnApplyWindowInsetsListener(root) { view, windowInsets ->
                val insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                )
                view.setPadding(
                    basePadH + insets.left,
                    basePadV + insets.top,
                    basePadH + insets.right,
                    basePadV + insets.bottom
                )
                windowInsets
            }

            // 1. Верхняя панель: индикатор сервера слева, три иконки справа
            val topBar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            // Индикатор состояния сервера: точка + подпись слева
            val statusBox = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            act.statusDot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#94A3B8"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply { rightMargin = dp(5) }
            }
            act.statusText = TextView(this).apply {
                text = if (AppStrings.isEnglish) "Checking..." else "Проверка..."
                textSize = 11f
                isSingleLine = true
                setTextColor(cSubText)
            }
            statusBox.addView(act.statusDot)
            statusBox.addView(act.statusText)
            topBar.addView(statusBox)

            // Распорка: занимает всё свободное место и прижимает иконки вправо
            topBar.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            })

            // Три компактные иконки фиксированного размера: ✕ | ↺ | ⚙
            fun makeTopIcon(symbol: String, onClick: () -> Unit): Button {
                return ui.makeIconBtn(symbol).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(40), dp(32)).apply { leftMargin = dp(6) }
                    setOnClickListener { onClick() }
                }
            }
            btnClear = makeTopIcon("\u2715") { clearFields() }
            btnDefaults = makeTopIcon("\u21BA") { applyDefaults(silentLog = false) }
            btnSettings = makeTopIcon("\u2699") { openSettings() }
            topBar.addView(btnClear)
            topBar.addView(btnDefaults)
            topBar.addView(btnSettings)
            root.addView(topBar)

            // 2. Главная карточка параметров
            val cardMain = ui.makeCard().apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            // Строка Формат RFID + кнопка Расширенные
            lblFormat = ui.makeLabel(AppStrings.labelFormat)
            cardMain.addView(lblFormat)
            val rowFormat = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            spFormat = Spinner(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            }
            ui.styleInputBox(spFormat)
            spFormat.adapter = ui.makeThemedSpinnerAdapter(formats)
            rowFormat.addView(spFormat)
            btnAdvanced = Button(this).apply {
                text = AppStrings.btnAdvanced
                textSize = 12.5f
                isAllCaps = false
                isSingleLine = true
                setTextColor(cText)
                setPadding(dp(10), 0, dp(10), 0)
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(cInputBg)
                    setStroke(dp(1), cCardStroke)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)
                ).apply { leftMargin = dp(8) }
                setOnClickListener { openAdvancedDialog() }
            }
            rowFormat.addView(btnAdvanced)
            cardMain.addView(rowFormat)

            // Компактный адаптер без системного ?android:attr/dropdownListPreferredItemHeight.
            // alwaysShowAll = true отключает фильтрацию по введённому тексту, чтобы по кнопке ▼ всегда открывался весь список.
            fun makeCompactDropdownAdapter(items: List<String>, alwaysShowAll: Boolean = false): ArrayAdapter<String> {
                return object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, ArrayList(items)) {
                    private val allItems = ArrayList(items)
                    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                        val tv = (convertView as? TextView) ?: TextView(this@with)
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
                    override fun getFilter(): Filter {
                        if (!alwaysShowAll) return super.getFilter()
                        return object : Filter() {
                            override fun performFiltering(constraint: CharSequence?): FilterResults {
                                return FilterResults().apply {
                                    values = allItems
                                    count = allItems.size
                                }
                            }
                            override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
                                clear()
                                addAll(allItems)
                                notifyDataSetChanged()
                            }
                        }
                    }
                }
            }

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
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f).apply {
                    rightMargin = dp(6)
                }
            }
            lblVendor = ui.makeLabel(AppStrings.labelVendor)
            colVendor.addView(lblVendor)
            val vendorBox = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
            }
            ui.styleInputBox(vendorBox)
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
                dropDownWidth = dp(135)
                setDropDownBackgroundDrawable(GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(cCard)
                    setStroke(dp(1), cCardStroke)
                })
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }
            actvVendor.setAdapter(makeCompactDropdownAdapter(VendorManager.getAllVendors(this)))
            val btnVendorDrop = TextView(this).apply {
                text = "▼"
                textSize = 10f
                setTextColor(cSubText)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.MATCH_PARENT)
                setOnClickListener {
                    actvVendor.dropDownWidth = vendorBox.width.takeIf { it > 0 } ?: dp(135)
                    actvVendor.setAdapter(makeCompactDropdownAdapter(VendorManager.getAllVendors(act)))
                    actvVendor.showDropDown()
                }
            }
            vendorBox.addView(actvVendor)
            vendorBox.addView(btnVendorDrop)
            colVendor.addView(vendorBox)
            rowSpecs.addView(colVendor)

            // Колонка Материал (AutoCompleteTextView для ручного ввода + выпадающий список)
            val colMat = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.55f).apply {
                    rightMargin = dp(6)
                }
            }
            lblMaterial = ui.makeLabel(AppStrings.labelMaterial)
            colMat.addView(lblMaterial)
            val matBox = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
            }
            ui.styleInputBox(matBox)
            actvMaterial = AutoCompleteTextView(this).apply {
                textSize = 13.5f
                isSingleLine = true
                setTextColor(cText)
                setHintTextColor(cSubText)
                hint = "PLA"
                background = null
                threshold = 1
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), 0, dp(2), 0)
                dropDownWidth = dp(135)
                setDropDownBackgroundDrawable(GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(cCard)
                    setStroke(dp(1), cCardStroke)
                })
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }
            // Используем динамический список материалов из MaterialsManager
            actvMaterial.setAdapter(makeCompactDropdownAdapter(materials))
            // При выборе из списка или вводе вручную — обновляем температуры и плотность
            actvMaterial.setOnItemClickListener { _, _, position, _ ->
                val mat = materials.getOrElse(position) { "PLA" }
                applyMaterialPresets(mat)
            }
            actvMaterial.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val mat = s?.toString()?.trim() ?: ""
                    if (mat.isNotEmpty()) {
                        applyMaterialPresets(mat)
                    }
                }
            })
            val btnMatDrop = TextView(this).apply {
                text = "▼"
                textSize = 10f
                setTextColor(cSubText)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.MATCH_PARENT)
                setOnClickListener {
                    actvMaterial.dropDownWidth = matBox.width.takeIf { it > 0 } ?: dp(135)
                    actvMaterial.setAdapter(makeCompactDropdownAdapter(materials))
                    actvMaterial.showDropDown()
                }
            }
            matBox.addView(actvMaterial)
            matBox.addView(btnMatDrop)
            colMat.addView(matBox)
            rowSpecs.addView(colMat)

            // Колонка Вес (г)
            val colWeight = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f)
            }
            lblWeight = ui.makeLabel(AppStrings.labelWeight)
            colWeight.addView(lblWeight)
            val weightBox = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38))
            }
            ui.styleInputBox(weightBox)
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
                setPadding(dp(6), 0, dp(2), 0)
                dropDownWidth = dp(82)
                setDropDownBackgroundDrawable(GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(cCard)
                    setStroke(dp(1), cCardStroke)
                })
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setAdapter(makeCompactDropdownAdapter(weightOptions, alwaysShowAll = true))
            }
            val btnWeightDrop = TextView(this).apply {
                text = "▼"
                textSize = 10f
                setTextColor(cSubText)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(20), ViewGroup.LayoutParams.MATCH_PARENT)
                setOnClickListener {
                    actvWeight.dropDownWidth = weightBox.width.takeIf { it > 0 } ?: dp(82)
                    actvWeight.setAdapter(makeCompactDropdownAdapter(weightOptions, alwaysShowAll = true))
                    actvWeight.showDropDown()
                }
            }
            weightBox.addView(actvWeight)
            weightBox.addView(btnWeightDrop)
            colWeight.addView(weightBox)
            rowSpecs.addView(colWeight)
            cardMain.addView(rowSpecs)

            // Строка Цвет пластика + кнопка По фото
            lblColor = ui.makeLabel(AppStrings.labelColor)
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
            ui.styleInputBox(colorCapsule)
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
            btnPhoto = Button(this).apply {
                text = if (AppStrings.isEnglish) "\ud83d\udcf7 Photo" else "\ud83d\udcf7 По фото"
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
                setOnClickListener { openPhotoColorPicker() }
            }
            rowColor.addView(colorCapsule)
            rowColor.addView(btnPhoto)
            cardMain.addView(rowColor)

            // Быстрая палитра из 16 цветов
            cardMain.addView(ui.buildQuickPalette { hex ->
                etColorHex.setText(hex)
            })
            root.addView(cardMain)

            // 3. Карточки температур
            val tempRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val nozzleFields = mutableListOf<EditText>()
            val (nozzleCard, nozzleTitle) = ui.makeTempCard(AppStrings.labelNozzle, Color.parseColor("#F97316"), nozzleFields)
            lblNozzle = nozzleTitle
            etNozzleMin = nozzleFields[0]
            etNozzleMax = nozzleFields[1]
            (nozzleCard.layoutParams as LinearLayout.LayoutParams).rightMargin = dp(8)
            val bedFields = mutableListOf<EditText>()
            val (bedCard, bedTitle) = ui.makeTempCard(AppStrings.labelBed, Color.parseColor("#3B82F6"), bedFields)
            lblBed = bedTitle
            etBedMin = bedFields[0]
            etBedMax = bedFields[1]
            tempRow.addView(nozzleCard)
            tempRow.addView(bedCard)
            root.addView(tempRow)

            // 3а. Карточка режима записи — после температур
            val cardMode = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(10), dp(14), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(cCard)
                    setStroke(dp(1), cCardStroke)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            lblWriteMode = ui.makeLabel(if (AppStrings.isEnglish) "Write mode" else "Режим записи")
            cardMode.addView(lblWriteMode)
            spWriteMode = Spinner(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)
                )
            }
            ui.styleInputBox(spWriteMode)
            spWriteMode.adapter = ui.makeThemedSpinnerAdapter(act.writeModeLabels())
            spWriteMode.setSelection(act.writeMode.coerceIn(0, 3), false)
            spWriteMode.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (position == act.writeMode) return
                    act.writeMode = position
                    act.prefs.edit().putInt("write_mode", position).apply()
                    act.updatePrimaryButtonText()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
            cardMode.addView(spWriteMode)
            root.addView(cardMode)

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
                text = if (AppStrings.isEnglish) "Read RFID" else "Считать RFID"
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

            // 5а. Третий ряд: На RFID | В Spoolman — точечная запись в одну цель
            val targetActionsRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            btnToRfid = Button(this).apply {
                text = if (AppStrings.isEnglish) "To RFID" else "На RFID"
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
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(6) }
                setOnClickListener { act.writeToRfidOnly() }
            }
            btnToSpoolman = Button(this).apply {
                text = if (AppStrings.isEnglish) "To Spoolman" else "В Spoolman"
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
                setOnClickListener { act.writeToSpoolmanOnly() }
            }
            targetActionsRow.addView(btnToRfid)
            targetActionsRow.addView(btnToSpoolman)
            root.addView(targetActionsRow)

            // 5б. Распорка — окно лога занимает чуть меньше места
            root.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.15f
                )
            })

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
                    DialogsHelper.showFullLogDialog(act, logEntries) {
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
                    DialogsHelper.showDonateDialog(act)
                }
            }
            root.addView(btnDonate)

            setContentView(root)
            ViewCompat.requestApplyInsets(root)
            updatePrimaryButtonText()
            if (logEntries.isNotEmpty()) {
                tvLogBox.text = logEntries.takeLast(20).joinToString("\n")
            }
        }
    }

    // Вспомогательный метод для применения пресетов материала
    private fun applyMaterialPresets(material: String) {
        val temps = act.getMaterialPresets(material)
        if (temps != null) {
            act.etNozzleMin.setText(temps[0].toString())
            act.etNozzleMax.setText(temps[1].toString())
            act.etBedMin.setText(temps[2].toString())
            act.etBedMax.setText(temps[3].toString())
        }
        val density = act.getMaterialDensity(material)
        act.advDensity = density
    }
}