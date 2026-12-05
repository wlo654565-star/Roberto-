# Mapper Moto G60S

Mapeador Android de teclado físico y controles flotantes, con perfiles separados por aplicación. Está pensado para Android 12+ y para funcionar sin root. Shizuku es opcional.

## Estado del proyecto

La ampliación completa se validó en GitHub Actions, ejecución #14: gradle clean assembleDebug y subida del artefacto terminaron correctamente. El APK de depuración está publicado como MapperMotoG60S-debug. La prueba de compilación no sustituye la prueba física de teclado, mouse y gestos en el Moto G60S.

## Compatibilidad y versiones

- Android mínimo: 12 (API 31).
- applicationId: com.example.mapper (se conserva).
- Kotlin Gradle Plugin: 2.3.21.
- Android Gradle Plugin: 8.13.2.
- Gradle: 8.13.
- JDK: 17.
- Compile SDK: 36.
- Target SDK: 35.
- Material Components: 1.14.0.
- Shizuku API / Provider: 13.1.5, opcionales.

Se conservan las versiones del proyecto que ya superaron una compilación real en GitHub Actions. No se cambia el identificador de paquete.

## Funciones

### Perfiles por aplicación

- La lista de aplicaciones se obtiene de las actividades instalables con categoría Launcher, sin pedir QUERY_ALL_PACKAGES.
- Cada perfil guarda el package name de la aplicación asociada.
- Con Mapper activado, el servicio de Accesibilidad observa cambios de ventana y la capa flotante se muestra solo cuando el paquete activo coincide con un perfil.
- Al cambiar a otra aplicación, los controles se retiran.
- Si hay varios perfiles para el mismo paquete, se prioriza el perfil activo; en su defecto se toma el primero asociado.

### Editor visual

1. Seleccioná una aplicación instalada.
2. Creá o elegí un perfil.
3. Abrí Editor visual.
4. Usá + Botón o + Joystick.
5. Tocá un control en la vista previa y arrastralo con el dedo para colocarlo.
6. Editá nombre, tecla, botón del mouse, X, Y, ancho y alto.
7. Usá Capturar tecla física y presioná una tecla del teclado OTG, o escribí su código Android.
8. Elegí un botón del mouse en la lista: izquierdo, derecho o central.
9. Pulsá Probar para enviar un toque de prueba en un botón; en el joystick, la prueba de movimiento se realiza con WASD en la aplicación objetivo.
10. Eliminá controles seleccionándolos y tocando Eliminar control. Guardá el perfil.

Las coordenadas se guardan normalizadas como números entre 0 y 1, relativas al área de pantalla:

- x: borde izquierdo.
- y: borde superior.
- width: ancho.
- height: alto.

Por ejemplo, x=0.25 representa el 25% del ancho de la pantalla. El tamaño y la posición se limitan al área visible.

### Teclado y joystick

- El servicio declara FLAG_REQUEST_FILTER_KEY_EVENTS y canRequestFilterKeyEvents.
- Las teclas asignadas a botones generan un toque mediante AccessibilityService.dispatchGesture.
- El joystick virtual usa W/A/S/D: W arriba, A izquierda, S abajo y D derecha.
- La sensibilidad del joystick se puede ajustar entre 10% y 100%.
- El movimiento continuo se envía como segmentos de gesto encadenados con GestureDescription.StrokeDescription.continueStroke, manteniendo el contacto hasta soltar las teclas.
- Si el sistema o la aplicación destino cancela el gesto, Mapper registra el problema y libera el estado local del joystick.

La recepción de teclas depende del dispositivo, del fabricante, del tipo de teclado y de que Android entregue el evento al servicio.

### Mouse

- Cada control puede tener asignado un botón izquierdo, derecho o central.
- Los eventos de clic sobre una ventana visible de Mapper pueden activar ese control.
- Se admite arrastrar una ventana de control sobre la propia capa para recolocarla; la nueva posición se guarda en el perfil.
- El estado indica si Android detectó un dispositivo mouse y si Mapper recibió eventos recientes.
- Mapper no captura los clics del mouse en toda la pantalla, no intercepta entradas destinadas a otras aplicaciones y no promete compatibilidad universal.

### Perfiles JSON y compatibilidad anterior

