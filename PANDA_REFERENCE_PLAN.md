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


---

# 11. Nuevo plan maestro: Mapper con editor dentro del juego y motor Shizuku

Fecha: 2026-12-06  
Este apartado **reemplaza como objetivo de producto** el flujo anterior de editor externo y activación mediante Accesibilidad. Las fases anteriores quedan como historial, no como definición final de UX.

## 11.1 Objetivo exacto

Mapper debe abrirse una vez para elegir la aplicación destino y activar el servicio. Después, el usuario entra al juego y configura los controles **sobre la pantalla real del juego**, sin exportar ni importar perfiles.

Flujo deseado:
1. Abrir Mapper.
2. Elegir el juego. Si todavía no existe perfil, Mapper crea uno vacío automáticamente.
3. Activar Shizuku y conceder permiso a Mapper.
4. Autorizar la superposición de Android (permiso especial del sistema, separado de Shizuku).
5. Activar Mapper aunque el perfil todavía no tenga controles.
6. Abrir el juego.
7. Abrir el panel flotante de Mapper dentro del juego.
8. Tocar dos veces una posición para crear un botón allí, o elegir joystick.
9. Pulsar una tecla física; el editor aprende esa tecla y la muestra sobre el botón (por ejemplo, K).
10. Guardar automáticamente el perfil asociado al paquete del juego.
11. Cerrar el panel y probar el mapeo.

No debe ser obligatorio crear un control antes de activar Mapper. El perfil vacío es un estado válido.

## 11.2 Análisis de referencia y hechos

APK de referencia ya registrado en este repositorio:
- `Panda+Mouse+Pro+9.2+(MACRO)+(1).apk`
- Paquete `com.panda.mouse`, versión 9.2, versionCode 920, minSdk 23, targetSdk 35.
- El manifiesto y los DEX muestran áreas de activación/proceso, superposición, cursor, aplicaciones, keymaps y gestión de entradas.
- El binario no contiene el proyecto fuente Kotlin/Java original. Los nombres de componentes no prueban por sí solos su implementación ni garantizan compatibilidad con cada juego.

Investigación técnica completada:
- Shizuku permite que un UserService se ejecute con identidad shell ADB (UID 2000) cuando el servidor se inició mediante ADB/Wireless Debugging.
- Shizuku requiere autorización explícita del usuario y el servidor puede necesitar reiniciarse tras reiniciar el teléfono.
- El permiso de superposición sigue siendo un permiso especial independiente.
- Las ventanas overlay normales no reciben foco en Android 10+, por lo que el editor no puede aprender teclas globales directamente desde su ventana.
- Android 12 restringe los toques que atraviesan superposiciones no confiables. La entrega de entradas al juego debe hacerse por una ruta de entrada autorizada, no suponiendo que un overlay transparente las atraviesa.
- AccessibilityService no es necesario para el diseño objetivo y se retirará cuando el reemplazo de detección de aplicación en primer plano y de entrada esté implementado y probado.
- El acceso a dispositivos `/dev/input/event*`, la inyección de eventos, SELinux y las políticas OEM deben verificarse en el Moto G60S. Shizuku no garantiza por sí solo que todos esos recursos estén disponibles.
- Si un juego oculta las superposiciones con sus políticas de ventana, el editor flotante puede no mostrarse. No se intentará eludir esa protección.

## 11.3 Arquitectura objetivo

### A. Activación Shizuku
- Shizuku será el mecanismo requerido para activar el motor de entrada.
- Comprobar servidor activo, UID del servidor, permiso de Mapper y disponibilidad del UserService.
- Solicitar autorización Shizuku con su API oficial.
- Mostrar estados claros: servidor detenido, permiso pendiente, permiso concedido, servicio listo o capacidad no disponible.
- No ejecutar comandos ocultos ni iniciar Shizuku silenciosamente. El usuario inicia el servidor desde la aplicación Shizuku mediante depuración inalámbrica de Android.
- Tras reiniciar el teléfono, mostrar que Shizuku debe volver a iniciarse si el sistema lo requiere.

### B. Detección de aplicación activa
- Sustituir la dependencia de `AccessibilityTouchService.foregroundPackage`.
- Evaluar una fuente de primer plano disponible mediante el proceso autorizado de Shizuku o una alternativa Android documentada.
- No usar permisos de Accesibilidad para detectar la app.
- Si el paquete activo no se puede determinar de forma fiable, ocultar controles y mostrar un estado de diagnóstico; nunca mostrar el perfil de otro juego.

### C. Motor de entrada autorizado
- Separar captura física, traducción de asignaciones e inyección de eventos.
- Verificar capacidades antes de activar: lectura de teclado, botones del mouse, rueda y disponibilidad de inyección.
- Usar únicamente APIs/servicios autorizados y documentados para el dispositivo.
- Los eventos táctiles virtuales deben mantener secuencias correctas DOWN/MOVE/UP y punteros independientes para joystick y botones simultáneos.
- Limpiar todos los estados de teclas/punteros cuando se desactive Mapper, cambie la app, se pause el juego o se desconecte el dispositivo.
- No añadir macros, repetición automática, turbo, automatización de combate, evasión de anti-cheat, ocultamiento ni alteración de protecciones.
- No afirmar compatibilidad con Free Fire ni con ningún juego hasta completar pruebas físicas y respetar las reglas del editor del juego.

