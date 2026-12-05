# ChangeLog - Mapper Moto G60S

## 2026-12-05 - Revisión y ampliación del proyecto

### Errores de compilación corregidos antes de ampliar

- Sustituida la configuración obsoleta kotlinOptions.jvmTarget por kotlin.compilerOptions.jvmTarget para Kotlin 2.3.21.
- Corregida la referencia a textAppearanceSmall en activity_main.xml, que impedía enlazar los recursos Android.
- Actualizada la acción android-actions/setup-android de v3 a v4 después de que la configuración del SDK fallara en Actions.
- Conservada la combinación AGP 8.13.2 / Gradle 8.13 / JDK 17 que superó la compilación base.
- Compilación base verificada en GitHub Actions, ejecución #10: clean assembleDebug y subida del artefacto debug completadas.

### Ampliación incluida en esta revisión

- Reemplazado el modelo de asignación puntual por controles con ID, tipo, nombre, x, y, width, height, código de tecla y botón de mouse.
- Añadido targetPackage y sensibilidad de joystick a cada perfil.
- Añadido selector de aplicaciones instaladas mediante intents Launcher y package visibility declarada.
- Añadido MappingEditorActivity y MappingEditorView para agregar, seleccionar y recolocar controles con el dedo.
- Añadidos campos de edición para nombre, tecla, mouse, posición y tamaño; captura de tecla física y prueba de toque.
- Añadido joystick WASD con sensibilidad ajustable y gestos continuos encadenados.
- Reemplazada la antigua barra flotante única por ventanas pequeñas independientes por control.
- Añadida detección de cambios de ventana para mostrar las ventanas solo sobre el paquete seleccionado.
- Añadido clic, arrastre y recolocación con mouse solo en la capa visible de Mapper, sin captura global.
- Añadida compatibilidad de lectura para perfiles JSON antiguos.
- Añadido estado del mouse y registro local de errores/advertencias visible y copiable.
- Mantenido Shizuku como opción informativa, sin convertirlo en requisito del modo básico.

### Validación de compilación

- GitHub Actions ejecución #13: SUCCESS (compilación Kotlin y empaquetado).\n- GitHub Actions ejecución #14: SUCCESS tras limitar los eventos de detección de foreground a TYPE_WINDOW_STATE_CHANGED para evitar reacciones a las ventanas flotantes de Mapper.
- Tarea ejecutada: gradle --no-daemon clean assembleDebug.
- Build debug APK: SUCCESS.
- Upload debug APK: SUCCESS.
- Artefacto final: MapperMotoG60S-debug (ID 15955305229; APK de depuración dentro del ZIP).
- Tamaño del APK extraído: 14.309.737 bytes.
- Integridad del ZIP: verificada sin errores.\n- SHA-256 del APK extraído: ae373bb5f004e464f00353e805129a0f088f865a93c9e3e2a6b97ac45a99bc9c.
- No se declara probado físicamente el comportamiento en Moto G60S, Free Fire ni otros juegos; requiere instalación y prueba real en el dispositivo.