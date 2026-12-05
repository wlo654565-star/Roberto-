package com.example.mapper

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class OverlayView(
    context: Context,
    mappings: List<KeyMapping>,
    onClose: () -> Unit,
    onTap: (Int) -> Unit,
    onDrag: (Int, Int) -> Unit
) : LinearLayout(context) {

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
        background = GradientDrawable().apply {
            setColor(Color.argb(232, 25, 29, 36))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.argb(170, 255, 255, 255))
        }

        val handle = TextView(context).apply {
            text = "Mapper  ⋮"
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(8), dp(10), dp(8))
            contentDescription = "Mover controles"
        }
        addView(handle, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        var lastX = 0f
        var lastY = 0f
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = (event.rawX - lastX).toInt()
                    val deltaY = (event.rawY - lastY).toInt()
                    lastX = event.rawX
                    lastY = event.rawY
                    onDrag(deltaX, deltaY)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }

        mappings.take(MAX_VISIBLE_MAPPINGS).forEachIndexed { index, mapping ->
            val button = Button(context).apply {
                text = KeyEvent.keyCodeToString(mapping.keyCode).removePrefix("KEYCODE_")
                textSize = 11f
                isAllCaps = false
                minWidth = dp(42)
                setPadding(dp(6), 0, dp(6), 0)
                setOnClickListener { onTap(index) }
                contentDescription = "Enviar toque para la tecla " + text
            }
            addView(
                button,
                LayoutParams(LayoutParams.WRAP_CONTENT, dp(42)).apply {
                    marginStart = dp(3)
                    marginEnd = dp(3)
                }
            )
        }

        if (mappings.isEmpty()) {
            val emptyLabel = TextView(context).apply {
                text = "Sin teclas"
                textSize = 11f
                setTextColor(Color.WHITE)
                setPadding(dp(4), 0, dp(4), 0)
            }
            addView(emptyLabel)
        }

        val closeButton = Button(context).apply {
            text = "×"
            textSize = 18f
            isAllCaps = false
            minWidth = dp(38)
            setPadding(0, 0, 0, 0)
            setOnClickListener { onClose() }
            contentDescription = "Cerrar controles flotantes"
        }
        addView(
            closeButton,
            LayoutParams(dp(40), dp(42)).apply {
                marginStart = dp(4)
            }
        )
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density + 0.5f).toInt()
    }

    companion object {
        private const val MAX_VISIBLE_MAPPINGS = 4
    }
}
