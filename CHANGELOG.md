# ChangeLog - Mapper Moto G60S

## Siguiente etapa - Configuración interna y editor guiado

### Almacenamiento y perfiles
- Añadido identificador estable a cada perfil; evita que perfiles con el mismo nombre en distintas aplicaciones se sobrescriban.
- Se conserva SharedPreferences privado y se guardan perfiles, controles y sensibilidad dentro de la aplicación.
- Añadidas operaciones de restaurar y eliminar por identificador.
- El formato anterior se lee para conservar perfiles existentes.
- Los botones de importación/exportación JSON dejan de formar parte del flujo principal.

### Interfaz y editor
- Rediseñada la pantalla principal con Material 3 y flujo de aplicación, perfil y editor.
- Añadidos diálogos que explican superposición, Accesibilidad y notificaciones antes de abrir Ajustes.
- Añadida pantalla de editor compacta con calibración visual, agregar botón/joystick, captura de tecla física, captura de mouse, ajuste de tamaño y sensibilidad numérica.
- Las capturas de tecla y mouse vencen a los 10 segundos sin evento: se cancela el modo, se muestra que Android no entregó la entrada y se registra una advertencia sin inventar asignaciones.
- Los cambios se guardan automáticamente en almacenamiento privado con debounce y al salir del editor.
- El editor no intenta probar gestos en su propia pantalla; informa cómo realizar la prueba real en la app vinculada.

### Teclado, mouse y seguridad
- El filtro de teclas solo realiza asignaciones cuando OverlayService está activo y el paquete objetivo está en primer plano.
- La captura de asignación valida que el evento proceda de un teclado físico no virtual.
- W/A/S/D quedan reservadas al joystick y se evitan teclas duplicadas.
- Se limpia el estado de teclado/joystick al desactivar, cambiar de app, interrumpirse Accesibilidad o destruir el servicio.
- Se puede capturar el botón de mouse recibido mientras Mapper está visible, incluidos botones compatibles adicionales de un solo bit.
- El estado diferencia dispositivo detectado de evento recibido por Mapper.
- El apuntado por movimiento relativo del mouse en otras aplicaciones se declara no disponible.
- Shizuku se conserva opcional, pero no se presenta como mecanismo de entrada activo.

### Coordenadas y rotación
- Añadido CoordinateMapper para utilizar las mismas coordenadas normalizadas en editor, pantalla y superposición.
- La vista previa usa el área completa de calibración, sin el margen interno que desalineaba posiciones.
- La capa flotante recalcula las ventanas ante cambios de configuración/orientación.

### Pruebas
- Añadidas pruebas unitarias para conversiones normalizadas, clamps, validación de paquetes, conflictos WASD y teclas duplicadas.
- GitHub Actions ejecuta `clean testDebugUnitTest assembleDebug` y sube el APK debug.

### Validación final
- GitHub Actions ejecución #16, intento 2: SUCCESS para `testDebugUnitTest`, `assembleDebug` y subida del artefacto.
- GitHub Actions ejecución #17: SUCCESS después de añadir los tiempos de espera de captura de 10 segundos.
- Comando: `gradle --no-daemon clean testDebugUnitTest assembleDebug`.
- `:app:testDebugUnitTest`: SUCCESS.
- `:app:assembleDebug`: SUCCESS.
- Subida de `MapperMotoG60S-debug`: SUCCESS.
- Artefacto final: ID 15956163413.
- APK extraído: 14.332.949 bytes.
- SHA-256 del APK final: `fee386281ade42fd0276d92e1775f901790c8872b7cc745bafa2fb8208b55030`.
- El primer intento de tests encontró errores de integración Kotlin; se corrigieron. Un intento posterior recibió HTTP 429 temporal de Maven Central al descargar JUnit y se reintentó sin cambiar las pruebas; los tests y el APK terminaron correctamente.
- Compilar y pasar pruebas unitarias no equivale a una prueba física en Moto G60S o Free Fire. Esas pruebas siguen pendientes en el dispositivo.

## 2026-12-06 - Administrador de perfiles, editor y diagnóstico de rueda

### Estabilidad de superposición
- Se agrupan los cambios de posición de los controles flotantes y se guardan con un debounce de 250 ms, evitando escribir el perfil en cada evento de movimiento.
- Se fuerza el guardado pendiente antes de cambiar el perfil activo y al destruir el servicio, para no perder el último movimiento.
- Los errores de persistencia se registran en el diagnóstico en lugar de dejar una excepción sin manejar.


