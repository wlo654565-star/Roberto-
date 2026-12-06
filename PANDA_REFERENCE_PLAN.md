# Análisis de Panda Mouse Pro 9.2 y plan de evolución para Mapper

Fecha de análisis: 2026-12-05
Repositorio destino: `wlo654565-star/Roberto-`
Rama de referencia: `main`
APK analizado: `Panda+Mouse+Pro+9.2+(MACRO)+(1).apk`

## 1. Identificación comprobada del APK

Datos leídos directamente del AndroidManifest binario del archivo:

- Paquete: `com.panda.mouse`
- Versión: `9.2`
- `versionCode`: `920`
- SDK mínimo: API 23
- SDK objetivo: API 35
- SDK de compilación declarado: API 36

El manifiesto declara pantallas separadas para inicio, alta de aplicación, gestión de keymaps, cursor, superposición, conexión, activación, proceso/ADB y acceso al módulo de macros. Los nombres de componentes demuestran que existen esas áreas de la aplicación; por sí solos no demuestran que una función concreta sea compatible con todos los teléfonos.

Permisos y componentes relevantes observados en el manifiesto:

- Superposición del sistema y servicio en primer plano de tipo `specialUse`.
- Notificaciones, bloqueo de suspensión y exclusión opcional de optimización de batería.
- Red, estado de red/Wi-Fi y permisos Bluetooth.
- Lectura de almacenamiento externo heredada.
- Integración declarada con Shizuku y un servicio de emparejamiento ADB inalámbrico.
- Componentes de proceso/servicio y proveedor adicionales.

El archivo contiene tres DEX principales, un DEX adicional empaquetado en assets, bibliotecas nativas y recursos auxiliares de activación. No contiene el proyecto fuente Kotlin/Java original. Por eso este análisis es una auditoría estática del binario, no una reconstrucción completa de su comportamiento en ejecución.

## 2. Qué se puede tomar como referencia

Hallazgos directos del APK:

- La gestión de aplicaciones y keymaps está separada en pantallas.
- Existe una zona de configuración de cursor.
- Existe una zona de configuración de superposición.
- El modelo interno distingue información de asignación de teclado, mouse, joystick y gestos.
- Hay componentes propios para estado de conexión, activación y proceso.
- Hay un subsistema de macros identificado por componentes y clases; el APK que se entregó no incluye su código fuente legible como proyecto mantenible.

Interpretación para Mapper:

- La mejor mejora portable es un administrador de distribuciones/keymaps por aplicación: conservar perfiles independientes, duplicarlos y renombrarlos sin perder sus controles.
- El editor visual y la superposición de Mapper ya cumplen una parte importante del flujo básico.
- Las funciones que dependan de código nativo propietario, procesos externos privilegiados, inyección en otras aplicaciones o captura global de eventos no se deben copiar.
- La presencia de Shizuku o ADB en el APK de referencia no demuestra que esas vías sean necesarias para Mapper ni que sean apropiadas para este proyecto.
- No se debe prometer control de movimiento relativo del mouse fuera de las ventanas que Android entrega a Mapper. La cámara/apuntado sigue fuera de alcance.

## 3. Comparación con el estado actual de Mapper

La versión actual de Mapper ya contiene:

- Perfiles vinculados a paquetes de aplicaciones.
- Selección recordada por paquete.
- Editor visual de botones y joystick WASD.
- Superposición filtrada por la aplicación en primer plano.
- Asignación explícita de teclas físicas y botones del mouse cuando Android entrega esos eventos.
- Cancelación y timeout de captura.
- Guardado privado mediante `SharedPreferences`.
- Diagnóstico local.
- Flujo explícito de activación de Mapper antes de abrir manualmente la aplicación destino.

Limitaciones actuales que se mantienen:

- No existe captura global de mouse o teclado que Android no entregue a Mapper.
- No existe movimiento relativo del mouse para cámara/apuntado.
- No se porta el motor nativo ni la activación privilegiada del APK de referencia.
- La compatibilidad con juegos concretos debe probarse físicamente; una compilación verde no lo demuestra.

