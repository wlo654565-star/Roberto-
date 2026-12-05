package com.example.mapper

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.TextView
import kotlin.math.abs

class OverlayView(
    context: Context,
    val control: MappingControl,
    private val onActivate: () -> Unit,
    private val onMove: (Int, Int) -> Unit
) : TextView(context) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var downMouseButtons = 0
    private var dragging = false
    private var touchIsMouse = false
    private var mouseDragButton = 0
    private var mouseDragging = false
    private var mouseDownX = 0f
    private var mouseDownY = 0f
    private var lastMouseActivationAt = 0L

    init {
        text = if (control.kind == ControlKind.JOYSTICK) {
            control.label.ifBlank { "WASD" }
        } else {
            control.label
        }
        textSize = if (control.kind == ControlKind.JOYSTICK) 12f else 14f
        setTextColor(Color.WHITE)
        gravity = android.view.Gravity.CENTER
        isClickable = true
        isFocusable = false
        setPadding(dp(4), dp(4), dp(4), dp(4))
        background = GradientDrawable().apply {
            shape = if (control.kind == ControlKind.JOYSTICK) {
                GradientDrawable.OVAL
            } else {
                GradientDrawable.RECTANGLE
            }
            setColor(
                if (control.kind == ControlKind.JOYSTICK) {
                    Color.argb(145, 30, 91, 153)
                } else {
                    Color.argb(218, 37, 86, 145)
                }
            )
            cornerRadius = dp(12).toFloat()
            setStroke(dp(2), Color.argb(235, 132, 201, 255))
        }
        contentDescription = if (control.kind == ControlKind.JOYSTICK) {
            "Joystick WASD. Arrastrá para cambiarlo de posición."
        } else {
            control.label + ". Arrastrá para mover o tocá para probar."
        }

        setOnTouchListener { _, event -> handleTouch(event) }
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        touchIsMouse = isMouseEvent(event)
        if (touchIsMouse) {
            MouseInputMonitor.markEvent()
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                downMouseButtons = event.buttonState
                dragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val deltaFromDownX = event.rawX - downRawX
                val deltaFromDownY = event.rawY - downRawY
                if (!dragging &&
                    (abs(deltaFromDownX) > touchSlop || abs(deltaFromDownY) > touchSlop)
                ) {
                    dragging = true
                }
                if (dragging) {
                    val deltaX = (event.rawX - lastRawX).toInt()
                    val deltaY = (event.rawY - lastRawY).toInt()
                    if (deltaX != 0 || deltaY != 0) onMove(deltaX, deltaY)
                }
                lastRawX = event.rawX
                lastRawY = event.rawY
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (!dragging) {
                    if (!touchIsMouse) {
                        if (control.kind == ControlKind.BUTTON) onActivate()
                    } else if (control.mouseButton != 0 &&
                        (downMouseButtons and control.mouseButton) == control.mouseButton
                    ) {
                        activateForMouse()
                    }
                }
                dragging = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                return true
        }
        }
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (isMouseEvent(event)) MouseInputMonitor.markEvent()

        when (event.actionMasked) {
            MotionEvent.ACTION_BUTTON_PRESS -> {
                val button = event.actionButton
                if (control.kind == ControlKind.BUTTON &&
                    control.mouseButton == button &&
                    button != MotionEvent.BUTTON_PRIMARY &&
                    button != MotionEvent.BUTTON_SECONDARY &&
                    button != MotionEvent.BUTTON_TERTIARY
                ) {
                    activateForMouse()
                    return true
                }
                if (button == MotionEvent.BUTTON_PRIMARY ||
                    button == MotionEvent.BUTTON_SECONDARY ||
                    button == MotionEvent.BUTTON_TERTIARY
                ) {
                    mouseDragButton = button
                    mouseDragging = false
                    mouseDownX = event.rawX
                    mouseDownY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    return true
                }
            }

            MotionEvent.ACTION_HOVER_MOVE -> {
                if (mouseDragButton != 0 &&
                    (event.buttonState and mouseDragButton) == mouseDragButton
                ) {
                    val distanceX = event.rawX - mouseDownX
                    val distanceY = event.rawY - mouseDownY
                    if (!mouseDragging &&
                        (abs(distanceX) > touchSlop || abs(distanceY) > touchSlop)
                    ) {
                        mouseDragging = true
                    }
                    if (mouseDragging) {
                        val dx = (event.rawX - lastRawX).toInt()
                        val dy = (event.rawY - lastRawY).toInt()
                        if (dx != 0 || dy != 0) onMove(dx, dy)
                    }
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    return true
                }
            }

            MotionEvent.ACTION_BUTTON_RELEASE -> {
                if (event.actionButton == mouseDragButton) {
                    if (!mouseDragging &&
                        control.kind == ControlKind.BUTTON &&
                        control.mouseButton == mouseDragButton
                    ) {
                        activateForMouse()
                    }
                    mouseDragButton = 0
                    mouseDragging = false
                    return true
                }
            }
        }
        return super.onGenericMotionEvent(event)
    }

    private fun activateForMouse() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastMouseActivationAt < 90L) return
        lastMouseActivationAt = now
        onActivate()
    }

    private fun isMouseEvent(event: MotionEvent): Boolean {
        return (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
