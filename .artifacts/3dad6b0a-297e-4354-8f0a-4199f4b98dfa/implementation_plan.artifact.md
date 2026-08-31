# Plan de Evolución Beta Multidispositivo - Tungsteno Power

Este plan detalla la transformación de la aplicación a una versión Beta profesional con sincronización en la nube, diagnóstico avanzado y mejoras en la interpretación de voz.

## User Review Required

> [!IMPORTANT]
> **Sincronización:** Se propone utilizar **Firebase (Firestore, Auth y Storage)** como base privada en la nube por su capacidad offline nativa y facilidad de autenticación. ¿Estás de acuerdo con el uso de Firebase o preferís otra tecnología específica?
>
> **Seguridad:** Para cumplir con "ninguna clave privada dentro de la APK", las credenciales de Firebase se manejarán mediante el archivo `google-services.json` (que Android Studio procesa) y las reglas de seguridad se definirán en la consola de Firebase.

## Open Questions

- ¿Existe ya una cuenta de Firebase para el proyecto o debo guiarte en su creación?
- Para el panel de administración: ¿Querés que sea una sección oculta dentro de la app actual (accesible solo para tu usuario) o una app separada? El plan asume una sección interna protegida.

---

## Proposed Changes

### 1. Voz e Interpretación (Jarvis)

Mejorar la lógica de "Informe Técnico" y la estabilidad del micrófono.

#### [MODIFY] [AnalizadorTecnico.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/AnalizadorTecnico.kt)
- Refinar la detección de importes (ciento veinte mil pesos).
- Mejorar el reconocimiento de repuestos y tareas.

#### [MODIFY] [JarvisCommandParser.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/JarvisCommandParser.kt)
- Ajustar `informeTecnicoSolicitado` para capturar la estructura compleja (Cliente -> Trabajo -> Equipo -> Importe).
- Implementar lógica para fechas relativas más allá de "ayer" (ej. "el martes pasado").

#### [MODIFY] [JarvisVoiceService.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/JarvisVoiceService.kt)
- Implementar la máquina de estados estricta: `APAGADO`, `PREPARANDO`, `ESCUCHANDO`, `PROCESANDO`, `RESPONDIENDO`, `ERROR`.
- Mejorar la selección de voz TTS femenina y permitir enumeración de voces instaladas para verificación.
- Asegurar que no haya bucles en el ciclo de escucha.

---

### 2. Diagnóstico Beta y Seguridad

Implementar el registro de telemetría detallada y el sistema de consentimiento.

#### [MODIFY] [DiagnosticoBeta.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/DiagnosticoBeta.kt)
- Permitir el registro de datos sensibles (nombres, montos, dictados) solo si el usuario dio consentimiento.
- Capturar información del dispositivo (modelo, versión Android) y métricas de uso.
- Preparar los datos para envío cifrado a la nube.

#### [NEW] [PantallaConsentimiento.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/ui/PantallaConsentimiento.kt)
- UI para que el probador acepte los términos de la Beta y la política de privacidad.

---

### 3. Sincronización y Persistencia (Nube)

Migrar la persistencia local JSON a un sistema sincronizado.

#### [NEW] [SincronizadorNube.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/SincronizadorNube.kt)
- Integración con Firebase Firestore.
- Cola de cambios local para funcionamiento offline.
- Resolución de conflictos basada en marcas de tiempo (`fecha_modificacion`).

#### [MODIFY] [OperacionesLocal.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/OperacionesLocal.kt)
- Adaptar para que, al guardar localmente, también se encole el cambio para la nube.
- Añadir IDs únicos globales (UUID) a cada entidad.

---

### 4. Panel de Administración

#### [NEW] [AdminPanel.kt](file:///C:/Users/prueb/Documents/Codex/2026-08-13/ch/work/TUNGSTENOPOWER-Android/app/src/main/java/com/tungstenopower/app/ui/AdminPanel.kt)
- Visualización de dispositivos registrados, actividad reciente y errores.
- Filtros por usuario, fecha y tipo de evento.
- Herramientas para corregir registros o bloquear dispositivos remotamente.

---

## Plan de Verificación

### Pruebas Automatizadas
- Tests unitarios para `JarvisCommandParser` con el ejemplo "Sergio Fox" y variaciones de montos.
- Tests de sincronización: Simular cambios offline y verificar subida al recuperar conexión.

### Verificación Manual
- Desplegar en un dispositivo real para probar la voz femenina TTS.
- Verificar que el logo activa correctamente el micrófono y procesa la orden completa.
- Validar que al reinstalar la app (update) no se pierda la información local.
