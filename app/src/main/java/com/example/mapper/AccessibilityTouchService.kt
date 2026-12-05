package com.example.mapper

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

class AccessibilityTouchService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
        try {
            serviceInfo = serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            }
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudieron activar los eventos de teclado.", exception)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No se inspecciona ni se guarda el contenido de otras aplicaciones.
    }

    override fun onInterrupt() {
        // Android puede interrumpir el servicio cuando cambia el estado de Accesibilidad.
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) {
            return false
        }

        val profile = ProfileStore.getActiveProfile(this) ?: return false
        val mapping = profile.mappings.firstOrNull { it.keyCode == event.keyCode } ?: return false
        return performMappedTap(mapping)
    }

    fun performMappedTap(mapping: KeyMapping): Boolean {
        return try {
            val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            val bounds: Rect = windowManager.currentWindowMetrics.bounds
            val x = bounds.left + (bounds.width() * mapping.xPercent / 100f)
            val y = bounds.top + (bounds.height() * mapping.yPercent / 100f)

            val path = Path().apply {
                moveTo(x, y)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 65L))
                .build()

            OverlayService.hideForGesture()
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        OverlayService.restoreAfterGesture()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        OverlayService.restoreAfterGesture()
                    }
                },
                Handler(Looper.getMainLooper())
            )

            if (!accepted) {
                OverlayService.restoreAfterGesture()
            }
            accepted
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo enviar el toque de Accesibilidad.", exception)
            OverlayService.restoreAfterGesture()
            false
        }
    }

    override fun onDestroy() {
        if (activeService === this) {
            activeService = null
        }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MapperAccessibility"

        @Volatile
        private var activeService: AccessibilityTouchService? = null

        fun getInstance(): AccessibilityTouchService? = activeService

        fun isRunning(): Boolean = activeService != null

        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, AccessibilityTouchService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            return splitter.any { ComponentName.unflattenFromString(it) == expected }
        }
    }
}
