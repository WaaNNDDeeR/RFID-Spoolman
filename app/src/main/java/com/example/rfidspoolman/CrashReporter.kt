package com.example.rfidspoolman

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Обработка сбоев. Вынесено из MainActivity:
 * install()      - хендлер необработанных исключений (пишет лог в prefs)
 * showPreviousCrash() - показывает и удаляет лог прошлого краша
 * showErrorScreen()   - аварийный экран с копированием лога
 * Поведение полностью повторяет старые checkPreviousCrashLog / showCrashErrorScreen.
 */
object CrashReporter {

    private const val PREFS_NAME = "rfid_spoolman_prefs"
    private const val KEY_CRASH = "last_crash_log"

    fun install(activity: Activity) {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val trace = android.util.Log.getStackTraceString(throwable)
                activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(
                        KEY_CRASH,
                        "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) - ${Build.MODEL}\n\n$trace"
                    )
                    .commit()
            } catch (_: Exception) {
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    fun showPreviousCrash(activity: Activity) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastCrash = prefs.getString(KEY_CRASH, null) ?: return
        prefs.edit().remove(KEY_CRASH).apply()

        AlertDialog.Builder(activity)
            .setTitle(if (AppStrings.isEnglish) "Previous Crash Report" else "Отчёт о прошлом сбое")
            .setMessage(lastCrash.take(1500))
            .setPositiveButton(if (AppStrings.isEnglish) "Copy log" else "Скопировать лог") { _, _ ->
                copyToClipboard(activity, lastCrash)
            }
            .setNegativeButton("OK", null)
            .show()
    }

    fun showErrorScreen(activity: Activity, errorText: String) {
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 16), dp(activity, 24), dp(activity, 16), dp(activity, 16))
            setBackgroundColor(Color.parseColor("#0F172A"))
        }
        val btn = Button(activity).apply {
            text = "Copy Error Log"
            setOnClickListener { copyToClipboard(activity, errorText) }
        }
        val tv = TextView(activity).apply {
            text = "RFID+Spoolman Error:\n\n$errorText"
            setTextColor(Color.WHITE)
            textSize = 12f
        }
        box.addView(btn)
        box.addView(tv)
        activity.setContentView(box)
    }

    private fun copyToClipboard(activity: Activity, text: String) {
        val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Log", text))
        Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
    }

    private fun dp(ctx: Context, v: Int): Int =
        (v * ctx.resources.displayMetrics.density).toInt()
}
