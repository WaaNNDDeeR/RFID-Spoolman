package com.example.rfidspoolman

object AppStrings {
    var isEnglish: Boolean = false

    // Верхняя панель
    val btnClear: String get() = if (isEnglish) "Clear ✕" else "Очистить ✕"
    val btnDefaults: String get() = if (isEnglish) "Defaults ↺" else "По умолч. ↺"
    val btnSettings: String get() = if (isEnglish) "Settings ⚙" else "Настройка ⚙"

    // Главный экран
    val labelFormat: String get() = if (isEnglish) "RFID Format" else "Формат RFID"
    val labelVendor: String get() = if (isEnglish) "Vendor" else "Производ."
    val labelMaterial: String get() = if (isEnglish) "Material" else "Материал"
    val labelWeight: String get() = if (isEnglish) "Weight (g)" else "Вес (г)"
    val labelColor: String get() = if (isEnglish) "Filament Color" else "Цвет пластика"
    val btnAdvanced: String get() = if (isEnglish) "Advanced" else "Расширенные"
    val labelNozzle: String get() = if (isEnglish) "Nozzle °C" else "Сопло °C"
    val labelBed: String get() = if (isEnglish) "Bed °C" else "Стол °C"
    val hintMin: String get() = if (isEnglish) "Min" else "Мин"
    val hintMax: String get() = if (isEnglish) "Max" else "Макс"
    val btnReadTag: String get() = if (isEnglish) "Read Tag" else "Считать метку"
    val btnFromSpoolman: String get() = if (isEnglish) "From Spoolman" else "Из Spoolman"
    val btnDonate: String get() = if (isEnglish) "Support Project ☕" else "Поддержать проект ☕"

    fun primaryActionText(writeSpoolman: Boolean, writeRfid: Boolean, tagCount: Int): String {
        return when {
            writeSpoolman && writeRfid && tagCount == 2 ->
                if (isEnglish) "Create in Spoolman & Write RFID x2" else "Создать в Spoolman и прошить RFID 2 раза"
            writeSpoolman && writeRfid ->
                if (isEnglish) "Create in Spoolman & Write RFID" else "Создать в Spoolman и прошить RFID"
            writeSpoolman ->
                if (isEnglish) "Create in Spoolman" else "Создать в Spoolman"
            tagCount == 2 ->
                if (isEnglish) "Write RFID x2" else "Прошить RFID 2 раза"
            else ->
                if (isEnglish) "Write RFID" else "Прошить RFID"
        }
    }

    // Общие кнопки диалогов
    val btnSave: String get() = if (isEnglish) "Save" else "Сохранить"
    val btnCancel: String get() = if (isEnglish) "Cancel" else "Отмена"
    val btnClose: String get() = if (isEnglish) "Close" else "Закрыть"
    val btnDelete: String get() = if (isEnglish) "Delete" else "Удалить"

    // Настройки
    val settingsTitle: String get() = if (isEnglish) "Settings" else "Настройки"
    val settingsLanguage: String get() = if (isEnglish) "Interface Language" else "Язык интерфейса"
    val settingsServerUrl: String get() = if (isEnglish) "Spoolman Server URL" else "Адрес сервера Spoolman"
    val statusChecking: String get() = if (isEnglish) "• Checking..." else "• Проверка..."
    val statusScanning: String get() = if (isEnglish) "• Scanning..." else "• Поиск..."
    val statusOnline: String get() = if (isEnglish) "● Online" else "● Онлайн"
    val statusOffline: String get() = if (isEnglish) "● Offline" else "● Офлайн"
    val btnCheck: String get() = if (isEnglish) "Check" else "Тест"
    val btnScanNet: String get() = if (isEnglish) "Find" else "Поиск"
    val settingsDefaultVendor: String get() = if (isEnglish) "Default Vendor" else "Производитель по умолчанию"
    val vendorAddNewItem: String get() = if (isEnglish) "+ New..." else "+ Новый..."
    val vendorNewHint: String get() = if (isEnglish) "Enter vendor name and press Save" else "Впишите название и нажмите Сохранить"
    val settingsUseServerVendors: String get() = if (isEnglish) "Load vendors from Spoolman server" else "Брать производителей с сервера Spoolman"
    val settingsUseServerMaterials: String get() = if (isEnglish) "Load materials from Spoolman server" else "Брать материалы с сервера Spoolman"
    val settingsWriteTo: String get() = if (isEnglish) "Write to..." else "Писать в..."
    val chkWriteRfid: String get() = if (isEnglish) "RFID Tag" else "RFID метку"
    val chkWriteSpoolman: String get() = if (isEnglish) "Spoolman Database" else "Базу Spoolman"
    val warnSelectAtLeastOne: String get() = if (isEnglish) "Select at least one target" else "Выберите хотя бы один вариант"
    val settingsTagCount: String get() = if (isEnglish) "Tags per Spool" else "Количество меток на катушку"
    val rbOneTag: String get() = if (isEnglish) "1 Tag" else "1 метка"
    val rbTwoTags: String get() = if (isEnglish) "2 Tags (both sides)" else "2 метки подряд"
    val settingsTheme: String get() = if (isEnglish) "Theme" else "Тема оформления"
    val themeSystem: String get() = if (isEnglish) "System" else "Системная"
    val themeDark: String get() = if (isEnglish) "Dark" else "Тёмная"
    val themeLight: String get() = if (isEnglish) "Light" else "Светлая"
    val settingsShowDonate: String get() = if (isEnglish) "Show \"Donate\" button" else "Показывать кнопку «Поддержать»"

