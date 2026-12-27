package com.example.rfidspoolman

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import java.net.HttpURLConnection
import java.net.URL

// Индикатор состояния сервера Spoolman для верхней панели.
// Extension-функции на MainActivity: внутри модуля видят все internal-поля активити.
// Остальная логика полей формы живёт в MainActivity (члены класса).

internal fun MainActivity.updateServerStatus(online: Boolean) {
    if (statusDot == null || statusText == null) return
    val color = Color.parseColor(if (online) "#26C55E" else "#EF6464")
    (statusDot?.background as? GradientDrawable)?.setColor(color)
    statusText?.text = if (AppStrings.isEnglish) {
        if (online) "Online" else "Offline"
    } else {
        if (online) "Онлайн" else "Офлайн"
    }
    statusText?.setTextColor(color)
}

internal fun MainActivity.checkServerStatus() {
    val base = serverUrl.trim().trimEnd('/')
    if (base.isEmpty()) {
        updateServerStatus(online = false)
        return
    }
    Thread {
        val online = try {
            val conn = URL("$base/health").openConnection() as HttpURLConnection
            conn.connectTimeout = 3000
            conn.readTimeout = 3000
            conn.requestMethod = "GET"
            conn.responseCode in 200..299
        } catch (e: Exception) {
            false
        }
        runOnUiThread { updateServerStatus(online) }
    }.start()
}
