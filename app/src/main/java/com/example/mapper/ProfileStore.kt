package com.example.mapper

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class KeyMapping(
    val keyCode: Int,
    val xPercent: Float,
    val yPercent: Float
)

data class MapperProfile(
    val name: String,
    val mappings: List<KeyMapping>
)

object ProfileStore {
    private const val PREFS_NAME = "mapper_profiles"
    private const val KEY_PROFILES = "profiles_json"
    private const val KEY_ACTIVE_PROFILE = "active_profile"
    private val lock = Any()

    fun getProfiles(context: Context): List<MapperProfile> {
        synchronized(lock) {
            return readProfiles(context)
        }
    }

    fun getActiveProfile(context: Context): MapperProfile? {
        synchronized(lock) {
            val profiles = readProfiles(context)
            val activeName = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACTIVE_PROFILE, null)
            return profiles.firstOrNull { it.name == activeName } ?: profiles.firstOrNull()
        }
    }

    fun setActiveProfile(context: Context, name: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_PROFILE, name)
            .apply()
    }

    fun saveProfile(context: Context, profile: MapperProfile) {
        require(profile.name.isNotBlank()) { "El perfil necesita un nombre." }
        require(profile.mappings.all { isValid(it) }) { "Hay una asignación fuera de rango." }

        synchronized(lock) {
            val profiles = readProfiles(context).toMutableList()
            val index = profiles.indexOfFirst { it.name.equals(profile.name, ignoreCase = true) }
            if (index >= 0) {
                profiles[index] = profile
            } else {
                profiles.add(profile)
            }

            val array = JSONArray()
            profiles.forEach { array.put(profileToJson(it)) }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PROFILES, array.toString())
                .putString(KEY_ACTIVE_PROFILE, profile.name.trim())
                .apply()
        }
    }

    fun serialize(profile: MapperProfile): String {
        require(profile.name.isNotBlank()) { "El perfil necesita un nombre." }
        require(profile.mappings.all { isValid(it) }) { "Hay una asignación fuera de rango." }
        return profileToJson(profile).toString(2)
    }

    @Throws(JSONException::class)
    fun deserialize(jsonText: String): MapperProfile {
        val json = JSONObject(jsonText)
        val name = json.getString("name").trim()
        require(name.isNotEmpty()) { "El archivo no contiene un nombre de perfil." }

        val mappingsJson = json.optJSONArray("mappings") ?: JSONArray()
        val mappings = ArrayList<KeyMapping>(mappingsJson.length())
        for (index in 0 until mappingsJson.length()) {
            val item = mappingsJson.optJSONObject(index) ?: continue
            val mapping = KeyMapping(
                keyCode = item.getInt("keyCode"),
                xPercent = item.getDouble("xPercent").toFloat(),
                yPercent = item.getDouble("yPercent").toFloat()
            )
            require(isValid(mapping)) { "El archivo contiene una asignación fuera de rango." }
            mappings.add(mapping)
        }

        return MapperProfile(name, mappings)
    }

    private fun readProfiles(context: Context): List<MapperProfile> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROFILES, null) ?: return emptyList()

        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    try {
                        val profile = jsonToProfile(item)
                        if (profile.name.isNotBlank()) add(profile)
                    } catch (_: Exception) {
                        // Se omite solamente el perfil dañado; los demás quedan disponibles.
                    }
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun profileToJson(profile: MapperProfile): JSONObject {
        val mappings = JSONArray()
        profile.mappings.forEach { mapping ->
            mappings.put(
                JSONObject()
                    .put("keyCode", mapping.keyCode)
                    .put("xPercent", mapping.xPercent.toDouble())
                    .put("yPercent", mapping.yPercent.toDouble())
            )
        }
        return JSONObject()
            .put("formatVersion", 1)
            .put("name", profile.name.trim())
            .put("mappings", mappings)
    }

    private fun jsonToProfile(json: JSONObject): MapperProfile {
        val name = json.getString("name").trim()
        val array = json.optJSONArray("mappings") ?: JSONArray()
        val mappings = ArrayList<KeyMapping>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val mapping = KeyMapping(
                item.getInt("keyCode"),
                item.getDouble("xPercent").toFloat(),
                item.getDouble("yPercent").toFloat()
            )
            if (isValid(mapping)) mappings.add(mapping)
        }
        return MapperProfile(name, mappings)
    }

    private fun isValid(mapping: KeyMapping): Boolean {
        return mapping.keyCode > 0 &&
            mapping.xPercent.isFinite() &&
            mapping.yPercent.isFinite() &&
            mapping.xPercent in 0f..100f &&
            mapping.yPercent in 0f..100f
    }
}
