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
        val launcherIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)

        return packageManager.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                val packageName = activityInfo.packageName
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


enum class MouseWheelDirection(val displayName: String) {
    UP("rueda arriba"),
    DOWN("rueda abajo"),
    LEFT("rueda izquierda"),
    RIGHT("rueda derecha")
}

object MouseWheelInput {
    private const val SCROLL_EPSILON = 0.01f

    fun directions(verticalScroll: Float, horizontalScroll: Float): List<MouseWheelDirection> {
        if (!verticalScroll.isFinite() || !horizontalScroll.isFinite()) return emptyList()
        val result = mutableListOf<MouseWheelDirection>()
        when {
            verticalScroll > SCROLL_EPSILON -> result.add(MouseWheelDirection.UP)
            verticalScroll < -SCROLL_EPSILON -> result.add(MouseWheelDirection.DOWN)
        }
        when {
            horizontalScroll > SCROLL_EPSILON -> result.add(MouseWheelDirection.RIGHT)
            horizontalScroll < -SCROLL_EPSILON -> result.add(MouseWheelDirection.LEFT)
        }
        return result
    }
}

object InputDeviceStatus {
    @Volatile
    private var lastKeyboardEventAt: Long = 0L

    @Volatile
    private var lastMouseEventAt: Long = 0L

    fun markKeyboardEvent() {
        lastKeyboardEventAt = SystemClock.elapsedRealtime()
    }

    fun markMouseEvent() {
        lastMouseEventAt = SystemClock.elapsedRealtime()
    }

    fun hasRecentMouseEvent(): Boolean {
        return lastMouseEventAt > 0L &&
            SystemClock.elapsedRealtime() - lastMouseEventAt < EVENT_RECENT_WINDOW_MS
    }

    fun hasRecentKeyboardEvent(): Boolean {
        return lastKeyboardEventAt > 0L &&
            SystemClock.elapsedRealtime() - lastKeyboardEventAt < EVENT_RECENT_WINDOW_MS
    }

    @Suppress("DEPRECATION")
    fun connectedKeyboardNames(): List<String> {
        return InputDevice.getDeviceIds().asSequence().mapNotNull { id ->
            val device = InputDevice.getDevice(id) ?: return@mapNotNull null
            if (device.isVirtual ||
                (device.sources and InputDevice.SOURCE_KEYBOARD) != InputDevice.SOURCE_KEYBOARD
            ) {
                return@mapNotNull null
            }
            device.name
        }.distinct().toList()
    }

    @Suppress("DEPRECATION")
    fun connectedMouseNames(): List<String> {
        return InputDevice.getDeviceIds().asSequence().mapNotNull { id ->
            val device = InputDevice.getDevice(id) ?: return@mapNotNull null
            if ((device.sources and InputDevice.SOURCE_MOUSE) != InputDevice.SOURCE_MOUSE) {
                return@mapNotNull null
            }
            device.name
        }.distinct().toList()
    }

    fun keyboardStatusText(): String {
        val devices = connectedKeyboardNames()
        val recentlyUsed = lastKeyboardEventAt > 0L &&
            SystemClock.elapsedRealtime() - lastKeyboardEventAt < EVENT_RECENT_WINDOW_MS
        return when {
            devices.isEmpty() -> "Teclado físico: no detectado"
            recentlyUsed -> "Teclado físico: conectado (" + devices.joinToString() + "); Mapper recibió teclas"
            else -> "Teclado físico: conectado (" + devices.joinToString() + "); todavía no se recibió una tecla"
        }
    }

    fun mouseStatusText(): String {
        val devices = connectedMouseNames()
        val recentlyUsed = lastMouseEventAt > 0L &&
            SystemClock.elapsedRealtime() - lastMouseEventAt < EVENT_RECENT_WINDOW_MS
        return when {
            devices.isEmpty() -> "Mouse: no detectado"
            recentlyUsed -> "Mouse: conectado (" + devices.joinToString() + "); Mapper recibió eventos en su propia capa"
            else -> "Mouse: conectado (" + devices.joinToString() + "); falta recibir un evento en Mapper"
        }
    }

    fun statusText(): String {
        return listOf(
            keyboardStatusText(),
            mouseStatusText(),
            "Movimiento relativo del mouse dentro de otros juegos: no disponible"
        ).joinToString("\n")
    }

    private const val EVENT_RECENT_WINDOW_MS = 60_000L
}

object MouseInputMonitor {
    fun markEvent() {
        InputDeviceStatus.markMouseEvent()
    }

    fun hasReceivedRecentEvent(): Boolean {
        return InputDeviceStatus.mouseStatusText().contains("recibió eventos")
    }

    @Suppress("DEPRECATION")
    fun connectedDeviceNames(): List<String> = InputDeviceStatus.connectedMouseNames()

    fun statusText(): String = InputDeviceStatus.mouseStatusText()
}
