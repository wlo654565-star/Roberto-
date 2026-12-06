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
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlin.math.hypot

class AccessibilityTouchService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val consumedKeyCodes = mutableSetOf<Int>()
    private val pressedJoystickKeys = mutableSetOf<Int>()

    private var activeJoystickControl: MappingControl? = null
    private var activeJoystickProfile: MapperProfile? = null
    private var joystickStroke: GestureDescription.StrokeDescription? = null
    private var joystickCurrentPoint: Pair<Float, Float>? = null
    private var joystickDispatchInFlight = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
        try {
            serviceInfo = serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            }
            val initialPackage = rootInActiveWindow?.packageName?.toString()
                ?.takeIf { it.isNotBlank() }
            if (initialPackage != null) {
                foregroundPackage = initialPackage
                OverlayService.onForegroundPackageChanged(initialPackage)
            }
            Log.i(TAG, "Servicio de Accesibilidad conectado. Paquete inicial: ${foregroundPackage ?: "no disponible"}.")
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudieron activar los eventos de teclado.", exception)
            Log.e(TAG, "No se pudieron activar los eventos de teclado.", exception)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val isForegroundWindowEvent =
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        if (!isForegroundWindowEvent) return

        // TYPE_WINDOWS_CHANGED may arrive without packageName on some Android builds.
        // In that case, preserve the last known foreground package instead of hiding
        // the selected profile because of a transient null event.
        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() }
            ?: rootInActiveWindow?.packageName?.toString()?.takeIf { it.isNotBlank() }
            ?: return
        val previousPackage = foregroundPackage
        if (previousPackage == packageName) return

        foregroundPackage = packageName
        consumedKeyCodes.clear()
        stopJoystick()
        OverlayService.onForegroundPackageChanged(packageName)
        DiagnosticsLog.record(
            this,
            "INFO",
            "Aplicación en primer plano detectada: $packageName"
        )
    }

    override fun onInterrupt() {
        stopMappingInput()
        OverlayService.stopForAccessibility(this)
        Log.w(TAG, "Android interrumpió el servicio de Accesibilidad.")
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        if (device != null && !device.isVirtual &&
            event.isFromSource(InputDevice.SOURCE_KEYBOARD)
        ) {
            InputDeviceStatus.markKeyboardEvent()
        }

        if (event.action == KeyEvent.ACTION_UP) {
            if (consumedKeyCodes.remove(event.keyCode)) {
                if (event.keyCode in JOYSTICK_KEY_CODES) {
                    pressedJoystickKeys.remove(event.keyCode)
                    updateJoystickDirection()
                }
                return true
            }
            return false
        }

        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.repeatCount > 0) return event.keyCode in consumedKeyCodes
        if (!OverlayService.isRunning()) return false

        val packageName = foregroundPackage ?: return false
        val profile = ProfileStore.getProfileForPackage(this, packageName) ?: return false

        val joystick = profile.controls.firstOrNull { it.kind == ControlKind.JOYSTICK }
        if (joystick != null && event.keyCode in JOYSTICK_KEY_CODES) {
            consumedKeyCodes.add(event.keyCode)
            pressedJoystickKeys.add(event.keyCode)
            activeJoystickControl = joystick
            activeJoystickProfile = profile
            updateJoystickDirection()
            return true
        }

        val control = profile.controls.firstOrNull {
            it.kind == ControlKind.BUTTON && it.keyCode > 0 && it.keyCode == event.keyCode
        } ?: return false

        consumedKeyCodes.add(event.keyCode)
        if (!performMappedTap(control)) {
            DiagnosticsLog.record(
                this,
                "WARN",
                "Android no aceptó el toque asignado a " + control.label
            )
            Log.w(TAG, "Android no aceptó el toque asignado a " + control.label)
        }
        return true
    }

    fun performMappedTap(control: MappingControl): Boolean {
        return try {
            stopJoystick()
            val bounds: Rect = screenBounds()
            val x = bounds.left + CoordinateMapper.centerX(control, bounds.width())
            val y = bounds.top + CoordinateMapper.centerY(control, bounds.height())
            val path = Path().apply { moveTo(x, y) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, TAP_DURATION_MS))
                .build()

            OverlayService.hideForGesture()
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        OverlayService.restoreAfterGesture()
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        DiagnosticsLog.record(this@AccessibilityTouchService, "WARN", "Android canceló el toque asignado.")
                        OverlayService.restoreAfterGesture()
                        Log.w(TAG, "Android canceló el toque enviado.")
                    }
                },
                mainHandler
            )
            if (!accepted) OverlayService.restoreAfterGesture()
            accepted
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo enviar un toque de Accesibilidad.", exception)
            Log.e(TAG, "No se pudo enviar el toque de Accesibilidad.", exception)
            OverlayService.restoreAfterGesture()
            false
        }
    }

    private fun updateJoystickDirection() {
        if (activeJoystickControl == null) return
        if (!joystickDispatchInFlight) dispatchJoystickSegment()
    }

    private fun dispatchJoystickSegment() {
        if (joystickDispatchInFlight) return
        val control = activeJoystickControl ?: return
        val profile = activeJoystickProfile ?: return

        try {
            val bounds = screenBounds()
            val centerX = bounds.left + bounds.width() * (control.x + control.width / 2f)
            val centerY = bounds.top + bounds.height() * (control.y + control.height / 2f)
            val radius = minOf(
                bounds.width() * control.width,
                bounds.height() * control.height
            ) * 0.46f * profile.joystickSensitivity

            var directionX = 0f
            var directionY = 0f
            if (KeyEvent.KEYCODE_D in pressedJoystickKeys) directionX += 1f
            if (KeyEvent.KEYCODE_A in pressedJoystickKeys) directionX -= 1f
            if (KeyEvent.KEYCODE_S in pressedJoystickKeys) directionY += 1f
            if (KeyEvent.KEYCODE_W in pressedJoystickKeys) directionY -= 1f

            val magnitude = hypot(directionX, directionY)
            if (magnitude > 1f) {
                directionX /= magnitude
                directionY /= magnitude
            }

            val destinationX = centerX + directionX * radius
            val destinationY = centerY + directionY * radius
            val start = joystickCurrentPoint ?: Pair(centerX, centerY)
            val returningToCenter = pressedJoystickKeys.isEmpty()
            val keepPointerDown = !returningToCenter ||
                hypot(destinationX - centerX, destinationY - centerY) > 1.5f

            val path = Path().apply {
                moveTo(start.first, start.second)
                lineTo(destinationX, destinationY)
            }

            val previousStroke = joystickStroke
            val nextStroke = if (previousStroke == null) {
                GestureDescription.StrokeDescription(
                    path,
                    0L,
                    JOYSTICK_SEGMENT_MS,
                    keepPointerDown
                )
            } else {
                if (!previousStroke.willContinue()) {
                    clearJoystickState()
                    return
                }
                previousStroke.continueStroke(
                    path,
                    0L,
                    JOYSTICK_SEGMENT_MS,
                    keepPointerDown
                )
            }

            val gesture = GestureDescription.Builder()
                .addStroke(nextStroke)
                .build()

            joystickDispatchInFlight = true
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        joystickDispatchInFlight = false
                        joystickStroke = nextStroke
                        joystickCurrentPoint = Pair(destinationX, destinationY)

                        val distanceFromCenter = hypot(
                            destinationX - centerX,
                            destinationY - centerY
                        )
                        if (pressedJoystickKeys.isNotEmpty() || distanceFromCenter > 1.5f) {
                            dispatchJoystickSegment()
                        } else {
                            clearJoystickState()
                        }
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        DiagnosticsLog.record(this@AccessibilityTouchService, "WARN", "Android canceló el movimiento continuo del joystick.")
                        Log.w(TAG, "Android canceló el movimiento continuo del joystick.")
                        clearJoystickState()
                    }
                },
                mainHandler
            )

            if (!accepted) {
                DiagnosticsLog.record(this, "WARN", "Android no aceptó un segmento del joystick.")
                Log.w(TAG, "Android no aceptó el segmento del joystick.")
                clearJoystickState()
            }
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "Error al mover el joystick virtual.", exception)
            Log.e(TAG, "Error al mover el joystick virtual.", exception)
            clearJoystickState()
        }
    }

    fun stopMappingInput() {
        consumedKeyCodes.clear()
        stopJoystick()
    }

    private fun stopJoystick() {
        pressedJoystickKeys.clear()
        if (activeJoystickControl == null) return
        if (joystickStroke == null && !joystickDispatchInFlight) {
            clearJoystickState()
        } else {
            updateJoystickDirection()
        }
    }

    private fun clearJoystickState() {
        activeJoystickControl = null
        activeJoystickProfile = null
        joystickStroke = null
        joystickCurrentPoint = null
        joystickDispatchInFlight = false
        pressedJoystickKeys.clear()
    }

    private fun screenBounds(): Rect {
        val manager = getSystemService(WINDOW_SERVICE) as WindowManager
        return manager.currentWindowMetrics.bounds
    }

    override fun onDestroy() {
        stopMappingInput()
        foregroundPackage = null
        if (activeService === this) {
            activeService = null
        }
        OverlayService.stopForAccessibility(this)
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MapperAccessibility"
        private const val TAP_DURATION_MS = 65L
        private const val JOYSTICK_SEGMENT_MS = 75L
        private val JOYSTICK_KEY_CODES = setOf(
            KeyEvent.KEYCODE_W,
            KeyEvent.KEYCODE_A,
            KeyEvent.KEYCODE_S,
            KeyEvent.KEYCODE_D
        )

        @Volatile
        private var activeService: AccessibilityTouchService? = null

        @Volatile
        var foregroundPackage: String? = null
            private set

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
