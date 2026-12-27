package com.example.rfidspoolman

object AppStrings {
    var currentLang = "ru" // "ru" или "en"

    private val isRu get() = currentLang == "ru"

    // Заголовок и основные поля
    val appTitle get() = if (isRu) "RFID + Spoolman" else "RFID + Spoolman"
    val btnRead get() = if (isRu) "Читать" else "Read"
    val btnWrite get() = if (isRu) "Записать" else "Write"
    val btnWriteNfc get() = if (isRu) "Прошить RFID" else "Write RFID"
    val btnToSpoolman get() = if (isRu) "Только в Spoolman" else "Spoolman Only"
    val btnScanServer get() = if (isRu) "Поиск сервера" else "Find Server"

    val labelVendor get() = if (isRu) "Производитель (Brand)" else "Manufacturer (Brand)"
    val labelMaterial get() = if (isRu) "Материал (Type)" else "Material (Type)"
    val labelWeight get() = if (isRu) "Вес (г)" else "Weight (g)"
    val labelColor get() = if (isRu) "Цвет (Color)" else "Color"
    val btnPhotoPick get() = if (isRu) "Фото" else "Photo"
    val btnPalettePick get() = if (isRu) "Палитра" else "Palette"

    val weightCustom get() = if (isRu) "Свой..." else "Custom..."
    val customWeightHint get() = if (isRu) "Введите вес в граммах" else "Enter weight in grams"

    // Режимы записи меток
    val labelTagCountMode get() = if (isRu) "Режим записи" else "Write Mode"
    val tagCount1 get() = if (isRu) "1 метка" else "1 Tag"
    val tagCount2 get() = if (isRu) "2 метки" else "2 Tags"
    val tagCountBatch get() = if (isRu) "Поток" else "Batch"

    // Температуры и доп. поля
    val labelTempNozzle get() = if (isRu) "Сопло (°C)" else "Nozzle (°C)"
    val labelTempBed get() = if (isRu) "Стол (°C)" else "Bed (°C)"
    val labelComment get() = if (isRu) "Примечание (необязательно)" else "Note (optional)"
    val hintComment get() = if (isRu) "Например: партия 2025, для шестерёнок" else "E.g., batch 2025, for gears"
    val labelFormat get() = if (isRu) "Формат метки:" else "Tag format:"
    val btnReset get() = if (isRu) "Сброс по умолчанию" else "Reset to defaults"

    // Spoolman
    val sectionSpoolman get() = if (isRu) "Интеграция со Spoolman" else "Spoolman Integration"
    val statusOnline get() = if (isRu) "Spoolman: Online" else "Spoolman: Online"
    val statusOffline get() = if (isRu) "Spoolman: Offline" else "Spoolman: Offline"
    val cbSyncSpoolman get() = if (isRu) "Создать/обновить катушку в Spoolman при записи" else "Create/update spool in Spoolman on write"
    val btnPickSpool get() = if (isRu) "Выбрать из Spoolman" else "Pick from Spoolman"
    val btnWriteSpoolmanOnly get() = if (isRu) "Записать только в Spoolman" else "Save to Spoolman only"
    val btnSettings get() = if (isRu) "Настройки" else "Settings"
    val btnInfo get() = if (isRu) "Инфо" else "Info"
    val btnExpand get() = if (isRu) "Расширенные" else "Advanced"
    val btnCollapse get() = if (isRu) "Свернуть" else "Collapse"

    // Производители
    val vendorAddNewItem get() = if (isRu) "+ Добавить своего..." else "+ Add custom..."
    val dialogAddVendorTitle get() = if (isRu) "Новый производитель" else "New Manufacturer"
    val dialogAddVendorHint get() = if (isRu) "Введите название (например, BestFilament)" else "Enter name (e.g. Hatchbox)"
    val vendorExists get() = if (isRu) "Такой производитель уже есть в списке" else "This vendor already exists"
    val vendorAdded get() = if (isRu) "Производитель добавлен" else "Vendor added"

    // Диалоги: общее
    val btnCancel get() = if (isRu) "Отмена" else "Cancel"
    val btnSave get() = if (isRu) "Сохранить" else "Save"
    val btnApply get() = if (isRu) "Применить" else "Apply"
    val btnAdd get() = if (isRu) "Добавить" else "Add"
    val btnClose get() = if (isRu) "Закрыть" else "Close"
    val btnDelete get() = if (isRu) "Удалить" else "Delete"
    val btnLater get() = if (isRu) "Позже" else "Later"
    val btnDownloadUpdate get() = if (isRu) "Скачать APK" else "Download APK"