## 4. Plan de implementación en Mapper

### Fase 1: administración segura de perfiles/keymaps

Implementar:

1. Duplicar el perfil seleccionado para la misma aplicación.
2. Al duplicar, generar un identificador nuevo para el perfil y para cada control, conservar el paquete destino, nombres de controles, posiciones, tamaños, asignaciones y sensibilidad.
3. Renombrar el perfil seleccionado sin cambiar su identidad ni perder controles.
4. Rechazar nombres vacíos o repetidos dentro de la misma aplicación.
5. Guardar automáticamente en el almacenamiento privado.
6. Mantener la confirmación al eliminar y las reglas actuales de validación.

Pruebas:

- Duplicar conserva la configuración, pero usa IDs nuevos.
- La copia mantiene el paquete correcto.
- Renombrar conserva el ID y los controles.
- No se permiten nombres duplicados en el mismo paquete.
- Se permiten nombres iguales en paquetes diferentes.
- Ejecutar `clean testDebugUnitTest assembleDebug` en Actions.

### Fase 2: pulido del editor

Después de que Fase 1 pase:

- Mejorar etiquetas y resumen del perfil seleccionado.
- Mostrar de forma más clara el nombre de la aplicación destino.
- Mantener el lienzo proporcional y recalculado al cambiar orientación.
- Conservar captura únicamente en primer plano y con timeout.

### Fase 3: evaluación de entradas

- Evaluar eventos de rueda del mouse solo si Android los entrega a una ventana Mapper.
- No presentar una prueba hecha sobre un control flotante como captura global.
- No habilitar cámara/apuntado ni simular movimiento relativo.

### Fuera de alcance de este plan

No portar el subsistema nativo/DEX de activación del APK de referencia, procesos de inyección, acceso root, evasión u ocultamiento, ni automatizaciones destinadas a alterar mecánicas de combate o a repetir acciones de forma automática. Tampoco se afirmará compatibilidad con Free Fire sin una prueba física real.

## 5. Orden de trabajo y criterio de aceptación

1. Guardar este plan en el repositorio antes de modificar código.
2. Implementar Fase 1 en cambios pequeños.
3. Añadir pruebas unitarias para la lógica que no requiere Android Runtime.
4. Ejecutar el workflow completo y revisar la publicación del artefacto.
5. Si la compilación pasa, revisar el commit y dejar registro del resultado.
6. La validación final en Moto G60S queda pendiente hasta que el APK se instale y pruebe físicamente.

## 6. Compatibilidad y conservación

- Mantener `namespace` y `applicationId` como `com.example.mapper`.
- Mantener el mínimo Android 12 / API 31 del proyecto actual.
- No añadir servicios de pago ni dependencia de conexión externa para la administración local.
- No reemplazar las APIs actuales de Accesibilidad y superposición por el motor propietario del APK de referencia.


## 7. Registro de implementación

### Fase 1: completada

Commit de código: `5cdfdce96f744eb9895aa0720d5d3067eef47910`.

Implementación incluida:

- Duplicar el perfil seleccionado desde la pantalla principal.
- Renombrar el perfil seleccionado sin alterar su ID ni sus controles.
- Al duplicar, crear ID nuevo para el perfil y para cada control.
- Conservar paquete destino, posiciones, tamaños, etiquetas, asignaciones y sensibilidad.
- Validar nombres vacíos, largos y repetidos dentro de la misma aplicación.
- Deshabilitar las acciones de duplicar/renombrar cuando no hay perfil seleccionado.

Pruebas añadidas:

- `duplicateProfileKeepsConfigurationButCreatesNewIdentifiers`
- `profileNameMustBeUniqueWithinTheSameApplication`
- `profileNameRejectsBlankAndOverlongValues`

Verificación GitHub Actions:

