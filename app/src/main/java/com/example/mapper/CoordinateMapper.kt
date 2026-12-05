package com.example.mapper

import kotlin.math.roundToInt

data class PixelRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

object CoordinateMapper {

    fun toPreviewRect(control: MappingControl, previewWidth: Float, previewHeight: Float): PixelRect {
        require(previewWidth > 0f && previewHeight > 0f)
        return PixelRect(
            left = control.x * previewWidth,
            top = control.y * previewHeight,
            right = (control.x + control.width) * previewWidth,
            bottom = (control.y + control.height) * previewHeight
        )
    }

    fun previewHeightForScreen(
        previewWidth: Int,
        screenWidth: Int,
        screenHeight: Int
    ): Int {
        require(previewWidth > 0 && screenWidth > 0 && screenHeight > 0)
        return (previewWidth.toFloat() * screenHeight / screenWidth)
            .roundToInt()
            .coerceAtLeast(1)
    }

    fun toScreenX(normalizedX: Float, screenWidth: Int): Int {
        require(screenWidth > 0)
        return (normalized(normalizedX) * screenWidth).toInt()
    }

    fun toScreenY(normalizedY: Float, screenHeight: Int): Int {
        require(screenHeight > 0)
        return (normalized(normalizedY) * screenHeight).toInt()
    }

    fun toNormalizedX(pixelX: Int, screenWidth: Int, controlWidth: Float): Float {
        require(screenWidth > 0 && controlWidth in 0f..1f)
        return (pixelX.toFloat() / screenWidth).coerceIn(0f, 1f - controlWidth)
    }

    fun toNormalizedY(pixelY: Int, screenHeight: Int, controlHeight: Float): Float {
        require(screenHeight > 0 && controlHeight in 0f..1f)
        return (pixelY.toFloat() / screenHeight).coerceIn(0f, 1f - controlHeight)
    }

    fun centerX(control: MappingControl, screenWidth: Int): Float {
        require(screenWidth > 0)
        return (control.x + control.width / 2f) * screenWidth
    }

    fun centerY(control: MappingControl, screenHeight: Int): Float {
        require(screenHeight > 0)
        return (control.y + control.height / 2f) * screenHeight
    }

    private fun normalized(value: Float): Float {
        require(value.isFinite())
        return value.coerceIn(0f, 1f)
    }
}
