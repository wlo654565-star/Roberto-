package com.example.mapper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.res.Configuration
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast

class OverlayService : Service() {

    private data class OverlayEntry(
        val view: OverlayView,
        val params: WindowManager.LayoutParams,
        var control: MappingControl
    )

    private lateinit var windowManager: WindowManager
    private val entries = LinkedHashMap<String, OverlayEntry>()
    private var statusOverlay: TextView? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingProfileSave: MapperProfile? = null
    private val profileSaveRunnable = Runnable { persistPendingProfileSave() }

    private var foregroundPackage: String? = null
    private var activeProfile: MapperProfile? = null
    private var startedByUser = false
    private var hiddenForGesture = false

    override fun onCreate() {
        super.onCreate()
        activeService = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Falta el permiso de superposición.", Toast.LENGTH_LONG).show()
            stopSelf()
            return START_NOT_STICKY
        }

        startedByUser = true
        createNotificationChannel()
        startAsForegroundService()
        foregroundPackage = AccessibilityTouchService.foregroundPackage
        refreshForCurrentPackage()
        return START_STICKY
    }

    private fun startAsForegroundService() {
        val stopIntent = Intent(this, OverlayService::class.java).setAction(ACTION_STOP)
        val pendingStop = PendingIntent.getService(
            this,
            NOTIFICATION_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }

        val notification = builder
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Mapper activo; controles solo en la aplicación seleccionada")
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        this,
                        android.R.drawable.ic_menu_close_clear_cancel
                    ),
                    "Desactivar",
                    pendingStop
                ).build()
            )
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Mapper - controles flotantes",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Indica cuándo está activo el servicio de controles de Mapper."
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun handleForegroundPackageChanged(packageName: String?) {
        foregroundPackage = packageName
        if (!startedByUser || hiddenForGesture) return
        refreshForCurrentPackage()
    }

    private fun refreshForCurrentPackage() {
        if (!startedByUser || hiddenForGesture) return
        flushPendingProfileSave()
        if (!Settings.canDrawOverlays(this)) {
            removeAllOverlays()
            return
        }

        val packageName = foregroundPackage ?: AccessibilityTouchService.foregroundPackage
        val profile = ProfileStore.getProfileForPackage(this, packageName)
        if (profile == null) {
            activeProfile = null
            removeAllOverlays()
            return
        }

        activeProfile = profile
        ProfileStore.setActiveProfile(this, profile.id)
        showProfile(profile)
    }

    private fun showProfile(profile: MapperProfile) {
        removeAllOverlays()
        if (profile.targetPackage.isNullOrBlank()) return

        showStatusOverlay(profile)
        if (profile.controls.isEmpty()) return

        val bounds = windowManager.currentWindowMetrics.bounds
        val screenWidth = bounds.width().coerceAtLeast(1)
        val screenHeight = bounds.height().coerceAtLeast(1)

        profile.controls.forEach { control ->
            val width = (screenWidth * control.width).toInt().coerceAtLeast(1).coerceAtMost(screenWidth)
            val height = (screenHeight * control.height).toInt().coerceAtLeast(1).coerceAtMost(screenHeight)
            val params = WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = CoordinateMapper.toScreenX(control.x, screenWidth)
                    .coerceIn(0, (screenWidth - width).coerceAtLeast(0))
                y = CoordinateMapper.toScreenY(control.y, screenHeight)
                    .coerceIn(0, (screenHeight - height).coerceAtLeast(0))
            }

            val view = OverlayView(
                this,
                control,
                onActivate = { activateControl(control.id) },
                onMove = { dx, dy -> moveControl(control.id, dx, dy) }
            )

            try {
                windowManager.addView(view, params)
                entries[control.id] = OverlayEntry(view, params, control)
            } catch (exception: Exception) {
                DiagnosticsLog.record(this, "ERROR", "No se pudo mostrar el control " + control.label, exception)
                Log.e(TAG, "No se pudo mostrar el control " + control.label, exception)
            }
        }
    }

    private fun showStatusOverlay(profile: MapperProfile) {
        val bounds = windowManager.currentWindowMetrics.bounds
        val screenWidth = bounds.width().coerceAtLeast(1)
        val statusText = TextView(this).apply {
            text = StatusOverlayPresentation.label(profile.name, profile.controls.size)
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.argb(220, 24, 34, 49))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(190, 132, 201, 255))
            }
            contentDescription = text
            isFocusable = false
            isClickable = false
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = dp(24)
            width = StatusOverlayPresentation.width(screenWidth, dp(24), dp(360))
        }
        try {
            windowManager.addView(statusText, params)
            statusOverlay = statusText
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "WARN", "No se pudo mostrar el estado flotante de Mapper.", exception)
            Log.w(TAG, "No se pudo mostrar el estado flotante de Mapper.", exception)
        }
    }

    private fun activateControl(controlId: String) {
        val profile = activeProfile ?: return
        val control = profile.controls.firstOrNull { it.id == controlId } ?: return
        if (control.kind == ControlKind.JOYSTICK) return

        val service = AccessibilityTouchService.getInstance()
        if (service == null) {
            Toast.makeText(this, "Accesibilidad no está activa. No se puede enviar el toque.", Toast.LENGTH_LONG).show()
            return
        }

        if (!service.performMappedTap(control)) {
            Toast.makeText(this, "Android no aceptó el toque. Revisá Accesibilidad.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun moveControl(controlId: String, deltaX: Int, deltaY: Int) {
        val profile = activeProfile ?: return
        val entry = entries[controlId] ?: return
        val bounds = windowManager.currentWindowMetrics.bounds
        val screenWidth = bounds.width().coerceAtLeast(1)
        val screenHeight = bounds.height().coerceAtLeast(1)

        entry.params.x = (entry.params.x + deltaX)
            .coerceIn(0, (screenWidth - entry.params.width).coerceAtLeast(0))
        entry.params.y = (entry.params.y + deltaY)
            .coerceIn(0, (screenHeight - entry.params.height).coerceAtLeast(0))

        try {
            windowManager.updateViewLayout(entry.view, entry.params)
            val movedControl = entry.control.copy(
                x = CoordinateMapper.toNormalizedX(entry.params.x, screenWidth, entry.control.width),
                y = CoordinateMapper.toNormalizedY(entry.params.y, screenHeight, entry.control.height)
            )
            entry.control = movedControl
            val updatedProfile = profile.copy(
                controls = profile.controls.map {
                    if (it.id == controlId) movedControl else it
                }
            )
            activeProfile = updatedProfile
            scheduleProfileSave(updatedProfile)
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "WARN", "No se pudo mover un control flotante.", exception)
            Log.w(TAG, "No se pudo mover el control flotante.", exception)
        }
    }

    private fun scheduleProfileSave(profile: MapperProfile) {
        pendingProfileSave = profile
        mainHandler.removeCallbacks(profileSaveRunnable)
        mainHandler.postDelayed(profileSaveRunnable, PROFILE_SAVE_DEBOUNCE_MS)
    }

    private fun persistPendingProfileSave() {
        val profile = pendingProfileSave ?: return
        pendingProfileSave = null
        try {
            ProfileStore.saveProfile(this, profile)
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo guardar la posición de los controles.", exception)
            Log.e(TAG, "No se pudo guardar la posición de los controles.", exception)
        }
    }

    private fun flushPendingProfileSave() {
        mainHandler.removeCallbacks(profileSaveRunnable)
        persistPendingProfileSave()
    }

    private fun removeAllOverlays() {
        statusOverlay?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (exception: Exception) {
                Log.w(TAG, "El estado flotante ya no estaba adjunto.", exception)
            }
        }
        statusOverlay = null
        entries.values.forEach { entry ->
            try {
                windowManager.removeView(entry.view)
            } catch (exception: Exception) {
                Log.w(TAG, "El control flotante ya no estaba adjunto.", exception)
            }
        }
        entries.clear()
    }

    private fun hideForGestureInternal() {
        hiddenForGesture = true
        removeAllOverlays()
    }

    private fun restoreAfterGestureInternal() {
        hiddenForGesture = false
        mainHandler.postDelayed(
            { if (activeService === this && startedByUser) refreshForCurrentPackage() },
            130L
        )
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (startedByUser && !hiddenForGesture) {
            refreshForCurrentPackage()
        }
    }

    override fun onDestroy() {
        flushPendingProfileSave()
        mainHandler.removeCallbacksAndMessages(null)
        AccessibilityTouchService.getInstance()?.stopMappingInput()
        startedByUser = false
        removeAllOverlays()
        activeProfile = null
        if (activeService === this) activeService = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "MapperOverlay"
        private const val CHANNEL_ID = "mapper_overlay"
        private const val NOTIFICATION_ID = 2401
        private const val NOTIFICATION_REQUEST_CODE = 2402
        private const val PROFILE_SAVE_DEBOUNCE_MS = 250L
        private const val ACTION_STOP = "com.example.mapper.action.STOP_OVERLAY"

        @Volatile
        private var activeService: OverlayService? = null

        fun isRunning(): Boolean = activeService?.startedByUser == true

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }

        fun onForegroundPackageChanged(packageName: String?) {
            activeService?.handleForegroundPackageChanged(packageName)
        }

        fun refreshIfRunning() {
            activeService?.refreshForCurrentPackage()
        }

        fun hideForGesture() {
            activeService?.hideForGestureInternal()
        }

        fun restoreAfterGesture() {
            activeService?.restoreAfterGestureInternal()
        }

        fun stopForAccessibility(context: Context) {
            activeService?.let {
                it.startedByUser = false
                it.stopSelf()
            } ?: context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
