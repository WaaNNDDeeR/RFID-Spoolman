package com.example.rfidspoolman

import android.app.AlertDialog
import android.nfc.Tag
import android.widget.Toast
import com.example.rfidspoolman.MainActivity.NfcMode

// NFC-цикл: сессии записи и чтения, обработка поднесённой метки.
// Вызывается из MainActivity.onNewIntent().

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
}

internal fun MainActivity.applyReadDataToUi(data: SpoolData) {
    pendingSpoolId = null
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
