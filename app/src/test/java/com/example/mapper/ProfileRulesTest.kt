package com.example.mapper

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun duplicateProfileKeepsConfigurationButCreatesNewIdentifiers() {
        val source = MapperProfile(
            name = "Perfil original",
            targetPackage = "com.example.game",
            joystickSensitivity = 0.64f,
            id = "profile-original",
            controls = listOf(
                MappingControl(
                    id = "button-original",
                    label = "Botón A",
                    kind = ControlKind.BUTTON,
                    x = 0.30f,
                    y = 0.40f,
                    width = 0.16f,
                    height = 0.12f,
                    keyCode = KeyEvent.KEYCODE_SPACE
                ),
                MappingControl(
                    id = "joystick-original",
                    label = "WASD",
                    kind = ControlKind.JOYSTICK,
                    x = 0.08f,
                    y = 0.62f,
                    width = 0.25f,
                    height = 0.25f
                )
            )
        )

        val duplicate = ProfileStore.duplicateProfileModel(source, "Perfil copia")

        assertNotEquals(source.id, duplicate.id)
        assertEquals("Perfil copia", duplicate.name)
        assertEquals(source.targetPackage, duplicate.targetPackage)
        assertEquals(source.joystickSensitivity, duplicate.joystickSensitivity, 0.0001f)
        assertEquals(source.controls.size, duplicate.controls.size)
        assertTrue(source.controls.zip(duplicate.controls).all { (original, copy) ->
            original.id != copy.id &&
                original.label == copy.label &&
                original.kind == copy.kind &&
                original.x == copy.x &&
                original.y == copy.y &&
                original.width == copy.width &&
                original.height == copy.height &&
                original.keyCode == copy.keyCode &&
                original.mouseButton == copy.mouseButton
        })
    }

    @Test
    fun profileNameMustBeUniqueWithinTheSameApplication() {
        val original = MapperProfile(
            name = "Diseño principal",
            targetPackage = "com.example.game",
            id = "original"
        )
        val profiles = listOf(original)

        assertEquals(
            "Ya existe un perfil con ese nombre para esta aplicación.",
            ProfileRules.validateProfileName(
                profiles,
                "com.example.game",
                " diseño PRINCIPAL "
            )
        )
        assertNull(
            ProfileRules.validateProfileName(
                profiles,
                "com.example.other",
                "Diseño principal"
            )
        )
        assertNull(
            ProfileRules.validateProfileName(
                profiles,
                "com.example.game",
                "Diseño principal",
                ignoredProfileId = "original"
            )
        )
    }

    @Test
    fun profileNameRejectsBlankAndOverlongValues() {
        assertEquals(
            "El perfil necesita un nombre.",
            ProfileRules.validateProfileName(emptyList(), "com.example.game", "   ")
        )
        assertEquals(
            "El nombre del perfil no puede superar 60 caracteres.",
            ProfileRules.validateProfileName(emptyList(), "com.example.game", "x".repeat(61))
        )
    }

    @Test
    fun restoresTheLastSelectedProfileForEachPackage() {
        val appAFirst = MapperProfile(
            name = "Perfil A1",
            targetPackage = "com.example.gamea",
            id = "a-first"
        )
        val appASelected = MapperProfile(
            name = "Perfil A2",
            targetPackage = "com.example.gamea",
            id = "a-selected"
        )
        val appBSelected = MapperProfile(
            name = "Perfil B1",
            targetPackage = "com.example.gameb",
            id = "b-selected"
        )
        val profiles = listOf(appAFirst, appASelected, appBSelected)

        assertEquals(
            appASelected,
            ProfileStore.selectProfileForPackage(
                profiles,
                "com.example.gamea",
                packageProfileId = "a-selected",
                globalProfileId = "b-selected"
            )
        )
        assertEquals(
            appBSelected,
            ProfileStore.selectProfileForPackage(
                profiles,
                "com.example.gameb",
                packageProfileId = null,
                globalProfileId = "a-selected"
            )
        )
    }

    @Test
    fun ignoresAStoredProfileIdFromAnotherPackage() {
        val first = MapperProfile(
            name = "Primero",
            targetPackage = "com.example.game",
            id = "first"
        )
        val secondApp = MapperProfile(
            name = "Otro",
            targetPackage = "com.example.other",
            id = "other"
        )

        assertEquals(
            first,
            ProfileStore.selectProfileForPackage(
                listOf(first, secondApp),
                "com.example.game",
                packageProfileId = "other",
                globalProfileId = "other"
            )
        )
    }
}
