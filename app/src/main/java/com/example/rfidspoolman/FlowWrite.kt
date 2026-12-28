package com.example.rfidspoolman

import android.app.AlertDialog
import android.nfc.Tag
import android.widget.Toast
import com.example.rfidspoolman.MainActivity.NfcMode

// Потоковая запись: сессия держится открытой до "Отмена" в диалоге.
// writeTags — писать метки; createSpools — создавать катушки в Spoolman.
// Главная кнопка: оба true. "На RFID": метки без катушек. "В Spoolman": катушки без меток.

internal fun MainActivity.startFlowSession(writeTags: Boolean = true, createSpools: Boolean = true) {
    if (createSpools && serverUrl.isBlank()) {
        Toast.makeText(this, if (AppStrings.isEnglish) "Set Spoolman URL in Settings first" else "Сначала укажите адрес Spoolman в Настройках", Toast.LENGTH_SHORT).show()
        openSettings()
        return
    }
    if (writeTags && (nfcAdapter == null || nfcAdapter?.isEnabled != true)) {
        val msg = if (AppStrings.isEnglish) "NFC is disabled on this phone" else "NFC выключен или не поддерживается на телефоне"
        appendLog("NFC: $msg")
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        return
    }
    pendingData = collectSpoolData()
    pendingSku = ""
    pendingSpoolId = null
    remainingWrites = 0
    flowActive = true
    flowWriteTags = writeTags
    flowCreateSpools = createSpools
    flowPairSecond = false
    flowGroupsDone = 0
    flowBusy = false
    lastWriteTagKey = -1
    lastWriteTime = 0
    nfcMode = NfcMode.WRITE

    nfcDialog?.dismiss()
    nfcDialog = AlertDialog.Builder(themedDialogCtx())
        .setTitle(AppStrings.nfcWaitWriteTitle)
        .setMessage(flowDialogMessage())
        .setCancelable(false)
        .setNegativeButton(AppStrings.btnCancel) { _, _ ->
            flowActive = false
            nfcMode = NfcMode.IDLE
            if (flowGroupsDone > 0) {
                appendLog(if (AppStrings.isEnglish) "Flow finished: spools created — $flowGroupsDone" else "Поток завершён: создано катушек — $flowGroupsDone")
            }
        }
        .apply { if (!writeTags) setPositiveButton(if (AppStrings.isEnglish) "Create spool" else "Создать катушку", null) }
        .show()
        .also { styleNfcDialogButtons(it) }
    if (!writeTags) {
        // Кнопка создаёт следующую катушку и оставляет диалог открытым
        nfcDialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener { createFlowSpool() }
    }
}

