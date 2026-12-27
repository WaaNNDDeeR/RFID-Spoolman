package com.example.rfidspoolman

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.KeyManager
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class SpoolTagData(
    val vendor: String = "Generic",
    val material: String = "PLA",
    val colorHex: String = "#FFFFFF",
    val weightGrams: Int = 1000,
    val nozzleTemp: Int = 210,
    val bedTemp: Int = 60,
    val note: String = "",
    val formatIndex: Int = 0 // 0 = Snapmaker/ACE Pro, 1 = OpenSpool JSON
)

data class SpoolmanSpool(
    val id: Int,
    val filamentId: Int,
    val vendor: String,
    val material: String,
    val colorHex: String,
    val remainingWeight: Int,
    val initialWeight: Int,
    val nozzleTemp: Int = 210,
    val bedTemp: Int = 60,
    val comment: String = ""
)

data class UpdateInfo(
    val isNewer: Boolean,
    val versionTag: String,
    val title: String,
    val body: String,
    val apkUrl: String,
    val htmlUrl: String
)

sealed class NfcWriteResult {
    object Success : NfcWriteResult()
    object TagTooSmall : NfcWriteResult()
    data class Error(val message: String) : NfcWriteResult()
}

class NfcSpoolManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("rfid_spoolman_prefs", Context.MODE_PRIVATE)
    private val certFile get() = File(context.filesDir, "client_cert.p12")

    // --- Настройки приложения ---

    var appLang: String
        get() = prefs.getString("app_lang", "ru") ?: "ru"
        set(value) = prefs.edit().putString("app_lang", value).apply()

    var appTheme: String
        get() = prefs.getString("app_theme", "system") ?: "system"
        set(value) = prefs.edit().putString("app_theme", value).apply()

    var spoolmanUrl: String
        get() = prefs.getString("spoolman_url", "") ?: ""
        set(value) = prefs.edit().putString("spoolman_url", normalizeUrl(value)).apply()

    var syncSpoolmanOnWrite: Boolean
        get() = prefs.getBoolean("sync_spoolman", true)
        set(value) = prefs.edit().putBoolean("sync_spoolman", value).apply()

    var selectedFormatIndex: Int
        get() = prefs.getInt("format_index", 0)
        set(value) = prefs.edit().putInt("format_index", value).apply()

    var tagWriteMode: Int
        get() = prefs.getInt("tag_write_mode", 0) // 0 = 1 метка, 1 = 2 метки, 2 = поток
        set(value) = prefs.edit().putInt("tag_write_mode", value).apply()

    var trustAllSsl: Boolean
        get() = prefs.getBoolean("trust_all_ssl", false)
        set(value) = prefs.edit().putBoolean("trust_all_ssl", value).apply()

    var basicAuthUser: String
        get() = prefs.getString("basic_user", "") ?: ""
        set(value) = prefs.edit().putString("basic_user", value).apply()

    var basicAuthPass: String
        get() = prefs.getString("basic_pass", "") ?: ""
        set(value) = prefs.edit().putString("basic_pass", value).apply()

    var clientCertPassword: String
        get() = prefs.getString("cert_pass", "") ?: ""
        set(value) = prefs.edit().putString("cert_pass", value).apply()

    fun hasClientCert(): Boolean = certFile.exists() && certFile.length() > 0

    fun saveClientCert(bytes: ByteArray) {
        certFile.writeBytes(bytes)
    }

    fun clearClientCert() {
        if (certFile.exists()) certFile.delete()
        clientCertPassword = ""
    }

    fun normalizeUrl(raw: String): String {
        var u = raw.trim()
        if (u.isEmpty()) return ""
        if (!u.startsWith("http://", ignoreCase = true) && !u.startsWith("https://", ignoreCase = true)) {
            u = "http://$u"
        }
        return u.trimEnd('/')
    }

    // --- Работа с NFC ---

    fun readTag(tag: Tag): SpoolTagData? {
        // 1. Попытка чтения через NDEF (OpenSpool JSON или Snapmaker NDEF)
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            try {
                ndef.connect()
                val msg = ndef.cachedNdefMessage ?: ndef.ndefMessage
                ndef.close()
                if (msg != null) {
                    parseNdefMessage(msg)?.let { return it }
                }
            } catch (_: Exception) {
                try { ndef.close() } catch (_: Exception) {}
            }
        }

        // 2. Попытка прямого чтения страниц NTAG / MifareUltralight (формат ACE Pro / Snapmaker U1)
        val ul = MifareUltralight.get(tag)
        if (ul != null) {
            try {
                ul.connect()
                val data = ByteArray(144) // Страницы 4..39 (36 страниц * 4 байта)
                for (page in 4..36 step 4) {
                    val chunk = ul.readPages(page)
                    val offset = (page - 4) * 4
                    val len = minOf(16, data.size - offset)
                    if (len > 0) System.arraycopy(chunk, 0, data, offset, len)
                }
                ul.close()
                parseAceProBinary(data)?.let { return it }
            } catch (_: Exception) {
                try { ul.close() } catch (_: Exception) {}
            }
        }

        return null
    }

    fun writeTag(tag: Tag, data: SpoolTagData): NfcWriteResult {
        return if (data.formatIndex == 1) {
            writeOpenSpoolNdef(tag, data)
        } else {
            writeAceProAndNdef(tag, data)
        }
    }

    private fun writeOpenSpoolNdef(tag: Tag, data: SpoolTagData): NfcWriteResult {
        val cleanHex = data.colorHex.removePrefix("#").uppercase()
        val json = JSONObject().apply {
            put("protocol", "openspool")
            put("version", "1.0")
            put("brand", data.vendor)
            put("type", data.material)
            put("color_hex", cleanHex)
            put("min_temp", data.nozzleTemp.toString())
            put("max_temp", (data.nozzleTemp + 15).toString())
            put("bed_temp", data.bedTemp.toString())
            put("weight", data.weightGrams)
            if (data.note.isNotBlank()) put("note", data.note)
        }
        val payloadBytes = json.toString().toByteArray(StandardCharsets.UTF_8)
        val record = NdefRecord.createMime("application/json", payloadBytes)
        val message = NdefMessage(arrayOf(record))
        return writeNdefMessage(tag, message)
    }

    private fun writeAceProAndNdef(tag: Tag, data: SpoolTagData): NfcWriteResult {
        val binary = buildAceProBinary(data)

        val ul = MifareUltralight.get(tag)
        if (ul != null) {
            try {
                ul.connect()
                val totalPages = binary.size / 4
                for (i in 0 until totalPages) {
                    val pageNum = 4 + i
                    val pageBytes = binary.copyOfRange(i * 4, (i + 1) * 4)
                    ul.writePage(pageNum, pageBytes)
                }
                ul.close()
                return NfcWriteResult.Success
            } catch (e: Exception) {
                try { ul.close() } catch (_: Exception) {}
                return NfcWriteResult.Error(e.message ?: "Write error")
            }
        }

        return writeOpenSpoolNdef(tag, data)
    }

    private fun writeNdefMessage(tag: Tag, message: NdefMessage): NfcWriteResult {
        val rawSize = message.toByteArray().size
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            return try {
                ndef.connect()
                if (!ndef.isWritable) {
                    ndef.close()
                    return NfcWriteResult.Error("Tag is read-only")
                }
                if (ndef.maxSize < rawSize) {
                    ndef.close()
                    return NfcWriteResult.TagTooSmall
                }
                ndef.writeNdefMessage(message)
                ndef.close()
                NfcWriteResult.Success
            } catch (e: Exception) {
                try { ndef.close() } catch (_: Exception) {}
                NfcWriteResult.Error(e.message ?: "NDEF write error")
            }
        }

        val formatable = NdefFormatable.get(tag)
        if (formatable != null) {
            return try {
                formatable.connect()
                formatable.format(message)
                formatable.close()
                NfcWriteResult.Success
            } catch (e: Exception) {
                try { formatable.close() } catch (_: Exception) {}
                NfcWriteResult.Error(e.message ?: "Format error")
            }
        }

        return NfcWriteResult.Error("Unsupported tag type")
    }

    private fun buildAceProBinary(data: SpoolTagData): ByteArray {
        val buf = ByteBuffer.allocate(144).order(ByteOrder.LITTLE_ENDIAN)
        buf.put(0x7B.toByte())
        buf.put(0x01.toByte())
        buf.putShort(data.weightGrams.toShort())

        val cleanHex = data.colorHex.removePrefix("#").padEnd(6, '0')
        val r = cleanHex.substring(0, 2).toIntOrNull(16) ?: 255
        val g = cleanHex.substring(2, 4).toIntOrNull(16) ?: 255
        val b = cleanHex.substring(4, 6).toIntOrNull(16) ?: 255
        buf.put(0xFF.toByte())
        buf.put(b.toByte())
        buf.put(g.toByte())
        buf.put(r.toByte())

        buf.putShort(data.nozzleTemp.toShort())
        buf.putShort((data.nozzleTemp + 15).toShort())
        buf.putShort(data.bedTemp.toShort())
        buf.putShort((data.bedTemp + 10).toShort())

        putFixedString(buf, data.vendor, 20)
        putFixedString(buf, data.material, 16)
        putFixedString(buf, data.note, 144 - buf.position())

        return buf.array()
    }

    private fun putFixedString(buf: ByteBuffer, text: String, maxLen: Int) {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        val count = minOf(bytes.size, maxLen - 1)
        if (count > 0) buf.put(bytes, 0, count)
        val pad = maxLen - count
        for (i in 0 until pad) buf.put(0.toByte())
    }

    private fun readFixedString(data: ByteArray, offset: Int, maxLen: Int): String {
        if (offset >= data.size) return ""
        val end = minOf(offset + maxLen, data.size)
        var actualEnd = offset
        while (actualEnd < end && data[actualEnd] != 0.toByte()) {
            actualEnd++
        }
        return String(data, offset, actualEnd - offset, StandardCharsets.UTF_8).trim()
    }

    private fun parseAceProBinary(data: ByteArray): SpoolTagData? {
        if (data.size < 52) return null
        if (data[0] != 0x7B.toByte() || data[1] != 0x01.toByte()) return null
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(2)
        val weight = buf.short.toInt().let { if (it in 50..10000) it else 1000 }
        val a = buf.get().toInt() and 0xFF
        val b = buf.get().toInt() and 0xFF
        val g = buf.get().toInt() and 0xFF
        val r = buf.get().toInt() and 0xFF
        if (a == 0 && r == 0 && g == 0 && b == 0) return null
        val colorHex = String.format("#%02X%02X%02X", r, g, b)

        val nozzleTemp = buf.short.toInt().let { if (it in 150..350) it else 210 }
        buf.short
        val bedTemp = buf.short.toInt().let { if (it in 0..150) it else 60 }
        buf.short

        val vendor = readFixedString(data, 16, 20).ifBlank { "Generic" }
        val material = readFixedString(data, 36, 16).ifBlank { "PLA" }
        val note = readFixedString(data, 52, data.size - 52)

        return SpoolTagData(
            vendor = vendor,
            material = material,
            colorHex = colorHex,
            weightGrams = weight,
            nozzleTemp = nozzleTemp,
            bedTemp = bedTemp,
            note = note,
            formatIndex = 0
        )
    }

    private fun parseNdefMessage(message: NdefMessage): SpoolTagData? {
        for (record in message.records) {
            val text = try {
                val payload = record.payload
                if (record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT)) {
                    val langLen = payload[0].toInt() and 0x3F
                    String(payload, 1 + langLen, payload.size - 1 - langLen, StandardCharsets.UTF_8)
                } else {
                    String(payload, StandardCharsets.UTF_8)
                }
            } catch (_: Exception) {
                continue
            }

            val jsonStart = text.indexOf('{')
            if (jsonStart >= 0) {
                try {
                    val obj = JSONObject(text.substring(jsonStart))
                    val vendor = obj.optString("brand", obj.optString("vendor", "Generic")).ifBlank { "Generic" }
                    val material = obj.optString("type", obj.optString("material", "PLA")).ifBlank { "PLA" }
                    val rawColor = obj.optString("color_hex", obj.optString("color", "FFFFFF")).removePrefix("#")
                    val colorHex = if (rawColor.length >= 6) "#${rawColor.take(6).uppercase()}" else "#FFFFFF"
                    val nozzle = obj.optString("min_temp", obj.optString("nozzle_temp", "210")).toIntOrNull() ?: 210
                    val bed = obj.optString("bed_temp", "60").toIntOrNull() ?: 60
                    val weight = obj.optInt("weight", 1000)
                    val note = obj.optString("note", "")
                    return SpoolTagData(
                        vendor = vendor,
                        material = material,
                        colorHex = colorHex,
                        weightGrams = weight,
                        nozzleTemp = nozzle,
                        bedTemp = bed,
                        note = note,
                        formatIndex = 1
                    )
                } catch (_: Exception) {}
            }
        }
        return null
    }

    // --- Сеть и Spoolman API ---

    private fun openConfiguredConnection(urlStr: String, method: String = "GET"): HttpURLConnection {
        val url = URL(urlStr)
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 6000
        conn.readTimeout = 8000
        conn.setRequestProperty("Accept", "application/json")

        if (basicAuthUser.isNotBlank()) {
            val creds = "$basicAuthUser:$basicAuthPass"
            val encoded = Base64.encodeToString(creds.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            conn.setRequestProperty("Authorization", "Basic $encoded")
        }

        if (conn is HttpsURLConnection) {
            val keyManagers: Array<KeyManager>? = if (hasClientCert()) {
                try {
                    val ks = KeyStore.getInstance("PKCS12")
                    FileInputStream(certFile).use { fis ->
                        ks.load(fis, clientCertPassword.toCharArray())
                    }
                    val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
                    kmf.init(ks, clientCertPassword.toCharArray())
                    kmf.keyManagers
                } catch (_: Exception) {
                    null
                }
            } else null

            val trustManagers: Array<TrustManager>? = if (trustAllSsl) {
                arrayOf(object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
                    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
                    override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
                })
            } else null

            if (keyManagers != null || trustManagers != null) {
                val sslContext = SSLContext.getInstance("TLS")
                sslContext.init(keyManagers, trustManagers, SecureRandom())
                conn.sslSocketFactory = sslContext.socketFactory
            }

            if (trustAllSsl) {
                conn.hostnameVerifier = HostnameVerifier { _, _ -> true }
            }
        }

        return conn
    }

    suspend fun pingSpoolman(): Boolean = withContext(Dispatchers.IO) {
        val base = normalizeUrl(spoolmanUrl)
        if (base.isBlank()) return@withContext false
        try {
            val conn = openConfiguredConnection("$base/api/v1/health", "GET")
            conn.connectTimeout = 2500
            conn.readTimeout = 2500
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    suspend fun scanForSpoolmanServer(): String? = withContext(Dispatchers.IO) {
        val localIp = getLocalWifiIp() ?: return@withContext null
        val prefix = localIp.substringBeforeLast(".")
        coroutineScope {
            val jobs = (1..254).map { host ->
                async {
                    val ip = "$prefix.$host"
                    if (isPortOpen(ip, 7912, 220)) {
                        val candidate = "http://$ip:7912"
                        try {
                            val conn = URL("$candidate/api/v1/health").openConnection() as HttpURLConnection
                            conn.connectTimeout = 600
                            conn.readTimeout = 600
                            val ok = conn.responseCode in 200..299
                            conn.disconnect()
                            if (ok) candidate else null
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                }
            }
            jobs.awaitAll().firstOrNull { it != null }
        }
    }

    private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun getLocalWifiIp(): String? {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(network)
            if (caps != null && !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                // Проверяем все сетевые интерфейсы ниже
            }
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp || intf.isLoopback) continue
                val addrs = intf.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress ?: continue
                        if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                            return host
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    suspend fun fetchSpoolmanSpools(): Result<List<SpoolmanSpool>> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(spoolmanUrl)
        if (base.isBlank()) return@withContext Result.failure(Exception("URL сервера не задан"))
        try {
            val conn = openConfiguredConnection("$base/api/v1/spool", "GET")
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(Exception("HTTP $code"))
            }
            val text = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
            conn.disconnect()

            val arr = JSONArray(text)
            val result = mutableListOf<SpoolmanSpool>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.optInt("id", 0)
                val remaining = obj.optDouble("remaining_weight", 1000.0).toInt()
                val initial = obj.optDouble("initial_weight", 1000.0).toInt()
                val comment = obj.optString("comment", "")

                val fil = obj.optJSONObject("filament")
                val filId = fil?.optInt("id", 0) ?: 0
                val material = fil?.optString("material", "PLA")?.ifBlank { "PLA" } ?: "PLA"
                val rawHex = fil?.optString("color_hex", "FFFFFF")?.removePrefix("#") ?: "FFFFFF"
                val colorHex = if (rawHex.length >= 6) "#${rawHex.take(6).uppercase()}" else "#FFFFFF"
                val nozzleTemp = fil?.optInt("settings_extruder_temp", 210) ?: 210
                val bedTemp = fil?.optInt("settings_bed_temp", 60) ?: 60

                val vendorObj = fil?.optJSONObject("vendor")
                val vendor = vendorObj?.optString("name", "Generic")?.ifBlank { "Generic" } ?: "Generic"

                result.add(
                    SpoolmanSpool(
                        id = id,
                        filamentId = filId,
                        vendor = vendor,
                        material = material,
                        colorHex = colorHex,
                        remainingWeight = remaining,
                        initialWeight = initial,
                        nozzleTemp = nozzleTemp,
                        bedTemp = bedTemp,
                        comment = comment
                    )
                )
            }
            Result.success(result.sortedByDescending { it.id })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createSpoolInSpoolman(data: SpoolTagData): Result<Int> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(spoolmanUrl)
        if (base.isBlank()) return@withContext Result.failure(Exception("URL сервера не задан"))
        try {
            val vendorId = findOrCreateVendor(base, data.vendor)
            val filamentId = findOrCreateFilament(base, vendorId, data)

            val payload = JSONObject().apply {
                put("filament_id", filamentId)
                put("remaining_weight", data.weightGrams)
                put("initial_weight", data.weightGrams)
                if (data.note.isNotBlank()) put("comment", data.note)
            }

            val resp = postJson("$base/api/v1/spool", payload)
            val newId = resp.optInt("id", 0)
            Result.success(newId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSpoolInSpoolman(spoolId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(spoolmanUrl)
        if (base.isBlank()) return@withContext Result.failure(Exception("URL сервера не задан"))
        try {
            val conn = openConfiguredConnection("$base/api/v1/spool/$spoolId", "DELETE")
            val code = conn.responseCode
            conn.disconnect()
            if (code in 200..299) Result.success(Unit)
            else Result.failure(Exception("HTTP $code"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findOrCreateVendor(base: String, vendorName: String): Int {
        val conn = openConfiguredConnection("$base/api/v1/vendor", "GET")
        val text = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
        conn.disconnect()
        val arr = JSONArray(text)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            if (obj.optString("name").equals(vendorName, ignoreCase = true)) {
                return obj.getInt("id")
            }
        }
        val created = postJson("$base/api/v1/vendor", JSONObject().put("name", vendorName))
        return created.getInt("id")
    }

    private fun findOrCreateFilament(base: String, vendorId: Int, data: SpoolTagData): Int {
        val cleanHex = data.colorHex.removePrefix("#").uppercase()
        val conn = openConfiguredConnection("$base/api/v1/filament", "GET")
        val text = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
        conn.disconnect()
        val arr = JSONArray(text)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val vId = obj.optJSONObject("vendor")?.optInt("id", -1) ?: -1
            val mat = obj.optString("material")
            val hex = obj.optString("color_hex").removePrefix("#")
            if (vId == vendorId && mat.equals(data.material, ignoreCase = true) && hex.equals(cleanHex, ignoreCase = true)) {
                return obj.getInt("id")
            }
        }
        val payload = JSONObject().apply {
            put("name", "${data.material} $cleanHex")
            put("vendor_id", vendorId)
            put("material", data.material)
            put("color_hex", cleanHex)
            put("density", guessDensity(data.material))
            put("diameter", 1.75)
            put("weight", data.weightGrams)
            put("settings_extruder_temp", data.nozzleTemp)
            put("settings_bed_temp", data.bedTemp)
        }
        val created = postJson("$base/api/v1/filament", payload)
        return created.getInt("id")
    }

    private fun postJson(urlStr: String, body: JSONObject): JSONObject {
        val conn = openConfiguredConnection(urlStr, "POST")
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        conn.doOutput = true
        conn.outputStream.use { os ->
            os.write(body.toString().toByteArray(StandardCharsets.UTF_8))
        }
        val code = conn.responseCode
        val respText = if (code in 200..299) {
            conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
        } else {
            val err = conn.errorStream?.bufferedReader(StandardCharsets.UTF_8)?.readText() ?: "HTTP $code"
            conn.disconnect()
            throw Exception(err)
        }
        conn.disconnect()
        return JSONObject(respText)
    }

    private fun guessDensity(material: String): Double {
        return when (material.uppercase()) {
            "PLA", "PLA+", "PLA-CF" -> 1.24
            "PETG", "PETG-CF" -> 1.27
            "ABS" -> 1.04
            "ASA" -> 1.07
            "TPU" -> 1.21
            "PA", "NYLON", "PA-CF" -> 1.14
            "PC" -> 1.20
            else -> 1.24
        }
    }

    // --- Проверка обновлений на GitHub ---

    suspend fun checkGitHubUpdate(currentVersionName: String): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://api.github.com/repos/WaaNNDDeeR/RFID-Spoolman/releases/latest")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "RFID-Spoolman-Android")

            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(Exception("GitHub HTTP $code"))
            }

            val text = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
            conn.disconnect()

            val obj = JSONObject(text)
            val tagName = obj.optString("tag_name", "")
            val title = obj.optString("name", tagName)
            val body = obj.optString("body", "")
            val htmlUrl = obj.optString("html_url", "https://github.com/WaaNNDDeeR/RFID-Spoolman/releases")

            var apkUrl = ""
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val dl = asset.optString("browser_download_url", "")
                    if (dl.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = dl
                        break
                    }
                }
            }

            val isNewer = isRemoteVersionNewer(currentVersionName, tagName)
            Result.success(
                UpdateInfo(
                    isNewer = isNewer,
                    versionTag = tagName,
                    title = title,
                    body = body,
                    apkUrl = apkUrl,
                    htmlUrl = htmlUrl
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun isRemoteVersionNewer(localVer: String, remoteTag: String): Boolean {
        val localParts = localVer.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val remoteParts = remoteTag.removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(localParts.size, remoteParts.size)
        for (i in 0 until maxLen) {
            val l = localParts.getOrElse(i) { 0 }
            val r = remoteParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