    // Окно донатов
    val donateTitle: String get() = if (isEnglish) "Support the Project" else "Поддержать проект"
    val donatePlaceholder: String get() = if (isEnglish) {
        "Donation links and details will be added here soon. Thank you for using the app!"
    } else {
        "Здесь скоро появятся ссылки и реквизиты для поддержки разработки. Спасибо за использование программы!"
    }

    // Расширенные параметры
    val advTitle: String get() = if (isEnglish) "Advanced Spoolman Fields" else "Расширенные параметры Spoolman"
    val advDiameter: String get() = if (isEnglish) "Diameter (mm)" else "Диаметр прутка (мм)"
    val advDensity: String get() = if (isEnglish) "Density (g/cm³)" else "Плотность (г/см³)"
    val advSpoolWeight: String get() = if (isEnglish) "Empty Spool Weight (g)" else "Вес пустой катушки (г)"
    val advFilamentName: String get() = if (isEnglish) "Custom Filament Name (optional)" else "Своё имя филамента (необязательно)"
    val advPrice: String get() = if (isEnglish) "Price" else "Цена катушки"
    val advSku: String get() = if (isEnglish) "Custom SKU (empty = auto)" else "Свой SKU / Артикул (пусто = авто)"
    val advLocation: String get() = if (isEnglish) "Location" else "Место хранения"
    val advComment: String get() = if (isEnglish) "Comment" else "Комментарий"
    val advForceNew: String get() = if (isEnglish) "Always create new filament card" else "Всегда создавать новую карточку филамента"

    // Выбор и удаление из Spoolman
    val spoolmanListTitle: String get() = if (isEnglish) "Spools in Spoolman" else "Катушки в Spoolman"
    val spoolmanSearchHint: String get() = if (isEnglish) "Search by ID, SKU, vendor, material..." else "Поиск по ID, SKU, бренду, материалу..."
    val spoolmanLoading: String get() = if (isEnglish) "Loading spools..." else "Загрузка списка катушек..."
    val spoolmanEmpty: String get() = if (isEnglish) "No spools found" else "Катушки не найдены"
    val deleteSpoolTitle: String get() = if (isEnglish) "Delete Spool?" else "Удалить катушку?"
    fun deleteSpoolConfirm(id: Int, title: String): String {
        return if (isEnglish) {
            "Delete spool #$id ($title) from Spoolman database? This cannot be undone."
        } else {
            "Удалить катушку #$id ($title) из базы Spoolman? Это действие нельзя отменить."
        }
    }
    fun spoolmanRemaining(grams: Int): String {
        return if (isEnglish) "Remaining: ${grams}g" else "Остаток: $grams г"
    }

    // Палитра и лог
    val colorPickerTitle: String get() = if (isEnglish) "Select Color" else "Выбор цвета"
    val logHistoryTitle: String get() = if (isEnglish) "Activity Log" else "История журнала"
    val logEmpty: String get() = if (isEnglish) "Log is empty" else "Журнал пуст"
    val btnLogClear: String get() = if (isEnglish) "Clear" else "Очистить"
    val btnLogCopy: String get() = if (isEnglish) "Copy" else "Копия"
    val toastLogCopied: String get() = if (isEnglish) "Log copied to clipboard" else "Лог скопирован"

    // Сообщения журнала
    val logAppStarted: String get() = if (isEnglish) "Ready" else "Приложение готово к работе"
    val logCleared: String get() = if (isEnglish) "Fields cleared" else "Поля очищены"
    val logDefaultsApplied: String get() = if (isEnglish) "Default values applied" else "Установлены значения по умолчанию"
    val logSettingsSaved: String get() = if (isEnglish) "Settings saved" else "Настройки сохранены"
    val logAdvSaved: String get() = if (isEnglish) "Advanced fields updated" else "Расширенные параметры сохранены"
    fun logLoadedFromSpoolman(id: Int, grams: Int): String {
        return if (isEnglish) {
            "Loaded spool #$id from Spoolman (${grams}g) — ready to write RFID"
        } else {
            "Загружена катушка #$id из Spoolman ($grams г) — готова к прошивке RFID"
        }
    }
    fun logDeletedFromSpoolman(id: Int): String {
        return if (isEnglish) {
            "Spool #$id deleted from Spoolman"
        } else {
            "Катушка #$id удалена из Spoolman"
        }
    }

    // NFC диалоги
    val nfcWaitWriteTitle: String get() = if (isEnglish) "Write RFID Tag" else "Запись RFID-метки"
    val nfcWaitReadTitle: String get() = if (isEnglish) "Read RFID Tag" else "Чтение RFID-метки"
    val nfcWaitReadMsg: String get() = if (isEnglish) "Hold the RFID tag near the phone's NFC antenna..." else "Поднесите RFID-метку к антенне NFC телефона..."
    fun nfcWaitWriteMsg(current: Int, total: Int): String {
        return if (isEnglish) {
            "Hold tag ($current of $total) near the NFC antenna..."
        } else {
            "Поднесите метку ($current из $total) к антенне NFC..."
        }
    }
    fun nfcStep1Done(): String {
        return if (isEnglish) {
            "Tag 1 written successfully!\nNow hold tag 2 near the NFC antenna..."
        } else {
            "1-я метка успешно прошита!\nТеперь поднесите 2-ю метку..."
        }
    }
    fun nfcWriteError(err: String): String {
        return if (isEnglish) {
            "Error: $err\n\nHold the tag steady near the NFC antenna to retry."
        } else {
            "Ошибка: $err\n\nПопробуйте снова поднести метку ровно к антенне NFC."
        }
    }
}