package com.example.rfidspoolman

import android.app.AlertDialog
import android.graphics.Color
import android.nfc.Tag
import android.widget.Toast
import com.example.rfidspoolman.MainActivity.NfcMode

// NFC-цикл: сессии записи и чтения, обработка поднесённой метки.
// Вызывается из MainActivity.onNewIntent().
internal fun MainActivity.styleNfcDialogButtons(dialog: AlertDialog) {
    val btnColor = if (isDarkTheme()) Color.parseColor("#60A5FA") else Color.parseColor("#2563EB")
    dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(btnColor)
    dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(btnColor)
    dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(btnColor)
}

internal fun MainActivity.handleNfcTag(tag: Tag) {
    when (nfcMode) {
        NfcMode.WRITE -> {
            if (flowActive) {
                // Потоковый режим: своя катушка и SKU на каждую метку или пару
                handleFlowWrite(tag)
            } else {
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
                                pendingData = null
                                pendingSpoolId = null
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
        }
        NfcMode.READ -> {
            Thread {
                try {
                    val readData = nfcManager.readTag(tag)
                    val foundSpoolId = if (readData != null && readData.customSku.isNotBlank() && serverUrl.isNotBlank()) {
                        nfcManager.findSpoolIdBySku(serverUrl, readData.customSku)
                    } else {
                        null
                    }
                    runOnUiThread {
                        nfcMode = NfcMode.IDLE
                        nfcDialog?.dismiss()
                        if (readData != null) {
                            applyReadDataToUi(readData)
                            pendingSpoolId = foundSpoolId
                            if (readData.customSku.isNotBlank()) {
                                appendLog("RFID SKU: ${readData.customSku}")
                            }
                            if (foundSpoolId != null) {
                                val msg = if (AppStrings.isEnglish) {
                                    "Found spool #$foundSpoolId in Spoolman (SKU: ${readData.customSku})"
                                } else {
                                    "Найдена катушка #$foundSpoolId в Spoolman (SKU: ${readData.customSku})"
                                }
                                appendLog(msg)
                                Toast.makeText(this, "RFID OK! Spool #$foundSpoolId", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this, "RFID OK!", Toast.LENGTH_SHORT).show()
                            }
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

internal fun MainActivity.beginNfcWriteSession(data: SpoolData, sku: String, spoolId: Int?, tagCount: Int) {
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
    nfcDialog = AlertDialog.Builder(themedDialogCtx())
        .setTitle(AppStrings.nfcWaitWriteTitle)
        .setMessage(AppStrings.nfcWaitWriteMsg(1, tagCount))
        .setCancelable(false)
        .setNegativeButton(AppStrings.btnCancel) { _, _ ->
            nfcMode = NfcMode.IDLE
            remainingWrites = 0
            pendingData = null
            pendingSpoolId = null
        }
        .show()
        .also { styleNfcDialogButtons(it) }
}

internal fun MainActivity.startReadTag() {
    if (nfcAdapter == null || nfcAdapter?.isEnabled != true) {
        val msg = if (AppStrings.isEnglish) "NFC is disabled on this phone" else "NFC выключен или не поддерживается на телефоне"
        appendLog("NFC: $msg")
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        return
    }
    nfcMode = NfcMode.READ
    nfcDialog?.dismiss()
    nfcDialog = AlertDialog.Builder(themedDialogCtx())
        .setTitle(AppStrings.nfcWaitReadTitle)
        .setMessage(AppStrings.nfcWaitReadMsg)
        .setCancelable(false)
        .setNegativeButton(AppStrings.btnCancel) { _, _ ->
            nfcMode = NfcMode.IDLE
        }
        .show()
        .also { styleNfcDialogButtons(it) }
}

internal fun MainActivity.applyReadDataToUi(data: SpoolData) {
    pendingSpoolId = null
    val fmtIdx = formats.indexOfFirst { it.equals(data.format, ignoreCase = true) }
    if (fmtIdx >= 0) spFormat.setSelection(fmtIdx)
    actvVendor.setText(data.vendor)
    // Теперь материал устанавливается как текст в AutoCompleteTextView
    // Если материал есть в списке — будет подсказка, если нет — просто вставится как текст
    actvMaterial.setText(data.material, false)
    actvWeight.setText(data.weightGrams.toString())
    etColorHex.setText(data.colorHex)
    etNozzleMin.post {
        etNozzleMin.setText(data.nozzleMin.toString())
        etNozzleMax.setText(data.nozzleMax.toString())
        etBedMin.setText(data.bedMin.toString())
        etBedMax.setText(data.bedMax.toString())
    }
    advDiameter = data.diameter
    advCustomSku = data.customSku
}