# Estado real de implementación - Mapper Moto G60S

Fecha de revisión: 2026-12-06
Rama: `feature/shizuku-ingame-mapper`

Este documento distingue lo que está implementado en el código, lo que requiere una prueba física y lo que no se va a implementar. Una compilación exitosa verifica compilación y pruebas unitarias; no demuestra compatibilidad con el teléfono ni con aplicaciones de terceros.

## Funciones implementadas

| Área | Estado comprobable |
|---|---|
| Perfiles locales por paquete | Implementado |
| Crear, duplicar, renombrar, restaurar y eliminar perfiles | Implementado |
| Identificadores estables de perfiles y controles | Implementado |
| Guardado automático y recuperación de selección por aplicación | Implementado |
| Editor visual dentro de Mapper | Implementado |
| Añadir, seleccionar, mover, redimensionar y eliminar controles visuales | Implementado |
| Captura de tecla física mientras Mapper está visible | Implementado |
| Captura de botón de mouse mientras Mapper está visible | Implementado |
| Diagnóstico de rueda del mouse sobre el lienzo de Mapper | Implementado como diagnóstico, no como asignación |
| Superposición pasiva con estado del perfil | Implementado |
| Detección de dispositivos de entrada conectados a Mapper | Implementado |
| Estado y solicitud de permiso de Shizuku | Implementado; no ejecuta un motor de entrada |
| Registro y copia de diagnóstico | Implementado |
| Guardado de posiciones flotantes con debounce y persistencia al cambiar de app/cerrar servicio | Implementado |
| Pruebas unitarias y compilación CI | Implementado |

## Pendiente de validación física

- Instalar el artefacto más reciente en un Moto G60S con Android 12.
- Confirmar detección real de teclado y mouse OTG en ese dispositivo.
- Confirmar que Android muestra la superposición en la aplicación elegida.
- Revisar rotación, cambio de aplicación, desconexión OTG y recuperación tras reiniciar.
- Comprobar persistencia de perfiles después de cerrar y volver a abrir Mapper.

No se debe interpretar una prueba unitaria o una compilación de GitHub Actions como validación de hardware.

## Funciones que no se implementarán

- Inyección de entradas sintetizadas en juegos de terceros.
- Automatización de acciones de combate, macros, repetición automática o funciones equivalentes.
- Captura global encubierta de teclado o mouse, evasión de restricciones del sistema o de mecanismos anti-trampas.
- Un motor privilegiado de Shizuku destinado a controlar juegos o sortear los límites de Android.

Estas funciones no se marcarán como completadas ni se prometerá que Shizuku las habilita. Shizuku solo confirma un canal de autorización; no concede automáticamente acceso a dispositivos de entrada ni una API universal de inyección.

## Alternativa segura que sí mantiene el proyecto útil

- Conservar el editor visual de perfiles dentro de Mapper.
- Mantener captura explícita de dispositivos únicamente cuando Mapper está visible.
- Mantener superposición pasiva e indicadores de estado.
- Mejorar validación, persistencia, accesibilidad visual, diagnóstico, recuperación y estabilidad.
- Documentar con precisión las limitaciones del dispositivo y del sistema.

## Última compilación verificada

- GitHub Actions run: [47589193561](https://github.com/wlo654565-star/Roberto-/actions/runs/47589193561)
- Commit: `90db384cb0eb99c4340c507a374fa6410b403ed7`
- Resultado: `success`
- Artefacto: `MapperMotoG60S-debug`
- Artifact ID: `15961593747`
- SHA-256 del ZIP: `1b6ffe470bb9b3e4d5646cce9d0c82035dcb7ca7f74207b0adc718436808c27c`
- La prueba física del teléfono sigue pendiente.
