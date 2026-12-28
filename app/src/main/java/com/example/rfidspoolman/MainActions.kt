package com.example.rfidspoolman

import android.widget.Toast

// Действия кнопок главного экрана: главная кнопка и точечные «На RFID» / «В Spoolman».

internal fun MainActivity.startPrimaryAction() {
    when (writeMode) {
        2, 3 -> startFlowSession()
        else -> startSingleSession()
    }
}

// Обычная запись: при нажатии главной кнопки всегда создаётся новая катушка в Spoolman
internal fun MainActivity.startSingleSession() {
    val data = collectSpoolData()
    val sku = nfcManager.generateSku(data.customSku)
    appendLog("--- SKU: $sku ---")
    val tagsToWrite = if (writeMode == 1) 2 else 1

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
                    Toast.makeText(this, "Spoolman: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    } else {
        Toast.makeText(this, if (AppStrings.isEnglish) "Set Spoolman URL in Settings first" else "Сначала укажите адрес Spoolman в Настройках", Toast.LENGTH_SHORT).show()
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
    beginNfcWriteSession(data, sku, pendingSpoolId, tags)
}

// Запись в Spoolman без прошивки метки:
// если катушка с этим SKU уже есть в базе — обновляет её, иначе создаёт новую
internal fun MainActivity.writeToSpoolmanOnly() {
    if (serverUrl.isBlank()) {
        Toast.makeText(this, if (AppStrings.isEnglish) "Set Spoolman URL in Settings first" else "Сначала укажите адрес Spoolman в Настройках", Toast.LENGTH_SHORT).show()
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
        val existingId = pendingSpoolId ?: nfcManager.findSpoolIdBySku(serverUrl, sku)
        val res = if (existingId != null) {
            nfcManager.updateSpoolInSpoolman(serverUrl, existingId, data, sku)
        } else {
            nfcManager.createSpoolInSpoolman(serverUrl, data, sku)
        }
        runOnUiThread {
            btnToSpoolman.isEnabled = true
            res.onSuccess { spoolId ->
                pendingSpoolId = spoolId
                if (existingId != null) {
                    val msg = if (AppStrings.isEnglish) {
                        "Spool #$spoolId updated in Spoolman (SKU: $sku)"
                    } else {
                        "Spool #$spoolId обновлён в Spoolman (SKU: $sku)"
                    }
                    appendLog(msg)
                    Toast.makeText(this, "Spool #$spoolId updated", Toast.LENGTH_SHORT).show()
                } else {
                    appendLog("Spool #$spoolId создан в Spoolman (без записи метки)")
                    Toast.makeText(this, "Spool #$spoolId OK", Toast.LENGTH_SHORT).show()
                }
            }.onFailure { err ->
                appendLog("Spoolman error: ${err.message}")
                Toast.makeText(this, "Spoolman: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }.start()
}