    // Диалог: Палитра и Пипетка
    val dialogColorTitle get() = if (isRu) "Выбор цвета" else "Choose Color"
    val tabWheel get() = if (isRu) "Цветовой круг" else "Color Wheel"
    val tabPresets get() = if (isRu) "Готовые цвета" else "Presets"
    val labelBrightness get() = if (isRu) "Яркость:" else "Brightness:"
    val dialogEyedropperTitle get() = if (isRu) "Нажмите на катушку на фото" else "Tap the filament on the photo"
    val dialogEyedropperHint get() = if (isRu) "Выберите участок без бликов и теней" else "Pick an area without glare or shadows"
    val photoLoadError get() = if (isRu) "Не удалось загрузить фото" else "Failed to load photo"

    // Диалог: Spoolman список
    val dialogSpoolsTitle get() = if (isRu) "Катушки в Spoolman" else "Spoolman Spools"
    val dialogSpoolsSearchHint get() = if (isRu) "Поиск по ID, бренду, материалу..." else "Search by ID, brand, material..."
    val dialogSpoolsEmpty get() = if (isRu) "Катушки не найдены" else "No spools found"
    val dialogDeleteSpoolTitle get() = if (isRu) "Удалить катушку?" else "Delete spool?"
    fun dialogDeleteSpoolMsg(id: Int, name: String) =
        if (isRu) "Вы уверены, что хотите удалить катушку #$id ($name) из базы Spoolman?"
        else "Are you sure you want to delete spool #$id ($name) from Spoolman?"

    // Диалог: Настройки
    val dialogSettingsTitle get() = if (isRu) "Настройки приложения" else "App Settings"
    val labelLanguage get() = if (isRu) "Язык интерфейса" else "Interface Language"
    val labelTheme get() = if (isRu) "Тема оформления" else "Theme"
    val themeSystem get() = if (isRu) "Как в системе" else "System Default"
    val themeLight get() = if (isRu) "Светлая" else "Light"
    val themeDark get() = if (isRu) "Тёмная" else "Dark"
    val labelSpoolmanUrl get() = if (isRu) "Адрес сервера Spoolman" else "Spoolman Server URL"
    val hintSpoolmanUrl get() = if (isRu) "http://192.168.1.100:7912" else "http://192.168.1.100:7912"
    val labelAuthSection get() = if (isRu) "Авторизация и SSL (опционально)" else "Auth & SSL (optional)"
    val cbTrustAllSsl get() = if (isRu) "Доверять самоподписанным SSL (HTTPS)" else "Trust self-signed SSL (HTTPS)"
    val hintBasicUser get() = if (isRu) "Логин (HTTP Basic Auth)" else "Username (HTTP Basic Auth)"
    val hintBasicPass get() = if (isRu) "Пароль (HTTP Basic Auth)" else "Password (HTTP Basic Auth)"
    val btnPickClientCert get() = if (isRu) "Выбрать клиентский сертификат (.p12 / .pfx)" else "Select Client Certificate (.p12 / .pfx)"
    val btnClearClientCert get() = if (isRu) "Удалить сертификат" else "Remove Certificate"
    val hintCertPass get() = if (isRu) "Пароль от сертификата (если есть)" else "Certificate password (if any)"
    fun certSelectedStatus(hasCert: Boolean) = if (isRu) {
        if (hasCert) "Сертификат загружен" else "Сертификат не выбран"
    } else {
        if (hasCert) "Certificate loaded" else "No certificate selected"
    }
    val certLoadedToast get() = if (isRu) "Сертификат успешно сохранён" else "Certificate saved"
    val btnCheckUpdates get() = if (isRu) "Проверить обновления на GitHub" else "Check GitHub Updates"

