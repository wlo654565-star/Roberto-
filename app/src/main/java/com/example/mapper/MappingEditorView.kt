package com.example.mapper

import android.content.Context
import android.util.AttributeSet
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

class MappingEditorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(18, 24, 35)
    }
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(27, 36, 51)
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(30, 220, 235, 255)
        strokeWidth = dp(1).toFloat()
    }
    private val controlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 47, 112, 196)
        style = Paint.Style.FILL
    }
    private val selectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(114, 202, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(2).toFloat()
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(12).toFloat()
        textAlign = Paint.Align.CENTER
    }
    private val joystickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(55, 110, 185, 250)
        style = Paint.Style.FILL
    }
    private val joystickStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 140, 205, 255)
        style = Paint.Style.STROKE
        strokeWidth = dp(2).toFloat()
    }

    private var controls: List<MappingControl> = emptyList()
    private var selectedId: String? = null
    private var dragging = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    var onSelectionChanged: ((MappingControl?) -> Unit)? = null
    var onControlsChanged: ((List<MappingControl>) -> Unit)? = null
    var onPreviewTest: ((MappingControl) -> Unit)? = null
    var onMouseWheel: ((List<MouseWheelDirection>) -> Boolean)? = null

    init {
        contentDescription = "Editor visual de controles. Tocá un botón para seleccionarlo y arrastralo para moverlo."
        setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    }

    fun setControls(items: List<MappingControl>, selectedControlId: String? = selectedId) {
        controls = items.toList()
        selectedId = selectedControlId
        invalidate()
    }

    fun addControl(control: MappingControl) {
        controls = controls + control
        selectedId = control.id
        onSelectionChanged?.invoke(control)
        onControlsChanged?.invoke(controls)
        invalidate()
    }

    fun removeSelected(): MappingControl? {
        val removed = controls.firstOrNull { it.id == selectedId } ?: return null
        controls = controls.filterNot { it.id == selectedId }
        selectedId = null
        onSelectionChanged?.invoke(null)
        onControlsChanged?.invoke(controls)
        invalidate()
        return removed
    }

    fun updateSelected(updated: MappingControl) {
        controls = controls.map { if (it.id == updated.id) updated else it }
        selectedId = updated.id
        onControlsChanged?.invoke(controls)
        invalidate()
    }

    fun selectedControl(): MappingControl? = controls.firstOrNull { it.id == selectedId }

    fun requestPreviewTest() {
        selectedControl()?.let { control ->
            onPreviewTest?.invoke(control)
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRoundRect(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            dp(18).toFloat(),
            dp(18).toFloat(),
            backgroundPaint
        )

        val screen = contentRect()
        canvas.drawRoundRect(screen, dp(14).toFloat(), dp(14).toFloat(), panelPaint)

        val columns = 8
        val rows = 5
        for (column in 1 until columns) {
            val x = screen.left + screen.width() * column / columns
            canvas.drawLine(x, screen.top, x, screen.bottom, gridPaint)
        }
        for (row in 1 until rows) {
            val y = screen.top + screen.height() * row / rows
            canvas.drawLine(screen.left, y, screen.right, y, gridPaint)
        }

        canvas.drawText(
            "ÁREA DE PANTALLA",
            screen.centerX(),
            screen.top + dp(18),
            textPaint.apply { color = Color.argb(150, 220, 235, 255); textSize = dp(9).toFloat() }
        )
        textPaint.color = Color.WHITE
        textPaint.textSize = dp(12).toFloat()

        controls.forEach { control ->
            val rect = controlRect(control, screen)
            if (control.kind == ControlKind.JOYSTICK) {
                canvas.drawOval(rect, joystickPaint)
                canvas.drawOval(rect, joystickStrokePaint)
                canvas.drawCircle(rect.centerX(), rect.centerY(), min(rect.width(), rect.height()) * 0.18f, controlPaint)
                canvas.drawText(
                    control.label.ifBlank { "WASD" },
                    rect.centerX(),
                    rect.bottom + dp(14),
                    textPaint
                )
            } else {
                canvas.drawRoundRect(rect, dp(12).toFloat(), dp(12).toFloat(), controlPaint)
                canvas.drawText(
                    control.label.take(12),
                    rect.centerX(),
                    rect.centerY() + dp(4),
                    textPaint
                )
            }

            if (control.id == selectedId) {
                val border = RectF(rect).apply { inset(-dp(3).toFloat(), -dp(3).toFloat()) }
                canvas.drawRoundRect(border, dp(14).toFloat(), dp(14).toFloat(), selectedPaint)
            }
        }

        textPaint.color = Color.argb(180, 220, 235, 255)
        textPaint.textSize = dp(10).toFloat()
        canvas.drawText(
            "Agregá un control y arrastralo con el dedo",
            screen.centerX(),
            screen.bottom - dp(10),
            textPaint
        )
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_MOUSE) &&
            event.actionMasked == MotionEvent.ACTION_SCROLL
        ) {
            val directions = MouseWheelInput.directions(
                verticalScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL),
                horizontalScroll = event.getAxisValue(MotionEvent.AXIS_HSCROLL)
            )
            if (directions.isNotEmpty() && onMouseWheel?.invoke(directions) == true) {
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                val hit = controls.asReversed().firstOrNull { control ->
                    controlRect(control, contentRect()).contains(event.x, event.y)
                }
                selectedId = hit?.id
                dragging = hit != null
                onSelectionChanged?.invoke(hit)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging) return true
                val selected = selectedControl() ?: return true
                val deltaX = (event.x - lastTouchX) / max(1f, width.toFloat())
                val deltaY = (event.y - lastTouchY) / max(1f, height.toFloat())
                lastTouchX = event.x
                lastTouchY = event.y

                val updated = selected.copy(
                    x = (selected.x + deltaX).coerceIn(0f, 1f - selected.width),
                    y = (selected.y + deltaY).coerceIn(0f, 1f - selected.height)
                )
                controls = controls.map { if (it.id == updated.id) updated else it }
                onControlsChanged?.invoke(controls)
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun controlRect(control: MappingControl, bounds: RectF): RectF {
        val mapped = CoordinateMapper.toPreviewRect(control, bounds.width(), bounds.height())
        return RectF(
            bounds.left + mapped.left,
            bounds.top + mapped.top,
            bounds.left + mapped.right,
            bounds.top + mapped.bottom
        )
    }

    private fun contentRect(): RectF {
        return RectF(0f, 0f, width.toFloat(), height.toFloat())
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
