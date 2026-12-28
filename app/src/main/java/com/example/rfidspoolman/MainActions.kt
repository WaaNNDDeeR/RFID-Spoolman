package com.example.rfidspoolman

import android.widget.Toast

// Действия кнопок главного экрана: главная кнопка и точечные «На RFID» / «В Spoolman».

internal fun MainActivity.startPrimaryAction() {
    when (writeMode) {
        2, 3 -> startFlowSession()
        else -> startSingleSession()
    }
}

// Обычная запись: катушка в Spoolman создаётся всегда, если указан адрес сервера
internal fun MainActivity.startSingleSession() {
    val data = collectSpoolData()
    val sku = nfcManager.generateSku(data.customSku)
    appendLog("--- SKU: $sku ---")
    val tagsToWrite = if (writeMode == 1) 2 else 1

    // Сбрасываем старый ID, чтобы главная кнопка всегда создавала новую катушку в Spoolman
    pendingSpoolId = null

    if (serverUrl.isNotBlank()) {
        btnPrimaryAction.isEnabled = false
        Thread {
            val res = nfcManager.createSpoolInSpoolman(serverUrl, data, sku)
            runOnUiThread {
                btnPrimaryAction.isEnabled = true
                res.onSuccess { createdId ->
                    beginNfcWriteSession(data, sku, createdId, tagsToWrite)
                }.onFailure { err ->
                    appendLog("Spoolman error: ${err.message}")
                    Toast.makeText(this, "Spoolman: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    } else {
        Toast.makeText(
            this,
            if (AppStrings.isEnglish) "Set Spoolman URL in Settings first" else "Сначала укажите адрес Spoolman в Настройках",
            Toast.LENGTH_SHORT
        ).show()
        openSettings()
    }
}

// Запись только на RFID-метки, без Spoolman — по выбранному режиму записи
internal fun MainActivity.writeToRfidOnly() {
    val data = collectSpoolData()
    if (writeMode >= 2) {
        // Поток: метки пишутся подряд (по одной или парами), катушки не создаются
        startFlowSession(writeTags = true, createSpools = false)
        return
    }
    val tags = if (writeMode == 1) 2 else 1
    val sku = nfcManager.generateSku(data.customSku)
    appendLog("--- SKU: $sku ---")
    beginNfcWriteSession(data, sku, null, tags)
}

// Создание катушки только в Spoolman, без записи метки
internal fun MainActivity.writeToSpoolmanOnly() {
    if (serverUrl.isBlank()) {
        Toast.makeText(
            this,
            if (AppStrings.isEnglish) "Set Spoolman URL in Settings first" else "Сначала укажите адрес Spoolman в Настройках",
            Toast.LENGTH_SHORT
        ).show()
        openSettings()
        return
    }
    if (writeMode >= 2) {
        // Поток: катушки создаются подряд, метки не пишутся — по кнопке в диалоге
        startFlowSession(writeTags = false, createSpools = true)
        return
    }
    val data = collectSpoolData()
    val sku = nfcManager.generateSku(data.customSku)
    appendLog("--- SKU: $sku ---")
    btnToSpoolman.isEnabled = false
    Thread {
        val res = nfcManager.createSpoolInSpoolman(serverUrl, data, sku)
        runOnUiThread {
            btnToSpoolman.isEnabled = true
            res.onSuccess { createdId ->
                pendingSpoolId = createdId
                appendLog("Spool #$createdId создан в Spoolman (без записи метки)")
                Toast.makeText(this, "Spool #$createdId OK", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                appendLog("Spoolman error: ${err.message}")
                Toast.makeText(this, "Spoolman: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }.start()
}
