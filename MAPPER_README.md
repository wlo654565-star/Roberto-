# Mapper Moto G60S

Mapper es una aplicación Android para configurar controles de teclado y botones visibles sobre una aplicación seleccionada. Está pensada para Android 12+ y teclado/mouse USB OTG.

## Estado de esta versión

- Identificador conservado: `com.example.mapper`.
- Android mínimo: 12 (API 31).
- Kotlin Gradle Plugin: 2.3.21.
- Android Gradle Plugin: 8.13.2.
- Gradle: 8.13.
- JDK: 17.
- Compile SDK: 36; target SDK: 35.
- Material Components: 1.14.0.
- Shizuku API/Provider: 13.1.5, conservados como integración opcional.

## Uso normal, sin archivos

Los perfiles se guardan dentro del almacenamiento privado de Mapper mediante `SharedPreferences` con `Context.MODE_PRIVATE`. Crear, editar, asignar, mover, cambiar sensibilidad y restaurar un perfil no necesita exportar o importar archivos. La antigua lectura del formato JSON se conserva dentro de `ProfileStore` para mantener compatibilidad interna con los datos anteriores, pero los botones de importación y exportación ya no aparecen en la aplicación.

Los perfiles tienen un identificador estable y un paquete de aplicación. Se pueden usar nombres iguales para aplicaciones diferentes. Los perfiles y los controles no se suben a ningún servidor.

## Flujo de configuración

1. Elegí la aplicación instalada.
2. Creá o seleccioná un perfil de esa aplicación.
3. Abrí el editor visual.
4. Agregá un botón o un joystick.
5. Tocá un control en el área de calibración y movelo con el dedo.
6. En un botón, pulsá `Asignar tecla` y luego una tecla del teclado físico OTG. La captura espera 10 segundos; si no recibe una tecla, muestra un aviso, registra el problema y no asigna nada.
7. Para el mouse, elegí `Capturar botón del mouse` y pulsá un botón mientras Mapper está visible. La app solo asigna lo que Android entrega a esa ventana. Si no recibe el evento en 10 segundos, avisa que no pudo detectarlo y no crea una asignación.
8. Ajustá el tamaño y la sensibilidad WASD si lo necesitás. El valor se muestra en porcentaje.
9. Los cambios se guardan automáticamente en el almacenamiento privado.

## Coordenadas

Las posiciones y dimensiones se guardan normalizadas de 0 a 1. El editor y la superposición comparten `CoordinateMapper`: `x` e `y` son la posición superior izquierda, `width` y `height` son proporciones del área de pantalla. Al cambiar orientación, las ventanas se vuelven a calcular a partir del perfil.

## Teclado y joystick

- Accesibilidad solicita `FLAG_REQUEST_FILTER_KEY_EVENTS` y filtra las teclas que Android le entrega.
- La captura de asignaciones en el editor solo acepta eventos de dispositivos físicos no virtuales identificados como teclado.
- Los botones pueden asignarse a teclas físicas distintas.
- Si existe un joystick, W/A/S/D quedan reservadas para él; no se aceptan asignaciones duplicadas.
- Al desactivar Mapper, salir de la aplicación vinculada o interrumpirse Accesibilidad, se limpian las teclas consumidas y se devuelve el joystick al centro.
- El estado distingue entre teclado detectado y eventos de teclado recibidos por Mapper.

Android o una aplicación destino pueden rechazar un gesto. Mapper registra el rechazo; no intenta eludirlo.

## Mouse

- El editor puede capturar un botón cuando Mapper está en primer plano y Android entrega `ACTION_BUTTON_PRESS` o el estado de botón correspondiente.
- La superposición puede activar una asignación y arrastrarse únicamente cuando el evento llega a una ventana visible de Mapper.
- El estado distingue mouse conectado de evento recibido por Mapper.
- No hay captura global de clics ni movimiento relativo del mouse en aplicaciones ajenas. La sensibilidad de apuntado en otro juego se marca como no disponible.
- La compatibilidad de mouse se debe probar con el dispositivo y la versión de Android reales.

## Shizuku

Shizuku permanece como dependencia opcional por compatibilidad. En esta versión no se usa para recibir teclado, mover el joystick ni inyectar entradas. El modo básico usa Accesibilidad y superposición; no necesita Shizuku ni root.

## Permisos

- **Superposición:** permite mostrar los controles por encima de la aplicación seleccionada. Mapper solicita autorización desde Ajustes después de explicar el motivo.
- **Accesibilidad:** permite recibir teclas físicas filtrables, detectar cambios de aplicación y enviar los gestos configurados. Mapper no lee contraseñas ni el contenido de otras aplicaciones.
- **Notificaciones (Android 13+):** la notificación muestra que el servicio de controles está activo. Se explica antes de solicitar el permiso; el usuario también puede continuar sin concederlo, sujeto al comportamiento de Android.

## Restaurar y eliminar

`Restaurar perfil` requiere confirmación y quita las asignaciones, conserva nombre y aplicación y devuelve la sensibilidad a 72%. `Eliminar perfil` también requiere confirmación y elimina ese perfil de los datos privados de Mapper.

## Diagnóstico

Las últimas 24 advertencias y errores se guardan localmente y se muestran en la pantalla principal. El usuario puede copiar el registro o limpiarlo. Se registran, entre otros, teclas de prueba no recibidas, gestos rechazados y fallos de superposición.

## Compilación

GitHub Actions ejecuta:

    gradle --no-daemon clean testDebugUnitTest assembleDebug

Sube el artefacto `MapperMotoG60S-debug`, que contiene `app/build/outputs/apk/debug/app-debug.apk`. Se puede descargar desde la pestaña Actions del repositorio sin usar una PC.

## Pruebas en el teléfono

1. Abrí Actions y descargá el último artefacto `MapperMotoG60S-debug` de una ejecución en verde.
2. Extraé `app-debug.apk` e instalalo en el Moto G60S. Si Android lo solicita, habilitá temporalmente instalar desde esa fuente.
3. Elegí una aplicación y creá un perfil.
4. Abrí el editor y agregá un botón. Arrastralo, pulsá `Asignar tecla` y presioná una tecla física OTG.
5. Si conectaste un mouse OTG, abrí la captura mientras Mapper está visible y pulsá un botón. Si no se recibe evento, no se crea una asignación.
6. Agregá el joystick y probá WASD en la aplicación vinculada.
7. Cambiá la sensibilidad y volvé a la pantalla principal. Reabrí el perfil para confirmar que se conservó.
8. Activá los permisos explicados, activá Mapper y abrí la aplicación elegida. Comprobá que la capa se oculte al salir de ella.
9. Ante un fallo, copiá `Diagnóstico reciente` y compartí el texto.

## Límites y prueba física

GitHub Actions ejecución #17 terminó correctamente: `testDebugUnitTest` y `assembleDebug` pasaron y se publicó el APK debug. Una compilación verde solo demuestra que el proyecto compila y sus pruebas unitarias pasan. No confirma compatibilidad en Free Fire ni en otro juego. Esa compatibilidad requiere prueba real en el Moto G60S con el teclado/mouse OTG usados. Mapper no necesita root y no evade anti-cheat ni restricciones de aplicaciones.