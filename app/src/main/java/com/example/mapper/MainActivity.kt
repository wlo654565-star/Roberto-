package com.example.mapper

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var profileNameInput: EditText
    private lateinit var profileSpinner: Spinner
    private lateinit var keyCodeInput: EditText
    private lateinit var xPercentInput: EditText
    private lateinit var yPercentInput: EditText
    private lateinit var mappingListText: TextView
    private lateinit var statusText: TextView

    private val currentMappings = mutableListOf<KeyMapping>()
    private var isUpdatingSpinner = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        profileNameInput = findViewById(R.id.profileNameInput)
        profileSpinner = findViewById(R.id.profileSpinner)
        keyCodeInput = findViewById(R.id.keyCodeInput)
        xPercentInput = findViewById(R.id.xPercentInput)
        yPercentInput = findViewById(R.id.yPercentInput)
        mappingListText = findViewById(R.id.mappingListText)
        statusText = findViewById(R.id.statusText)

        findViewById<Button>(R.id.addMappingButton).setOnClickListener { addMapping() }
        findViewById<Button>(R.id.saveProfileButton).setOnClickListener { saveCurrentProfile() }
        findViewById<Button>(R.id.importProfileButton).setOnClickListener { launchImport() }
        findViewById<Button>(R.id.exportProfileButton).setOnClickListener { launchExport() }
        findViewById<Button>(R.id.overlayPermissionButton).setOnClickListener { requestOverlayPermission() }
        findViewById<Button>(R.id.accessibilitySettingsButton).setOnClickListener { openAccessibilitySettings() }
        findViewById<Button>(R.id.startOverlayButton).setOnClickListener { startOverlay() }
        findViewById<Button>(R.id.stopOverlayButton).setOnClickListener { OverlayService.stop(this) }
        findViewById<Button>(R.id.shizukuRequestButton).setOnClickListener {
            val requested = ShizukuManager.requestPermission()
            showMessage(
                if (requested) "Solicitud de Shizuku enviada o permiso ya concedido."
                else "Shizuku no está conectado. Esta función es opcional."
            )
        }

        configureProfileSpinner()
        refreshProfiles()
        renderMappings()
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun configureProfileSpinner() {
        profileSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (isUpdatingSpinner) return
                val selectedName = parent?.getItemAtPosition(position)?.toString() ?: return
                loadProfile(selectedName)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun refreshProfiles(selectedName: String? = null) {
        val profiles = ProfileStore.getProfiles(this)
        val names = profiles.map { it.name }.ifEmpty { listOf("Sin perfiles guardados") }
        isUpdatingSpinner = true
        profileSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            names
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val selectedIndex = names.indexOf(selectedName).let { if (it >= 0) it else 0 }
        profileSpinner.setSelection(selectedIndex)
        isUpdatingSpinner = false
    }

    private fun loadProfile(name: String) {
        val profile = ProfileStore.getProfiles(this).firstOrNull { it.name == name } ?: return
        profileNameInput.setText(profile.name)
        currentMappings.clear()
        currentMappings.addAll(profile.mappings)
        ProfileStore.setActiveProfile(this, profile.name)
        renderMappings()
        updateStatus()
    }

    private fun addMapping() {
        val keyCode = keyCodeInput.text.toString().trim().toIntOrNull()
        val x = xPercentInput.text.toString().trim().replace(',', '.').toFloatOrNull()
        val y = yPercentInput.text.toString().trim().replace(',', '.').toFloatOrNull()

        if (keyCode == null || keyCode <= 0) {
            showMessage("Ingresá un código de tecla válido. Ejemplo: 29 para A.")
            return
        }
        if (x == null || y == null || x !in 0f..100f || y !in 0f..100f) {
            showMessage("Las coordenadas X e Y deben estar entre 0 y 100.")
            return
        }

        currentMappings.removeAll { it.keyCode == keyCode }
        currentMappings.add(KeyMapping(keyCode, x, y))
        renderMappings()
        showMessage("Asignación agregada. Guardá el perfil para conservarla.")
    }

    private fun saveCurrentProfile() {
        val name = profileNameInput.text.toString().trim()
        if (name.isEmpty()) {
            showMessage("Escribí un nombre para el perfil.")
            return
        }

        try {
            val profile = MapperProfile(name, currentMappings.toList())
            ProfileStore.saveProfile(this, profile)
            refreshProfiles(name)
            renderMappings()
            showMessage("Perfil guardado: " + name)
        } catch (exception: Exception) {
            showMessage(exception.message ?: "No se pudo guardar el perfil.")
        }
    }

    private fun renderMappings() {
        if (currentMappings.isEmpty()) {
            mappingListText.text = "Todavía no hay teclas asignadas."
            return
        }

        mappingListText.text = currentMappings.mapIndexed { index, mapping ->
            val keyName = KeyEvent.keyCodeToString(mapping.keyCode)
            (index + 1).toString() + ". " + keyName +
                "  →  X " + mapping.xPercent + "%, Y " + mapping.yPercent + "%"
        }.joinToString(separator = "\n")
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            showMessage("El permiso de superposición ya está concedido.")
            updateStatus()
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:" + packageName)
        )
        startActivity(intent)
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun startOverlay(allowWithoutNotificationPermission: Boolean = false) {
        if (!allowWithoutNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATIONS
            )
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            showMessage("Concedé el permiso de mostrar sobre otras aplicaciones.")
            return
        }

        if (!AccessibilityTouchService.isEnabled(this)) {
            showMessage("Primero activá Mapper en los ajustes de Accesibilidad.")
            openAccessibilitySettings()
            return
        }

        try {
            OverlayService.start(this)
            showMessage("Iniciando controles flotantes.")
        } catch (exception: Exception) {
            showMessage(exception.message ?: "Android no permitió iniciar los controles.")
        }
    }

    private fun launchExport() {
        val name = profileNameInput.text.toString().trim()
        if (name.isEmpty()) {
            showMessage("Escribí el nombre del perfil antes de exportarlo.")
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "mapper_" + name.replace(" ", "_") + ".json")
        }
        startActivityForResult(intent, REQUEST_EXPORT)
    }

    private fun launchImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, REQUEST_IMPORT)
    }

    @Deprecated("Se conserva compatibilidad con el selector de archivos del sistema.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return

        when (requestCode) {
            REQUEST_EXPORT -> exportProfile(uri)
            REQUEST_IMPORT -> importProfile(uri)
        }
    }

    @Deprecated("Se conserva el callback para Android 12 y versiones posteriores.")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                startOverlay()
            } else {
                showMessage("Sin permiso de notificaciones el aviso puede quedar limitado. Se iniciarán los controles igualmente.")
                startOverlay(allowWithoutNotificationPermission = true)
            }
        }
    }

    private fun exportProfile(uri: Uri) {
        try {
            val profile = MapperProfile(
                profileNameInput.text.toString().trim(),
                currentMappings.toList()
            )
            val json = ProfileStore.serialize(profile)
            contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(json)
            } ?: throw IllegalStateException("No se pudo abrir el archivo de destino.")
            showMessage("Perfil exportado correctamente.")
        } catch (exception: Exception) {
            showMessage(exception.message ?: "No se pudo exportar el perfil.")
        }
    }

    private fun importProfile(uri: Uri) {
        try {
            val json = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: throw IllegalStateException("No se pudo leer el archivo.")
            val profile = ProfileStore.deserialize(json)
            ProfileStore.saveProfile(this, profile)
            profileNameInput.setText(profile.name)
            currentMappings.clear()
            currentMappings.addAll(profile.mappings)
            refreshProfiles(profile.name)
            renderMappings()
            showMessage("Perfil importado: " + profile.name)
        } catch (exception: Exception) {
            showMessage(exception.message ?: "El archivo no es un perfil válido.")
        }
    }

    private fun updateStatus() {
        val overlayStatus = if (Settings.canDrawOverlays(this)) {
            "Superposición: autorizada"
        } else {
            "Superposición: falta permiso"
        }
        val accessibilityStatus = if (AccessibilityTouchService.isEnabled(this)) {
            "Accesibilidad: activada"
        } else {
            "Accesibilidad: desactivada"
        }
        val activeProfile = ProfileStore.getActiveProfile(this)?.name ?: "ninguno"
        statusText.text = overlayStatus + "\n" +
            accessibilityStatus + "\n" +
            "Perfil activo: " + activeProfile + "\n" +
            ShizukuManager.statusText()
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        updateStatus()
    }

    companion object {
        private const val REQUEST_EXPORT = 4101
        private const val REQUEST_IMPORT = 4102
        private const val REQUEST_NOTIFICATIONS = 4103
    }
}
