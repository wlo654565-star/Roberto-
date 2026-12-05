package com.example.mapper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: OverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var savedX = 0
    private var savedY = 0
    private var hasSavedPosition = false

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

        createNotificationChannel()
        startAsForegroundService()
        showOrRefreshOverlay()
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
            .setContentText("Controles flotantes activos")
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(
                        this,
                        android.R.drawable.ic_menu_close_clear_cancel
                    ),
                    "Detener",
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
                "Controles flotantes",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantiene visibles los controles flotantes mientras se usan."
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun showOrRefreshOverlay() {
        if (overlayView != null) {
            removeOverlay()
        }

        val mappings = ProfileStore.getActiveProfile(this)?.mappings.orEmpty()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (hasSavedPosition) savedX else dp(12)
            y = if (hasSavedPosition) savedY else dp(130)
        }

        val view = OverlayView(
            this,
            mappings,
            onClose = { stopSelf() },
            onTap = { index -> sendOverlayMapping(index) },
            onDrag = { deltaX, deltaY -> moveOverlay(deltaX, deltaY) }
        )

        try {
            windowManager.addView(view, params)
            overlayView = view
            layoutParams = params
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo mostrar la superposición.", exception)
            Toast.makeText(this, "Android no permitió mostrar los controles.", Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    private fun sendOverlayMapping(index: Int) {
        val mapping = ProfileStore.getActiveProfile(this)?.mappings?.getOrNull(index)
        if (mapping == null) {
            Toast.makeText(this, "Agregá y guardá una asignación primero.", Toast.LENGTH_SHORT).show()
            return
        }

        val service = AccessibilityTouchService.getInstance()
        if (service == null) {
            Toast.makeText(this, "Activá el servicio de Accesibilidad de Mapper.", Toast.LENGTH_LONG).show()
            return
        }

        if (!service.performMappedTap(mapping)) {
            Toast.makeText(this, "No se pudo enviar el toque.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun moveOverlay(deltaX: Int, deltaY: Int) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        params.x = (params.x + deltaX).coerceAtLeast(0)
        params.y = (params.y + deltaY).coerceAtLeast(0)
        savedX = params.x
        savedY = params.y
        hasSavedPosition = true
        try {
            windowManager.updateViewLayout(view, params)
        } catch (exception: Exception) {
            Log.w(TAG, "No se pudo mover la superposición.", exception)
        }
    }

    private fun removeOverlay() {
        val view = overlayView ?: return
        val params = layoutParams
        if (params != null) {
            savedX = params.x
            savedY = params.y
            hasSavedPosition = true
        }
        try {
            windowManager.removeView(view)
        } catch (exception: Exception) {
            Log.w(TAG, "La superposición ya no estaba agregada.", exception)
        } finally {
            overlayView = null
            layoutParams = null
        }
    }

    private fun restoreOverlay() {
        if (overlayView != null || !Settings.canDrawOverlays(this)) return
        mainHandler.postDelayed(
            { if (overlayView == null && activeService === this) showOrRefreshOverlay() },
            120L
        )
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density + 0.5f).toInt()
    }

    override fun onDestroy() {
        removeOverlay()
        if (activeService === this) {
            activeService = null
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "MapperOverlay"
        private const val CHANNEL_ID = "mapper_overlay"
        private const val NOTIFICATION_ID = 2401
        private const val NOTIFICATION_REQUEST_CODE = 2402
        private const val ACTION_STOP = "com.example.mapper.action.STOP_OVERLAY"

        @Volatile
        private var activeService: OverlayService? = null

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, OverlayService::class.java).setAction(ACTION_STOP)
            )
        }

        fun hideForGesture() {
            activeService?.removeOverlay()
        }

        fun restoreAfterGesture() {
            activeService?.restoreOverlay()
        }
    }
}
