package com.example.mapper

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.view.MotionEvent
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private lateinit var targetAppSpinner: Spinner
    private lateinit var profileSpinner: Spinner
    private lateinit var appSubtitle: TextView
    private lateinit var profileSummaryText: TextView
    private lateinit var statusText: TextView
    private lateinit var inputStatusText: TextView
    private lateinit var errorLogText: TextView
    private lateinit var shizukuInfoText: TextView


    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuManager.PERMISSION_REQUEST_CODE) {
                showMessage(
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        "Permiso de Shizuku concedido. Todavía no habilita funciones de entrada dentro de otras aplicaciones."
                    } else {
                        "Permiso de Shizuku denegado. Mapper seguirá usando su motor actual."
                    }
                )
                updateStatus()
            }
        }

    private val shizukuBinderReceivedListener = object : Shizuku.OnBinderReceivedListener {
        override fun onBinderReceived() {
            runOnUiThread { updateStatus() }
        }
    }

    private val shizukuBinderDeadListener = object : Shizuku.OnBinderDeadListener {
        override fun onBinderDead() {
            runOnUiThread { updateStatus() }
        }
    }

    private var installedApps: List<InstalledApp> = emptyList()
    private var filteredProfiles: List<MapperProfile> = emptyList()
    private var currentProfile: MapperProfile? = null
    private var selectedPackage: String? = null
    private var updatingSpinners = false
    private val inputManager: InputManager by lazy {
        getSystemService(INPUT_SERVICE) as InputManager
    }
    private val inputHandler = Handler(Looper.getMainLooper())
    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = updateStatus()
        override fun onInputDeviceRemoved(deviceId: Int) = updateStatus()
        override fun onInputDeviceChanged(deviceId: Int) = updateStatus()
    }

    override fun onStart() {
        super.onStart()
        inputManager.registerInputDeviceListener(inputDeviceListener, inputHandler)
        updateStatus()
    }

    override fun onStop() {
        inputManager.unregisterInputDeviceListener(inputDeviceListener)
        super.onStop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0 &&
            device != null &&
            !device.isVirtual &&
            event.isFromSource(InputDevice.SOURCE_KEYBOARD)
        ) {
            InputDeviceStatus.markKeyboardEvent()
            updateStatus()
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            InputDeviceStatus.markMouseEvent()
            updateStatus()
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        targetAppSpinner = findViewById(R.id.targetAppSpinner)
        profileSpinner = findViewById(R.id.profileSpinner)
        appSubtitle = findViewById(R.id.appSubtitle)
        profileSummaryText = findViewById(R.id.profileSummaryText)
        statusText = findViewById(R.id.statusText)
        inputStatusText = findViewById(R.id.inputStatusText)
        errorLogText = findViewById(R.id.errorLogText)
        shizukuInfoText = findViewById(R.id.shizukuInfoText)
        shizukuInfoText.setOnClickListener { requestShizukuPermission() }
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        Shizuku.addBinderReceivedListenerSticky(shizukuBinderReceivedListener)
        Shizuku.addBinderDeadListener(shizukuBinderDeadListener)

        findViewById<Button>(R.id.createProfileButton).setOnClickListener { showCreateProfileDialog() }
        findViewById<Button>(R.id.duplicateProfileButton).setOnClickListener { showDuplicateProfileDialog() }
        findViewById<Button>(R.id.renameProfileButton).setOnClickListener { showRenameProfileDialog() }
        findViewById<Button>(R.id.openEditorButton).setOnClickListener { openEditor() }
        findViewById<Button>(R.id.launchTargetAppButton).setOnClickListener { launchSelectedApplication() }
        findViewById<Button>(R.id.restoreProfileButton).setOnClickListener { confirmRestoreProfile() }
        findViewById<Button>(R.id.deleteProfileButton).setOnClickListener { confirmDeleteProfile() }
        findViewById<Button>(R.id.overlayPermissionButton).setOnClickListener { explainOverlayPermission() }
        findViewById<Button>(R.id.accessibilitySettingsButton).setOnClickListener { explainAccessibilityPermission() }
        findViewById<Button>(R.id.activateMapperButton).setOnClickListener { activateMapper() }
        findViewById<Button>(R.id.deactivateMapperButton).setOnClickListener { deactivateMapper() }

        findViewById<Button>(R.id.copyLogButton).setOnClickListener {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(
                ClipData.newPlainText("Mapper - diagnóstico", DiagnosticsLog.getRecent(this))
            )
            showMessage("Registro copiado.")
        }
        findViewById<Button>(R.id.clearLogButton).setOnClickListener {
            DiagnosticsLog.clear(this)
            updateStatus()
            showMessage("Registro limpiado.")
        }

        loadInstalledApps()
        configureSpinners()

        val activeProfile = ProfileStore.getActiveProfile(this)
        selectedPackage = activeProfile?.targetPackage
        selectApplicationInSpinner(selectedPackage)
        refreshProfiles(activeProfile?.id)
        updateStatus()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        Shizuku.removeBinderReceivedListener(shizukuBinderReceivedListener)
        Shizuku.removeBinderDeadListener(shizukuBinderDeadListener)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        refreshProfiles(currentProfile?.id)
        updateStatus()
    }

    private fun loadInstalledApps() {
        installedApps = listOf(InstalledApp("", "Elegí una aplicación")) +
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
        targetAppSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (updatingSpinners) return
                val app = installedApps.getOrNull(position) ?: return
                if (selectedPackage == app.packageName) return
                selectedPackage = app.packageName.takeIf { it.isNotBlank() }
                currentProfile = null
                refreshProfiles()
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }

        profileSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: android.widget.AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (updatingSpinners) return
                currentProfile = filteredProfiles.getOrNull(position)
                currentProfile?.let {
                    ProfileStore.setActiveProfile(this@MainActivity, it.id)
                }
                updateProfileSummary()
                updateStatus()
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
    }

    private fun selectApplicationInSpinner(packageName: String?) {
        val index = installedApps.indexOfFirst { it.packageName == packageName }
            .let { if (it < 0) 0 else it }
        updatingSpinners = true
        targetAppSpinner.setSelection(index)
        updatingSpinners = false
    }

    private fun refreshProfiles(preferredProfileId: String? = null) {
        val packageName = selectedPackage
        if (!packageName.isNullOrBlank()) {
            val existingProfiles = ProfileStore.getProfiles(this)
                .filter { it.targetPackage == packageName }
            if (existingProfiles.isEmpty()) {
                try {
                    val appLabel = installedApps.firstOrNull { it.packageName == packageName }?.label
                        ?.takeIf { it.isNotBlank() } ?: packageName
                    ProfileStore.saveProfile(
                        this,
                        MapperProfile(
                            name = "$appLabel · Predeterminado",
                            targetPackage = packageName
                        )
                    )
                } catch (exception: Exception) {
                    DiagnosticsLog.record(this, "ERROR", "No se pudo crear el perfil inicial.", exception)
                }
            }
        }
        filteredProfiles = if (packageName.isNullOrBlank()) {
            emptyList()
        } else {
            ProfileStore.getProfiles(this).filter { it.targetPackage == packageName }
        }

        val profileLabels = if (filteredProfiles.isEmpty()) {
            listOf("Todavía no hay perfiles")
        } else {
            filteredProfiles.map { it.name }
        }

        val preferred = preferredProfileId ?: currentProfile?.id
        val selectedForPackage = selectedPackage?.let {
            ProfileStore.getProfileForPackage(this, it)?.id
        }
        val active = ProfileStore.getActiveProfile(this)
        val preferredIndex = filteredProfiles.indexOfFirst { it.id == preferred }
        val packageIndex = filteredProfiles.indexOfFirst { it.id == selectedForPackage }
        val activeIndex = filteredProfiles.indexOfFirst { it.id == active?.id }
        val selectedIndex = when {
            preferredIndex >= 0 -> preferredIndex
            packageIndex >= 0 -> packageIndex
            activeIndex >= 0 -> activeIndex
            else -> 0
        }

        updatingSpinners = true
        profileSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            profileLabels
        ).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        if (filteredProfiles.isNotEmpty()) {
            profileSpinner.setSelection(selectedIndex)
            currentProfile = filteredProfiles[selectedIndex]
            currentProfile?.let { ProfileStore.setActiveProfile(this, it.id) }
        } else {
            profileSpinner.setSelection(0)
            currentProfile = null
        }
        updatingSpinners = false

        findViewById<Button>(R.id.duplicateProfileButton).isEnabled = currentProfile != null
        findViewById<Button>(R.id.renameProfileButton).isEnabled = currentProfile != null

        val app = installedApps.firstOrNull { it.packageName == selectedPackage }
        appSubtitle.text = when {
            app == null -> "Elegí primero una aplicación instalada."
            currentProfile != null -> app.label + " · " + app.packageName
            else -> app.label + " · Creá un perfil para empezar."
        }
        updateProfileSummary()

        updateStatus()
    }

    private fun updateProfileSummary() {
        if (!::profileSummaryText.isInitialized) return
        profileSummaryText.text = currentProfile?.let { profile ->
            val buttons = profile.controls.count { it.kind == ControlKind.BUTTON }
            val joysticks = profile.controls.count { it.kind == ControlKind.JOYSTICK }
            "Perfil: ${profile.name}\n" +
                "Controles guardados: ${profile.controls.size} · Botones: $buttons · Joystick: $joysticks\n" +
                "Sensibilidad WASD: ${(profile.joystickSensitivity * 100f).toInt()}%"
        } ?: "Todavía no hay un perfil seleccionado para esta aplicación."
    }

    private fun showCreateProfileDialog() {
        val app = selectedApp()
        if (app == null) {
            showMessage("Elegí una aplicación instalada primero.")
            return
        }

        val nameInput = EditText(this).apply {
            hint = "Nombre del perfil"
            setSingleLine(true)
            setText(app.label + " · Perfil")
            setSelection(text.length)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }

        AlertDialog.Builder(this)
            .setTitle("Crear perfil")
            .setMessage("Este perfil quedará guardado en Mapper y vinculado a " + app.label + ".")
            .setView(nameInput)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Crear") { _, _ ->
                val name = nameInput.text.toString().trim()
                if (name.isBlank()) {
                    showMessage("Escribí un nombre para el perfil.")
                    return@setPositiveButton
                }
                val duplicate = ProfileStore.getProfiles(this).any {
                    it.targetPackage == app.packageName && it.name.equals(name, ignoreCase = true)
                }
                if (duplicate) {
                    showMessage("Ya existe un perfil con ese nombre para esta aplicación.")
                    return@setPositiveButton
                }
                try {
                    val created = MapperProfile(name = name, targetPackage = app.packageName)
                    ProfileStore.saveProfile(this, created)
                    refreshProfiles(created.id)
                    showMessage("Perfil creado. Ahora abrí el editor visual.")
                } catch (exception: Exception) {
                    DiagnosticsLog.record(this, "ERROR", "No se pudo crear el perfil.", exception)
                    showMessage(exception.message ?: "No se pudo crear el perfil.")
                }
            }
            .show()
            .window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }

    private fun showDuplicateProfileDialog() {
        val source = currentProfile
        if (source == null) {
            showMessage("Seleccioná un perfil primero.")
            return
        }

        val nameInput = EditText(this).apply {
            hint = "Nombre de la copia"
            setSingleLine(true)
            setText(source.name + " copia")
            setSelection(text.length)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }

        AlertDialog.Builder(this)
            .setTitle("Duplicar perfil")
            .setMessage(
                "Se copiarán los controles, posiciones, asignaciones y sensibilidad. " +
                    "La copia quedará vinculada a la misma aplicación, con identificadores independientes."
            )
            .setView(nameInput)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Duplicar") { _, _ ->
                try {
                    val duplicate = ProfileStore.duplicateProfile(
                        this,
                        source.id,
                        nameInput.text.toString()
                    )
                    currentProfile = duplicate
                    refreshProfiles(duplicate.id)
                    OverlayService.refreshIfRunning()
                    showMessage("Perfil duplicado. La copia ya está guardada en Mapper.")
                } catch (exception: Exception) {
                    DiagnosticsLog.record(this, "ERROR", "No se pudo duplicar el perfil.", exception)
                    showMessage(exception.message ?: "No se pudo duplicar el perfil.")
                }
            }
            .show()
            .window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }

    private fun showRenameProfileDialog() {
        val source = currentProfile
        if (source == null) {
            showMessage("Seleccioná un perfil primero.")
            return
        }

        val nameInput = EditText(this).apply {
            hint = "Nombre del perfil"
            setSingleLine(true)
            setText(source.name)
            setSelection(text.length)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }

        AlertDialog.Builder(this)
            .setTitle("Renombrar perfil")
            .setMessage("Se conservarán el identificador, la aplicación y todos los controles guardados.")
            .setView(nameInput)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar nombre") { _, _ ->
                try {
                    val renamed = ProfileStore.renameProfile(
                        this,
                        source.id,
                        nameInput.text.toString()
                    )
                    currentProfile = renamed
                    refreshProfiles(renamed.id)
                    OverlayService.refreshIfRunning()
                    showMessage("Nombre actualizado. Los controles no cambiaron.")
                } catch (exception: Exception) {
                    DiagnosticsLog.record(this, "ERROR", "No se pudo renombrar el perfil.", exception)
                    showMessage(exception.message ?: "No se pudo renombrar el perfil.")
                }
            }
            .show()
            .window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }

    private fun openEditor() {
        val profile = currentProfile
        if (profile == null) {
            showMessage("Elegí una aplicación y creá o seleccioná un perfil.")
            return
        }
        try {
            startActivity(
                Intent(this, MappingEditorActivity::class.java)
                    .putExtra(MappingEditorActivity.EXTRA_PROFILE_ID, profile.id)
            )
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo abrir el editor visual.", exception)
            AlertDialog.Builder(this)
                .setTitle("No se pudo abrir el editor")
                .setMessage("Mapper encontró un problema al abrir el editor. El error quedó guardado en Diagnóstico.\n\n${exception.localizedMessage ?: exception.javaClass.simpleName}")
                .setPositiveButton("Entendido", null)
                .show()
        }
    }

    private fun launchSelectedApplication() {
        val app = selectedApp()
        if (app == null) {
            showMessage("Primero elegí una aplicación instalada.")
            return
        }
        val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName)
        if (launchIntent == null) {
            showMessage("Android no ofrece un acceso directo para abrir ${app.label}.")
            DiagnosticsLog.record(this, "WARN", "No hay actividad de inicio para ${app.packageName}.")
            return
        }
        try {
            startActivity(launchIntent)
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "No se pudo abrir ${app.label}.", exception)
            showMessage("No se pudo abrir la aplicación: ${exception.localizedMessage ?: "error desconocido"}")
        }
    }

    private fun confirmRestoreProfile() {
        val profile = currentProfile
        if (profile == null) {
            showMessage("Seleccioná un perfil primero.")
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Restaurar perfil")
            .setMessage(
                "Se quitarán todos los botones y asignaciones de este perfil y la sensibilidad volverá al 72%. " +
                    "La aplicación vinculada y el nombre se conservarán."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Restaurar") { _, _ ->
                try {
                    val restored = ProfileStore.restoreProfile(this, profile.id)
                    currentProfile = restored
                    refreshProfiles(restored?.id)
                    OverlayService.refreshIfRunning()
                    showMessage("Perfil restaurado.")
                } catch (exception: Exception) {
                    DiagnosticsLog.record(this, "ERROR", "No se pudo restaurar el perfil.", exception)
                    showMessage(exception.message ?: "No se pudo restaurar el perfil.")
                }
            }
            .show()
    }

    private fun confirmDeleteProfile() {
        val profile = currentProfile
        if (profile == null) {
            showMessage("Seleccioná un perfil primero.")
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Eliminar perfil")
            .setMessage("Se eliminarán este perfil y todos sus controles guardados. Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ ->
                ProfileStore.deleteProfile(this, profile.id)
                currentProfile = null
                refreshProfiles()
                OverlayService.refreshIfRunning()
                showMessage("Perfil eliminado.")
            }
            .show()
    }

    private fun explainOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            showMessage("La superposición ya está autorizada.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Permitir controles flotantes")
            .setMessage(
                "Mapper necesita mostrar los botones configurados encima de la aplicación elegida. " +
                    "Los controles se ocultan al salir de esa aplicación. Android te pedirá autorizarlo en Ajustes."
            )
            .setNegativeButton("Ahora no", null)
            .setPositiveButton("Abrir ajustes") { _, _ ->
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + packageName)
                    )
                )
            }
            .show()
    }

    private fun requestShizukuPermission() {
        when {
            !ShizukuManager.isAvailable() -> {
                AlertDialog.Builder(this)
                    .setTitle("Shizuku no está iniciado")
                    .setMessage(
                        "Abrí la aplicación Shizuku e iniciá su servidor mediante Depuración inalámbrica. " +
                            "Mapper no puede iniciar ese servidor silenciosamente."
                    )
                    .setPositiveButton("Entendido", null)
                    .show()
            }
            ShizukuManager.hasPermission() -> {
                showMessage("Mapper ya tiene autorización de Shizuku. El motor de entrada actual todavía no utiliza esa autorización.")
            }
            !ShizukuManager.requestPermission() -> {
                showMessage("No se pudo solicitar el permiso de Shizuku. Revisá que su servidor esté activo.")
            }
            else -> {
                showMessage("Solicitud de permiso enviada a Shizuku. Confirmá el diálogo del sistema.")
            }
        }
    }

    private fun explainAccessibilityPermission() {
        if (AccessibilityTouchService.isEnabled(this)) {
            showMessage("Accesibilidad ya está activada.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Activar Accesibilidad")
            .setMessage(
                "Mapper utiliza Accesibilidad para recibir las teclas físicas que Android permita filtrar, " +
                    "detectar qué aplicación está abierta y enviar los toques que configuraste. " +
                    "No lee contraseñas, textos ni contenido de otras aplicaciones. Tenés que habilitar Mapper manualmente."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Abrir Accesibilidad") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .show()
    }

    private fun activateMapper() {
        val profile = currentProfile
        if (profile == null || profile.targetPackage.isNullOrBlank()) {
            showMessage("Elegí una aplicación y un perfil primero.")
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            explainOverlayPermission()
            return
        }
        if (!AccessibilityTouchService.isEnabled(this)) {
            explainAccessibilityPermission()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            explainNotificationPermission()
            return
        }

        startOverlayService(profile)
    }

    private fun explainNotificationPermission() {
        AlertDialog.Builder(this)
            .setTitle("Notificación de Mapper")
            .setMessage(
                "Mapper muestra una notificación persistente mientras los controles están activos. " +
                    "En Android 13 o posterior podés permitir las notificaciones o continuar sin mostrarlas en la bandeja."
            )
            .setNegativeButton("Continuar sin permiso") { _, _ ->
                startOverlayService(currentProfile)
            }
            .setPositiveButton("Permitir") { _, _ ->
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_NOTIFICATIONS
                )
            }
            .show()
    }

    private fun startOverlayService(profile: MapperProfile?) {
        if (profile == null) return
        try {
            ProfileStore.setActiveProfile(this, profile.id)
            OverlayService.start(this)
            showMessage("Mapper está activado. Volvé a esta pantalla y tocá «Abrir aplicación seleccionada». Los controles aparecerán cuando Android detecte esa aplicación en primer plano.")
        } catch (exception: Exception) {
            DiagnosticsLog.record(this, "ERROR", "Android no permitió iniciar Mapper.", exception)
            showMessage(exception.message ?: "Android no permitió iniciar Mapper.")
        }
    }

    private fun deactivateMapper() {
        OverlayService.stop(this)
        AccessibilityTouchService.getInstance()?.stopMappingInput()
        updateStatus()
        showMessage("Mapper desactivado. Se detuvieron las asignaciones activas.")
    }

    @Deprecated("Se conserva el callback de permisos compatible con Android 12+.")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                startOverlayService(currentProfile)
            } else {
                showMessage("Notificaciones no autorizadas. Mapper seguirá funcionando con el aviso limitado por Android.")
                startOverlayService(currentProfile)
            }
        }
    }

    private fun selectedApp(): InstalledApp? {
        return installedApps.getOrNull(targetAppSpinner.selectedItemPosition)
            ?.takeIf { it.packageName.isNotBlank() }
    }

    private fun updateStatus() {
        val profile = currentProfile
        val activeText = if (OverlayService.isRunning()) {
            "Mapper: ACTIVADO"
        } else {
            "Mapper: desactivado"
        }
        val overlayText = if (Settings.canDrawOverlays(this)) {
            "Superposición: autorizada"
        } else {
            "Superposición: falta autorización"
        }
        val accessibilityText = if (AccessibilityTouchService.isEnabled(this)) {
            "Accesibilidad: activada (motor actual)"
        } else {
            "Accesibilidad: pendiente (requerida por el motor actual)"
        }
        val shizukuStatus = ShizukuManager.statusText()
        shizukuInfoText.text = "$shizukuStatus\nTocá aquí para solicitar autorización. Shizuku todavía no reemplaza el motor de entrada."
        statusText.text = listOf(
            activeText,
            "Perfil: " + (profile?.name ?: "ninguno seleccionado"),
            "Aplicación: " + (profile?.targetPackage ?: "ninguna"),
            overlayText,
            accessibilityText,
            shizukuStatus
        ).joinToString("\n")
        inputStatusText.text = InputDeviceStatus.statusText()
        errorLogText.text = DiagnosticsLog.getRecent(this)
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        updateStatus()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val REQUEST_NOTIFICATIONS = 5101
    }
}
