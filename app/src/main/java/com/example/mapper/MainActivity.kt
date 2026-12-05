package com.example.mapper

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.ClipboardManager
import android.content.ClipData
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var targetAppSpinner: Spinner
    private lateinit var profileSpinner: Spinner
    private lateinit var profileNameInput: EditText
    private lateinit var statusText: TextView
    private lateinit var appSubtitle: TextView
    private lateinit var errorLogText: TextView

    private var installedApps: List<InstalledApp> = emptyList()
    private var profiles: List<MapperProfile> = emptyList()
    private var currentProfile: MapperProfile? = null
    private var isUpdatingSpinners = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        targetAppSpinner = findViewById(R.id.targetAppSpinner)
        profileSpinner = findViewById(R.id.profileSpinner)
        profileNameInput = findViewById(R.id.profileNameInput)
        statusText = findViewById(R.id.statusText)
        appSubtitle = findViewById(R.id.appSubtitle)
        errorLogText = findViewById(R.id.errorLogText)

        findViewById<Button>(R.id.createProfileButton).setOnClickListener { createProfile() }
        findViewById<Button>(R.id.saveProfileButton).setOnClickListener { saveCurrentProfile() }
        findViewById<Button>(R.id.openEditorButton).setOnClickListener { openEditor() }
        findViewById<Button>(R.id.importProfileButton).setOnClickListener { launchImport() }
        findViewById<Button>(R.id.exportProfileButton).setOnClickListener { launchExport() }
        findViewById<Button>(R.id.overlayPermissionButton).setOnClickListener { requestOverlayPermission() }
        findViewById<Button>(R.id.accessibilitySettingsButton).setOnClickListener { openAccessibilitySettings() }
        findViewById<Button>(R.id.activateMapperButton).setOnClickListener { activateMapper() }
        findViewById<Button>(R.id.deactivateMapperButton).setOnClickListener { deactivateMapper() }
        findViewById<Button>(R.id.clearLogButton).setOnClickListener {
            DiagnosticsLog.clear(this)
            updateStatus()
            showMessage("Registro de errores limpiado.")
        }
        findViewById<Button>(R.id.copyLogButton).setOnClickListener {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(
                ClipData.newPlainText("Mapper - diagnóstico", DiagnosticsLog.getRecent(this))
            )
            showMessage("Registro copiado al portapapeles.")
        }
        findViewById<Button>(R.id.shizukuRequestButton).setOnClickListener {
            val requested = ShizukuManager.requestPermission()
            showMessage(
                if (requested) "Shizuku está conectado o se envió la solicitud. El modo básico no lo necesita."
                else "Shizuku no está conectado. Mapper seguirá funcionando sin él."
            )
        }

        loadInstalledApps()
        configureSpinners()
        refreshProfiles(ProfileStore.getActiveProfile(this)?.name)
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshProfiles(currentProfile?.name)
        updateStatus()
    }

    private fun loadInstalledApps() {
        installedApps = listOf(InstalledApp("", "Elegí una aplicación…")) +
            InstalledApps.loadLaunchable(this)
        targetAppSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            installedApps
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun configureSpinners() {
        targetAppSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (isUpdatingSpinners) return
                val selected = installedApps.getOrNull(position) ?: return
                val profile = currentProfile ?: return
                currentProfile = profile.copy(targetPackage = selected.packageName.takeIf { it.isNotBlank() })
                appSubtitle.text = if (selected.packageName.isBlank()) {
                    "Seleccioná la aplicación donde querés que aparezcan los controles."
                } else {
                    selected.packageName
                }
                updateStatus()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        profileSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (isUpdatingSpinners) return
                val selectedName = parent?.getItemAtPosition(position)?.toString() ?: return
                profiles.firstOrNull { it.name == selectedName }?.let { loadProfile(it) }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun refreshProfiles(selectedName: String? = null) {
        profiles = ProfileStore.getProfiles(this)
        val names = profiles.map { it.name }.ifEmpty { listOf("Sin perfiles guardados") }
        isUpdatingSpinners = true
        profileSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            names
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val index = names.indexOf(selectedName).let { if (it >= 0) it else 0 }
        profileSpinner.setSelection(index)
        isUpdatingSpinners = false

        val selected = profiles.firstOrNull { it.name == selectedName } ?: profiles.firstOrNull()
        if (selected != null) {
            loadProfile(selected, updateProfileSpinner = false)
        } else if (currentProfile == null) {
            profileNameInput.setText("")
            appSubtitle.text = "Creá un perfil y vinculalo con una aplicación instalada."
        }
    }

    private fun loadProfile(profile: MapperProfile, updateProfileSpinner: Boolean = true) {
        currentProfile = profile
        profileNameInput.setText(profile.name)
        isUpdatingSpinners = true
        val appIndex = installedApps.indexOfFirst { it.packageName == profile.targetPackage }
        targetAppSpinner.setSelection(if (appIndex >= 0) appIndex else 0)
        isUpdatingSpinners = false
        appSubtitle.text = profile.targetPackage ?: "Este perfil todavía no tiene una aplicación asignada."
        if (updateProfileSpinner) {
            val index = profiles.indexOfFirst { it.name == profile.name }
            if (index >= 0) {
                isUpdatingSpinners = true
                profileSpinner.setSelection(index)
                isUpdatingSpinners = false
            }
        }
        updateStatus()
    }

    private fun createProfile() {
        val app = selectedApp()
        if (app == null) {
            showMessage("Elegí primero una aplicación instalada.")
            return
        }
        val enteredName = profileNameInput.text.toString().trim()
        val name = enteredName.ifBlank { app.label + " - Mapper" }
        val newProfile = MapperProfile(
            name = name,
            targetPackage = app.packageName,
            controls = emptyList()
        )
        try {
            ProfileStore.saveProfile(this, newProfile)
            currentProfile = newProfile
            refreshProfiles(name)
            showMessage("Perfil creado para " + app.label + ".")
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo crear el perfil.", exception)

            showMessage(exception.message ?: "No se pudo crear el perfil.")
        }
    }

    private fun saveCurrentProfile(): Boolean {
        val profile = currentProfile
        if (profile == null) {
            showMessage("Creá o seleccioná un perfil primero.")
            return false
        }
        val app = selectedApp()
        if (app == null) {
            showMessage("Elegí la aplicación a la que pertenece este perfil.")
            return false
        }
        val name = profileNameInput.text.toString().trim()
        if (name.isEmpty()) {
            showMessage("Escribí un nombre para el perfil.")
            return false
        }

        return try {
            val updated = profile.copy(
                name = name,
                targetPackage = app.packageName
            )
            ProfileStore.saveProfile(this, updated)
            currentProfile = updated
            refreshProfiles(updated.name)
            showMessage("Perfil guardado: " + updated.name)
            true
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo guardar el perfil.", exception)

            showMessage(exception.message ?: "No se pudo guardar el perfil.")
            false
        }
    }

    private fun openEditor() {
        val profile = currentProfile
        if (profile == null) {
            showMessage("Creá o seleccioná un perfil antes de abrir el editor.")
            return
        }
        if (!saveCurrentProfile()) return
        val current = currentProfile ?: return
        startActivity(
            Intent(this, MappingEditorActivity::class.java)
                .putExtra(MappingEditorActivity.EXTRA_PROFILE_NAME, current.name)
        )
    }

    private fun selectedApp(): InstalledApp? {
        val index = targetAppSpinner.selectedItemPosition
        return installedApps.getOrNull(index)?.takeIf { it.packageName.isNotBlank() }
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            showMessage("El permiso de superposición ya está concedido.")
            return
        }
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + packageName)
            )
        )
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun activateMapper(allowWithoutNotificationPermission: Boolean = false) {
        if (!saveCurrentProfile()) return
        val profile = currentProfile
        if (profile == null || profile.targetPackage.isNullOrBlank()) {
            showMessage("Guardá primero un perfil vinculado a una aplicación.")
            return
        }
        if (profile.controls.isEmpty()) {
            showMessage("Agregá al menos un botón o joystick en el editor visual.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !allowWithoutNotificationPermission &&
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
            showMessage("Concedé el permiso de mostrar sobre otras aplicaciones y volvé a activar Mapper.")
            return
        }
        if (!AccessibilityTouchService.isEnabled(this)) {
            showMessage("Activá Mapper en los ajustes de Accesibilidad.")
            openAccessibilitySettings()
            return
        }

        try {
            OverlayService.start(this)
            showMessage("Mapper activado. Los controles aparecerán solo al abrir " + profile.targetPackage + ".")
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "Android no permitió iniciar Mapper.", exception)

            showMessage(exception.message ?: "Android no permitió iniciar Mapper.")
        }
    }

    private fun deactivateMapper() {
        OverlayService.stop(this)
        updateStatus()
        showMessage("Mapper desactivado.")
    }

    private fun launchExport() {
        val profile = currentProfile
        if (profile == null) {
            showMessage("Seleccioná un perfil para exportar.")
            return
        }
        if (!saveCurrentProfile()) return
        val current = currentProfile ?: return
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(
                Intent.EXTRA_TITLE,
                "mapper_" + current.name.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json"
            )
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

    @Deprecated("Se conserva compatibilidad con el selector de documentos del sistema.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return

        when (requestCode) {
            REQUEST_EXPORT -> exportProfile(uri)
            REQUEST_IMPORT -> importProfile(uri)
        }
    }

    private fun exportProfile(uri: Uri) {
        try {
            val profile = currentProfile ?: throw IllegalStateException("No hay perfil seleccionado.")
            val json = ProfileStore.serialize(profile)
            contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(json)
            } ?: throw IllegalStateException("No se pudo abrir el archivo de destino.")
            showMessage("Perfil exportado como JSON.")
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo exportar el perfil.", exception)

            showMessage(exception.message ?: "No se pudo exportar el perfil.")
        }
    }

    private fun importProfile(uri: Uri) {
        try {
            val json = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            } ?: throw IllegalStateException("No se pudo leer el archivo.")
            val imported = ProfileStore.deserialize(json)
            ProfileStore.saveProfile(this, imported)
            currentProfile = imported
            refreshProfiles(imported.name)
            showMessage("Perfil importado: " + imported.name)
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "El archivo no es un perfil válido.", exception)

            showMessage(exception.message ?: "El archivo no es un perfil válido.")
        }
    }

    @Deprecated("Se conserva el callback para compatibilidad con Android 12.")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                activateMapper()
            } else {
                showMessage("Sin permiso de notificaciones el aviso puede quedar limitado. Se intentará activar Mapper.")
                activateMapper(allowWithoutNotificationPermission = true)
            }
        }
    }

    private fun updateStatus() {
        val overlayText = if (Settings.canDrawOverlays(this)) {
            "Superposición: autorizada"
        } else {
            "Superposición: falta permiso"
        }
        val accessibilityText = if (AccessibilityTouchService.isEnabled(this)) {
            "Accesibilidad: activada"
        } else {
            "Accesibilidad: desactivada"
        }
        val activeText = if (OverlayService.isRunning()) "Mapper: activado" else "Mapper: desactivado"
        val targetText = currentProfile?.targetPackage ?: "sin aplicación vinculada"
        statusText.text = listOf(
            activeText,
            overlayText,
            accessibilityText,
            "Perfil: " + (currentProfile?.name ?: "ninguno"),
            "Aplicación: " + targetText,
            MouseInputMonitor.statusText(),
            ShizukuManager.statusText()
        ).joinToString(separator = "\n")
        errorLogText.text = DiagnosticsLog.getRecent(this)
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
