package com.example.mapper

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.UUID

enum class ControlKind {
    BUTTON,
    JOYSTICK
}

data class MappingControl(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Botón",
    val kind: ControlKind = ControlKind.BUTTON,
    val x: Float = 0.42f,
    val y: Float = 0.42f,
    val width: Float = 0.16f,
    val height: Float = 0.12f,
    val keyCode: Int = 0,
    val mouseButton: Int = 0
)

data class MapperProfile(
    val name: String,
    val targetPackage: String? = null,
    val controls: List<MappingControl> = emptyList(),
    val joystickSensitivity: Float = DEFAULT_JOYSTICK_SENSITIVITY,
    val id: String = UUID.randomUUID().toString()
) {
    companion object {
        const val DEFAULT_JOYSTICK_SENSITIVITY = 0.72f
    }
}

object ProfileStore {
    private const val PREFS_NAME = "mapper_profiles"
    private const val KEY_PROFILES = "profiles_json"
    private const val KEY_ACTIVE_PROFILE = "active_profile"
    private const val KEY_ACTIVE_PROFILE_BY_PACKAGE_PREFIX = "active_profile_for:"
    private const val FORMAT_VERSION = 3
    private val lock = Any()

    private fun activeProfileKey(packageName: String): String =
        KEY_ACTIVE_PROFILE_BY_PACKAGE_PREFIX + packageName

    fun getProfiles(context: Context): List<MapperProfile> {
        synchronized(lock) {
            return readProfiles(context)
        }
    }

    fun getActiveProfile(context: Context): MapperProfile? {
        synchronized(lock) {
            val profiles = readProfiles(context)
            val storedActive = preferences(context).getString(KEY_ACTIVE_PROFILE, null)
            return profiles.firstOrNull { it.id == storedActive }
                ?: profiles.firstOrNull { it.name == storedActive }?.also {
                    preferences(context).edit().putString(KEY_ACTIVE_PROFILE, it.id).apply()
                }
                ?: profiles.firstOrNull()
        }
    }

    fun getProfileForPackage(context: Context, packageName: String?): MapperProfile? {
        if (packageName.isNullOrBlank()) return null
        synchronized(lock) {
            val profiles = readProfiles(context)
            val prefs = preferences(context)
            val selectedForPackage = prefs.getString(activeProfileKey(packageName), null)
            val storedActive = prefs.getString(KEY_ACTIVE_PROFILE, null)
            val selected = selectProfileForPackage(
                profiles = profiles,
                packageName = packageName,
                packageProfileId = selectedForPackage,
                globalProfileId = storedActive
            )
            if (selected != null && selectedForPackage != selected.id) {
                prefs.edit().putString(activeProfileKey(packageName), selected.id).apply()
            }
            return selected
        }
    }

    fun setActiveProfile(context: Context, profileId: String) {
        synchronized(lock) {
            val profile = readProfiles(context).firstOrNull { it.id == profileId } ?: return
            val editor = preferences(context).edit()
                .putString(KEY_ACTIVE_PROFILE, profile.id)
            profile.targetPackage
                ?.takeIf { it.isNotBlank() }
                ?.let { editor.putString(activeProfileKey(it), profile.id) }
            editor.apply()
        }
    }

    internal fun selectProfileForPackage(
        profiles: List<MapperProfile>,
        packageName: String,
        packageProfileId: String?,
        globalProfileId: String?
    ): MapperProfile? {
        return profiles.firstOrNull {
            it.id == packageProfileId && it.targetPackage == packageName
        } ?: profiles.firstOrNull {
            it.id == globalProfileId && it.targetPackage == packageName
        } ?: profiles.firstOrNull {
            it.name == globalProfileId && it.targetPackage == packageName
        } ?: profiles.firstOrNull { it.targetPackage == packageName }
    }

    fun saveProfile(context: Context, profile: MapperProfile) {
        val validationError = ProfileRules.validate(profile)
        require(validationError == null) { validationError ?: "El perfil no es válido." }

        synchronized(lock) {
            val profiles = readProfiles(context).toMutableList()
            val existingIndex = profiles.indexOfFirst {
                it.id == profile.id ||
                    (it.targetPackage == profile.targetPackage &&
                        it.name.equals(profile.name.trim(), ignoreCase = true))
            }
            val cleanProfile = if (existingIndex >= 0) {
                profile.copy(id = profiles[existingIndex].id, name = profile.name.trim())
            } else {
                profile.copy(name = profile.name.trim())
            }

            if (existingIndex >= 0) {
                profiles[existingIndex] = cleanProfile
            } else {
                profiles.add(cleanProfile)
            }

            persistProfiles(context, profiles, cleanProfile.id)
        }
    }

