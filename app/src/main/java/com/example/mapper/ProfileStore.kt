package com.example.mapper

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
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
    val joystickSensitivity: Float = 0.72f
)

object ProfileStore {
    private const val PREFS_NAME = "mapper_profiles"
    private const val KEY_PROFILES = "profiles_json"
    private const val KEY_ACTIVE_PROFILE = "active_profile"
    private const val FORMAT_VERSION = 2
    private val lock = Any()

    fun getProfiles(context: Context): List<MapperProfile> {
        synchronized(lock) {
            return readProfiles(context)
        }
    }

    fun getActiveProfile(context: Context): MapperProfile? {
        synchronized(lock) {
            val profiles = readProfiles(context)
            val activeName = preferences(context).getString(KEY_ACTIVE_PROFILE, null)
            return profiles.firstOrNull { it.name == activeName } ?: profiles.firstOrNull()
        }
    }

    fun getProfileForPackage(context: Context, packageName: String?): MapperProfile? {
        if (packageName.isNullOrBlank()) return null
        synchronized(lock) {
            val profiles = readProfiles(context)
            val activeName = preferences(context).getString(KEY_ACTIVE_PROFILE, null)
            val active = profiles.firstOrNull {
                it.name == activeName && it.targetPackage == packageName
            }
            return active ?: profiles.firstOrNull { it.targetPackage == packageName }
        }
    }

    fun setActiveProfile(context: Context, name: String) {
        preferences(context).edit().putString(KEY_ACTIVE_PROFILE, name).apply()
    }

    fun saveProfile(context: Context, profile: MapperProfile) {
        require(profile.name.isNotBlank()) { "El perfil necesita un nombre." }
        require(profile.targetPackage.isNullOrBlank() || PACKAGE_PATTERN.matches(profile.targetPackage)) {
            "El paquete de aplicación no es válido."
        }
        require(profile.joystickSensitivity.isFinite() && profile.joystickSensitivity in 0.1f..1f) {
            "La sensibilidad del joystick debe estar entre 10 y 100 por ciento."
        }
        require(profile.controls.all(::isValid)) { "Hay un control con coordenadas o asignaciones no válidas." }

        synchronized(lock) {
            val cleanProfile = profile.copy(name = profile.name.trim())
            val profiles = readProfiles(context).toMutableList()
            val index = profiles.indexOfFirst {
                it.name.equals(cleanProfile.name, ignoreCase = true)
            }
            if (index >= 0) profiles[index] = cleanProfile else profiles.add(cleanProfile)

            val array = JSONArray()
            profiles.forEach { array.put(profileToJson(it)) }
            preferences(context).edit()
                .putString(KEY_PROFILES, array.toString())
                .putString(KEY_ACTIVE_PROFILE, cleanProfile.name)
                .apply()
        }
    }

    fun deleteProfile(context: Context, name: String) {
        synchronized(lock) {
            val profiles = readProfiles(context).filterNot { it.name == name }
            val array = JSONArray()
            profiles.forEach { array.put(profileToJson(it)) }
            val active = preferences(context).getString(KEY_ACTIVE_PROFILE, null)
            val editor = preferences(context).edit().putString(KEY_PROFILES, array.toString())
            if (active == name) {
                if (profiles.isEmpty()) editor.remove(KEY_ACTIVE_PROFILE)
                else editor.putString(KEY_ACTIVE_PROFILE, profiles.first().name)
            }
            editor.apply()
        }
    }

    fun updateControl(context: Context, profileName: String, control: MappingControl) {
        val profile = getProfiles(context).firstOrNull { it.name == profileName } ?: return
        val updated = profile.copy(
            controls = profile.controls.map { if (it.id == control.id) control else it }
        )
        saveProfile(context, updated)
    }

    fun serialize(profile: MapperProfile): String {
        require(profile.name.isNotBlank()) { "El perfil necesita un nombre." }
        require(profile.controls.all(::isValid)) { "Hay un control no válido." }
        return profileToJson(profile).toString(2)
    }

    @Throws(JSONException::class)
    fun deserialize(jsonText: String): MapperProfile {
        val json = JSONObject(jsonText)
        val name = json.getString("name").trim()
        require(name.isNotEmpty()) { "El archivo no contiene un nombre de perfil." }

        val targetPackage = json.optString("targetPackage").takeIf { it.isNotBlank() }
        val controlsJson = json.optJSONArray("controls")
        val controls = if (controlsJson != null) {
            parseControls(controlsJson)
        } else {
            parseLegacyMappings(json.optJSONArray("mappings") ?: JSONArray())
        }

        val sensitivity = json.optDouble("joystickSensitivity", 0.72).toFloat()
            .coerceIn(0.1f, 1f)
        val profile = MapperProfile(name, targetPackage, controls, sensitivity)
        require(profile.controls.all(::isValid)) { "El archivo contiene un control fuera de rango." }
        return profile
    }

    private fun readProfiles(context: Context): List<MapperProfile> {
        val raw = preferences(context).getString(KEY_PROFILES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    try {
                        val parsed = parseProfile(item)
                        if (parsed.name.isNotBlank() && parsed.controls.all(::isValid)) add(parsed)
                    } catch (_: Exception) {
                        // Conserva los perfiles válidos aunque otro registro esté dañado.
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
        return MapperProfile(
            name = name,
            targetPackage = targetPackage,
            controls = controls,
            joystickSensitivity = json.optDouble("joystickSensitivity", 0.72).toFloat().coerceIn(0.1f, 1f)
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
            if (isValid(control)) controls.add(control)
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
            if (isValid(control)) controls.add(control)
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
            .put("name", profile.name.trim())
            .put("targetPackage", profile.targetPackage ?: "")
            .put("joystickSensitivity", profile.joystickSensitivity.toDouble())
            .put("controls", controls)
    }

    private fun isValid(control: MappingControl): Boolean {
        return control.id.isNotBlank() &&
            control.label.isNotBlank() &&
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
            control.mouseButton in 0..MotionButtons.MAX_BUTTON
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val PACKAGE_PATTERN = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")

    private object MotionButtons {
        const val MAX_BUTTON = 16
    }
}
