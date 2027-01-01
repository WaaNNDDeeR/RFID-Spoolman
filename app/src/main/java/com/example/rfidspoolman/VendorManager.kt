package com.example.rfidspoolman

import android.content.Context
import org.json.JSONArray

object VendorManager {
    private const val PREFS_NAME = "rfid_spoolman_vendors"
    private const val KEY_CUSTOM_VENDORS = "custom_vendors_json"
    private const val KEY_DEFAULT_VENDOR = "default_vendor"
    private const val KEY_SERVER_VENDORS = "server_vendors_json"
    private const val KEY_USE_SERVER_VENDORS = "use_server_vendors"

    private val builtInVendors = listOf(
        "NIT",
        "Bestfilament",
        "REC",
        "FDPlast",
        "PrintProduct",
        "U3Print",
        "Cyberfiber",
        "eSUN",
        "SUNLU",
        "Anycubic",
        "Bambu Lab",
        "Creality",
        "Elegoo",
        "Prusament",
        "Polymaker",
        "Overture",
        "Flashforge",
        "KINGROON",
        "JAYO",
        "ERYONE",
        "Panchroma",
        "Fiberlogy",
        "Devil Design",
        "FormFutura",
        "3DXTECH",
        "Generic"
    )

    // ========== Кастомные производители (добавленные вручную) ==========

    fun getCustomVendors(ctx: Context): MutableList<String> {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CUSTOM_VENDORS, "[]") ?: "[]"
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) list.add(item)
            }
        } catch (_: Exception) { }
        return list
    }

    fun addCustomVendor(ctx: Context, vendorName: String) {
        val clean = vendorName.trim()
        if (clean.isEmpty()) return
        val existingAll = getAllVendors(ctx)
        if (existingAll.any { it.equals(clean, ignoreCase = true) }) return
        val custom = getCustomVendors(ctx)
        custom.add(0, clean)
        val arr = JSONArray()
        custom.forEach { arr.put(it) }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_CUSTOM_VENDORS, arr.toString())
            .apply()
    }

    // ========== Серверные производители (кэш с Spoolman) ==========

    /**
     * Получить список производителей с сервера из локального кэша.
     */
    fun getServerVendors(ctx: Context): List<String> {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SERVER_VENDORS, "[]") ?: "[]"
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) list.add(item)
            }
        } catch (_: Exception) { }
        return list
    }

    /**
     * Сохранить список производителей, полученный с сервера, в локальный кэш.
     */
    fun saveServerVendors(ctx: Context, vendors: List<String>) {
        val arr = JSONArray()
        vendors.forEach { arr.put(it) }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_SERVER_VENDORS, arr.toString())
            .apply()
    }

    /**
     * Проверить, включена ли галочка "Брать производителей с сервера".
     */
    fun shouldUseServerVendors(ctx: Context): Boolean {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_USE_SERVER_VENDORS, false)
    }

    /**
     * Установить значение галочки "Брать производителей с сервера".
     */
    fun setUseServerVendors(ctx: Context, use: Boolean) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_USE_SERVER_VENDORS, use)
            .apply()
    }

    // ========== Общий список для UI ==========

    /**
     * Получить полный список производителей для выпадающего списка.
     *
     * Логика:
     * - Если галочка "Брать с сервера" включена И кэш серверных не пуст —
     *   возвращает ТОЛЬКО серверных (без встроенных).
     * - Иначе — кастомные + встроенные (как раньше).
     */
    fun getAllVendors(ctx: Context): List<String> {
        // Если галочка включена — пытаемся использовать серверный кэш
        if (shouldUseServerVendors(ctx)) {
            val serverVendors = getServerVendors(ctx)
            if (serverVendors.isNotEmpty()) {
                // Кэш есть — возвращаем только серверных
                return serverVendors
            }
            // Кэш пуст (сервер ещё не загружен) — fallback ниже
        }

        // Галочка выключена или кэш пуст — кастомные + встроенные
        val custom = getCustomVendors(ctx)
        val result = mutableListOf<String>()
        result.addAll(custom)
        for (v in builtInVendors) {
            if (result.none { it.equals(v, ignoreCase = true) }) {
                result.add(v)
            }
        }
        return result
    }

    // ========== Список для настроек (с пунктом "+ Новый...") ==========

    fun getSettingsSpinnerList(ctx: Context): MutableList<String> {
        val list = mutableListOf<String>()
        list.add(AppStrings.vendorAddNewItem)
        list.addAll(getAllVendors(ctx))
        return list
    }

    // ========== Производитель по умолчанию ==========

    fun getDefaultVendor(ctx: Context): String {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DEFAULT_VENDOR, "NIT")?.takeIf { it.isNotBlank() } ?: "NIT"
    }

    fun setDefaultVendor(ctx: Context, vendorName: String) {
        val clean = vendorName.trim().ifEmpty { "NIT" }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DEFAULT_VENDOR, clean)
            .apply()
    }
}