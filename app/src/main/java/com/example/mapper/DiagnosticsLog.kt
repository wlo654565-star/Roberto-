package com.example.mapper

import android.content.Context
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticsLog {
    private const val PREFS_NAME = "mapper_diagnostics"
    private const val KEY_ENTRIES = "recent_entries"
    private const val MAX_ENTRIES = 24

    @Synchronized
    fun record(
        context: Context,
        level: String,
        message: String,
        throwable: Throwable? = null
    ) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val details = throwable?.let {
            " (" + it.javaClass.simpleName + ": " + (it.message ?: "sin detalle") + ")"
        }.orEmpty()
        val line = timestamp + " [" + level.uppercase(Locale.ROOT) + "] " + message + details

        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = preferences.getString(KEY_ENTRIES, "").orEmpty()
        val entries = (existing.lineSequence().filter { it.isNotBlank() } + line)
            .toList()
            .takeLast(MAX_ENTRIES)
        preferences.edit().putString(KEY_ENTRIES, entries.joinToString("\n")).apply()

        when (level.uppercase(Locale.ROOT)) {
            "ERROR" -> Log.e(TAG, message, throwable)
            "WARN", "WARNING" -> Log.w(TAG, message, throwable)
            else -> Log.i(TAG, message, throwable)
        }
    }

    fun getRecent(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null)
            ?.takeIf { it.isNotBlank() }
            ?: "Sin errores registrados."
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ENTRIES)
            .apply()
    }

    private const val TAG = "MapperDiagnostics"
}
