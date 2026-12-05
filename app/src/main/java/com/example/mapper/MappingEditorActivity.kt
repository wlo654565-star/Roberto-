package com.example.mapper

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import android.text.Editable
import android.text.TextWatcher
import android.graphics.Color
import android.view.Gravity
import android.widget.ScrollView

class MappingEditorActivity : Activity() {

    private lateinit var profile: MapperProfile
    private lateinit var canvas: MappingEditorView
    private lateinit var selectedInfo: TextView
    private lateinit var labelInput: EditText
    private lateinit var keyCodeInput: EditText
    private lateinit var xInput: EditText
    private lateinit var yInput: EditText
    private lateinit var widthInput: EditText
    private lateinit var heightInput: EditText
    private lateinit var mouseSpinner: Spinner
    private lateinit var sensitivitySeekBar: SeekBar
    private lateinit var captureKeyButton: Button

    private var selectedControlId: String? = null
    private var bindingFields = false
    private var waitingForKey = false
    private var controls: List<MappingControl> = emptyList()

    private val mouseButtons = listOf(
        "Sin asignar",
        "Clic izquierdo",
        "Clic derecho",
        "Clic central"
    )
    private val mouseButtonValues = listOf(
        0,
        android.view.MotionEvent.BUTTON_PRIMARY,
        android.view.MotionEvent.BUTTON_SECONDARY,
        android.view.MotionEvent.BUTTON_TERTIARY
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME)
        profile = ProfileStore.getProfiles(this).firstOrNull { it.name == profileName }
            ?: ProfileStore.getActiveProfile(this)
            ?: run {
                finish()
                return
            }
        controls = profile.controls.toList()
        buildScreen()
        canvas.setControls(controls, selectedControlId)
    }

    private fun buildScreen() {
        val scrollView = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
            setBackgroundColor(Color.rgb(15, 21, 32))
        }
        scrollView.addView(root)
        setContentView(scrollView)

        root.addView(textView("Editor visual", 24f, Color.WHITE, true))
        root.addView(textView(
            "Agregá controles, tocá uno y movelo con el dedo. Las posiciones se guardan en proporciones de pantalla.",
            14f,
            Color.LTGRAY
        ).apply { setPadding(0, dp(6), 0, dp(14)) })

        canvas = MappingEditorView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(270)
            )
            onSelectionChanged = { control -> bindSelectedControl(control) }
            onControlsChanged = { changed ->
                controls = changed
                val selected = controls.firstOrNull { it.id == selectedControlId }
                selectedInfo.text = selected?.let { coordinateSummary(it) } ?: "Ningún control seleccionado"
            }
            onPreviewTest = { control -> testControl(control) }
        }
        root.addView(canvas)

        val addRow = horizontalRow()
        addRow.addView(actionButton("＋ Botón") {
            val button = MappingControl(
                label = "Botón",
                kind = ControlKind.BUTTON,
                x = 0.40f,
                y = 0.40f,
                width = 0.16f,
                height = 0.12f
            )
            addControl(button)
        }, weightedParams())
        addRow.addView(actionButton("＋ Joystick") {
            val joystick = MappingControl(
                label = "WASD",
                kind = ControlKind.JOYSTICK,
                x = 0.08f,
                y = 0.62f,
                width = 0.25f,
                height = 0.25f
            )
            addControl(joystick)
        }, weightedParams())
        root.addView(addRow)

        selectedInfo = textView("Seleccioná un control para editarlo", 13f, Color.rgb(145, 205, 255), true)
        selectedInfo.setPadding(0, dp(12), 0, dp(10))
        root.addView(selectedInfo)

        root.addView(textView("Propiedades del control", 17f, Color.WHITE, true))
        labelInput = editField("Nombre visible", android.text.InputType.TYPE_CLASS_TEXT)
        keyCodeInput = editField("Código de tecla (ejemplo: A = 29)", android.text.InputType.TYPE_CLASS_NUMBER)
        xInput = editField("X: posición izquierda en %", android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL)
        yInput = editField("Y: posición superior en %", android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL)
        widthInput = editField("Ancho en %", android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL)
        heightInput = editField("Alto en %", android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL)

        root.addView(labelInput)
        root.addView(keyCodeInput)
        val captureRow = horizontalRow()
        captureKeyButton = actionButton("Capturar tecla física") {
            waitingForKey = true
            captureKeyButton.text = "Presioná una tecla…"
            showMessage("Presioná la tecla del teclado OTG que querés asignar.")
        }
        captureRow.addView(captureKeyButton, weightedParams())
        captureRow.addView(actionButton("Probar") {
            canvas.requestPreviewTest()
        }, weightedParams())
        root.addView(captureRow)

        root.addView(textView("Botón del mouse", 14f, Color.WHITE, true))
        mouseSpinner = Spinner(this)
        mouseSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            mouseButtons
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        root.addView(mouseSpinner)

        root.addView(textView("Tamaño y posición", 14f, Color.WHITE, true).apply {
            setPadding(0, dp(10), 0, dp(4))
        })
        root.addView(xInput)
        root.addView(yInput)
        root.addView(widthInput)
        root.addView(heightInput)

        root.addView(textView("Sensibilidad del joystick WASD", 14f, Color.WHITE, true).apply {
            setPadding(0, dp(12), 0, dp(4))
        })
        sensitivitySeekBar = SeekBar(this).apply {
            max = 100
            progress = (profile.joystickSensitivity * 100f).toInt()
            min = 10
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) {
                        profile = profile.copy(joystickSensitivity = progress.coerceIn(10, 100) / 100f)
                    }
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        root.addView(sensitivitySeekBar)

        val bottomRow = horizontalRow()
        bottomRow.addView(actionButton("Eliminar control") {
            val removed = canvas.removeSelected()
            if (removed == null) showMessage("Seleccioná un control primero.")
            else {
                controls = canvasControls()
                selectedControlId = null
                bindSelectedControl(null)
                showMessage("Control eliminado.")
            }
        }, weightedParams())
        bottomRow.addView(actionButton("Guardar") { saveAndFinish() }, weightedParams())
        root.addView(bottomRow)

        listOf(labelInput, keyCodeInput, xInput, yInput, widthInput, heightInput).forEach { input ->
            input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (!bindingFields) applyProperties()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }

        mouseSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: android.view.View?,
                position: Int,
                id: Long
            ) {
                if (!bindingFields) applyProperties()
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        bindSelectedControl(controls.firstOrNull())
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (waitingForKey && event.action == KeyEvent.ACTION_DOWN && event.keyCode != KeyEvent.KEYCODE_UNKNOWN) {
            waitingForKey = false
            bindingFields = true
            keyCodeInput.setText(event.keyCode.toString())
            captureKeyButton.text = "Capturar tecla física"
            bindingFields = false
            applyProperties()
            showMessage("Tecla asignada: " + KeyEvent.keyCodeToString(event.keyCode))
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun addControl(control: MappingControl) {
        canvas.addControl(control)
        controls = canvasControls()
        selectedControlId = control.id
        bindSelectedControl(control)
    }

    private fun bindSelectedControl(control: MappingControl?) {
        selectedControlId = control?.id
        bindingFields = true
        val selected = control
        labelInput.setText(selected?.label.orEmpty())
        keyCodeInput.setText(if (selected == null || selected.keyCode == 0) "" else selected.keyCode.toString())
        xInput.setText(selected?.let { percentText(it.x) }.orEmpty())
        yInput.setText(selected?.let { percentText(it.y) }.orEmpty())
        widthInput.setText(selected?.let { percentText(it.width) }.orEmpty())
        heightInput.setText(selected?.let { percentText(it.height) }.orEmpty())
        val buttonIndex = selected?.let { mouseButtonValues.indexOf(it.mouseButton) } ?: 0
        mouseSpinner.setSelection(buttonIndex.coerceAtLeast(0))
        selectedInfo.text = selected?.let { coordinateSummary(it) } ?: "Ningún control seleccionado"
        bindingFields = false
    }

    private fun applyProperties() {
        val selected = canvas.selectedControl() ?: return
        val label = labelInput.text.toString().trim().ifBlank {
            if (selected.kind == ControlKind.JOYSTICK) "WASD" else "Botón"
        }
        val keyCode = keyCodeInput.text.toString().toIntOrNull()?.coerceAtLeast(0) ?: 0
        val x = parsePercent(xInput.text.toString()) ?: selected.x
        val y = parsePercent(yInput.text.toString()) ?: selected.y
        val width = (parsePercent(widthInput.text.toString()) ?: selected.width)
            .coerceIn(0.04f, 1f)
        val height = (parsePercent(heightInput.text.toString()) ?: selected.height)
            .coerceIn(0.04f, 1f)
        val mouseIndex = mouseSpinner.selectedItemPosition.coerceIn(mouseButtonValues.indices)
        val updated = selected.copy(
            label = label,
            keyCode = keyCode,
            mouseButton = mouseButtonValues[mouseIndex],
            width = width,
            height = height,
            x = x.coerceIn(0f, 1f - width),
            y = y.coerceIn(0f, 1f - height)
        )
        canvas.updateSelected(updated)
        controls = canvasControls()
        selectedInfo.text = coordinateSummary(updated)
    }

    private fun testControl(control: MappingControl) {
        if (control.kind == ControlKind.JOYSTICK) {
            showMessage("Joystick listo. Probalo en la aplicación elegida manteniendo WASD.")
            return
        }
        val service = AccessibilityTouchService.getInstance()
        if (service == null) {
            DiagnosticsLog.record(this, "WARN", "Prueba de control solicitada sin Accesibilidad activa.")
            showMessage("Activá Mapper en Accesibilidad para probar un toque real.")
            return
        }
        val sent = service.performMappedTap(control)
        if (!sent) DiagnosticsLog.record(this, "WARN", "Android no aceptó el toque de prueba.")
        showMessage(if (sent) "Toque de prueba enviado a la posición configurada." else "Android no aceptó el toque de prueba.")
    }

    private fun saveAndFinish() {
        applyProperties()
        profile = profile.copy(
            controls = canvasControls(),
            joystickSensitivity = (sensitivitySeekBar.progress.coerceIn(10, 100) / 100f)
        )
        try {
            ProfileStore.saveProfile(this, profile)
            OverlayService.refreshIfRunning()
            setResult(RESULT_OK)
            finish()
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo guardar el perfil desde el editor.", exception)
            showMessage(exception.message ?: "No se pudo guardar el perfil.")
        }
    }

    private fun canvasControls(): List<MappingControl> {
        return controlsFromCanvas()
    }

    private fun controlsFromCanvas(): List<MappingControl> {
        return controls.toList()
    }

    private fun editField(hintText: String, inputTypeValue: Int): EditText {
        return EditText(this).apply {
            hint = hintText
            inputType = inputTypeValue
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = getDrawable(android.R.drawable.edit_text)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply { bottomMargin = dp(4) }
        }
    }

    private fun textView(value: String, size: Float, color: Int, bold: Boolean = false): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
    }

    private fun actionButton(label: String, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }
    }

    private fun horizontalRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(6)
            }
        }
    }

    private fun weightedParams() = LinearLayout.LayoutParams(
        0,
        dp(48),
        1f
    ).apply {
        marginStart = dp(3)
        marginEnd = dp(3)
    }

    private fun parsePercent(value: String): Float? {
        return value.trim().replace(',', '.').toFloatOrNull()
            ?.takeIf { it.isFinite() && it in 0f..100f }
            ?.div(100f)
    }

    private fun percentText(value: Float): String = (value * 100f).toInt().toString()

    private fun coordinateSummary(control: MappingControl): String {
        return control.label + " · X " + percentText(control.x) +
            "% · Y " + percentText(control.y) + "%"
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        const val EXTRA_PROFILE_NAME = "com.example.mapper.extra.PROFILE_NAME"
    }
}
