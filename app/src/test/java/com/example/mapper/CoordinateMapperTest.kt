package com.example.mapper

import org.junit.Assert.assertEquals
import org.junit.Test

class CoordinateMapperTest {

    @Test
    fun normalizedRectangleUsesWholePreviewArea() {
        val control = MappingControl(
            x = 0.25f,
            y = 0.50f,
            width = 0.20f,
            height = 0.10f
        )

        val result = CoordinateMapper.toPreviewRect(control, 400f, 800f)

        assertEquals(100f, result.left, 0.001f)
        assertEquals(400f, result.top, 0.001f)
        assertEquals(180f, result.right, 0.001f)
        assertEquals(480f, result.bottom, 0.001f)
    }

    @Test
    fun normalizedPointConvertsToScreenPixelsAndBack() {
        val controlWidth = 0.16f
        val controlHeight = 0.12f
        val pixelX = CoordinateMapper.toScreenX(0.30f, 1080)
        val pixelY = CoordinateMapper.toScreenY(0.45f, 2400)

        val normalizedX = CoordinateMapper.toNormalizedX(pixelX, 1080, controlWidth)
        val normalizedY = CoordinateMapper.toNormalizedY(pixelY, 2400, controlHeight)

        assertEquals(0.30f, normalizedX, 0.001f)
        assertEquals(0.45f, normalizedY, 0.001f)
    }

    @Test
    fun coordinatesClampControlsInsideScreen() {
        assertEquals(0.80f, CoordinateMapper.toNormalizedX(1200, 1000, 0.20f), 0.001f)
        assertEquals(0.70f, CoordinateMapper.toNormalizedY(1200, 1000, 0.30f), 0.001f)
    }

    @Test
    fun previewHeightMatchesPortraitAndLandscapeScreenAspectRatios() {
        assertEquals(
            889,
            CoordinateMapper.previewHeightForScreen(
                previewWidth = 400,
                screenWidth = 1080,
                screenHeight = 2400
            )
        )
        assertEquals(
            360,
            CoordinateMapper.previewHeightForScreen(
                previewWidth = 800,
                screenWidth = 2400,
                screenHeight = 1080
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun previewHeightRejectsInvalidScreenDimensions() {
        CoordinateMapper.previewHeightForScreen(
            previewWidth = 400,
            screenWidth = 0,
            screenHeight = 2400
        )
    }
}
