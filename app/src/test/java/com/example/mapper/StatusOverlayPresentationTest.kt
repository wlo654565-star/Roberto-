package com.example.mapper

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusOverlayPresentationTest {

    @Test
    fun showsEmptyProfileState() {
        assertEquals(
            "Mapper activo · Perfil principal · perfil vacío",
            StatusOverlayPresentation.label("Perfil principal", 0)
        )
    }

    @Test
    fun showsControlCountForConfiguredProfile() {
        assertEquals(
            "Mapper activo · Perfil principal · 3 controles",
            StatusOverlayPresentation.label("Perfil principal", 3)
        )
    }

    @Test
    fun sanitizesBlankNameAndNegativeControlCount() {
        assertEquals(
            "Mapper activo · perfil sin nombre · perfil vacío",
            StatusOverlayPresentation.label("   ", -4)
        )
    }

    @Test
    fun constrainsOverlayWidthToAvailableScreenSpace() {
        assertEquals(336, StatusOverlayPresentation.width(360, 24, 420))
        assertEquals(300, StatusOverlayPresentation.width(500, 24, 300))
    }

    @Test
    fun keepsOverlayWidthPositiveOnVeryNarrowScreens() {
        assertEquals(1, StatusOverlayPresentation.width(0, 24, 360))
        assertEquals(1, StatusOverlayPresentation.width(10, 24, 360))
    }
}