    // Диалог: Информация
    val dialogInfoTitle get() = if (isRu) "Справка и совместимость" else "Info & Compatibility"
    val infoContent get() = if (isRu) {
        """
        <b>Поддерживаемые метки:</b><br/>
        • NTAG213 (144 байта)<br/>
        • NTAG215 (504 байта) — рекомендуется<br/>
        • NTAG216 (888 байт)<br/><br/>
        <b>Форматы записи:</b><br/>
        • <b>Snapmaker U1 / Anycubic ACE Pro:</b> стандартный формат для автоматического распознавания пластика в мультиматериальных системах (включая прошивку paxx12).<br/>
        • <b>OpenSpool (JSON):</b> открытый формат для совместимости с альтернативными считывателями.<br/><br/>
        <b>Автопоиск сервера:</b><br/>
        Кнопка поиска сканирует локальную Wi-Fi подсеть на порт 7912 и автоматически подставляет рабочий адрес Spoolman.
        """.trimIndent()
    } else {
        """
        <b>Supported Tags:</b><br/>
        • NTAG213 (144 bytes)<br/>
        • NTAG215 (504 bytes) — recommended<br/>
        • NTAG216 (888 bytes)<br/><br/>
        <b>Write Formats:</b><br/>
        • <b>Snapmaker U1 / Anycubic ACE Pro:</b> standard format for automatic filament recognition in multi-material systems (including paxx12 firmware).<br/>
        • <b>OpenSpool (JSON):</b> open format for alternative readers.<br/><br/>
        <b>Server Auto-Discovery:</b><br/>
        The search button scans your local Wi-Fi subnet on port 7912 and fills in the active Spoolman address automatically.
        """.trimIndent()
    }

    // Диалог: Обновление
    fun dialogUpdateTitle(version: String) =
        if (isRu) "Доступно обновление $version" else "Update $version Available"
    val updateChecking get() = if (isRu) "Проверка обновлений..." else "Checking for updates..."
    val updateUpToDate get() = if (isRu) "У вас установлена актуальная версия!" else "You are on the latest version!"
    val updateError get() = if (isRu) "Не удалось проверить обновления" else "Failed to check for updates"

    // Ожидание метки / Статусы NFC / Сообщения
    val promptHoldTagWrite get() = if (isRu) "Поднесите NFC-метку к телефону для записи..." else "Hold NFC tag near phone to write..."
    val promptHoldTagRead get() = if (isRu) "Поднесите NFC-метку к телефону для чтения..." else "Hold NFC tag near phone to read..."
    fun promptHoldTagMulti(current: Int, total: Int) =
        if (isRu) "Поднесите метку №$current из $total..." else "Hold tag #$current of $total..."
    val promptHoldTagStream get() = if (isRu) "Поточная запись: подносите метки по очереди..." else "Batch write: tap tags one by one..."

    val statusNfcDisabled get() = if (isRu) "NFC выключен в настройках телефона" else "NFC is disabled in phone settings"
    val statusNoNfc get() = if (isRu) "На устройстве нет модуля NFC" else "Device has no NFC hardware"
    val statusTagReadOk get() = if (isRu) "Метка успешно прочитана!" else "Tag read successfully!"
    val statusTagReadEmpty get() = if (isRu) "Метка пустая или неизвестный формат" else "Tag is empty or unknown format"
    val statusTagWriteOk get() = if (isRu) "Метка успешно записана!" else "Tag written successfully!"
    fun statusTagWriteProgress(current: Int, total: Int) =
        if (isRu) "Записано меток: $current из $total" else "Tags written: $current of $total"
    fun statusTagWriteStreamCount(count: Int) =
        if (isRu) "Записано меток в потоке: $count" else "Batch tags written: $count"
    val statusTagWriteError get() = if (isRu) "Ошибка записи! Не убирайте метку слишком быстро" else "Write error! Do not move tag away too fast"
    val statusTagTooSmall get() = if (isRu) "Недостаточно памяти на метке (нужна NTAG215/216)" else "Tag memory too small (use NTAG215/216)"

    val searchingServer get() = if (isRu) "Поиск Spoolman в локальной сети..." else "Searching for Spoolman on LAN..."
    val serverNotFound get() = if (isRu) "Сервер Spoolman в локальной сети не найден" else "Spoolman server not found on LAN"

    val spoolmanSavedOk get() = if (isRu) "Катушка сохранена в Spoolman!" else "Spool saved to Spoolman!"
    val spoolmanDeletedOk get() = if (isRu) "Катушка удалена из Spoolman" else "Spool deleted from Spoolman"
    fun spoolmanError(msg: String) = if (isRu) "Ошибка Spoolman: $msg" else "Spoolman error: $msg"
    fun serverFound(url: String) = if (isRu) "Найден сервер: $url" else "Server found: $url"
    val serverScanNotFound get() = if (isRu) "Сервер Spoolman не найден в локальной сети" else "Spoolman server not found on local network"
}
