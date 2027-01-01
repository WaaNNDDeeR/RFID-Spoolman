package com.example.rfidspoolman

import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

// Диалоги главного экрана: настройки, расширенные параметры, выбор из Spoolman,
// подбор цвета по фото и колесо цвета.
internal fun MainActivity.openSettings() {
    val currentState = DialogsHelper.SettingsState(
        serverUrl = serverUrl,
        themeMode = themeMode,
        defaultVendor = VendorManager.getDefaultVendor(this),
        showDonate = showDonate,
        useServerVendors = VendorManager.shouldUseServerVendors(this),
        useServerMaterials = MaterialsManager.shouldUseServerMaterials(this)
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
            themeMode = updated.themeMode
            showDonate = updated.showDonate

            // Сохраняем галочки "Брать с сервера" в SharedPreferences
            VendorManager.setUseServerVendors(this, updated.useServerVendors)
            MaterialsManager.setUseServerMaterials(this, updated.useServerMaterials)

            savePrefs()
            refreshVendorDropdownAdapter()
            btnDonate.visibility = if (showDonate) View.VISIBLE else View.GONE
            updatePrimaryButtonText()
            appendLog(AppStrings.logSettingsSaved)
            checkServerStatus()

            // Если галочка для производителей включена — тянем их с сервера
            if (updated.useServerVendors && serverUrl.isNotBlank()) {
                syncVendorsFromServer()
            } else {
                refreshVendorDropdownAdapter()
            }

            // Если галочка для материалов включена — тянем их с сервера
            if (updated.useServerMaterials && serverUrl.isNotBlank()) {
                syncMaterialsFromServer()
            } else {
                refreshMaterialsDropdown()
            }

            if (themeChanged) {
                buildMainUi()
            }
        }
    )
}

internal fun MainActivity.openAdvancedDialog() {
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

internal fun MainActivity.openSpoolmanPicker() {
    if (serverUrl.isBlank()) {
        Toast.makeText(this, if (AppStrings.isEnglish) "Set Spoolman URL in Settings first" else "Сначала укажите адрес Spoolman в Настройках", Toast.LENGTH_SHORT).show()
        openSettings()
        return
    }
    DialogsHelper.showSpoolmanPickerDialog(this, serverUrl, nfcManager) { item ->
        actvVendor.setText(item.vendor)
        // ИСПРАВЛЕНО: actvMaterial вместо spMaterial — просто вставляем текст материала
        actvMaterial.setText(item.material, false)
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
        appendLog(AppStrings.logLoadedFromSpoolman(item.id, item.remainingGrams))
    }
}

// ---------- Подбор цвета по фото ----------
internal fun MainActivity.openPhotoColorPicker() {
    AlertDialog.Builder(themedDialogCtx())
        .setTitle(if (AppStrings.isEnglish) "Pick color from photo" else "Цвет по фото")
        .setItems(
            arrayOf(
                if (AppStrings.isEnglish) "\ud83d\udcf7 Take photo" else "\ud83d\udcf7 Сделать фото",
                if (AppStrings.isEnglish) "\ud83d\udcba From gallery" else "\ud83d\udcba Из галереи"
            )
        ) { _, which ->
            if (which == 0) launchCamera() else launchGallery()
        }
        .setNegativeButton(AppStrings.btnCancel, null)
        .show()
}

internal fun MainActivity.launchCamera() {
    try {
        val dir = File(cacheDir, "photos")
        if (!dir.exists()) dir.mkdirs()
        val photoFile = File(dir, "color_pick_" + System.currentTimeMillis() + ".jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", photoFile)
        pendingCameraUri = uri
        cameraLauncher?.launch(uri)
    } catch (e: Exception) {
        Toast.makeText(this, "Camera: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

internal fun MainActivity.launchGallery() {
    galleryLauncher?.launch("image/*")
}

// Декодирование изображения с понижением разрешения, чтобы не поймать OOM
internal fun MainActivity.decodeSampledBitmap(uri: Uri, maxSide: Int): Bitmap? {
    return try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
        var sample = 1
        while (opts.outWidth / sample > maxSide || opts.outHeight / sample > maxSide) {
            sample *= 2
        }
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, o2)
        }
    } catch (_: Exception) {
        null
    }
}

internal fun MainActivity.showPhotoColorDialog(uri: Uri) {
    val bmp = decodeSampledBitmap(uri, 1024) ?: run {
        Toast.makeText(
            this,
            if (AppStrings.isEnglish) "Failed to load image" else "Не удалось открыть изображение",
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    val dark = isDarkTheme()
    val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
    val cSubText = if (dark) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
    val container = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(10), dp(20), dp(4))
    }
    val info = TextView(this).apply {
        textSize = 12.5f
        setTextColor(cSubText)
        text = if (AppStrings.isEnglish) "Tap or slide on the photo to pick a color" else "Нажмите или ведите пальцем по фото, чтобы выбрать цвет"
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
    }
    container.addView(info)
    val iv = ImageView(this).apply {
        adjustViewBounds = true
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
    }
    iv.setImageBitmap(bmp)
    container.addView(iv)
    val swatch = View(this).apply {
        background = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(Color.WHITE)
            setStroke(dp(1), cSubText)
        }
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(26)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(6)
        }
    }
    container.addView(swatch)
    val hexLabel = TextView(this).apply {
        textSize = 15f
        setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        setTextColor(cText)
        gravity = Gravity.CENTER
        text = "#FFFFFF"
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) }
    }
    container.addView(hexLabel)
    iv.setOnTouchListener { v, event ->
        if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
            val dw = iv.drawable?.bounds?.width()?.toFloat() ?: 0f
            val dh = iv.drawable?.bounds?.height()?.toFloat() ?: 0f
            if (dw > 0 && dh > 0) {
                val ox = (v.width - dw) / 2f
                val oy = (v.height - dh) / 2f
                val px = ((event.x - ox) / dw * bmp.width).toInt().coerceIn(0, bmp.width - 1)
                val py = ((event.y - oy) / dh * bmp.height).toInt().coerceIn(0, bmp.height - 1)
                val c = bmp.getPixel(px, py)
                val hex = String.format(Locale.US, "#%06X", 0xFFFFFF and c)
                hexLabel.text = hex
                (swatch.background as? GradientDrawable)?.setColor(c)
                return@setOnTouchListener true
            }
        }
        false
    }
    val dlg = AlertDialog.Builder(themedDialogCtx())
        .setTitle(if (AppStrings.isEnglish) "Pick color from photo" else "Цвет по фото")
        .setView(container)
        .setPositiveButton(if (AppStrings.isEnglish) "Apply" else "Применить") { _, _ ->
            val hex = hexLabel.text.toString().replace("#", "")
            if (hex.length == 6) {
                etColorHex.setText(hex)
                updateColorPreview(hex)
                appendLog("Color: #$hex (photo)")
            }
        }
        .setNegativeButton(AppStrings.btnCancel, null)
        .create()
    dlg.show()
    dlg.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}

internal fun MainActivity.openColorWheel() {
    val currentHex = etColorHex.text.toString().trim().ifEmpty { "FFFFFF" }
    DialogsHelper.showColorPickerDialog(this, currentHex) { pickedHex ->
        etColorHex.setText(pickedHex)
    }
}