# RFID+Spoolman

![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)![Platform](https://img.shields.io/badge/Platform-Android-green.svg)![Release](https://img.shields.io/github/v/release/WaaNNDDeeR/RFID-Spoolman?label=Download%20APK)

RFID+Spoolman — независимое Android-приложение для чтения и записи NFC-меток катушек 3D-филамента (Anycubic ACE, OpenSpool, OpenTag3D, Flashforge) с прямой синхронизацией базы катушек в Spoolman.

*(English description below / Описание на английском языке ниже)*

---

## 🇷🇺 Описание и возможности

Приложение позволяет в пару касаний программировать NFC-метки (NTAG213 / NTAG215 / NTAG216) и синхронизировать данные о пластике со Spoolman:

### 🏷️ Поддержка форматов меток
- **Anycubic ACE / ACE Pro** (полная совместимость с автоматической подачей)
- **OpenSpool**
- **OpenTag3D**
- **Flashforge (AD5X)**

### 🌐 Интеграция со Spoolman
- Автоматический поиск сервера Spoolman в локальной сети (порт 7912)
- Загрузка списка существующих катушек из Spoolman и запись выбранной катушки на NFC-метку
- Автоматическое создание нового филамента и катушки при записи метки
- Удаление катушек из базы прямо из приложения

### 🔄 Синхронизация с сервером (NEW!)
- **Автозагрузка материалов и производителей** — новые галочки в настройках «Брать материалы с сервера» и «Брать производителей с сервера»
- **Офлайн-кэш** — загруженные данные сохраняются на устройстве. Если сервер недоступен (уехали на дачу, пропал Wi-Fi), список остаётся рабочим
- **Умная логика списков** — при включённой галочке показываются только серверные данные, при выключенной — только встроенные. Без смешивания и дубликатов
- **Автосинхронизация** — происходит при запуске приложения, при сохранении настроек и после успешной записи катушки

### ✏️ Удобство работы
- **Ручной ввод материала** — поле «Материал» теперь позволяет не только выбирать из списка, но и вводить произвольное значение вручную (как поле «Производитель»)
- **Поддержка кириллицы** — можно вводить материалы и производителей на русском языке. Для Anycubic ACE выполняется автоматическая транслитерация, для NDEF-форматов данные записываются в UTF-8
- Поддержка записи сразу на 1 или 2 метки (на обе стороны катушки)
- Потоковая запись: режим «по 1 метке» и «по 2 метки на катушку»
- Визуальная палитра (цветовой круг) и ручной ввод HEX-кода цвета
- Расширенные параметры: диаметр, плотность, вес пустой катушки, цена, SKU, место хранения, комментарий
- Автоподстановка температур сопла/стола и плотности при выборе материала из списка
- Поддержка русского (RU) и английского (EN) языков, тёмная и светлая темы оформления

---

## 🇬🇧 Overview & Features

RFID+Spoolman is an unofficial Android app designed to read and write 3D printer filament NFC tags and synchronize spool inventory directly with your local Spoolman server.

### 🏷️ Supported Tag Formats
- **Anycubic ACE / ACE Pro**
- **OpenSpool**
- **OpenTag3D**
- **Flashforge (AD5X)**

### 🌐 Spoolman Integration
- Auto-discovery of Spoolman server on your local network (port 7912)
- Pick an existing spool from Spoolman and write it to an NFC tag
- Automatically create new filaments & spools when writing tags
- Manage and delete spools directly from the app

### 🔄 Server Synchronization (NEW!)
- **Auto-load materials & vendors** — new checkboxes in Settings: "Load materials from Spoolman server" and "Load vendors from Spoolman server"
- **Offline cache** — downloaded data is saved on the device. If the server is unreachable (no Wi-Fi, remote location), the list remains fully functional
- **Smart list logic** — with the checkbox ON, only server data is shown; with it OFF, only built-in data. No mixing, no duplicates
- **Auto-sync** — triggers at app startup, when saving settings, and after successful spool creation

### ✏️ Key Features
- **Manual material input** — the "Material" field now supports both dropdown selection and free-text input (just like the "Vendor" field)
- **Cyrillic support** — you can enter materials and vendors in Russian. For Anycubic ACE format, automatic transliteration is applied; for NDEF formats, data is stored as UTF-8
- Write to 1 or 2 tags in a row (for both sides of the spool)
- Flow write mode: "1 tag per spool" and "2 tags per spool"
- Interactive color wheel picker and HEX color input
- Advanced settings: diameter, density, empty spool weight, price, custom SKU, location, and notes
- Auto-fill temperatures and density when selecting a material from the list
- Built-in English (EN) and Russian (RU) localization, Dark & Light themes

---

## 📥 Установка / Installation

1. Перейдите в раздел **Releases** справа / Go to the **Releases** page
2. Скачайте актуальный файл `RFID-Spoolman-vX.X.apk` на Android-смартфон с поддержкой NFC / Download the latest `.apk` file onto your NFC-enabled Android device
3. Разрешите установку из неизвестных источников и установите приложение / Allow installation from unknown sources and install the APK
4. Запустите приложение и начните работу / Start the app and begin scanning or writing filament tags

---

## 🚀 Быстрый старт / Quick Start

### 🇷🇺
1. Откройте **Настройки** (⚙) → укажите адрес вашего Spoolman-сервера → нажмите **Тест** для проверки связи
2. Включите галочки **«Брать материалы с сервера»** и/или **«Брать производителей с сервера»**
3. Нажмите **Сохранить** — в журнале появится сообщение о количестве загруженных записей
4. Готово! Списки на главном экране обновятся автоматически

### 🇬🇧
1. Open **Settings** (⚙) → enter your Spoolman server URL → tap **Check** to verify connection
2. Enable checkboxes **"Load materials from Spoolman server"** and/or **"Load vendors from Spoolman server"**
3. Tap **Save** — a log message will show the number of loaded entries
4. Done! The dropdown lists on the main screen will update automatically

---

## ☕ Поддержать автора / Support the Author

Если проект оказался полезным и экономит ваше время при работе с 3D-принтером, вы можете поддержать дальнейшую разработку:

*If this project is useful and saves you time working with your 3D printer, you can support further development:*

- **Карты РФ / СБП (CloudTips):** [Поддержать через CloudTips](https://pay.cloudtips.ru/p/0073a8ba)
- **TON / USDT (сеть TON):** `UQAk5QEGWm6qDhobXIP8T2J8tOj75IGtrdBPqpu0xshQ5kmX`
- **USDT (сеть TRC-20):** `TUW3ynPb3ZK3s2EXZPW4WqdZmg752m7zk4`
- **ETH / EVM (Ethereum, Arbitrum, Base):** `0x1f3441e149490430532f22228aca295303d1375d`

---

## 📄 Лицензия / License

Проект распространяется под лицензией **GNU General Public License v3.0** — подробности в файле [LICENSE](LICENSE).

*This project is licensed under the GNU General Public License v3.0 — see the [LICENSE](LICENSE) file for details.*

---

**Disclaimer:** Anycubic, Flashforge, and Spoolman are trademarks of their respective owners. This is an independent community-developed application.

*Anycubic, Flashforge и Spoolman являются товарными знаками их соответствующих владельцев. Это независимое приложение, разработанное сообществом.*

**Copyright © 2026 WaaNNDDeeR**