### D. Editor flotante in-game
- Crear un panel lateral plegable que se abra sobre el juego.
- Herramientas: añadir botón, añadir joystick, seleccionar/mover, cambiar tamaño, eliminar, guardar y cerrar.
- Doble toque sobre el área del juego: insertar botón en la coordenada tocada.
- Al insertar un botón, entrar inmediatamente en modo de aprendizaje de tecla física; la tecla capturada se convierte en la etiqueta visible.
- Añadir botón de mouse mediante aprendizaje explícito.
- Añadir joystick WASD con centro, radio y sensibilidad editables.
- Mantener una capa visual distinta del canal de entrada para que el panel de edición no robe el foco permanentemente.
- Guardar automáticamente por paquete y perfil; no habrá paso obligatorio de exportación/importación.

### E. Diseño visual
- Rediseñar inicio como pantalla breve: juego elegido, estado Shizuku, estado superposición y botón Activar/Desactivar.
- Quitar tarjetas de diagnóstico extensas del flujo principal; conservar diagnóstico dentro de una sección avanzada.
- Eliminar textos que sugieran que se debe editar fuera del juego.
- En juego, usar un botón flotante pequeño para abrir/cerrar el panel y un panel lateral compacto.
- Controles visibles sobre el juego con etiquetas de tecla legibles, transparencia configurable y tamaños ajustables.

## 11.4 Plan de implementación y criterios de aceptación

**Fase A — Base Shizuku y eliminación de Accesibilidad**
- Integrar el UserService y el ciclo de permisos Shizuku.
- Eliminar el requisito de activar AccessibilityService.
- Mantener permiso de superposición y notificación/foreground service donde Android lo exija.
- Aceptación: Mapper muestra el estado real de Shizuku y no abre Ajustes de Accesibilidad.

**Fase B — Capacidades de entrada**
- Implementar pruebas de capacidad para el Moto G60S: enumeración/lectura de entradas físicas y disponibilidad de inyección.
- No activar un motor parcial como si fuera completo.
- Aceptación: informe de capacidades por dispositivo y pruebas unitarias del parser/traductor.

**Fase C — Editor flotante**
- Implementar panel lateral, doble toque para insertar, selección, arrastre, tamaño y aprendizaje de tecla.
- Aceptación: crear y mover controles sin salir del juego y ver la tecla capturada sobre cada control.

**Fase D — Mapeo y joystick**
- Conectar asignaciones al motor autorizado; soportar botones individuales y joystick WASD multitáctil.
- Aceptación: eventos DOWN/MOVE/UP correctos, sin teclas pegadas al cambiar de app o desactivar.

**Fase E — Persistencia y acabado**
- Guardado automático por paquete, restauración al volver al mismo juego y rediseño de inicio.
- Aceptación: cerrar/reabrir Mapper conserva el layout y no requiere exportación/importación.

**Fase F — Verificación**
- Ejecutar pruebas unitarias y compilación en GitHub Actions.
- Instalar en Moto G60S Android 12 y verificar con una aplicación de prueba no competitiva antes de evaluar un juego.
- Documentar por separado cada capacidad no disponible por OEM, Android o política de la aplicación objetivo.

## 11.5 Restricciones técnicas que no se deben ocultar

- Shizuku no equivale a root y sus permisos dependen de la sesión ADB.
- La superposición requiere autorización independiente de Android.
- La lectura de eventos globales y la inyección pueden fallar por permisos Linux, SELinux, firmware o cambios de API.
- Un overlay puede ser ocultado por la app destino o restringido por Android 12.
- No se puede prometer que cualquier juego acepte entradas sintetizadas ni que permita overlays.
- Si el dispositivo no ofrece una ruta autorizada para una capacidad, se informa como no compatible; no se sustituye por Accesibilidad ni se evade la protección del juego.


## 10. Iteración de estado flotante y Shizuku

Commits de implementación:
- 421245a7f7bf33646f8a0c2bb578f8056bfbeff8: listeners de permiso y ciclo de vida del binder de Shizuku.
- 50d8b572a7545f39d1398e502210c5ac6d2ded1b: constante pública del código de solicitud.
- f040a8cd861a9eae3b7e888069a3df0d63015800: activar compilación CI para la rama de trabajo.

Implementado:
- La pantalla principal actualiza el estado cuando Shizuku conecta o pierde el binder.
- Se procesa el resultado de concesión/denegación de permiso y se retiran los listeners al destruir la actividad.
- La compilación de la rama se ejecuta en cada push.
- La superposición muestra una etiqueta pasiva de estado para el perfil activo. Si el perfil está vacío, informa explícitamente "perfil vacío" en lugar de dejar al usuario sin indicación visual.

Verificación:
- GitHub Actions run 47588629281 para commit f040a8cd861a9eae3b7e888069a3df0d63015800: success.
- La etiqueta pasiva se añadió después de esa ejecución y requiere una nueva compilación.
- No se ha verificado en el Moto G60S físico.

Pendiente o fuera de alcance:
- Un editor interactivo dentro de otra aplicación y captura global/inyección de entradas no se implementan en esta iteración. Android limita el foco y el paso de eventos de ventanas superpuestas; no se afirmará compatibilidad sin pruebas específicas.
- Shizuku sigue siendo únicamente estado/permisos; no se ejecuta un servicio privilegiado ni se usa para inyectar eventos.
- La sustitución de Accesibilidad no está implementada. El motor existente sigue dependiendo de ella.
- Las funciones de automatización de combate, macros o evasión quedan fuera del alcance.


## 12. Endurecimiento del estado flotante

- La etiqueta de estado usa una función pura compartida y probada: diferencia perfil vacío de perfil con controles, sanea nombres vacíos y cantidades negativas.
- El ancho del estado flotante se limita al espacio disponible y nunca queda en cero o negativo en pantallas estrechas.
- Se añadieron pruebas unitarias para texto, saneamiento y límites de ancho.
- Esta mejora solo afecta a la presentación pasiva; no añade captura ni inyección de entradas.