- Ejecución: #31.
- Run ID: `47584863234`.
- Resultado: `success`.
- Comando ejecutado: `gradle --no-daemon clean testDebugUnitTest assembleDebug`.
- Resultado del registro: `BUILD SUCCESSFUL in 40s`.
- Artefacto: `MapperMotoG60S-debug`.
- Artifact ID: `15960041766`.
- SHA-256 del ZIP: `b706873512d69078658c9b4d357d5acd06660d749c326b8164bcf362e859ab6a`.
- Caducidad del artefacto: 2026-12-19 23:55 UTC.

La compilación y las pruebas unitarias pasaron. No se ha probado todavía la función de duplicar/renombrar en el Moto G60S físico. Las fases 2 y 3 siguen pendientes.


## 8. Fase 2: pulido del editor - completada

Commit principal: `acdcdfddd59f7b8899c8cd8d55a31ee73ace6507`.
Ajuste adicional de selección: `7815791fbd43fb7c5feb8113bacdda45be5ba65c`.

Implementado:

- La pantalla principal muestra el nombre del perfil, cantidad total de controles, cantidad de botones, cantidad de joysticks y sensibilidad WASD.
- El resumen se actualiza al cambiar la selección de perfil, no solamente al cambiar de aplicación.
- El editor identifica la aplicación por su etiqueta y muestra el paquete destino.
- El editor resume controles, botones, joystick y sensibilidad.
- El lienzo recalcula su altura proporcional cuando cambia el ancho disponible, además del cálculo inicial al abrir la pantalla.

Verificación:

- GitHub Actions #32, Run ID `47585288244`.
- Resultado: `success`.
- `testDebugUnitTest`: success.
- `assembleDebug`: success.
- `BUILD SUCCESSFUL in 32s`.
- Artefacto publicado: ID `15960650630`.

## 9. Fase 3: evaluación de rueda del mouse - completada como diagnóstico

Commit de implementación: `e4fe69bff6e93ee7c5d5e828b1d8bc2a2f6f6fb4`.
Corrección de resumen de perfil: `7815791fbd43fb7c5feb8113bacdda45be5ba65c`.

Implementado:

- Botón de diagnóstico de rueda en el editor.
- La detección escucha `ACTION_SCROLL` de un dispositivo `SOURCE_MOUSE` únicamente cuando Android entrega el evento al lienzo de Mapper.
- Identifica rueda arriba/abajo e izquierda/derecha y admite que lleguen ambos ejes.
- Timeout de 10 segundos y cancelación manual.
- El resultado se muestra y se registra en el diagnóstico.
- La detección no crea asignaciones ni afirma captura global.

Pruebas unitarias:

- Direcciones verticales.
- Direcciones horizontales.
- Desplazamiento diagonal en ambos ejes.
- Ruido pequeño y valores cero.
- Valores no finitos.

Verificación final:

- GitHub Actions #34, Run ID `47585548732`.
- Resultado: `success`.
- Comando: `gradle --no-daemon clean testDebugUnitTest assembleDebug`.
- `:app:testDebugUnitTest`: success.
- `:app:assembleDebug`: success.
- Registro: `BUILD SUCCESSFUL in 33s`.
- Artefacto: `MapperMotoG60S-debug`.
- Artifact ID: `15960187353`.
- Tamaño ZIP: 5.378.240 bytes.
- SHA-256 del ZIP: `606e433867bb2a85cf7bf1f7ea22d9130a7832141e98c361fc4eb32ed8ef3539`.
- Vencimiento: 2026-12-20 00:02 UTC.

## 10. Límites y pruebas pendientes

- La detección de rueda está implementada como diagnóstico, no como asignación a un botón.
- No se ha confirmado todavía que el mouse OTG del Moto G60S entregue `ACTION_SCROLL` al lienzo; requiere prueba física.
- La prueba del evento en el lienzo no demuestra captura de rueda en otras aplicaciones.
- No existe movimiento relativo de mouse para cámara/apuntado.
- No se implementan macros de combate, inyección privilegiada, root, evasión u ocultamiento.
- No se ha probado Free Fire ni se afirma compatibilidad.
- El APK debug de Actions es una compilación verificada, no una prueba física del teléfono.
