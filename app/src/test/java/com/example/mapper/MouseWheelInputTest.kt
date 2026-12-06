package com.example.mapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MouseWheelInputTest {

    @Test
    fun identifiesVerticalWheelDirections() {
        assertEquals(
            listOf(MouseWheelDirection.UP),
            MouseWheelInput.directions(verticalScroll = 1f, horizontalScroll = 0f)
        )
        assertEquals(
            listOf(MouseWheelDirection.DOWN),
            MouseWheelInput.directions(verticalScroll = -1f, horizontalScroll = 0f)
        )
    }

    @Test
    fun identifiesHorizontalWheelDirections() {
        assertEquals(
            listOf(MouseWheelDirection.RIGHT),
            MouseWheelInput.directions(verticalScroll = 0f, horizontalScroll = 1f)
        )
        assertEquals(
            listOf(MouseWheelDirection.LEFT),
            MouseWheelInput.directions(verticalScroll = 0f, horizontalScroll = -1f)
        )
    }

    @Test
    fun keepsDiagonalScrollAxesWhenBothArePresent() {
        assertEquals(
            listOf(MouseWheelDirection.UP, MouseWheelDirection.RIGHT),
            MouseWheelInput.directions(verticalScroll = 1f, horizontalScroll = 1f)
        )
    }

    @Test
    fun ignoresZeroAndTinyNoise() {
        assertTrue(
            MouseWheelInput.directions(verticalScroll = 0f, horizontalScroll = 0f).isEmpty()
        )
        assertTrue(
            MouseWheelInput.directions(verticalScroll = 0.005f, horizontalScroll = -0.005f).isEmpty()
        )
    }

    @Test
    fun ignoresNonFiniteAxisValues() {
        assertTrue(
            MouseWheelInput.directions(Float.NaN, 1f).isEmpty()
        )
        assertTrue(
            MouseWheelInput.directions(Float.POSITIVE_INFINITY, 0f).isEmpty()
        )
    }
}
