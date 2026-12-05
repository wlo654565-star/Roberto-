package com.example.mapper

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileRulesTest {

    @Test
    fun acceptsValidProfile() {
        val profile = MapperProfile(
            name = "Perfil de prueba",
            targetPackage = "com.example.game",
            controls = listOf(
                MappingControl(label = "A", keyCode = KeyEvent.KEYCODE_SPACE)
            )
        )

        assertNull(ProfileRules.validate(profile))
    }

    @Test
    fun rejectsInvalidPackageName() {
        val profile = MapperProfile(
            name = "Perfil",
            targetPackage = "no es un paquete"
        )

        assertEquals("El paquete de aplicación no es válido.", ProfileRules.validate(profile))
    }

    @Test
    fun reservesWasdWhenJoystickExists() {
        val profile = MapperProfile(
            name = "Perfil",
            targetPackage = "com.example.game",
            controls = listOf(
                MappingControl(
                    label = "Disparo",
                    keyCode = KeyEvent.KEYCODE_W
                ),
                MappingControl(
                    label = "WASD",
                    kind = ControlKind.JOYSTICK
                )
            )
        )

        assertEquals(
            "W, A, S y D quedan reservadas para el joystick de este perfil.",
            ProfileRules.validate(profile)
        )
    }

    @Test
    fun rejectsDuplicateKeyAssignments() {
        val profile = MapperProfile(
            name = "Perfil",
            targetPackage = "com.example.game",
            controls = listOf(
                MappingControl(label = "Botón 1", keyCode = KeyEvent.KEYCODE_SPACE),
                MappingControl(label = "Botón 2", keyCode = KeyEvent.KEYCODE_SPACE)
            )
        )

        assertEquals(
            "Hay dos botones asignados a la misma tecla. Asigná una tecla distinta a cada uno.",
            ProfileRules.validate(profile)
        )
    }

    @Test
    fun rejectsControlOutsideNormalizedArea() {
        val profile = MapperProfile(
            name = "Perfil",
            targetPackage = "com.example.game",
            controls = listOf(
                MappingControl(x = 0.90f, width = 0.20f)
            )
        )

        assertEquals(
            "El control Botón tiene tamaño, posición o asignación no válida.",
            ProfileRules.validate(profile)
        )
    }

    @Test
    fun acceptsMultipleProfilesWithSameNameForDifferentAppsAsSeparateRecords() {
        val first = MapperProfile(name = "Perfil", targetPackage = "com.example.first")
        val second = MapperProfile(name = "Perfil", targetPackage = "com.example.second")

        assertNull(ProfileRules.validate(first))
        assertNull(ProfileRules.validate(second))
    }
}
