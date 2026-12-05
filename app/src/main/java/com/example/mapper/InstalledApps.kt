package com.example.mapper

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.InputDevice

data class InstalledApp(
    val packageName: String,
    val label: String
) {
    override fun toString(): String = label
}

object InstalledApps {
    @Suppress("DEPRECATION")
    fun loadLaunchable(context: Context): List<InstalledApp> {
        val packageManager = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                val packageName = activityInfo.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null

                val label = runCatching {
                    resolveInfo.loadLabel(packageManager)?.toString()
                }.getOrNull().orEmpty().ifBlank { packageName }

                InstalledApp(packageName, label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}

object MouseInputMonitor {
    @Volatile
    private var lastReceivedAt: Long = 0L

    fun markEvent() {
        lastReceivedAt = SystemClock.elapsedRealtime()
    }

    fun hasReceivedRecentEvent(): Boolean {
        val last = lastReceivedAt
        return last > 0L && SystemClock.elapsedRealtime() - last < 60_000L
    }

    @Suppress("DEPRECATION")
    fun connectedDeviceNames(): List<String> {
        return InputDevice.getDeviceIds().asSequence().mapNotNull { id ->
            val device = InputDevice.getDevice(id) ?: return@mapNotNull null
            if ((device.sources and InputDevice.SOURCE_MOUSE) != InputDevice.SOURCE_MOUSE) {
                return@mapNotNull null
            }
            device.name
        }.distinct().toList()
    }

    fun statusText(): String {
        val devices = connectedDeviceNames()
        return when {
            devices.isNotEmpty() && hasReceivedRecentEvent() ->
                "Mouse: conectado; Mapper recibió eventos de la capa visible"
            devices.isNotEmpty() ->
                "Mouse: conectado (" + devices.joinToString() + "); falta probar un botón de Mapper"
            hasReceivedRecentEvent() ->
                "Mouse: eventos recibidos en la capa visible de Mapper"
            else ->
                "Mouse: no detectado todavía; Android solo entrega eventos dentro de la capa visible"
        }
    }
}