// Поток создания катушек без записи меток: одна катушка на нажатие кнопки
internal fun MainActivity.createFlowSpool() {
    if (flowBusy) return
    val data = pendingData ?: return
    flowBusy = true
    val sku = flowSku()
    appendLog("--- SKU: $sku ---")
    btnToSpoolman.isEnabled = false
    Thread {
        val res = nfcManager.createSpoolInSpoolman(serverUrl, data, sku)
        runOnUiThread {
            btnToSpoolman.isEnabled = true
            flowBusy = false
            res.onSuccess { createdId ->
                flowGroupsDone++
                appendLog("Поток: катушка #$createdId ($sku)")
                nfcDialog?.setMessage(flowDialogMessage())
            }.onFailure { err ->
                appendLog("Spoolman error: ${err.message}")
                Toast.makeText(this, "Spoolman: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }.start()
}

internal fun MainActivity.flowDialogMessage(): String {
    val done = flowGroupsDone
    if (!flowWriteTags) {
        return if (AppStrings.isEnglish)
            "Press \"Create spool\" for each new spool.\nSpools created: $done"
        else
            "Нажмите «Создать катушку» для каждой новой катушки.\nКатушек создано: $done"
    }
    if (!flowCreateSpools) {
        return if (writeMode == 2) {
            if (AppStrings.isEnglish)
                "Attach a tag — each tag gets its own SKU (without Spoolman).\nTags written: $done"
            else
                "Приложите метку — каждая метка получит свой SKU (без Spoolman).\nМеток записано: $done"
        } else {
            if (flowPairSecond)
                if (AppStrings.isEnglish) "Attach the SECOND tag of the pair." else "Приложите вторую метку пары."
            else
                if (AppStrings.isEnglish) "Attach the FIRST tag of the next pair.\nPairs written: $done" else "Приложите первую метку следующей пары.\nПар записано: $done"
        }
    }
    return if (writeMode == 2) {
        if (AppStrings.isEnglish)
            "Attach a tag — each tag gets its own SKU and its own spool in Spoolman.\nSpools created: $done"
        else
            "Приложите метку — каждая метка получит свой SKU и катушку в Spoolman.\nКатушек создано: $done"
    } else {
        if (flowPairSecond)
            if (AppStrings.isEnglish) "Attach the SECOND tag for spool #$done" else "Приложите вторую метку для катушки №$done"
        else
            if (AppStrings.isEnglish) "Attach the FIRST tag — I'll create the spool in Spoolman.\nSpools created: $done" else "Приложите первую метку — создам катушку в Spoolman.\nКатушек создано: $done"
    }
}

// Уникальный SKU для потоковой записи: базовый + номер катушки
internal fun MainActivity.flowSku(): String {
    val base = advCustomSku.trim()
    return if (base.isEmpty()) nfcManager.generateSku("")
    else nfcManager.generateSku("$base-${flowGroupsDone + 1}")
}

// Запись одной метки в потоковом режиме: создаёт катушку (если это первая метка группы) и пишет метку
internal fun MainActivity.handleFlowWrite(tag: Tag) {
    if (!flowWriteTags) return // поток только по катушкам: метки игнорируем
    val now = System.currentTimeMillis()
    if (flowBusy) return
    // Дедупликация: та же метка, удерживаемая у считывателя, срабатывает один раз за 2 секунды
    if (lastWriteTagKey == tag.hashCode() && now - lastWriteTime < 2000) return
    flowBusy = true
    lastWriteTagKey = tag.hashCode()
    lastWriteTime = now

    val data = pendingData
    if (data == null) {
        flowBusy = false
        return
    }
    val isPair = writeMode == 3
    val isSecond = isPair && flowPairSecond

    Thread {
        var failed = false
        var errMsg: String? = null
        var sku = ""
        var sid: Int? = null
        if (!isSecond) {
            // Первая метка группы: новый уникальный SKU, катушка — если она нужна
            val newSku = flowSku()
            if (flowCreateSpools) {
                val res = nfcManager.createSpoolInSpoolman(serverUrl, data, newSku)
                val created = res.getOrNull()
                if (created == null) {
                    failed = true
                    errMsg = res.exceptionOrNull()?.message ?: "unknown"
                } else {
                    sku = newSku
                    sid = created
                }
            } else {
                // Без Spoolman: метка (или пара) пишет только свой SKU
                sku = newSku
                sid = null
            }
            // Запоминаем для второй метки пары и повтора
            pendingSku = sku
            pendingSpoolId = sid
        } else {
            // Вторая метка группы: та же катушка, тот же SKU
            sku = pendingSku
            sid = pendingSpoolId
        }
        if (failed) {
            runOnUiThread {
                flowBusy = false
                appendLog("Spoolman error: $errMsg")
                nfcDialog?.setMessage(
                    if (AppStrings.isEnglish)
                        "Spoolman error: $errMsg\n\nAttach the tag again to retry."
                    else
                        "Ошибка Spoolman: $errMsg\n\nПриложите метку ещё раз для повторной попытки."
                )
            }
            return@Thread
        }
        try {
            nfcManager.writeTag(tag, data, sku, sid)
            runOnUiThread {
                onFlowTagDone(isSecond)
            }
        } catch (e: Exception) {
            runOnUiThread {
                flowBusy = false
                appendLog("NFC error: ${e.message}")
                nfcDialog?.setMessage(AppStrings.nfcWriteError(e.message ?: "unknown"))
            }
        }
    }.start()
}

// Метка записана: двигаем счётчик группы и ждём следующую метку
internal fun MainActivity.onFlowTagDone(wasSecond: Boolean) {
    flowBusy = false
    if (writeMode == 2) {
        flowGroupsDone++
        appendLog(
            if (AppStrings.isEnglish)
                (if (flowCreateSpools) "Tag written, spool #$flowGroupsDone created" else "Tag written — #$flowGroupsDone done")
            else
                (if (flowCreateSpools) "Метка записана, катушка #$flowGroupsDone создана" else "Метка записана — #$flowGroupsDone")
        )
    } else {
        if (wasSecond) {
            flowGroupsDone++
            flowPairSecond = false
            appendLog(
                if (AppStrings.isEnglish)
                    (if (flowCreateSpools) "Pair written — spool #$flowGroupsDone done" else "Pair written — #$flowGroupsDone done")
                else
                    (if (flowCreateSpools) "Пара записана — катушка #$flowGroupsDone готова" else "Пара записана — #$flowGroupsDone")
            )
        } else {
            flowPairSecond = true
            appendLog(if (AppStrings.isEnglish) "First tag written — attach the second one" else "Первая метка записана — приложите вторую")
        }
    }
    nfcDialog?.setMessage(flowDialogMessage())
}
