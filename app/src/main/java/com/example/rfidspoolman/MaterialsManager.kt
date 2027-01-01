package com.example.rfidspoolman

import android.content.Context
import org.json.JSONArray

object MaterialsManager {
    private const val PREFS_NAME = "rfid_spoolman_materials"
    private const val KEY_SERVER_MATERIALS = "server_materials_json"
    private const val KEY_USE_SERVER = "use_server_materials"
    
    /**
     * Получить список материалов для отображения в UI.
     * Если галочка включена и есть кэш — возвращает ТОЛЬКО серверные.
     * Иначе — только встроенные из MaterialsCatalog.
     */
    fun getAllMaterials(ctx: Context): List<String> {
        val useServer = shouldUseServerMaterials(ctx)
        
        if (useServer) {
            val serverMaterials = getServerMaterials(ctx)
            // Если кэш не пуст — возвращаем только серверные
            if (serverMaterials.isNotEmpty()) {
                return serverMaterials
            }
            // Если кэш пуст (сервер ещё не загружен) — fallback на встроенные
        }
        
        // Галочка выключена или кэш пуст — встроенные
        return MaterialsCatalog.materials.map { it.trim() }
    }
    
    fun getServerMaterials(ctx: Context): List<String> {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SERVER_MATERIALS, "[]") ?: "[]"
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
    
    fun saveServerMaterials(ctx: Context, materials: List<String>) {
        val arr = JSONArray()
        materials.forEach { arr.put(it) }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_SERVER_MATERIALS, arr.toString())
            .apply()
    }
    
    fun shouldUseServerMaterials(ctx: Context): Boolean {
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_USE_SERVER, false)
    }
    
    fun setUseServerMaterials(ctx: Context, use: Boolean) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_USE_SERVER, use)
            .apply()
    }
}