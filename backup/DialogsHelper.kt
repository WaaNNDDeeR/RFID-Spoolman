package com.example.rfidspoolman

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.text.Editable
import android.text.Html
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.ContextCompat
import java.util.Locale

object DialogsHelper {

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    private fun getThemeColor(context: Context, attrId: Int, fallback: Int): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(attrId, tv, true)) {
            if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
        } else {
            fallback
        }
    }

    // 1. Диалог выбора цвета (Цветовой круг + Готовые цвета)
    fun showColorPickerDialog(
        context: Context,
        initialHex: String,
        onColorSelected: (String) -> Unit
    ) {
        var currentColor = try {
            Color.parseColor(if (initialHex.startsWith("#")) initialHex else "#$initialHex")
        } catch (_: Exception) {
            Color.RED
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 8))
        }

        // Верхняя полоса с превью и HEX-полем
        val previewRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(context, 12))
        }

        val colorPreview = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)).apply {
                marginEnd = dp(context, 12)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(currentColor)
                setStroke(dp(context, 2), Color.GRAY)
            }
        }

        val hexInput = EditText(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setText(String.format("#%06X", 0xFFFFFF and currentColor))
            inputType = InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            maxLines = 1
        }

        previewRow.addView(colorPreview)
        previewRow.addView(hexInput)
        root.addView(previewRow)

        // Вкладки: Цветовой круг / Готовые цвета
        val tabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(context, 10))
        }
        val btnTabWheel = Button(context).apply {
            text = AppStrings.tabWheel
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnTabPresets = Button(context).apply {
            text = AppStrings.tabPresets
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tabRow.addView(btnTabWheel)
        tabRow.addView(btnTabPresets)
        root.addView(tabRow)

        val contentFrame = FrameLayout(context)

        // Контейнер цветового круга
        val wheelContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val colorWheel = ColorWheelView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(context, 230), dp(context, 230)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }

        val brightnessLabel = TextView(context).apply {
            text = AppStrings.labelBrightness
            setPadding(0, dp(context, 10), 0, dp(context, 4))
        }

        val brightnessSeek = SeekBar(context).apply {
            max = 100
            progress = 100
        }

        wheelContainer.addView(colorWheel)
        wheelContainer.addView(brightnessLabel)
        wheelContainer.addView(brightnessSeek)

        // Контейнер готовых цветов (палитра популярных филаментов)
        val presetScroll = ScrollView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 260)
            )
            visibility = View.GONE
        }
        val presetGrid = GridLayout(context).apply {
            columnCount = 5
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val filamentColors = listOf(
            "#FFFFFF", "#E0E0E0", "#9E9E9E", "#424242", "#121212",
            "#F44336", "#D32F2F", "#E91E63", "#FF4081", "#9C27B0",
            "#673AB7", "#3F51B5", "#2196F3", "#03A9F4", "#00BCD4",
            "#009688", "#4CAF50", "#8BC34A", "#CDDC39", "#FFEB3B",
            "#FFC107", "#FF9800", "#FF5722", "#795548", "#D7CCC8",
            "#FFD700", "#C0C0C0", "#CD7F32", "#1B5E20", "#0D47A1"
        )

        var isUpdatingFromCode = false
        fun updateSelectedColor(newColor: Int, updateWheel: Boolean = false) {
            currentColor = newColor
            (colorPreview.background as? GradientDrawable)?.setColor(newColor)
            isUpdatingFromCode = true
            hexInput.setText(String.format("#%06X", 0xFFFFFF and newColor))
            isUpdatingFromCode = false
            if (updateWheel) {
                val hsv = FloatArray(3)
                Color.colorToHSV(newColor, hsv)
                brightnessSeek.progress = (hsv[2] * 100).toInt()
                colorWheel.setColor(newColor)
            }
        }

        for (hex in filamentColors) {
            val swatch = View(context).apply {
                val size = dp(context, 44)
                val margin = dp(context, 6)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = size
                    height = size
                    setMargins(margin, margin, margin, margin)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(hex))
                    setStroke(dp(context, 1), Color.GRAY)
                }
                setOnClickListener {
                    updateSelectedColor(Color.parseColor(hex), updateWheel = true)
                }
            }
            presetGrid.addView(swatch)
        }
        presetScroll.addView(presetGrid)

        contentFrame.addView(wheelContainer)
        contentFrame.addView(presetScroll)
        root.addView(contentFrame)

        // Синхронизация круга, яркости и HEX
        colorWheel.setColor(currentColor)
        val initHsv = FloatArray(3)
        Color.colorToHSV(currentColor, initHsv)
        brightnessSeek.progress = (initHsv[2] * 100).toInt()

        colorWheel.onColorChanged = { picked ->
            val hsv = FloatArray(3)
            Color.colorToHSV(picked, hsv)
            hsv[2] = brightnessSeek.progress / 100f
            updateSelectedColor(Color.HSVToColor(hsv), updateWheel = false)
        }

        brightnessSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val hsv = FloatArray(3)
                Color.colorToHSV(currentColor, hsv)
                hsv[2] = progress / 100f
                val adjusted = Color.HSVToColor(hsv)
                colorWheel.setBrightness(progress / 100f)
                updateSelectedColor(adjusted, updateWheel = false)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        hexInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isUpdatingFromCode) return
                val raw = s?.toString()?.trim() ?: return
                val clean = if (raw.startsWith("#")) raw else "#$raw"
                if (clean.length == 7) {
                    try {
                        val parsed = Color.parseColor(clean)
                        currentColor = parsed
                        (colorPreview.background as? GradientDrawable)?.setColor(parsed)
                        val hsv = FloatArray(3)
                        Color.colorToHSV(parsed, hsv)
                        brightnessSeek.progress = (hsv[2] * 100).toInt()
                        colorWheel.setColor(parsed)
                    } catch (_: Exception) {}
                }
            }
        })

        btnTabWheel.setOnClickListener {
            wheelContainer.visibility = View.VISIBLE
            presetScroll.visibility = View.GONE
        }
        btnTabPresets.setOnClickListener {
            wheelContainer.visibility = View.GONE
            presetScroll.visibility = View.VISIBLE
        }

        AlertDialog.Builder(context)
            .setTitle(AppStrings.dialogColorTitle)
            .setView(root)
            .setPositiveButton(AppStrings.btnApply) { _, _ ->
                onColorSelected(String.format("#%06X", 0xFFFFFF and currentColor))
            }
            .setNegativeButton(AppStrings.btnCancel, null)
            .show()
    }

    // 2. Диалог пипетки с фото (с лупой-прицелом при касании)
    fun showPhotoEyedropperDialog(
        context: Context,
        bitmap: Bitmap,
        onColorSelected: (String) -> Unit
    ) {
        var pickedColor = Color.WHITE

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 8))
        }

        val hintTv = TextView(context).apply {
            text = AppStrings.dialogEyedropperHint
            textSize = 13f
            setPadding(0, 0, 0, dp(context, 8))
        }
        root.addView(hintTv)

        val previewRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(context, 10))
        }

        val swatch = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)).apply {
                marginEnd = dp(context, 12)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(pickedColor)
                setStroke(dp(context, 2), Color.GRAY)
            }
        }

        val hexTv = TextView(context).apply {
            text = "#FFFFFF"
            textSize = 16f
        }

        previewRow.addView(swatch)
        previewRow.addView(hexTv)
        root.addView(previewRow)

        val loupeView = PhotoLoupeView(context, bitmap) { color ->
            pickedColor = color
            (swatch.background as? GradientDrawable)?.setColor(color)
            hexTv.text = String.format("#%06X", 0xFFFFFF and color)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 320)
            )
        }
        root.addView(loupeView)

        AlertDialog.Builder(context)
            .setTitle(AppStrings.dialogEyedropperTitle)
            .setView(root)
            .setPositiveButton(AppStrings.btnApply) { _, _ ->
                onColorSelected(String.format("#%06X", 0xFFFFFF and pickedColor))
            }
            .setNegativeButton(AppStrings.btnCancel, null)
            .show()
    }

    private class PhotoLoupeView(
        context: Context,
        private val bitmap: Bitmap,
        private val onPixelPicked: (Int) -> Unit
    ) : View(context) {

        private var touchX = -1f
        private var touchY = -1f
        private val drawMatrix = Matrix()
        private val inverseMatrix = Matrix()
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.WHITE
        }
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f
            color = Color.BLACK
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width <= 0 || height <= 0) return

            val scale = minOf(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
            val dx = (width - bitmap.width * scale) / 2f
            val dy = (height - bitmap.height * scale) / 2f

            drawMatrix.reset()
            drawMatrix.postScale(scale, scale)
            drawMatrix.postTranslate(dx, dy)
            drawMatrix.invert(inverseMatrix)

            canvas.drawBitmap(bitmap, drawMatrix, null)

            if (touchX >= 0f && touchY >= 0f) {
                canvas.drawCircle(touchX, touchY, 34f, shadowPaint)
                canvas.drawCircle(touchX, touchY, 34f, ringPaint)
                canvas.drawCircle(touchX, touchY, 5f, shadowPaint)
                canvas.drawCircle(touchX, touchY, 5f, ringPaint)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    touchX = event.x.coerceIn(0f, width.toFloat())
                    touchY = event.y.coerceIn(0f, height.toFloat())

                    val pts = floatArrayOf(touchX, touchY)
                    inverseMatrix.mapPoints(pts)
                    val bx = pts[0].toInt()
                    val by = pts[1].toInt()
                    if (bx in 0 until bitmap.width && by in 0 until bitmap.height) {
                        val pixel = bitmap.getPixel(bx, by)
                        onPixelPicked(pixel)
                    }
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    // 3. Диалог настроек
    fun showSettingsDialog(
        context: Context,
        manager: NfcSpoolManager,
        currentVersion: String,
        onPickCertClicked: () -> Unit,
        onCheckUpdateClicked: () -> Unit,
        onSettingsSaved: () -> Unit
    ) {
        val scroll = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 18), dp(context, 12), dp(context, 18), dp(context, 12))
        }

        // Язык
        root.addView(TextView(context).apply {
            text = AppStrings.labelLanguage
            textSize = 13f
        })
        val langSpinner = Spinner(context).apply {
            adapter = ArrayAdapter(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Русский (RU)", "English (EN)")
            )
            setSelection(if (manager.appLang == "en") 1 else 0)
        }
        root.addView(langSpinner)

        // Тема
        root.addView(TextView(context).apply {
            text = AppStrings.labelTheme
            textSize = 13f
            setPadding(0, dp(context, 10), 0, 0)
        })
        val themeSpinner = Spinner(context).apply {
            adapter = ArrayAdapter(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                listOf(AppStrings.themeSystem, AppStrings.themeLight, AppStrings.themeDark)
            )
            setSelection(
                when (manager.appTheme) {
                    "light" -> 1
                    "dark" -> 2
                    else -> 0
                }
            )
        }
        root.addView(themeSpinner)

        // Адрес сервера Spoolman
        root.addView(TextView(context).apply {
            text = AppStrings.labelSpoolmanUrl
            textSize = 13f
            setPadding(0, dp(context, 12), 0, 0)
        })
        val urlInput = EditText(context).apply {
            hint = AppStrings.hintSpoolmanUrl
            setText(manager.spoolmanUrl)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            maxLines = 1
        }
        root.addView(urlInput)

        // Секция SSL / Basic Auth
        root.addView(TextView(context).apply {
            text = AppStrings.labelAuthSection
            textSize = 13f
            setPadding(0, dp(context, 14), 0, dp(context, 4))
        })

        val trustSslCb = CheckBox(context).apply {
            text = AppStrings.cbTrustAllSsl
            isChecked = manager.trustAllSsl
        }
        root.addView(trustSslCb)

        val userInput = EditText(context).apply {
            hint = AppStrings.hintBasicUser
            setText(manager.basicAuthUser)
            maxLines = 1
        }
        root.addView(userInput)

        val passInput = EditText(context).apply {
            hint = AppStrings.hintBasicPass
            setText(manager.basicAuthPass)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            maxLines = 1
        }
        root.addView(passInput)

        val certStatusTv = TextView(context).apply {
            text = AppStrings.certSelectedStatus(manager.hasClientCert())
            textSize = 12f
            setPadding(0, dp(context, 8), 0, dp(context, 4))
        }
        root.addView(certStatusTv)

        val certRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val btnPickCert = Button(context).apply {
            text = AppStrings.btnPickClientCert
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { onPickCertClicked() }
        }
        val btnClearCert = Button(context).apply {
            text = AppStrings.btnClearClientCert
            textSize = 12f
            visibility = if (manager.hasClientCert()) View.VISIBLE else View.GONE
            setOnClickListener {
                manager.clearClientCert()
                certStatusTv.text = AppStrings.certSelectedStatus(false)
                visibility = View.GONE
            }
        }
        certRow.addView(btnPickCert)
        certRow.addView(btnClearCert)
        root.addView(certRow)

        val certPassInput = EditText(context).apply {
            hint = AppStrings.hintCertPass
            setText(manager.clientCertPassword)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            maxLines = 1
        }
        root.addView(certPassInput)

        // Кнопка проверки обновлений GitHub
        val btnUpdate = Button(context).apply {
            text = "${AppStrings.btnCheckUpdates} (v$currentVersion)"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(context, 14)
            }
            setOnClickListener { onCheckUpdateClicked() }
        }
        root.addView(btnUpdate)

        scroll.addView(root)

        AlertDialog.Builder(context)
            .setTitle(AppStrings.dialogSettingsTitle)
            .setView(scroll)
            .setPositiveButton(AppStrings.btnSave) { _, _ ->
                manager.appLang = if (langSpinner.selectedItemPosition == 1) "en" else "ru"
                AppStrings.currentLang = manager.appLang
                manager.appTheme = when (themeSpinner.selectedItemPosition) {
                    1 -> "light"
                    2 -> "dark"
                    else -> "system"
                }
                manager.spoolmanUrl = urlInput.text.toString()
                manager.trustAllSsl = trustSslCb.isChecked
                manager.basicAuthUser = userInput.text.toString().trim()
                manager.basicAuthPass = passInput.text.toString()
                manager.clientCertPassword = certPassInput.text.toString()
                onSettingsSaved()
            }
            .setNegativeButton(AppStrings.btnCancel, null)
            .show()
    }

    // 4. Диалог справки и информации
    fun showInfoDialog(context: Context, currentVersion: String) {
        val scroll = ScrollView(context)
        val tv = TextView(context).apply {
            setPadding(dp(context, 20), dp(context, 14), dp(context, 20), dp(context, 14))
            textSize = 14f
            val fullHtml = "${AppStrings.infoContent}<br/><br/><b>Версия приложения:</b> v$currentVersion"
            text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Html.fromHtml(fullHtml, Html.FROM_HTML_MODE_LEGACY)
            } else {
                @Suppress("DEPRECATION")
                Html.fromHtml(fullHtml)
            }
        }
        scroll.addView(tv)

        AlertDialog.Builder(context)
            .setTitle(AppStrings.dialogInfoTitle)
            .setView(scroll)
            .setPositiveButton(AppStrings.btnClose, null)
            .show()
    }

    // 5. Диалог доступного обновления с GitHub
    fun showUpdateAvailableDialog(context: Context, release: UpdateInfo) {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 12), dp(context, 20), dp(context, 8))
        }

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 180)
            )
        }
        val notesTv = TextView(context).apply {
            text = release.body.ifBlank { release.title }
            textSize = 14f
        }
        scroll.addView(notesTv)
        container.addView(scroll)

        AlertDialog.Builder(context)
            .setTitle(AppStrings.dialogUpdateTitle(release.versionTag))
            .setView(container)
            .setPositiveButton(AppStrings.btnDownloadUpdate) { _, _ ->
                val targetUrl = release.apkUrl.ifBlank { release.htmlUrl }
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                } catch (_: Exception) {}
            }
            .setNegativeButton(AppStrings.btnLater, null)
            .show()
    }

    // 6. Диалог выбора / удаления катушек из Spoolman
    fun showSpoolmanListDialog(
        context: Context,
        spools: List<SpoolmanSpool>,
        onSpoolSelected: (SpoolmanSpool) -> Unit,
        onSpoolDeleted: (SpoolmanSpool, () -> Unit) -> Unit
    ) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 8))
        }

        val searchInput = EditText(context).apply {
            hint = AppStrings.dialogSpoolsSearchHint
            maxLines = 1
        }
        root.addView(searchInput)

        val emptyTv = TextView(context).apply {
            text = AppStrings.dialogSpoolsEmpty
            gravity = Gravity.CENTER
            setPadding(0, dp(context, 20), 0, dp(context, 20))
            visibility = if (spools.isEmpty()) View.VISIBLE else View.GONE
        }
        root.addView(emptyTv)

        val listView = ListView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 360)
            )
        }
        root.addView(listView)

        val allSpools = spools.toMutableList()
        val filteredSpools = spools.toMutableList()

        val textPrimary = getThemeColor(context, android.R.attr.textColorPrimary, Color.BLACK)
        val textSecondary = getThemeColor(context, android.R.attr.textColorSecondary, Color.DKGRAY)

        lateinit var dialog: AlertDialog

        val adapter = object : ArrayAdapter<SpoolmanSpool>(context, 0, filteredSpools) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val spool = getItem(position) ?: return View(context)

                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(context, 8), dp(context, 10), dp(context, 8), dp(context, 10))
                }

                val colorCircle = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(context, 28), dp(context, 28)).apply {
                        marginEnd = dp(context, 12)
                    }
                    val parsed = try {
                        Color.parseColor(spool.colorHex)
                    } catch (_: Exception) {
                        Color.GRAY
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(parsed)
                        setStroke(dp(context, 1), Color.GRAY)
                    }
                }

                val infoCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }

                val titleTv = TextView(context).apply {
                    text = "#${spool.id} • ${spool.vendor} ${spool.material}"
                    textSize = 15f
                    setTextColor(textPrimary)
                }

                val subText = buildString {
                    append("${spool.remainingWeight}g / ${spool.initialWeight}g • ${spool.nozzleTemp}°C / ${spool.bedTemp}°C")
                    if (spool.comment.isNotBlank()) append(" • ${spool.comment}")
                }
                val subTv = TextView(context).apply {
                    text = subText
                    textSize = 12f
                    setTextColor(textSecondary)
                }

                infoCol.addView(titleTv)
                infoCol.addView(subTv)

                val delBtn = Button(context).apply {
                    text = "✕"
                    textSize = 13f
                    layoutParams = LinearLayout.LayoutParams(dp(context, 42), dp(context, 40))
                    setOnClickListener {
                        AlertDialog.Builder(context)
                            .setTitle(AppStrings.dialogDeleteSpoolTitle)
                            .setMessage(AppStrings.dialogDeleteSpoolMsg(spool.id, "${spool.vendor} ${spool.material}"))
                            .setPositiveButton(AppStrings.btnDelete) { _, _ ->
                                onSpoolDeleted(spool) {
                                    allSpools.removeAll { it.id == spool.id }
                                    filteredSpools.removeAll { it.id == spool.id }
                                    notifyDataSetChanged()
                                    emptyTv.visibility = if (filteredSpools.isEmpty()) View.VISIBLE else View.GONE
                                }
                            }
                            .setNegativeButton(AppStrings.btnCancel, null)
                            .show()
                    }
                }

                row.addView(colorCircle)
                row.addView(infoCol)
                row.addView(delBtn)

                row.setOnClickListener {
                    onSpoolSelected(spool)
                    dialog.dismiss()
                }

                return row
            }
        }

        listView.adapter = adapter

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim()?.lowercase(Locale.getDefault()) ?: ""
                filteredSpools.clear()
                if (q.isEmpty()) {
                    filteredSpools.addAll(allSpools)
                } else {
                    filteredSpools.addAll(
                        allSpools.filter {
                            "#${it.id}".contains(q) ||
                                it.vendor.lowercase(Locale.getDefault()).contains(q) ||
                                it.material.lowercase(Locale.getDefault()).contains(q) ||
                                it.comment.lowercase(Locale.getDefault()).contains(q)
                        }
                    )
                }
                adapter.notifyDataSetChanged()
                emptyTv.visibility = if (filteredSpools.isEmpty()) View.VISIBLE else View.GONE
            }
        })

        dialog = AlertDialog.Builder(context)
            .setTitle(AppStrings.dialogSpoolsTitle)
            .setView(root)
            .setNegativeButton(AppStrings.btnClose, null)
            .create()

        dialog.show()
    }
}