- Añadido duplicado y renombrado de perfiles por aplicación, conservando configuraciones y creando IDs independientes para las copias.
- Añadida validación de nombres vacíos, demasiado largos o repetidos dentro del mismo paquete.
- La pantalla principal muestra un resumen del perfil y lo actualiza al cambiar la selección.
- El editor muestra etiqueta y paquete de la aplicación destino, cantidad de controles y sensibilidad WASD.
- La vista previa recalcula su proporción cuando cambia el ancho del lienzo.
- Añadida detección diagnóstica de rueda del mouse solo sobre el lienzo del editor, cuando Android entrega `ACTION_SCROLL`; timeout de 10 segundos y cancelación.
- La rueda se detecta únicamente para diagnóstico, sin asignar acciones ni afirmar captura global.
- Añadidas pruebas unitarias de direcciones verticales/horizontales, diagonales, ruido y valores no finitos.
- GitHub Actions #32: SUCCESS, pruebas unitarias y APK debug.
- GitHub Actions #34: SUCCESS, pruebas unitarias y APK debug final.
- Artefacto final Actions #34: ID 15960187353, SHA-256 ZIP `606e433867bb2a85cf7bf1f7ea22d9130a7832141e98c361fc4eb32ed8ef3539`.
- Prueba física en Moto G60S, rueda OTG y compatibilidad con Free Fire: pendientes.


## 2026-12-06 - Preparación de Shizuku y perfiles vacíos

- Al seleccionar una aplicación instalada sin perfiles, Mapper crea automáticamente un perfil local vacío asociado a su paquete.
- Se quitó la validación que impedía activar Mapper cuando el perfil no tenía controles.
- La pantalla principal muestra el estado real del servidor Shizuku y permite solicitar autorización tocando el estado.
- Se aclara que la autorización Shizuku todavía no sustituye el motor de entrada actual.
- Se simplificaron los textos de inicio y se dejó explícito que el editor sigue siendo externo en esta iteración.
- La superposición sigue requiriendo su permiso especial de Android.
- **No se retiró Accesibilidad:** el servicio actual todavía depende de ella para detectar la aplicación y procesar la entrada. Quitarla antes de reemplazar esas funciones rompería el comportamiento existente.
- **No se implementó inyección de entradas ni mapeo dentro de juegos.** La compilación de esta rama está pendiente de GitHub Actions y prueba física.


## Iteración Shizuku y estado flotante
- Añadidos callbacks de permiso y conexión/desconexión del binder Shizuku, con retirada de listeners al cerrar MainActivity.
- Habilitada la compilación de GitHub Actions en la rama feature.
- Añadida una etiqueta flotante pasiva para mostrar el perfil activo y el estado "perfil vacío" al activar un perfil sin controles.
- La etiqueta no recibe toques ni teclado y se retira junto con el resto de la superposición.
- Pendiente: compilar esta última modificación y probarla físicamente en Moto G60S. Shizuku no es todavía un motor de entrada y Accesibilidad sigue siendo requerida por el motor actual.


## Estado flotante: robustez y pruebas
- Extraída la generación de la etiqueta de estado a una función pura y testeable.
- Añadidos tests para perfil vacío, perfiles con controles, nombres vacíos y conteos inválidos.
- El ancho del overlay se limita al espacio visible disponible y se mantiene positivo incluso en pantallas muy estrechas.
- No cambia el comportamiento de entrada ni agrega automatización.

## 2026-12-06 - Rediseño de navegación y editor
- Se reorganizó la pantalla principal en secciones visuales: aplicación, perfil, editor, activación, dispositivos y diagnóstico.
- Se agregó el botón «Abrir aplicación seleccionada», que lanza la actividad principal de la app elegida desde el selector.
- Se aclaró el orden de uso: activar Mapper primero, abrir la aplicación desde Mapper después; para volver al editor, regresar a Mapper.
- Se agregó manejo visible de errores al abrir el editor y un mensaje guiado si el identificador de perfil ya no existe, en lugar de cerrar silenciosamente.
- Se reorganizó el editor visual en tarjetas y pasos cortos, manteniendo todos los controles y sus identificadores.
- No se añadieron funciones de captura global ni de inyección privilegiada.

## 2026-12-06 - Correcciones de cierre del editor y detección de aplicación
- Causa concreta del cierre del editor: `MappingEditorView` se declaraba solo con constructor `Context`, pero se infla desde XML y Android necesita el constructor compatible con `Context, AttributeSet`. Se añadió constructor XML con `@JvmOverloads`.
- La detección de aplicación en primer plano ahora procesa `TYPE_WINDOW_STATE_CHANGED` y `TYPE_WINDOWS_CHANGED`, y conserva el último paquete válido si Android entrega un evento sin paquete.
- Al conectar Accesibilidad se intenta obtener el paquete de la ventana activa para inicializar la detección.
- Al cambiar de aplicación o detener el servicio se limpian las teclas retenidas del mapeador.
- Se corrigió el texto de activación para indicar que el juego se abre desde «Abrir aplicación seleccionada».
- Se unificó el esquema Material 3 con contraste legible para botones, texto y superficies oscuras.
- Pendiente: prueba física en Android 12 para confirmar que Roblox/otros juegos generan eventos de ventana suficientes y que el fabricante permite la superposición.