    fun duplicateProfile(
        context: Context,
        profileId: String,
        requestedName: String
    ): MapperProfile {
        synchronized(lock) {
            val profiles = readProfiles(context)
            val source = profiles.firstOrNull { it.id == profileId }
                ?: throw IllegalArgumentException("No se encontró el perfil que querés duplicar.")
            val nameError = ProfileRules.validateProfileName(
                profiles = profiles,
                targetPackage = source.targetPackage,
                requestedName = requestedName
            )
            require(nameError == null) { nameError ?: "El nombre de la copia no es válido." }

            val duplicate = duplicateProfileModel(source, requestedName)
            val validationError = ProfileRules.validate(duplicate)
            require(validationError == null) {
                validationError ?: "No se pudo validar el perfil duplicado."
            }

            persistProfiles(context, profiles + duplicate, duplicate.id)
            setActiveProfile(context, duplicate.id)
            return duplicate
        }
    }

    fun renameProfile(
        context: Context,
        profileId: String,
        requestedName: String
    ): MapperProfile {
        synchronized(lock) {
            val profiles = readProfiles(context)
            val source = profiles.firstOrNull { it.id == profileId }
                ?: throw IllegalArgumentException("No se encontró el perfil que querés renombrar.")
            val nameError = ProfileRules.validateProfileName(
                profiles = profiles,
                targetPackage = source.targetPackage,
                requestedName = requestedName,
                ignoredProfileId = source.id
            )
            require(nameError == null) { nameError ?: "El nombre del perfil no es válido." }

            val renamed = source.copy(name = requestedName.trim())
            val validationError = ProfileRules.validate(renamed)
            require(validationError == null) {
                validationError ?: "No se pudo validar el nombre del perfil."
            }

            persistProfiles(
                context,
                profiles.map { if (it.id == renamed.id) renamed else it },
                renamed.id
            )
            setActiveProfile(context, renamed.id)
            return renamed
        }
    }

    internal fun duplicateProfileModel(source: MapperProfile, requestedName: String): MapperProfile {
        val cleanName = requestedName.trim()
        return source.copy(
            name = cleanName,
            controls = source.controls.map { control ->
                control.copy(id = UUID.randomUUID().toString())
            },
            id = UUID.randomUUID().toString()
        )
    }

    fun updateControl(context: Context, profileId: String, control: MappingControl) {
        val profile = getProfiles(context).firstOrNull { it.id == profileId } ?: return
        val updated = profile.copy(
            controls = profile.controls.map { if (it.id == control.id) control else it }
        )
        saveProfile(context, updated)
    }

    fun restoreProfile(context: Context, profileId: String): MapperProfile? {
        val profile = getProfiles(context).firstOrNull { it.id == profileId } ?: return null
        val restored = profile.copy(
            controls = emptyList(),
            joystickSensitivity = MapperProfile.DEFAULT_JOYSTICK_SENSITIVITY
        )
        saveProfile(context, restored)
        return getProfiles(context).firstOrNull { it.id == restored.id } ?: restored
    }

    fun deleteProfile(context: Context, profileId: String) {
        synchronized(lock) {
            val profiles = readProfiles(context).filterNot { it.id == profileId }
            val activeId = preferences(context).getString(KEY_ACTIVE_PROFILE, null)
            val nextActive = if (activeId == profileId) profiles.firstOrNull()?.id else activeId
            persistProfiles(context, profiles, nextActive)
        }
    }

    fun serialize(profile: MapperProfile): String {
        val validationError = ProfileRules.validate(profile)
        require(validationError == null) { validationError ?: "El perfil no es válido." }
        return profileToJson(profile).toString(2)
    }

    @Throws(JSONException::class)
    fun deserialize(jsonText: String): MapperProfile {
        val json = JSONObject(jsonText)
        val profile = parseProfile(json)
        val validationError = ProfileRules.validate(profile)
        require(validationError == null) { validationError ?: "El archivo contiene un perfil no válido." }
        return profile
    }

