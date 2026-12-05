package com.example.mapper

import android.view.KeyEvent

object ProfileRules {
    private val packagePattern = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    private val supportedMouseButtons = setOf(
        android.view.MotionEvent.BUTTON_PRIMARY,
        android.view.MotionEvent.BUTTON_SECONDARY,
        android.view.MotionEvent.BUTTON_TERTIARY,
        android.view.MotionEvent.BUTTON_BACK,
        android.view.MotionEvent.BUTTON_FORWARD,
        android.view.MotionEvent.BUTTON_STYLUS_PRIMARY,
        android.view.MotionEvent.BUTTON_STYLUS_SECONDARY
    )
    private val joystickKeys = setOf(
        KeyEvent.KEYCODE_W,
        KeyEvent.KEYCODE_A,
        KeyEvent.KEYCODE_S,
        KeyEvent.KEYCODE_D
    )

    fun validate(profile: MapperProfile): String? {
        if (profile.name.isBlank()) return "El perfil necesita un nombre."
        if (profile.name.trim().length > 60) return "El nombre del perfil no puede superar 60 caracteres."
        if (!profile.targetPackage.isNullOrBlank() && !packagePattern.matches(profile.targetPackage)) {
            return "El paquete de aplicación no es válido."
        }
        if (!profile.joystickSensitivity.isFinite() || profile.joystickSensitivity !in 0.1f..1f) {
            return "La sensibilidad del joystick debe estar entre 10% y 100%."
        }
        if (profile.controls.size > 32) return "Un perfil no puede tener más de 32 controles."
        if (profile.controls.map { it.id }.distinct().size != profile.controls.size) {
            return "Hay controles con identificadores repetidos."
        }

        profile.controls.firstOrNull { !isValidControl(it) }?.let {
            return "El control ${it.label} tiene tamaño, posición o asignación no válida."
        }

        val joystickCount = profile.controls.count { it.kind == ControlKind.JOYSTICK }
        if (joystickCount > 1) return "Cada perfil puede tener un solo joystick WASD."

        val mappedKeys = profile.controls
            .filter { it.kind == ControlKind.BUTTON && it.keyCode > 0 }
            .groupBy { it.keyCode }
        if (mappedKeys.values.any { it.size > 1 }) {
            return "Hay dos botones asignados a la misma tecla. Asigná una tecla distinta a cada uno."
        }

        if (joystickCount == 1 && mappedKeys.keys.any { it in joystickKeys }) {
            return "W, A, S y D quedan reservadas para el joystick de este perfil."
        }

        return null
    }

    fun validateProfileName(
        profiles: List<MapperProfile>,
        targetPackage: String?,
        requestedName: String,
        ignoredProfileId: String? = null
    ): String? {
        val cleanName = requestedName.trim()
        if (cleanName.isBlank()) return "El perfil necesita un nombre."
        if (cleanName.length > 60) return "El nombre del perfil no puede superar 60 caracteres."

        val alreadyExists = profiles.any { profile ->
            profile.id != ignoredProfileId &&
                profile.targetPackage == targetPackage &&
                profile.name.equals(cleanName, ignoreCase = true)
        }
        return if (alreadyExists) {
            "Ya existe un perfil con ese nombre para esta aplicación."
        } else {
            null
        }
    }

    fun isValidControl(control: MappingControl): Boolean {
        return control.id.isNotBlank() &&
            control.label.isNotBlank() &&
            control.label.length <= 24 &&
            control.x.isFinite() &&
            control.y.isFinite() &&
            control.width.isFinite() &&
            control.height.isFinite() &&
            control.x in 0f..1f &&
            control.y in 0f..1f &&
            control.width in 0.04f..1f &&
            control.height in 0.04f..1f &&
            control.x + control.width <= 1.001f &&
            control.y + control.height <= 1.001f &&
            control.keyCode >= 0 &&
            (control.mouseButton == 0 ||
                control.mouseButton in supportedMouseButtons ||
                (control.mouseButton > 0 &&
                    (control.mouseButton and (control.mouseButton - 1)) == 0 &&
                    control.mouseButton <= (1 shl 30)))
    }

    fun isJoystickKey(keyCode: Int): Boolean = keyCode in joystickKeys
}