- Importar y exportar perfiles en JSON mediante el selector de documentos de Android.
- El formato nuevo guarda targetPackage, sensibilidad y controles con x, y, width, height, keyCode y mouseButton.
- El lector conserva compatibilidad con el formato anterior que tenía mappings, keyCode, xPercent y yPercent; esos datos se migran a controles de tamaño inicial.

### Shizuku

Shizuku sigue siendo opcional. La aplicación puede consultar si está disponible y solicitar su permiso, pero el mapeo normal no depende de Shizuku. Esta versión no utiliza Shizuku para inyectar entradas ni promete capacidades adicionales de entrada.

## Permisos

### Mostrar sobre otras aplicaciones

SYSTEM_ALERT_WINDOW permite mostrar los controles flotantes. Android exige que el usuario conceda el permiso desde Ajustes.

### Accesibilidad

El usuario debe activar manualmente Mapper: teclado y controles en Ajustes > Accesibilidad. El servicio recibe las teclas físicas filtrables, detecta cambios de aplicación y envía los gestos configurados. No lee textos, contraseñas ni contenido de otras aplicaciones.

### Servicio en primer plano y notificaciones

El servicio de superposición se inicia después de pulsar Activar Mapper y muestra una notificación persistente con una acción para desactivarlo. En Android 13+ se solicita permiso de notificaciones. El modo básico también funciona sin Shizuku.

## Límites conocidos

- dispatchGesture es una función oficial de Accesibilidad, pero algunas aplicaciones, ventanas seguras o políticas del fabricante pueden cancelar o ignorar gestos.
- Juegos con protecciones propias pueden bloquear el filtrado o los gestos. No se desactivan ni evaden esas protecciones.
- No se ha realizado una prueba física en un Moto G60S con Free Fire en esta tarea. La compatibilidad con ese juego no está confirmada.
- El mouse solo está disponible en las ventanas flotantes de Mapper cuando Android les entrega el evento.
- El joystick WASD requiere que el teclado físico entregue correctamente los eventos de pulsación y liberación.
- Los botones flotantes se colocan usando el área de pantalla reportada por Android; barras del sistema, recortes, rotación o resoluciones especiales pueden requerir calibración.

## Compilar con GitHub Actions

El workflow está en .github/workflows/build.yml. Se ejecuta al hacer push a main, al abrir un pull request contra main o manualmente desde Actions.

La tarea principal es:

    gradle --no-daemon clean assembleDebug

El artefacto generado se llama MapperMotoG60S-debug y contiene:

    app/build/outputs/apk/debug/app-debug.apk

GitHub conserva ese artefacto por 14 días.

## Probar desde Android sin PC

1. Abrí el repositorio y entrá en la pestaña Actions.
2. Abrí la ejecución más reciente del workflow Android build.
3. Confirmá que el trabajo build terminó en verde.
4. En Artifacts, descargá MapperMotoG60S-debug.
5. Abrí el ZIP desde Archivos y extraé app-debug.apk.
6. Abrí el APK. Android puede pedir habilitar temporalmente Instalar apps desconocidas para la aplicación Archivos o el navegador que lo descargó.
7. Iniciá Mapper, elegí una app instalada y creá un perfil para ella.
8. Concedé el permiso de superposición y activá el servicio de Mapper en Accesibilidad.
9. Abrí el editor, agregá un botón, arrastralo, asignale una tecla y guardá. Para el joystick agregá el control circular y probá W/A/S/D en la app objetivo.
10. Activá Mapper y abrí la aplicación del perfil. Los controles deben aparecer solo sobre esa aplicación.
11. Conectá un mouse OTG y probá clic o arrastre sobre un control visible. Revisá el estado Mouse en la pantalla principal.
12. Si algo falla, volvé a Mapper y revisá Diagnóstico reciente. Tocá Copiar registro para copiar las últimas entradas y compartirlas.

La descarga e instalación desde Android no requiere Android Studio ni una computadora. La compilación la realiza GitHub Actions en sus servidores.

## Diagnóstico

Mapper conserva localmente las últimas 24 entradas de error o advertencia. Se ven en la tarjeta Diagnóstico reciente de la pantalla principal, se pueden copiar al portapapeles o limpiar. Los registros no se suben a ningún servidor.

## Privacidad y seguridad

Los perfiles y el diagnóstico se guardan en el almacenamiento privado de la aplicación. No se envían a servicios externos. Mapper no requiere root, no intenta controlar el sistema de forma oculta y no evade anti-cheat.