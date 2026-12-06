package com.example.mapper

import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku

object ShizukuManager {
    private const val TAG = "MapperShizuku"
    const val PERMISSION_REQUEST_CODE = 7301

    fun isAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (exception: Exception) {
            Log.w(TAG, "Shizuku todavía no está disponible.", exception)
            false
        }
    }

    fun hasPermission(): Boolean {
        if (!isAvailable()) return false
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (exception: Exception) {
            Log.w(TAG, "No se pudo consultar el permiso de Shizuku.", exception)
            false
        }
    }

    fun requestPermission(): Boolean {
        if (!isAvailable()) return false
        return try {
            if (hasPermission()) {
                true
            } else {
                Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
                true
            }
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo solicitar el permiso de Shizuku.", exception)
            false
        }
    }

    fun statusText(): String {
        return when {
            !isAvailable() -> "Shizuku: no conectado (opcional)"
            hasPermission() -> "Shizuku: conectado y autorizado"
            else -> "Shizuku: conectado, falta autorización"
        }
    }
}
