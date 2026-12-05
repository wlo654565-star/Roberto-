# Mapper Moto G60S

Aplicación Android orientada a perfiles de teclado y controles flotantes.

## Tecnologías

- Android 12 (API 31) mínimo.
- Kotlin 2.3.21 y JDK 17.
- Android Gradle Plugin 8.13.2 y Gradle 8.13.
- Compile SDK 36 y Target SDK 35.
- Material 3 XML.
- Shizuku API 13.1.5 opcional.

## Funciones

- Crear y guardar perfiles locales.
- Asignar una tecla de teclado físico a una posición X/Y de la pantalla.
- Recibir teclas mediante AccessibilityService, cuando Android las entrega al servicio.
- Enviar toques mediante AccessibilityService.dispatchGesture.
- Mostrar un panel flotante movible con hasta cuatro botones para activar las primeras cuatro asignaciones del perfil.
- Importar y exportar perfiles JSON mediante el selector de archivos de Android.
- Consultar y solicitar autorización de Shizuku de forma opcional. Esta versión no ejecuta comandos privilegiados con Shizuku.

## Instalación y permisos

1. Instalá la aplicación y abrila.
2. Creá un perfil y agregá asignaciones. Para la tecla A, por ejemplo, el código Android es 29.
3. Definí X e Y como porcentajes de la pantalla, entre 0 y 100.
4. Concedé el permiso de superposición desde la pantalla correspondiente.
5. Habilitá Mapper en Ajustes > Accesibilidad.
6. Volvé a la app e iniciá los controles flotantes.
7. Arrastrá la etiqueta Mapper para mover el panel. Pulsá cualquiera de los botones para enviar el toque configurado.

Para Android 13 y posteriores se solicita permiso de notificaciones al iniciar el panel flotante.

## Códigos de ejemplo

| Tecla | Código |
|---|---:|
| A | 29 |
| B | 30 |
| W | 51 |
| S | 47 |
| D | 32 |
| Espacio | 62 |
| Enter | 66 |

Las coordenadas se calculan como porcentaje del área de pantalla. Hay que ajustarlas al diseño y orientación de cada aplicación.

## Límites técnicos

- El filtrado global de teclado depende de Android, del fabricante y de que el evento llegue al servicio de Accesibilidad.
- Una aplicación normal no puede capturar de forma universal cada movimiento y clic del mouse dentro de todas las demás aplicaciones. El mouse puede accionar el propio panel flotante cuando Android entrega ese evento a la superposición; no se garantiza remapeo global del mouse.
- Algunas aplicaciones, juegos y ventanas seguras pueden bloquear los gestos.
- No se usa root ni se evaden mecanismos anti-cheat.
- Shizuku es opcional y su permiso no otorga una capacidad universal para inyectar entradas.

## Compilación

Abrí el proyecto en Android Studio con JDK 17 e instalá Android SDK Platform 36 y Build Tools 36.0.0.

Con Gradle 8.13 instalado:

    gradle --no-daemon clean assembleDebug

El APK queda en:

    app/build/outputs/apk/debug/app-debug.apk

El repositorio no incluye el binario del Gradle Wrapper. Para generarlo desde una terminal que tenga Gradle 8.13:

    gradle wrapper --gradle-version 8.13

## GitHub Actions

El workflow ubicado en .github/workflows/build.yml compila el APK debug en cada push a main, pull request o ejecución manual. El artefacto MapperMotoG60S-debug se conserva durante 14 días tras una compilación correcta.

## Privacidad

Los perfiles se guardan localmente en el almacenamiento privado de la app. No se envían a servidores. El servicio de Accesibilidad se limita al filtrado de entrada permitido y al despacho de las coordenadas configuradas; no lee contenido ni textos de las otras aplicaciones.