    private fun persistProfiles(
        context: Context,
        profiles: List<MapperProfile>,
        activeProfileId: String?
    ) {
        val array = JSONArray()
        profiles.forEach { array.put(profileToJson(it)) }
        val editor = preferences(context).edit().putString(KEY_PROFILES, array.toString())
        if (activeProfileId.isNullOrBlank()) {
            editor.remove(KEY_ACTIVE_PROFILE)
        } else {
            editor.putString(KEY_ACTIVE_PROFILE, activeProfileId)
        }
        editor.apply()
    }

    private fun readProfiles(context: Context): List<MapperProfile> {
        val raw = preferences(context).getString(KEY_PROFILES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    try {
                        val profile = parseProfile(item)
                        if (profile.name.isNotBlank() &&
                            profile.id.isNotBlank() &&
                            profile.joystickSensitivity.isFinite() &&
                            profile.joystickSensitivity in 0.1f..1f &&
                            profile.controls.all(ProfileRules::isValidControl)
                        ) {
                            add(profile)
                        }
                    } catch (_: Exception) {
                        // Un elemento dañado no impide recuperar los demás perfiles válidos.
                    }
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun parseProfile(json: JSONObject): MapperProfile {
        val name = json.getString("name").trim()
        val targetPackage = json.optString("targetPackage").takeIf { it.isNotBlank() }
        val controlsJson = json.optJSONArray("controls")
        val controls = if (controlsJson != null) {
            parseControls(controlsJson)
        } else {
            parseLegacyMappings(json.optJSONArray("mappings") ?: JSONArray())
        }

        val legacyStableId = UUID.nameUUIDFromBytes(
            ((targetPackage ?: "unlinked") + "|" + name).toByteArray(StandardCharsets.UTF_8)
        ).toString()

        return MapperProfile(
            name = name,
            targetPackage = targetPackage,
            controls = controls,
            joystickSensitivity = json.optDouble(
                "joystickSensitivity",
                MapperProfile.DEFAULT_JOYSTICK_SENSITIVITY.toDouble()
            ).toFloat().coerceIn(0.1f, 1f),
            id = json.optString("id").ifBlank { legacyStableId }
        )
    }

    private fun parseControls(array: JSONArray): List<MappingControl> {
        val controls = ArrayList<MappingControl>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val kind = runCatching {
                ControlKind.valueOf(item.optString("kind", "BUTTON").uppercase())
            }.getOrDefault(ControlKind.BUTTON)
            val control = MappingControl(
                id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                label = item.optString("label").ifBlank {
                    if (kind == ControlKind.JOYSTICK) "Joystick" else "Botón"
                },
                kind = kind,
                x = item.optDouble("x", 0.42).toFloat(),
                y = item.optDouble("y", 0.42).toFloat(),
                width = item.optDouble("width", 0.16).toFloat(),
                height = item.optDouble("height", 0.12).toFloat(),
                keyCode = item.optInt("keyCode", 0),
                mouseButton = item.optInt("mouseButton", 0)
            )
            if (ProfileRules.isValidControl(control)) controls.add(control)
        }
        return controls
    }

    private fun parseLegacyMappings(array: JSONArray): List<MappingControl> {
        val controls = ArrayList<MappingControl>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val xPercent = item.optDouble("xPercent", 50.0).toFloat()
            val yPercent = item.optDouble("yPercent", 50.0).toFloat()
            val control = MappingControl(
                label = "Tecla " + item.optInt("keyCode", 0),
                x = (xPercent / 100f).coerceIn(0f, 0.88f),
                y = (yPercent / 100f).coerceIn(0f, 0.88f),
                width = 0.12f,
                height = 0.12f,
                keyCode = item.optInt("keyCode", 0)
            )
            if (ProfileRules.isValidControl(control)) controls.add(control)
        }
        return controls
    }

    private fun profileToJson(profile: MapperProfile): JSONObject {
        val controls = JSONArray()
        profile.controls.forEach { control ->
            controls.put(
                JSONObject()
                    .put("id", control.id)
                    .put("label", control.label)
                    .put("kind", control.kind.name)
                    .put("x", control.x.toDouble())
                    .put("y", control.y.toDouble())
                    .put("width", control.width.toDouble())
                    .put("height", control.height.toDouble())
                    .put("keyCode", control.keyCode)
                    .put("mouseButton", control.mouseButton)
            )
        }

        return JSONObject()
            .put("formatVersion", FORMAT_VERSION)
            .put("id", profile.id)
            .put("name", profile.name.trim())
            .put("targetPackage", profile.targetPackage ?: "")
            .put("joystickSensitivity", profile.joystickSensitivity.toDouble())
            .put("controls", controls)
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
