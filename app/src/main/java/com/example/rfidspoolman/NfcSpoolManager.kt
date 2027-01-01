package com.example.rfidspoolman

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorCompletionService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class SpoolData(
    val format: String,
    val vendor: String,
    val material: String,
    val colorHex: String,
    val weightGrams: Int,
    val nozzleMin: Int,
    val nozzleMax: Int,
    val bedMin: Int,
    val bedMax: Int,
    val diameter: Double = 1.75,
    val density: Double = 1.24,
    val spoolWeight: Int = 200,
    val filamentName: String = "",
    val price: Double = 0.0,
    val customSku: String = "",
    val location: String = "",
    val comment: String = "",
    val forceNewFilament: Boolean = false
)

data class SpoolmanSpoolItem(
    val id: Int,
    val vendor: String,
    val material: String,
    val filamentName: String,
    val colorHex: String,
    val remainingGrams: Int,
    val initialWeight: Int,
    val spoolWeight: Int,
    val diameter: Double,
    val density: Double,
    val nozzleTemp: Int,
    val bedTemp: Int,
    val sku: String,
    val location: String,
    val comment: String
)

class NfcSpoolManager(private val logger: (String) -> Unit) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun log(ru: String, en: String) {
        logger(if (AppStrings.isEnglish) en else ru)
    }

    fun normalizeSpoolmanUrl(rawUrl: String): String {
        var u = rawUrl.trim()
        if (u.isEmpty()) return ""
        if (!u.startsWith("http://", ignoreCase = true) && !u.startsWith("https://", ignoreCase = true)) {
            u = "http://$u"
        }
        while (u.endsWith("/")) {
            u = u.dropLast(1)
        }
        if (u.endsWith("/api/v1", ignoreCase = true)) {
            u = u.dropLast(7)
        }
        val withoutProto = u.substringAfter("://")
        if (!withoutProto.contains(":") && !withoutProto.contains("/")) {
            u = "$u:7912"
        }
        return u
    }

    fun checkConnection(rawUrl: String): Boolean {
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) return false
        val probeClient = client.newBuilder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .build()
        for (endpoint in listOf("/api/v1/health", "/api/v1/info")) {
            try {
                val req = Request.Builder().url("$baseUrl$endpoint").get().build()
                probeClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) return true
                }
            } catch (_: Exception) { }
        }
        return false
    }

    fun discoverSpoolmanServer(): String? {
        val subnet = getLocalSubnetPrefix() ?: run {
            log("Сеть: не удалось определить локальный Wi-Fi IP", "Network: failed to detect local Wi-Fi IP")
            return null
        }
        log("Поиск Spoolman в подсети $subnet.1..254...", "Scanning Spoolman in $subnet.1..254...")
        val scanClient = OkHttpClient.Builder()
            .connectTimeout(1200, TimeUnit.MILLISECONDS)
            .readTimeout(1200, TimeUnit.MILLISECONDS)
            .build()
        val executor = Executors.newFixedThreadPool(48)
        val completionService = ExecutorCompletionService<String?>(executor)
        try {
            for (i in 1..254) {
                val candidate = "http://$subnet.$i:7912"
                completionService.submit {
                    for (path in listOf("/api/v1/health", "/api/v1/info")) {
                        try {
                            val req = Request.Builder().url("$candidate$path").get().build()
                            scanClient.newCall(req).execute().use { resp ->
                                if (resp.isSuccessful) return@submit candidate
                            }
                        } catch (_: Exception) { }
                    }
                    null
                }
            }
            for (i in 1..254) {
                try {
                    val future = completionService.poll(1500, TimeUnit.MILLISECONDS) ?: break
                    val found = future.get()
                    if (found != null) {
                        log("Сервер Spoolman найден: $found", "Spoolman server found: $found")
                        return found
                    }
                } catch (_: Exception) { }
            }
        } finally {
            executor.shutdownNow()
        }
        log("Сервер Spoolman в локальной сети не найден", "Spoolman server not found in local network")
        return null
    }

    private fun getLocalSubnetPrefix(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val ip = addr.hostAddress ?: continue
                        val parts = ip.split(".")
                        if (parts.size == 4) {
                            return "${parts[0]}.${parts[1]}.${parts[2]}"
                        }
                    }
                }
            }
        } catch (_: Exception) { }
        return null
    }

    fun generateSku(customSku: String): String {
        val clean = customSku.trim()
        if (clean.isNotEmpty() && !clean.equals("AC-FIL", ignoreCase = true)) return clean
        val datePart = SimpleDateFormat("yyMMddHHmmss", Locale.US).format(Date())
        val subSecPart = ((System.nanoTime() / 100_000L) % 10_000L).toString().padStart(4, '0')
        return "$datePart$subSecPart"
    }

    private fun transliterateToAscii(input: String): String {
        val map = mapOf(
            'А' to "A", 'Б' to "B", 'В' to "V", 'Г' to "G", 'Д' to "D",
            'Е' to "E", 'Ё' to "Yo", 'Ж' to "Zh", 'З' to "Z", 'И' to "I",
            'Й' to "Y", 'К' to "K", 'Л' to "L", 'М' to "M", 'Н' to "N",
            'О' to "O", 'П' to "P", 'Р' to "R", 'С' to "S", 'Т' to "T",
            'У' to "U", 'Ф' to "F", 'Х' to "Kh", 'Ц' to "Ts", 'Ч' to "Ch",
            'Ш' to "Sh", 'Щ' to "Sch", 'Ъ' to "", 'Ы' to "Y", 'Ь' to "",
            'Э' to "E", 'Ю' to "Yu", 'Я' to "Ya",
            'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d",
            'е' to "e", 'ё' to "yo", 'ж' to "zh", 'з' to "z", 'и' to "i",
            'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n",
            'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t",
            'у' to "u", 'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch",
            'ш' to "sh", 'щ' to "sch", 'ъ' to "", 'ы' to "y", 'ь' to "",
            'э' to "e", 'ю' to "yu", 'я' to "ya",
            '№' to "#"
        )
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = map[ch]
            when {
                mapped != null -> sb.append(mapped)
                ch.code in 32..126 -> sb.append(ch)
                else -> sb.append('_')
            }
        }
        return sb.toString()
    }

    /**
     * Загрузить список уникальных производителей с сервера Spoolman.
     * Использует эндпоинт /api/v1/vendor и извлекает поле name.
     */
    fun fetchVendorsFromServer(rawUrl: String): Result<List<String>> {
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException(if (AppStrings.isEnglish) "Empty server URL" else "Не указан адрес сервера"))
        }
        return try {
            val req = Request.Builder().url("$baseUrl/api/v1/vendor").get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(RuntimeException("HTTP ${resp.code}: $body"))
                }
                val arr = JSONArray(body)
                val unique = linkedSetOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name", "").trim()
                    if (name.isNotEmpty()) {
                        unique.add(name)
                    }
                }
                val sorted = unique.toList().sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })
                log("Производители с сервера: загружено ${sorted.size}", "Vendors from server: loaded ${sorted.size}")
                Result.success(sorted)
            }
        } catch (e: Exception) {
            log("Ошибка загрузки производителей: ${e.message}", "Vendors fetch error: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Загрузить список уникальных материалов с сервера Spoolman.
     * Использует эндпоинт /api/v1/filament и извлекает поле material.
     */
    fun fetchMaterialsFromServer(rawUrl: String): Result<List<String>> {
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException(if (AppStrings.isEnglish) "Empty server URL" else "Не указан адрес сервера"))
        }
        return try {
            val req = Request.Builder().url("$baseUrl/api/v1/filament").get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(RuntimeException("HTTP ${resp.code}: $body"))
                }
                val arr = JSONArray(body)
                val unique = linkedSetOf<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val mat = obj.optString("material", "").trim()
                    if (mat.isNotEmpty()) {
                        unique.add(mat)
                    }
                }
                val sorted = unique.toList().sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })
                log("Материалы с сервера: загружено ${sorted.size}", "Materials from server: loaded ${sorted.size}")
                Result.success(sorted)
            }
        } catch (e: Exception) {
            log("Ошибка загрузки материалов: ${e.message}", "Materials fetch error: ${e.message}")
            Result.failure(e)
        }
    }

    fun fetchSpoolmanSpools(rawUrl: String): Result<List<SpoolmanSpoolItem>> {
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException(if (AppStrings.isEnglish) "Empty server URL" else "Не указан адрес сервера"))
        }
        return try {
            val req = Request.Builder().url("$baseUrl/api/v1/spool?allow_archived=false").get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(RuntimeException("HTTP ${resp.code}: $body"))
                }
                val arr = JSONArray(body)
                val result = mutableListOf<SpoolmanSpoolItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optInt("id", 0)
                    val remWeight = obj.optDouble("remaining_weight", 0.0).toInt()
                    val lotNr = obj.optString("lot_nr", "").trim()
                    val comment = obj.optString("comment", "").trim()
                    val location = obj.optString("location", "").trim()
                    val fil = obj.optJSONObject("filament")
                    val filName = fil?.optString("name", "")?.trim().orEmpty()
                    val mat = fil?.optString("material", "PLA")?.trim().orEmpty().ifEmpty { "PLA" }
                    val hex = fil?.optString("color_hex", "FFFFFF")?.replace("#", "")?.uppercase(Locale.US)?.ifEmpty { "FFFFFF" } ?: "FFFFFF"
                    val initWeight = fil?.optDouble("weight", 1000.0)?.toInt() ?: 1000
                    val spoolWeight = fil?.optDouble("spool_weight", 200.0)?.toInt() ?: 200
                    val diameter = fil?.optDouble("diameter", 1.75) ?: 1.75
                    val density = fil?.optDouble("density", 1.24) ?: 1.24
                    val nozzleTemp = fil?.optInt("settings_extruder_temp", 210) ?: 210
                    val bedTemp = fil?.optInt("settings_bed_temp", 60) ?: 60
                    val article = fil?.optString("article_number", "")?.trim().orEmpty()
                    val vendorObj = fil?.optJSONObject("vendor")
                    val vendorName = vendorObj?.optString("name", "Generic")?.trim().orEmpty().ifEmpty { "Generic" }
                    val extractedSku = when {
                        lotNr.isNotEmpty() -> lotNr
                        comment.startsWith("SKU:", ignoreCase = true) -> comment.substringAfter(":").substringBefore("|").trim()
                        article.isNotEmpty() -> article
                        else -> ""
                    }
                    result.add(
                        SpoolmanSpoolItem(
                            id = id,
                            vendor = vendorName,
                            material = mat,
                            filamentName = filName,
                            colorHex = hex,
                            remainingGrams = if (remWeight > 0) remWeight else initWeight,
                            initialWeight = initWeight,
                            spoolWeight = spoolWeight,
                            diameter = diameter,
                            density = density,
                            nozzleTemp = nozzleTemp,
                            bedTemp = bedTemp,
                            sku = extractedSku,
                            location = location,
                            comment = comment
                        )
                    )
                }
                result.sortByDescending { it.id }
                Result.success(result)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun findSpoolIdBySku(rawUrl: String, sku: String): Int? {
        val cleanSku = sku.trim()
        if (cleanSku.isEmpty() || cleanSku.equals("AC-FIL", ignoreCase = true)) return null
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) return null
        return try {
            val req = Request.Builder().url("$baseUrl/api/v1/spool?allow_archived=false").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val lotNr = obj.optString("lot_nr", "").trim()
                    val comment = obj.optString("comment", "").trim()
                    val extractedFromComment = if (comment.startsWith("SKU:", ignoreCase = true)) {
                        comment.substringAfter(":").substringBefore("|").trim()
                    } else {
                        ""
                    }
                    if (lotNr.equals(cleanSku, ignoreCase = true) ||
                        extractedFromComment.equals(cleanSku, ignoreCase = true) ||
                        comment.contains(cleanSku, ignoreCase = true) ||
                        (cleanSku.length >= 16 && (
                            lotNr.startsWith(cleanSku, ignoreCase = true) ||
                            extractedFromComment.startsWith(cleanSku, ignoreCase = true)
                        ))
                    ) {
                        return obj.getInt("id")
                    }
                }
                null
            }
        } catch (e: Exception) {
            log("Spoolman поиск по SKU ошибка: ${e.message}", "Spoolman SKU search error: ${e.message}")
            null
        }
    }

    fun findVendorBySku(rawUrl: String, sku: String): String? {
        val cleanSku = sku.trim()
        if (cleanSku.isEmpty() || cleanSku.equals("AC-FIL", ignoreCase = true)) return null
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) return null
        return try {
            val req = Request.Builder().url("$baseUrl/api/v1/spool?allow_archived=false").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val lotNr = obj.optString("lot_nr", "").trim()
                    val comment = obj.optString("comment", "").trim()
                    val extractedFromComment = if (comment.startsWith("SKU:", ignoreCase = true)) {
                        comment.substringAfter(":").substringBefore("|").trim()
                    } else {
                        ""
                    }
                    if (lotNr.equals(cleanSku, ignoreCase = true) ||
                        extractedFromComment.equals(cleanSku, ignoreCase = true) ||
                        comment.contains(cleanSku, ignoreCase = true) ||
                        (cleanSku.length >= 16 && (
                            lotNr.startsWith(cleanSku, ignoreCase = true) ||
                            extractedFromComment.startsWith(cleanSku, ignoreCase = true)
                        ))
                    ) {
                        val vendorName = obj.optJSONObject("filament")
                            ?.optJSONObject("vendor")
                            ?.optString("name", "")
                            ?.trim()
                            .orEmpty()
                        if (vendorName.isNotEmpty()) return vendorName
                    }
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun deleteSpoolFromSpoolman(rawUrl: String, spoolId: Int): Result<Unit> {
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException(if (AppStrings.isEnglish) "Empty server URL" else "Не указан адрес сервера"))
        }
        return try {
            log("Spoolman: удаление катушки #$spoolId...", "Spoolman: deleting spool #$spoolId...")
            val req = Request.Builder()
                .url("$baseUrl/api/v1/spool/$spoolId")
                .delete()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = "HTTP ${resp.code}: $body"
                    log("Spoolman ошибка удаления: $err", "Spoolman delete error: $err")
                    return Result.failure(RuntimeException(err))
                }
                log(AppStrings.logDeletedFromSpoolman(spoolId), AppStrings.logDeletedFromSpoolman(spoolId))
                Result.success(Unit)
            }
        } catch (e: Exception) {
            log("Spoolman сбой: ${e.message}", "Spoolman failure: ${e.message}")
            Result.failure(e)
        }
    }

    fun updateSpoolInSpoolman(rawUrl: String, spoolId: Int, data: SpoolData, sku: String): Result<Int> {
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) {
            val err = if (AppStrings.isEnglish) "Server URL is empty" else "Не указан адрес сервера Spoolman"
            log("Spoolman: $err", "Spoolman: $err")
            return Result.failure(IllegalArgumentException(err))
        }
        return try {
            val vendorName = data.vendor.trim().ifEmpty { "Generic" }
            val vendorId = findOrCreateVendor(baseUrl, vendorName)
            val cleanHex = data.colorHex.replace("#", "").uppercase(Locale.US).padStart(6, '0').take(6)
            val filamentId = if (data.forceNewFilament) {
                createFilament(baseUrl, vendorId, data, cleanHex, sku)
            } else {
                findExistingFilament(baseUrl, vendorId, data.material, cleanHex, data.diameter)
                    ?: createFilament(baseUrl, vendorId, data, cleanHex, sku)
            }
            val commentText = buildString {
                append("SKU: $sku")
                if (data.comment.isNotBlank()) {
                    append(" | ${data.comment.trim()}")
                }
            }
            val payload = JSONObject().apply {
                put("filament_id", filamentId)
                put("remaining_weight", data.weightGrams.toDouble())
                if (data.price > 0.0) {
                    put("price", data.price)
                }
                if (data.location.isNotBlank()) {
                    put("location", data.location.trim())
                }
                put("lot_nr", sku)
                put("comment", commentText)
            }
            log("Spoolman: обновление катушки #$spoolId (SKU: $sku)...", "Spoolman: updating spool #$spoolId (SKU: $sku)...")
            val patchReq = Request.Builder()
                .url("$baseUrl/api/v1/spool/$spoolId")
                .patch(payload.toString().toRequestBody(jsonMedia))
                .build()
            client.newCall(patchReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw RuntimeException("Spool PATCH ${resp.code}: $body")
                val updatedId = JSONObject(body).optInt("id", spoolId)
                log("Spoolman: обновлена катушка ID #$updatedId", "Spoolman: updated spool ID #$updatedId")
                Result.success(updatedId)
            }
        } catch (e: Exception) {
            log("Spoolman ошибка обновления: ${e.message}", "Spoolman update error: ${e.message}")
            Result.failure(e)
        }
    }

    fun createSpoolInSpoolman(rawUrl: String, data: SpoolData, sku: String): Result<Int> {
        val baseUrl = normalizeSpoolmanUrl(rawUrl)
        if (baseUrl.isEmpty()) {
            val err = if (AppStrings.isEnglish) "Server URL is empty" else "Не указан адрес сервера Spoolman"
            log("Spoolman: $err", "Spoolman: $err")
            return Result.failure(IllegalArgumentException(err))
        }
        return try {
            val vendorName = data.vendor.trim().ifEmpty { "Generic" }
            log("Spoolman: поиск производителя '$vendorName'...", "Spoolman: looking up vendor '$vendorName'...")
            val vendorId = findOrCreateVendor(baseUrl, vendorName)
            val cleanHex = data.colorHex.replace("#", "").uppercase(Locale.US).padStart(6, '0').take(6)
            val filamentId = if (data.forceNewFilament) {
                log("Spoolman: принудительное создание карточки филамента...", "Spoolman: force creating new filament card...")
                createFilament(baseUrl, vendorId, data, cleanHex, sku)
            } else {
                val existingId = findExistingFilament(baseUrl, vendorId, data.material, cleanHex, data.diameter)
                if (existingId != null) {
                    log("Spoolman: найден существующий филамент ID #$existingId", "Spoolman: found existing filament ID #$existingId")
                    existingId
                } else {
                    log("Spoolman: создание новой карточки филамента...", "Spoolman: creating new filament card...")
                    createFilament(baseUrl, vendorId, data, cleanHex, sku)
                }
            }
            log("Spoolman: создание новой катушки (SKU: $sku)...", "Spoolman: creating new spool (SKU: $sku)...")
            val spoolId = createSpool(baseUrl, filamentId, data, sku)
            log("Spoolman: создана катушка ID #$spoolId (филамент #$filamentId)", "Spoolman: created spool ID #$spoolId (filament #$filamentId)")
            Result.success(spoolId)
        } catch (e: Exception) {
            log("Spoolman ошибка: ${e.message}", "Spoolman error: ${e.message}")
            Result.failure(e)
        }
    }

    private fun findOrCreateVendor(baseUrl: String, vendorName: String): Int {
        val getReq = Request.Builder().url("$baseUrl/api/v1/vendor").get().build()
        client.newCall(getReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("Vendor GET ${resp.code}: $body")
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.optString("name").equals(vendorName, ignoreCase = true)) {
                    return obj.getInt("id")
                }
            }
        }
        val payload = JSONObject().apply {
            put("name", vendorName)
        }
        val postReq = Request.Builder()
            .url("$baseUrl/api/v1/vendor")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(postReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("Vendor POST ${resp.code}: $body")
            return JSONObject(body).getInt("id")
        }
    }

    private fun findExistingFilament(
        baseUrl: String,
        vendorId: Int,
        material: String,
        colorHex: String,
        diameter: Double
    ): Int? {
        val getReq = Request.Builder().url("$baseUrl/api/v1/filament").get().build()
        client.newCall(getReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("Filament GET ${resp.code}: $body")
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val vObj = obj.optJSONObject("vendor")
                val vId = vObj?.optInt("id", -1) ?: obj.optInt("vendor_id", -1)
                val mat = obj.optString("material", "")
                val hex = obj.optString("color_hex", "").replace("#", "").uppercase(Locale.US)
                val diam = obj.optDouble("diameter", 1.75)
                if (vId == vendorId &&
                    mat.equals(material, ignoreCase = true) &&
                    hex == colorHex &&
                    kotlin.math.abs(diam - diameter) < 0.05
                ) {
                    return obj.getInt("id")
                }
            }
        }
        return null
    }

    private fun createFilament(
        baseUrl: String,
        vendorId: Int,
        data: SpoolData,
        colorHex: String,
        sku: String
    ): Int {
        val resolvedName = data.filamentName.trim().ifEmpty {
            "${data.vendor.trim()} ${data.material.trim()}".trim()
        }
        val payload = JSONObject().apply {
            put("name", resolvedName)
            put("vendor_id", vendorId)
            put("material", data.material.trim())
            put("color_hex", colorHex)
            put("diameter", data.diameter)
            put("density", data.density)
            put("weight", data.weightGrams.toDouble())
            put("spool_weight", data.spoolWeight.toDouble())
            put("settings_extruder_temp", (data.nozzleMin + data.nozzleMax) / 2)
            put("settings_bed_temp", (data.bedMin + data.bedMax) / 2)
            put("article_number", sku)
            if (data.price > 0.0) {
                put("price", data.price)
            }
        }
        val postReq = Request.Builder()
            .url("$baseUrl/api/v1/filament")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(postReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("Filament POST ${resp.code}: $body")
            return JSONObject(body).getInt("id")
        }
    }

    private fun createSpool(
        baseUrl: String,
        filamentId: Int,
        data: SpoolData,
        sku: String
    ): Int {
        val commentText = buildString {
            append("SKU: $sku")
            if (data.comment.isNotBlank()) {
                append(" | ${data.comment.trim()}")
            }
        }
        val payload = JSONObject().apply {
            put("filament_id", filamentId)
            put("remaining_weight", data.weightGrams.toDouble())
            if (data.price > 0.0) {
                put("price", data.price)
            }
            if (data.location.isNotBlank()) {
                put("location", data.location.trim())
            }
            put("lot_nr", sku)
            put("comment", commentText)
        }
        val postReq = Request.Builder()
            .url("$baseUrl/api/v1/spool")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(postReq).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw RuntimeException("Spool POST ${resp.code}: $body")
            return JSONObject(body).getInt("id")
        }
    }

    fun writeTag(tag: Tag, data: SpoolData, sku: String, spoolId: Int?) {
        val uidHex = tag.id?.joinToString(":") { "%02X".format(it) } ?: "unknown"
        val effectiveSku = sku.trim().ifEmpty { generateSku(data.customSku) }
        log("NFC: обнаружена метка UID $uidHex (${data.format})", "NFC: tag detected UID $uidHex (${data.format})")
        if (data.format == "Anycubic ACE") {
            writeAnycubicAce(tag, data, effectiveSku)
        } else {
            val jsonPayload = buildNdefJson(data, effectiveSku, spoolId)
            writeNdefText(tag, jsonPayload)
        }
        log("NFC: запись и проверка завершены успешно!", "NFC: write and verification succeeded!")
    }

    private fun buildNdefJson(data: SpoolData, sku: String, spoolId: Int?): String {
        val cleanHex = data.colorHex.replace("#", "").uppercase(Locale.US).padStart(6, '0').take(6)
        val obj = JSONObject()
        when (data.format) {
            "OpenSpool" -> {
                obj.put("protocol", "openspool")
                obj.put("version", "1.0")
                obj.put("type", data.material)
                obj.put("color_hex", cleanHex)
                obj.put("brand", data.vendor)
                obj.put("min_temp", data.nozzleMin.toString())
                obj.put("max_temp", data.nozzleMax.toString())
                obj.put("bed_min_temp", data.bedMin.toString())
                obj.put("bed_max_temp", data.bedMax.toString())
                obj.put("weight", data.weightGrams)
                obj.put("diameter", data.diameter)
                obj.put("sku", sku)
                if (spoolId != null) obj.put("spool_id", spoolId)
            }
            "OpenTag3D" -> {
                obj.put("standard", "opentag3d")
                obj.put("manufacturer", data.vendor)
                obj.put("material", data.material)
                obj.put("color", "#$cleanHex")
                obj.put("net_weight_g", data.weightGrams)
                obj.put("diameter_mm", data.diameter)
                obj.put("density_g_cm3", data.density)
                obj.put("nozzle_temp_min", data.nozzleMin)
                obj.put("nozzle_temp_max", data.nozzleMax)
                obj.put("bed_temp_min", data.bedMin)
                obj.put("bed_temp_max", data.bedMax)
                obj.put("sku", sku)
                if (spoolId != null) obj.put("spool_id", spoolId)
            }
            else -> {
                obj.put("vendor", data.vendor)
                obj.put("material", data.material)
                obj.put("color", "#$cleanHex")
                obj.put("weight", data.weightGrams)
                obj.put("nozzle_min", data.nozzleMin)
                obj.put("nozzle_max", data.nozzleMax)
                obj.put("bed_min", data.bedMin)
                obj.put("bed_max", data.bedMax)
                obj.put("sku", sku)
                if (spoolId != null) obj.put("spool_id", spoolId)
            }
        }
        return obj.toString()
    }

    private fun writeNdefText(tag: Tag, jsonText: String) {
        val record = NdefRecord.createMime("application/json", jsonText.toByteArray(StandardCharsets.UTF_8))
        val msg = NdefMessage(arrayOf(record))
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                if (!ndef.isWritable) {
                    throw IllegalStateException(if (AppStrings.isEnglish) "Tag is write-protected" else "Метка защищена от записи")
                }
                val size = msg.toByteArray().size
                if (ndef.maxSize < size) {
                    throw IllegalStateException(if (AppStrings.isEnglish) "Not enough tag memory ($size > ${ndef.maxSize})" else "Не хватает памяти чипа ($size > ${ndef.maxSize} байт)")
                }
                ndef.writeNdefMessage(msg)
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
            return
        }
        val formatable = NdefFormatable.get(tag)
            ?: throw IllegalStateException(if (AppStrings.isEnglish) "Tag does not support NDEF" else "Метка не поддерживает NDEF")
        formatable.connect()
        try {
            formatable.format(msg)
        } finally {
            try { formatable.close() } catch (_: Exception) {}
        }
    }

    private fun writeAnycubicAce(tag: Tag, data: SpoolData, sku: String) {
        val nfca = NfcA.get(tag)
            ?: throw IllegalStateException(if (AppStrings.isEnglish) "NfcA not supported by tag" else "Метка не поддерживает NfcA (нужен NTAG213/215/216)")
        nfca.connect()
        nfca.timeout = 1000
        try {
            val pages = ByteArray(32 * 4)
            fun putAscii(pageIndex: Int, str: String, maxBytes: Int) {
                val asciiStr = transliterateToAscii(str)
                val bytes = asciiStr.toByteArray(StandardCharsets.US_ASCII)
                val offset = (pageIndex - 4) * 4
                for (i in 0 until minOf(bytes.size, maxBytes)) {
                    pages[offset + i] = bytes[i]
                }
            }
            fun putShortLE(pageIndex: Int, byteInPage: Int, value: Int) {
                val offset = (pageIndex - 4) * 4 + byteInPage
                pages[offset] = (value and 0xFF).toByte()
                pages[offset + 1] = ((value shr 8) and 0xFF).toByte()
            }
            pages[0] = 0x7B.toByte()
            pages[1] = 0x00.toByte()
            putAscii(5, sku.ifEmpty { "AC-FIL" }, 16)
            putAscii(10, data.vendor, 16)
            putAscii(15, data.material, 16)
            val cleanHex = data.colorHex.replace("#", "").padStart(6, '0').take(6)
            val r = cleanHex.substring(0, 2).toIntOrNull(16) ?: 255
            val g = cleanHex.substring(2, 4).toIntOrNull(16) ?: 255
            val b = cleanHex.substring(4, 6).toIntOrNull(16) ?: 255
            val cOff = (20 - 4) * 4
            pages[cOff] = 0xFF.toByte()
            pages[cOff + 1] = b.toByte()
            pages[cOff + 2] = g.toByte()
            pages[cOff + 3] = r.toByte()
            putShortLE(24, 0, data.nozzleMin)
            putShortLE(24, 2, data.nozzleMax)
            putShortLE(29, 0, data.bedMin)
            putShortLE(29, 2, data.bedMax)
            val diamVal = (data.diameter * 100).toInt()
            putShortLE(30, 0, diamVal)
            val lengthMeters = ((data.weightGrams / data.density) / (Math.PI * Math.pow(data.diameter / 2.0, 2.0)) / 1000.0).toInt()
            putShortLE(30, 2, lengthMeters.coerceAtLeast(1))
            putShortLE(31, 0, data.weightGrams)
            for (p in 0 until 32) {
                val pageNum = 4 + p
                val pageData = pages.copyOfRange(p * 4, p * 4 + 4)
                val cmd = ByteBuffer.allocate(6)
                    .put(0xA2.toByte())
                    .put(pageNum.toByte())
                    .put(pageData)
                    .array()
                val resp = nfca.transceive(cmd)
                if (resp == null || resp.isEmpty() || (resp[0].toInt() and 0x0F) != 0x0A) {
                    throw IllegalStateException("Write failed at page $pageNum")
                }
                Thread.sleep(6)
            }
        } finally {
            try { nfca.close() } catch (_: Exception) {}
        }
    }

    fun readTag(tag: Tag): SpoolData? {
        val uidHex = tag.id?.joinToString(":") { "%02X".format(it) } ?: "unknown"
        log("NFC: чтение метки UID $uidHex...", "NFC: reading tag UID $uidHex...")
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                val msg = ndef.ndefMessage ?: ndef.cachedNdefMessage
                if (msg != null && msg.records.isNotEmpty()) {
                    val payloadStr = String(msg.records[0].payload, StandardCharsets.UTF_8)
                    val jsonStart = payloadStr.indexOf('{')
                    if (jsonStart >= 0) {
                        val json = JSONObject(payloadStr.substring(jsonStart))
                        val parsed = parseNdefJson(json)
                        log("NFC: считан формат ${parsed.format} (${parsed.vendor} ${parsed.material})", "NFC: read ${parsed.format} (${parsed.vendor} ${parsed.material})")
                        return parsed
                    }
                }
            } finally {
                try { ndef.close() } catch (_: Exception) {}
            }
        }
        val nfca = NfcA.get(tag)
        if (nfca != null) {
            nfca.connect()
            try {
                val raw = ByteArray(32 * 4)
                for (p in 0 until 32 step 4) {
                    val pageNum = 4 + p
                    val resp = nfca.transceive(byteArrayOf(0x30.toByte(), pageNum.toByte()))
                    if (resp != null && resp.size >= 16) {
                        System.arraycopy(resp, 0, raw, p * 4, 16)
                    }
                }
                fun readAscii(pageIdx: Int, len: Int): String {
                    val start = (pageIdx - 4) * 4
                    val slice = raw.copyOfRange(start, start + len)
                    val zeroIdx = slice.indexOf(0.toByte())
                    val valid = if (zeroIdx >= 0) slice.copyOfRange(0, zeroIdx) else slice
                    return String(valid, StandardCharsets.US_ASCII).trim()
                }
                fun readShortLE(pageIdx: Int, byteInPage: Int): Int {
                    val off = (pageIdx - 4) * 4 + byteInPage
                    return (raw[off].toInt() and 0xFF) or ((raw[off + 1].toInt() and 0xFF) shl 8)
                }
                val rawSku = readAscii(5, 16)
                val sku = if (rawSku.equals("AC-FIL", ignoreCase = true)) "" else rawSku
                val vendor = readAscii(10, 16).ifEmpty { "NIT" }
                val material = readAscii(15, 16).ifEmpty { "PLA" }
                val cOff = (20 - 4) * 4
                val b = raw[cOff + 1].toInt() and 0xFF
                val g = raw[cOff + 2].toInt() and 0xFF
                val r = raw[cOff + 3].toInt() and 0xFF
                val hex = "%02X%02X%02X".format(r, g, b)
                val nMin = readShortLE(24, 0).takeIf { it in 100..400 } ?: 200
                val nMax = readShortLE(24, 2).takeIf { it in 100..400 } ?: 220
                val bMin = readShortLE(29, 0).takeIf { it in 0..200 } ?: 55
                val bMax = readShortLE(29, 2).takeIf { it in 0..200 } ?: 65
                val diamRaw = readShortLE(30, 0)
                val diam = if (diamRaw in 100..350) diamRaw / 100.0 else 1.75
                val weight = readShortLE(31, 0).takeIf { it in 10..10000 } ?: 1000
                log("NFC: считан Anycubic ACE ($vendor $material, $weight г)", "NFC: read Anycubic ACE ($vendor $material, ${weight}g)")
                return SpoolData(
                    format = "Anycubic ACE",
                    vendor = vendor,
                    material = material,
                    colorHex = hex,
                    weightGrams = weight,
                    nozzleMin = nMin,
                    nozzleMax = nMax,
                    bedMin = bMin,
                    bedMax = bMax,
                    diameter = diam,
                    customSku = sku
                )
            } finally {
                try { nfca.close() } catch (_: Exception) {}
            }
        }
        log("NFC: не удалось распознать данные на метке", "NFC: unrecognized tag data")
        return null
    }

    private fun parseNdefJson(json: JSONObject): SpoolData {
        val proto = json.optString("protocol", "")
        val std = json.optString("standard", "")
        val format = when {
            proto.equals("openspool", true) -> "OpenSpool"
            std.equals("opentag3d", true) -> "OpenTag3D"
            else -> "Flashforge (AD5X)"
        }
        val vendor = json.optString("brand", json.optString("manufacturer", json.optString("vendor", "NIT")))
        val material = json.optString("type", json.optString("material", "PLA"))
        val rawColor = json.optString("color_hex", json.optString("color", "FFFFFF"))
        val hex = rawColor.replace("#", "").uppercase(Locale.US).padStart(6, '0').take(6)
        val weight = json.optInt("weight", json.optInt("net_weight_g", 1000))
        val nMin = json.optString("min_temp", json.optString("nozzle_temp_min", json.optString("nozzle_min", "200"))).toIntOrNull() ?: 200
        val nMax = json.optString("max_temp", json.optString("nozzle_temp_max", json.optString("nozzle_max", "220"))).toIntOrNull() ?: 220
        val bMin = json.optString("bed_min_temp", json.optString("bed_temp_min", json.optString("bed_min", "55"))).toIntOrNull() ?: 55
        val bMax = json.optString("bed_max_temp", json.optString("bed_temp_max", json.optString("bed_max", "65"))).toIntOrNull() ?: 65
        val diam = json.optDouble("diameter", json.optDouble("diameter_mm", 1.75))
        val rawSku = json.optString("sku", "")
        val sku = if (rawSku.equals("AC-FIL", ignoreCase = true)) "" else rawSku
        return SpoolData(
            format = format,
            vendor = vendor,
            material = material,
            colorHex = hex,
            weightGrams = weight,
            nozzleMin = nMin,
            nozzleMax = nMax,
            bedMin = bMin,
            bedMax = bMax,
            diameter = diam,
            customSku = sku
        )
    }
}