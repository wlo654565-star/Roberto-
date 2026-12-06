package com.example.mapper

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MappingEditorActivity : Activity() {

    private lateinit var profile: MapperProfile
    private lateinit var canvas: MappingEditorView
    private lateinit var selectedControlText: TextView
    private lateinit var captureKeyButton: Button
    private lateinit var captureMouseButton: Button
    private lateinit var captureWheelButton: Button
    private lateinit var wheelCaptureStatusText: TextView
    private lateinit var mouseCaptureStatusText: TextView
    private lateinit var sensitivitySeekBar: SeekBar
    private lateinit var sensitivityValue: TextView
    private lateinit var saveStatusText: TextView
    private lateinit var profileSummaryText: TextView
    private var targetApplicationLabel: String = "Aplicación no disponible"

    private val saveHandler = Handler(Looper.getMainLooper())
    private var controls: List<MappingControl> = emptyList()
    private var selectedControlId: String? = null
    private var waitingForKey = false
    private var waitingForMouse = false
    private var waitingForWheel = false
    private var bindingSensitivity = false

    private val autoSaveRunnable = Runnable { persistProfile() }
    private val keyCaptureTimeout = Runnable {
        if (waitingForKey) {
            endKeyCapture()
            mouseCaptureStatusText.text = "No se recibió ninguna tecla física. Revisá la conexión OTG y que Android permita filtrar teclas."
            DiagnosticsLog.record(this, "WARN", "No se recibió una tecla física durante la captura.")
            showMessage("No se detectó una tecla. No se asignó nada; revisá el teclado OTG y Accesibilidad.")
        }
    }
    private val mouseCaptureTimeout = Runnable {
        if (waitingForMouse) {
            endMouseCapture()
            mouseCaptureStatusText.text = "No se detectó el botón: Android no entregó el evento a Mapper."
            DiagnosticsLog.record(this, "WARN", "No se recibió un botón del mouse durante la captura visible.")
            showMessage("No se pudo detectar el mouse. No se asignó nada; Android no entregó el clic a Mapper.")
        }
    }

    private val wheelCaptureTimeout = Runnable {
        if (waitingForWheel) {
            endWheelCapture()
            wheelCaptureStatusText.text =
                "No se recibió la rueda sobre el lienzo. Android no entregó el evento a esa vista."
            DiagnosticsLog.record(
                this,
                "WARN",
                "No se recibió un evento de rueda del mouse sobre el lienzo durante la captura."
            )
            showMessage(
                "No se detectó la rueda sobre el lienzo. No se asignó nada; Android no entregó el evento a Mapper."
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val profileId = intent.getStringExtra(EXTRA_PROFILE_ID)
        val resolvedProfile = ProfileStore.getProfiles(this).firstOrNull { it.id == profileId }
            ?: ProfileStore.getActiveProfile(this)
        if (resolvedProfile == null) {
            android.app.AlertDialog.Builder(this)
                .setTitle("No hay un perfil disponible")
                .setMessage("Volvé a Mapper, elegí una aplicación y creá o seleccioná un perfil antes de abrir el editor.")
                .setPositiveButton("Volver") { _, _ -> finish() }
                .setOnCancelListener { finish() }
                .show()
            return
        }
        profile = resolvedProfile

        controls = profile.controls.toList()
        setContentView(R.layout.activity_mapping_editor)

        findViewById<TextView>(R.id.editorProfileSubtitle).text = profile.name
        targetApplicationLabel = profile.targetPackage?.let { targetPackage ->
            InstalledApps.loadLaunchable(this)
                .firstOrNull { it.packageName == targetPackage }
                ?.label ?: targetPackage
        } ?: "Sin aplicación vinculada"

        canvas = findViewById(R.id.mappingCanvas)
        canvas.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) {
                updatePreviewAspectRatio()
            }
        }
        updatePreviewAspectRatio()
        profileSummaryText = findViewById(R.id.editorProfileSummary)
        selectedControlText = findViewById(R.id.selectedControlText)
        captureKeyButton = findViewById(R.id.assignKeyButton)
        captureMouseButton = findViewById(R.id.captureMouseButton)
        mouseCaptureStatusText = findViewById(R.id.mouseCaptureStatusText)
        captureWheelButton = findViewById(R.id.captureWheelButton)
        wheelCaptureStatusText = findViewById(R.id.wheelCaptureStatusText)
        sensitivitySeekBar = findViewById(R.id.joystickSensitivitySeekBar)
        sensitivityValue = findViewById(R.id.joystickSensitivityValue)
        saveStatusText = findViewById(R.id.editorSaveStatusText)

        canvas.onSelectionChanged = { control ->
            selectedControlId = control?.id
            renderSelectedControl(control)
        }
        canvas.onControlsChanged = { changed ->
            controls = changed.toList()
            renderSelectedControl(canvas.selectedControl())
            updateProfileSummary()
            scheduleAutoSave()
        }
        canvas.onPreviewTest = {
            showMessage(
                "Esta vista es una calibración. Para probar una entrada real, guardá automáticamente y abrí la aplicación del perfil."
            )
        }
        canvas.onMouseWheel = { directions ->
            if (!waitingForWheel) {
                false
            } else {
                InputDeviceStatus.markMouseEvent()
                endWheelCapture()
                val description = directions.joinToString(" + ") { it.displayName }
                wheelCaptureStatusText.text =
                    "Android entregó al lienzo: $description. Solo diagnóstico; no se asignó una acción."
                DiagnosticsLog.record(
                    this,
                    "INFO",
                    "Android entregó al lienzo de Mapper un evento de rueda: $description."
                )
                showMessage(
                    "Mapper recibió la rueda ($description) sobre el lienzo. No se asignó ninguna acción."
                )
                true
            }
        }

        canvas.setControls(controls)
        sensitivitySeekBar.progress = (profile.joystickSensitivity * 100f).toInt().coerceIn(10, 100)
        updateSensitivityLabel(sensitivitySeekBar.progress)
        updateProfileSummary()

        findViewById<Button>(R.id.addButtonControlButton).setOnClickListener {
            val index = controls.count { it.kind == ControlKind.BUTTON } + 1
            canvas.addControl(
                MappingControl(
                    label = "Botón $index",
                    kind = ControlKind.BUTTON,
                    x = 0.40f,
                    y = 0.40f,
                    width = 0.16f,
                    height = 0.12f
                )
            )
        }

        findViewById<Button>(R.id.addJoystickControlButton).setOnClickListener {
            if (controls.any { it.kind == ControlKind.JOYSTICK }) {
                showMessage("Este perfil ya tiene un joystick WASD.")
                return@setOnClickListener
            }
            if (controls.any { it.kind == ControlKind.BUTTON && ProfileRules.isJoystickKey(it.keyCode) }) {
                showMessage("Primero cambiá las teclas W, A, S o D de los botones existentes. Esas teclas quedarán reservadas para el joystick.")
                return@setOnClickListener
            }
            canvas.addControl(
                MappingControl(
                    label = "WASD",
                    kind = ControlKind.JOYSTICK,
                    x = 0.08f,
                    y = 0.62f,
                    width = 0.25f,
                    height = 0.25f
                )
            )
        }

        captureKeyButton.setOnClickListener { toggleKeyCapture() }
        captureMouseButton.setOnClickListener { toggleMouseCapture() }
        captureWheelButton.setOnClickListener { toggleWheelCapture() }

        findViewById<Button>(R.id.smallerControlButton).setOnClickListener {
            resizeSelected(0.90f)
        }
        findViewById<Button>(R.id.biggerControlButton).setOnClickListener {
            resizeSelected(1.10f)
        }
        findViewById<Button>(R.id.previewTestButton).setOnClickListener {
            canvas.requestPreviewTest()
        }
        findViewById<Button>(R.id.deleteControlButton).setOnClickListener {
            val removed = canvas.removeSelected()
            if (removed == null) {
                showMessage("Tocá primero el control que querés quitar.")
            } else {
                selectedControlId = null
                renderSelectedControl(null)
                showMessage("Control quitado. El cambio ya está guardándose.")
            }
        }
        findViewById<Button>(R.id.finishEditorButton).setOnClickListener {
            finishEditor()
        }

        sensitivitySeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!bindingSensitivity && fromUser) {
                    profile = profile.copy(joystickSensitivity = progress.coerceIn(10, 100) / 100f)
                    updateSensitivityLabel(progress)
                    updateProfileSummary()
                    scheduleAutoSave()
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        renderSelectedControl(controls.firstOrNull())
        saveStatusText.text = "Los cambios se guardan automáticamente en Mapper."
    }

    private fun updatePreviewAspectRatio() {
        canvas.post {
            try {
                val bounds = (getSystemService(WINDOW_SERVICE) as WindowManager)
                    .currentWindowMetrics
                    .bounds
                if (canvas.width <= 0 || bounds.width() <= 0 || bounds.height() <= 0) {
                    return@post
                }

                val previewHeight = CoordinateMapper.previewHeightForScreen(
                    previewWidth = canvas.width,
                    screenWidth = bounds.width(),
                    screenHeight = bounds.height()
                )
                if (canvas.layoutParams.height != previewHeight) {
                    canvas.layoutParams = canvas.layoutParams.apply {
                        height = previewHeight
                    }
                }
            } catch (exception: Exception) {
                DiagnosticsLog.record(
                    this,
                    "WARN",
                    "No se pudo ajustar la proporción de la vista previa.",
                    exception
                )
            }
        }
    }

    private fun toggleKeyCapture() {
        val selected = canvas.selectedControl()
        if (selected == null) {
            showMessage("Seleccioná un botón antes de asignar una tecla.")
            return
        }
        if (selected.kind == ControlKind.JOYSTICK) {
            showMessage("El joystick usa W, A, S y D. No necesita una tecla única.")
            return
        }
        if (waitingForKey) {
            endKeyCapture()
            mouseCaptureStatusText.text = "Captura de tecla cancelada."
            return
        }

        endMouseCapture()
        endWheelCapture()
        waitingForKey = true
        captureKeyButton.text = "Cancelar captura de tecla"
        mouseCaptureStatusText.text = "Esperando una tecla del teclado físico conectado a Mapper."
        saveHandler.removeCallbacks(keyCaptureTimeout)
        saveHandler.postDelayed(keyCaptureTimeout, CAPTURE_TIMEOUT_MS)
        findViewById<View>(R.id.mappingCanvas).clearFocus()
        hideKeyboard()
    }

    private fun toggleMouseCapture() {
        val selected = canvas.selectedControl()
        if (selected == null) {
            showMessage("Seleccioná un botón antes de capturar el mouse.")
            return
        }
        if (selected.kind == ControlKind.JOYSTICK) {
            showMessage("El botón del mouse se asigna a botones, no al joystick WASD.")
            return
        }
        if (waitingForMouse) {
            endMouseCapture()
            mouseCaptureStatusText.text = "Captura de mouse cancelada."
            return
        }

        endKeyCapture()
        endWheelCapture()
        waitingForMouse = true
        captureMouseButton.text = "Cancelar captura del mouse"
        mouseCaptureStatusText.text =
            "Esperando clic del mouse sobre Mapper. No se capturan clics globales de otras aplicaciones."
        saveHandler.removeCallbacks(mouseCaptureTimeout)
        saveHandler.postDelayed(mouseCaptureTimeout, CAPTURE_TIMEOUT_MS)
        if (InputDeviceStatus.connectedMouseNames().isEmpty()) {
            DiagnosticsLog.record(this, "WARN", "Captura de mouse iniciada sin un mouse físico detectado.")
        }
    }

    private fun toggleWheelCapture() {
        if (waitingForWheel) {
            endWheelCapture()
            wheelCaptureStatusText.text = "Detección de rueda cancelada."
            return
        }

        endKeyCapture()
        endMouseCapture()
        waitingForWheel = true
        captureWheelButton.text = "Cancelar detección de rueda"
        wheelCaptureStatusText.text =
            "Mové la rueda con el puntero sobre el lienzo. Solo se comprueba la entrega del evento; no se asigna."
        saveHandler.removeCallbacks(wheelCaptureTimeout)
        saveHandler.postDelayed(wheelCaptureTimeout, CAPTURE_TIMEOUT_MS)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!waitingForKey) return super.dispatchKeyEvent(event)
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) {
            return if (event.action == KeyEvent.ACTION_UP && waitingForKey) true
            else super.dispatchKeyEvent(event)
        }

        val device = event.device
        val isPhysicalKeyboard = device != null &&
            !device.isVirtual &&
            event.isFromSource(InputDevice.SOURCE_KEYBOARD)

        if (!isPhysicalKeyboard || event.keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            return super.dispatchKeyEvent(event)
        }

        InputDeviceStatus.markKeyboardEvent()
        val selected = canvas.selectedControl()
        if (selected == null) {
            endKeyCapture()
            showMessage("Seleccioná un botón antes de asignar una tecla.")
            return true
        }
        if (selected.kind != ControlKind.BUTTON) {
            showMessage("El joystick ya utiliza W, A, S y D.")
            return true
        }
        if (controls.any { it.kind == ControlKind.JOYSTICK } && ProfileRules.isJoystickKey(event.keyCode)) {
            endKeyCapture()
            mouseCaptureStatusText.text = "W, A, S y D quedan reservadas para el joystick."
            showMessage("No se puede asignar esa tecla a un botón mientras el joystick está activo.")
            return true
        }
        if (controls.any { it.id != selected.id && it.kind == ControlKind.BUTTON && it.keyCode == event.keyCode }) {
            endKeyCapture()
            showMessage("Esa tecla ya está asignada a otro botón.")
            return true
        }

        endKeyCapture()
        updateSelected(selected.copy(keyCode = event.keyCode))
        mouseCaptureStatusText.text = "Tecla asignada: " + displayKey(event.keyCode)
        showMessage("Asignada " + displayKey(event.keyCode) + ". Se guardó automáticamente.")
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (waitingForMouse && event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            InputDeviceStatus.markMouseEvent()
            if (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS) {
                val button = event.actionButton
                if (button != 0) {
                    assignCapturedMouseButton(button)
                    return true
                }
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (waitingForMouse &&
            event.isFromSource(InputDevice.SOURCE_MOUSE) &&
            event.actionMasked == MotionEvent.ACTION_DOWN
        ) {
            InputDeviceStatus.markMouseEvent()
            val button = firstButtonInMask(event.buttonState)
            if (button != 0) {
                assignCapturedMouseButton(button)
                return true
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun assignCapturedMouseButton(button: Int) {
        val selected = canvas.selectedControl()
        if (selected == null || selected.kind != ControlKind.BUTTON) {
            endMouseCapture()
            showMessage("Seleccioná un botón del editor para asignarle el mouse.")
            return
        }

        endMouseCapture()
        updateSelected(selected.copy(mouseButton = button))
        val description = displayMouseButton(button)
        mouseCaptureStatusText.text = "Mouse detectado y asignado: $description."
        showMessage("Asignado $description. Se guardó automáticamente.")
    }

    private fun firstButtonInMask(buttonState: Int): Int {
        val knownButtons = listOf(
            MotionEvent.BUTTON_PRIMARY,
            MotionEvent.BUTTON_SECONDARY,
            MotionEvent.BUTTON_TERTIARY,
            MotionEvent.BUTTON_BACK,
            MotionEvent.BUTTON_FORWARD,
            MotionEvent.BUTTON_STYLUS_PRIMARY,
            MotionEvent.BUTTON_STYLUS_SECONDARY
        )
        val known = knownButtons.firstOrNull { (buttonState and it) == it }
        if (known != null) return known
        val unknownMask = buttonState and knownButtons.fold(0) { mask, value -> mask or value }.inv()
        return if (unknownMask > 0) unknownMask and -unknownMask else 0
    }

    private fun displayMouseButton(button: Int): String {
        return when (button) {
            MotionEvent.BUTTON_PRIMARY -> "clic izquierdo"
            MotionEvent.BUTTON_SECONDARY -> "clic derecho"
            MotionEvent.BUTTON_TERTIARY -> "clic central"
            MotionEvent.BUTTON_BACK -> "botón lateral atrás"
            MotionEvent.BUTTON_FORWARD -> "botón lateral adelante"
            MotionEvent.BUTTON_STYLUS_PRIMARY -> "botón auxiliar del lápiz"
            MotionEvent.BUTTON_STYLUS_SECONDARY -> "segundo botón auxiliar del lápiz"
            else -> "otro botón compatible (código $button)"
        }
    }

    private fun endKeyCapture() {
        waitingForKey = false
        saveHandler.removeCallbacks(keyCaptureTimeout)
        if (::captureKeyButton.isInitialized) captureKeyButton.text = "Asignar tecla"
    }

    private fun endMouseCapture() {
        waitingForMouse = false
        saveHandler.removeCallbacks(mouseCaptureTimeout)
        if (::captureMouseButton.isInitialized) {
            captureMouseButton.text = "Capturar botón del mouse"
        }
    }

    private fun endWheelCapture() {
        waitingForWheel = false
        saveHandler.removeCallbacks(wheelCaptureTimeout)
        if (::captureWheelButton.isInitialized) {
            captureWheelButton.text = "Detectar rueda del mouse"
        }
    }

    private fun updateSelected(updated: MappingControl) {
        canvas.updateSelected(updated)
        selectedControlId = updated.id
        renderSelectedControl(updated)
        scheduleAutoSave()
    }

    private fun renderSelectedControl(control: MappingControl?) {
        if (!::selectedControlText.isInitialized) return
        if (control == null) {
            selectedControlText.text = "Seleccioná un control en la vista para ver sus asignaciones."
            captureKeyButton.isEnabled = false
            captureMouseButton.isEnabled = false
            return
        }

        captureKeyButton.isEnabled = control.kind == ControlKind.BUTTON
        captureMouseButton.isEnabled = control.kind == ControlKind.BUTTON
        val keyLabel = if (control.keyCode == 0) "Sin tecla" else displayKey(control.keyCode)
        val mouseLabel = if (control.mouseButton == 0) "Sin mouse" else displayMouseButton(control.mouseButton)
        val kindLabel = if (control.kind == ControlKind.JOYSTICK) "Joystick WASD" else "Botón"
        selectedControlText.text = "$kindLabel: ${control.label}\nTecla: $keyLabel · Mouse: $mouseLabel\nX: ${(control.x * 100).toInt()}% · Y: ${(control.y * 100).toInt()}%"
    }

    private fun resizeSelected(factor: Float) {
        val selected = canvas.selectedControl()
        if (selected == null) {
            showMessage("Seleccioná un control primero.")
            return
        }
        val newWidth = (selected.width * factor).coerceIn(0.04f, 0.80f)
        val newHeight = (selected.height * factor).coerceIn(0.04f, 0.80f)
        val resized = selected.copy(
            width = newWidth,
            height = newHeight,
            x = selected.x.coerceIn(0f, 1f - newWidth),
            y = selected.y.coerceIn(0f, 1f - newHeight)
        )
        updateSelected(resized)
    }

    private fun scheduleAutoSave() {
        profile = profile.copy(
            controls = controls,
            joystickSensitivity = (sensitivitySeekBar.progress.coerceIn(10, 100) / 100f)
        )
        saveStatusText.text = "Guardando cambios…"
        saveHandler.removeCallbacks(autoSaveRunnable)
        saveHandler.postDelayed(autoSaveRunnable, AUTO_SAVE_DELAY_MS)
    }

    private fun persistProfile(): Boolean {
        profile = profile.copy(
            controls = controls,
            joystickSensitivity = (sensitivitySeekBar.progress.coerceIn(10, 100) / 100f)
        )
        return try {
            ProfileStore.saveProfile(this, profile)
            saveStatusText.text = "Guardado automáticamente en este teléfono."
            OverlayService.refreshIfRunning()
            true
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo guardar automáticamente el perfil.", exception)
            saveStatusText.text = exception.message ?: "No se pudo guardar. Revisá el diagnóstico."
            false
        }
    }

    private fun finishEditor() {
        cancelCaptureModes()
        saveHandler.removeCallbacks(autoSaveRunnable)
        if (persistProfile()) finish()
        else showMessage("No se pudo guardar el perfil. Corregí las asignaciones indicadas antes de salir.")
    }

    private fun cancelCaptureModes() {
        endKeyCapture()
        endMouseCapture()
        endWheelCapture()
    }

    override fun onStop() {
        cancelCaptureModes()
        if (::sensitivitySeekBar.isInitialized && ::canvas.isInitialized) {
            saveHandler.removeCallbacks(autoSaveRunnable)
            persistProfile()
        }
        super.onStop()
    }

    override fun onDestroy() {
        saveHandler.removeCallbacks(autoSaveRunnable)
        super.onDestroy()
    }

    private fun updateProfileSummary() {
        if (!::profileSummaryText.isInitialized) return
        val buttonCount = controls.count { it.kind == ControlKind.BUTTON }
        val joystickCount = controls.count { it.kind == ControlKind.JOYSTICK }
        val sensitivity = (profile.joystickSensitivity * 100f).toInt()
        val packageName = profile.targetPackage ?: "Sin paquete vinculado"
        profileSummaryText.text =
            "Aplicación: $targetApplicationLabel\n" +
                "Paquete: $packageName\n" +
                "Controles: ${controls.size} · Botones: $buttonCount · Joystick: $joystickCount · WASD: $sensitivity%"
    }

    private fun updateSensitivityLabel(progress: Int) {
        sensitivityValue.text = progress.coerceIn(10, 100).toString() + "%"
    }

    private fun displayKey(keyCode: Int): String {
        return KeyEvent.keyCodeToString(keyCode)
            .removePrefix("KEYCODE_")
            .replace('_', ' ')
    }

    private fun hideKeyboard() {
        val manager = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        manager.hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        const val EXTRA_PROFILE_ID = "com.example.mapper.extra.PROFILE_ID"
        private const val AUTO_SAVE_DELAY_MS = 220L
        private const val CAPTURE_TIMEOUT_MS = 10_000L
    }
}
