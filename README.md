# RFID+Spoolman

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![Platform](https://img.shields.io/badge/Platform-Android-green.svg)](https://developer.android.com)
[![Release](https://img.shields.io/github/v/release/WaaNNDDeeR/RFID-Spoolman?label=Download%20APK)](https://github.com/WaaNNDDeeR/RFID-Spoolman/releases/latest)

**RFID+Spoolman** — независимое Android-приложение для чтения и записи NFC-меток катушек 3D-филамента (Anycubic ACE, OpenSpool, OpenTag3D, Flashforge) с прямой синхронизацией базы катушек в [Spoolman](https://github.com/Donkie/Spoolman).

*(English description below / Описание на английском языке ниже)*

---

## 🇷🇺 Описание и возможности

Приложение позволяет в пару касаний программировать NFC-метки (NTAG213 / NTAG215 / NTAG216) и синхронизировать данные о пластике со Spoolman:

* **Поддержка популярных форматов меток:**
  * **Anycubic ACE / ACE Pro** (полная совместимость с автоматической подачей)
  * **OpenSpool**
  * **OpenTag3D**
  * **Flashforge**
* **Интеграция со Spoolman:**
  * Автоматический поиск сервера Spoolman в локальной сети (порт `7912`)
  * Загрузка списка существующих катушек из Spoolman и запись выбранной катушки на NFC-метку
  * Автоматическое создание нового филамента и катушки при записи метки
  * Удаление катушек из базы прямо из приложения
* **Удобство работы:**
  * Поддержка записи сразу на 1 или 2 метки (на обе стороны катушки)
  * Визуальная палитра (цветовой круг) и ручной ввод HEX-кода цвета
  * Расширенные параметры: диаметр, плотность, вес пустой катушки, цена, SKU, место хранения, комментарий
  * Поддержка русского (RU) и английского (EN) языков, тёмная и светлая темы оформления

### 📥 Установка

1. Перейдите в раздел **[Releases](https://github.com/WaaNNDDeeR/RFID-Spoolman/releases/latest)** справа.
2. Скачайте актуальный файл `RFID-Spoolman-vX.X.apk` на Android-смартфон с поддержкой NFC.
3. Разрешите установку из неизвестных источников и установите приложение.

---

## 🇬🇧 Overview & Features

**RFID+Spoolman** is an unofficial Android app designed to read and write 3D printer filament NFC tags and synchronize spool inventory directly with your local [Spoolman](https://github.com/Donkie/Spoolman) server.

* **Supported Tag Formats:**
  * **Anycubic ACE / ACE Pro**
  * **OpenSpool**
  * **OpenTag3D**
  * **Flashforge**
* **Spoolman Integration:**
  * Auto-discovery of Spoolman server on your local network (port `7912`)
  * Pick an existing spool from Spoolman and write it to an NFC tag
  * Automatically create new filaments & spools when writing tags
  * Manage and delete spools directly from the app
* **Key Features:**
  * Write to 1 or 2 tags in a row (for both sides of the spool)
  * Interactive color wheel picker and HEX color input
  * Advanced settings: diameter, density, empty spool weight, price, custom SKU, location, and notes
  * Built-in English (EN) and Russian (RU) localization, Dark & Light themes

### 📥 Installation

1. Go to the **[Releases](https://github.com/WaaNNDDeeR/RFID-Spoolman/releases/latest)** page.
2. Download the latest `.apk` file onto your NFC-enabled Android device.
3. Install the APK and start scanning or writing filament tags.

---

## ☕ Поддержать автора / Support the Author

Если проект оказался полезным и экономит ваше время при работе с 3D-принтером, вы можете поддержать дальнейшую разработку:

* **Карты РФ / СБП (CloudTips):** [Поддержать через CloudTips](https://pay.cloudtips.ru/p/0073a8ba)
* **TON / USDT (сеть TON):** `UQAk5QEGWm6qDhobXIP8T2J8tOj75IGtrdBPqpu0xshQ5kmX`
* **USDT (сеть TRC-20):** `TUW3ynPb3ZK3s2EXZPW4WqdZmg752m7zk4`
* **ETH / EVM (Ethereum, Arbitrum, Base):** `0x1f3441e149490430532f22228aca295303d1375d`

---

## 📄 Лицензия / License

Проект распространяется под лицензией **GNU General Public License v3.0** — подробности в файле [LICENSE](LICENSE).

*Disclaimer: Anycubic, Flashforge, and Spoolman are trademarks of their respective owners. This is an independent community-developed application.*

Copyright © 2026 **WaaNNDDeeR**
