package com.example.rfidspoolman

// Локализация главного экрана: подписи полей, текст главной кнопки, названия режимов записи.

internal fun MainActivity.refreshAllTextsOnLanguageChange() {
    lblFormat.text = AppStrings.labelFormat
    lblVendor.text = AppStrings.labelVendor
    lblMaterial.text = AppStrings.labelMaterial
    lblWeight.text = AppStrings.labelWeight
    lblColor.text = AppStrings.labelColor
    btnAdvanced.text = AppStrings.btnAdvanced
    btnPhoto.text = if (AppStrings.isEnglish) "\ud83d\udcf7 Photo" else "\ud83d\udcf7 По фото"
    lblNozzle.text = AppStrings.labelNozzle
    lblBed.text = AppStrings.labelBed
    etNozzleMin.hint = AppStrings.hintMin
    etNozzleMax.hint = AppStrings.hintMax
    etBedMin.hint = AppStrings.hintMin
    etBedMax.hint = AppStrings.hintMax
    btnReadTag.text = if (AppStrings.isEnglish) "Read RFID" else "Считать RFID"
    btnToRfid.text = if (AppStrings.isEnglish) "To RFID" else "На RFID"
    btnToSpoolman.text = if (AppStrings.isEnglish) "To Spoolman" else "В Spoolman"
    lblWriteMode.text = if (AppStrings.isEnglish) "Write mode" else "Режим записи"
    spWriteMode.adapter = ui.makeThemedSpinnerAdapter(writeModeLabels())
    spWriteMode.setSelection(writeMode.coerceIn(0, 3), false)
    btnDonate.text = AppStrings.btnDonate
    updatePrimaryButtonText()
}

internal fun MainActivity.updatePrimaryButtonText() {
    btnPrimaryAction.text = when (writeMode) {
        1 -> if (AppStrings.isEnglish) "Create in Spoolman & write 2 RFID tags" else "Создать в Spoolman и прошить 2 RFID"
        2 -> if (AppStrings.isEnglish) "Flow: 1 tag + Spoolman" else "Поток: 1 метка + Spoolman"
        3 -> if (AppStrings.isEnglish) "Flow: 2 tags + Spoolman" else "Поток: 2 метки + Spoolman"
        else -> if (AppStrings.isEnglish) "Create in Spoolman & write RFID" else "Создать в Spoolman и прошить RFID"
    }
}

internal fun MainActivity.writeModeLabels(): List<String> = if (AppStrings.isEnglish)
    listOf("1 tag", "2 tags in a row", "Flow write (1 tag each)", "Flow write (2 tags per spool)")
else
    listOf("1 метка", "2 метки подряд", "Потоковая запись (по 1 метке)", "Потоковая запись (по 2 метки)")
