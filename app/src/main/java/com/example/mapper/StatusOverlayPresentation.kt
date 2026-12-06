package com.example.mapper

object StatusOverlayPresentation {

    fun label(profileName: String, controlCount: Int): String {
        val safeName = profileName.trim().ifBlank { "perfil sin nombre" }
        val safeCount = controlCount.coerceAtLeast(0)
        return if (safeCount == 0) {
            "Mapper activo · $safeName · perfil vacío"
        } else {
            "Mapper activo · $safeName · $safeCount controles"
        }
    }

    fun width(screenWidthPx: Int, horizontalMarginPx: Int, maxWidthPx: Int): Int {
        val availableWidth = (screenWidthPx - horizontalMarginPx.coerceAtLeast(0)).coerceAtLeast(1)
        return minOf(availableWidth, maxWidthPx.coerceAtLeast(1))
    }
}
