<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Logo de HyperContacts" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Marcador telefónico Android orientado a la privacidad, filtro antispam HyperShield y bóveda privada de grabación de llamadas diseñados para Android y Xiaomi HyperOS.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Plataforma: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="Licencia" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="Último Release" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <strong>Español</strong> ·
    <a href="README.pt.md">Português</a> ·
    <a href="README.fr.md">Français</a> ·
    <a href="README.de.md">Deutsch</a> ·
    <a href="README.it.md">Italiano</a> ·
    <a href="README.zh-CN.md">简体中文</a> ·
    <a href="README.ja.md">日本語</a> ·
    <a href="README.ko.md">한국어</a> ·
    <a href="README.ru.md">Русский</a>
  </p>
</div>

---

## Capturas de pantalla

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="Teléfono y Recientes" width="240" /><br />
        <sub><b>Teléfono y Recientes</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="Llamada a pantalla completa" width="240" /><br />
        <sub><b>Llamada a pantalla completa</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="Bóveda de Grabaciones" width="240" /><br />
        <sub><b>Bóveda de Grabaciones</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield y Ajustes" width="240" /><br />
        <sub><b>HyperShield y Ajustes</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## Características principales

- **Integración dual como App de Teléfono y Filtro de Spam:** Funciona simultáneamente como aplicación de teléfono predeterminada (`ROLE_DIALER` / `InCallService`) e identificador de llamadas y spam (`ROLE_CALL_SCREENING` / `CallScreeningService`), con pantalla completa sobre la pantalla de bloqueo (`InCallActivity`).
- **Filtro inteligente HyperShield y simulador interactivo (100% gratis offline + Gemini IA opcional):** Funciona **100% gratis y sin internet** mediante el motor de reglas local inteligente (verificación anti-suplantación STIR/SHAKEN, bloqueo de números ocultos, prefijos internacionales, Horas de Silencio Inteligentes con **paso prioritario para Favoritos y VIP**, reglas personalizadas y Lista Blanca/Negra), permite añadir opcionalmente tu propia **API Key gratuita de Google AI Studio (Gemini)** en Ajustes, incluye un **simulador interactivo de llamadas entrantes** con traza paso a paso y un historial de **Filtrado agrupado por número** con línea temporal cronológica.
- **Grabación de llamadas de alta claridad (Optimizada para HyperOS 4):** Captura llamadas entrantes y salientes mediante `AccessibilityService` en primer plano y `AudioRecord` (`UNPROCESSED` con respaldo automático a `VOICE_RECOGNITION`), aplicando compresión dinámica y nivelación automática PCM de 16 bits en tiempo real antes de codificar en AAC/M4A.
- **Bóveda privada y reproductor integrado:** Las grabaciones se guardan exclusivamente en el almacenamiento privado de la app (ocultas de la galería), protegidas con **Biometría / PIN**, con selector instantáneo de salida **Altavoz / Auricular**, **Refuerzo de voz (+18 dB)**, control de velocidad, diagnóstico de tamaño/duración y envío seguro mediante `FileProvider`.
- **Controles completos de llamada activa:** Cronómetro en tiempo real, indicador visual de grabación, teclado DTMF, Espera, Añadir llamada, Conferencia, selector de audio (*Bluetooth*, *Auriculares*, *Auricular*, *Altavoz*) y notificaciones dinámicas consolidadas.
- **Contactos modernos, fuentes de cuenta y marcador T9:** Directorio local con sincronización y borrado real bidireccional en Android (`ContactsContract`), **selector de fuentes y cuentas** (*Google*, *Teléfono/Local*, *SIM*, *WhatsApp*), carrusel de Favoritos/VIP, teclado inteligente y selector de fotos sin permisos amplios (`PickVisualMedia`).
- **Localización nativa en 10 idiomas:** Compatible con Idioma por aplicación en Android 13+ (`locales_config.xml`), pluralización gramatical CLDR y recarga en vivo sin reiniciar la app.

---

## Permisos y Privacidad

HyperContacts está diseñada bajo una arquitectura **100 % local-first**. Tus contactos, historial de llamadas, reglas de bloqueo, listas de reputación y grabaciones permanecen estrictamente en tu dispositivo, sin rastreadores ni copias en la nube.

| Permiso | Finalidad | Obligatorio / Opcional |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Sincronizar y gestionar la agenda local e identificar contactos conocidos y VIP. | Opcional (Recomendado) |
| `CALL_PHONE` | Realizar llamadas salientes desde Recientes, Contactos o el Marcador. | Obligatorio para Marcador |
| `RECORD_AUDIO` | Capturar audio de voz para grabaciones manuales o automáticas. | Opcional (Grabación) |
| `MODIFY_AUDIO_SETTINGS` | Alternar limpiamente la reproducción de grabaciones entre Altavoz y Auricular. | Opcional (Reproducción) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Mantener estable la gestión y grabación de llamadas en segundo plano en Android 14–16. | Obligatorio para Llamadas / Grabación |
| `POST_NOTIFICATIONS` | Mostrar controles dinámicos de llamada en curso y alertas de llamadas sospechosas. | Opcional (Recomendado) |
| `USE_BIOMETRIC` | Desbloquear la Bóveda Privada de Grabaciones con huella o reconocimiento facial. | Opcional (Bloqueo de Bóveda) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | Roles del sistema para gestionar llamadas y filtrar spam antes de sonar. | Rol del sistema |
| `BIND_ACCESSIBILITY_SERVICE` | Necesario en Xiaomi/HyperOS para capturar audio durante llamadas activas. **No lee el contenido de la pantalla ni datos de la interfaz.** | Opcional (Grabación en HyperOS) |
| `INTERNET` | Solo se utiliza si ejecutas voluntariamente el diagnóstico de riesgo asistido; el filtrado principal funciona 100 % sin conexión. | Opcional |

> **Cero permisos amplios de almacenamiento:** HyperContacts utiliza Android Photo Picker (`PickVisualMedia`) para las fotos de contacto y nunca solicita `READ_EXTERNAL_STORAGE` ni `READ_MEDIA_IMAGES`.

---

## Instalación y Requisitos

- **Sistema mínimo:** Android 7.0 (API 24)
- **Sistema recomendado:** Android 13 – Android 16 y **Xiaomi HyperOS 4**
- **Descargar APK:** Obtén la última versión firmada en [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases).

### Configuración inicial (Android y Xiaomi HyperOS 4)
1. Abre **HyperContacts → Ajustes (pestaña Escudo)** y otorga los roles de **App de Teléfono predeterminada** y **App de Identificador y Spam**.
2. *(Grabación en Xiaomi / HyperOS 4)* Antes de activar el servicio de accesibilidad **Grabación de llamadas HyperContacts**, ve a **Ajustes → Aplicaciones → Administrar aplicaciones → HyperContacts → ⋮ (arriba derecha) → Permitir ajustes restringidos**, y luego actívalo en **Accesibilidad → Aplicaciones descargadas**.
3. *(Opcional)* Configura el ahorro de batería en *Sin restricciones* y habilita *Inicio automático* en HyperOS para evitar que el sistema cierre el filtro o la grabación.

### Compilar desde el código fuente
```bash
# Compilar APK de depuración
gradle :app:assembleDebug

# Ejecutar pruebas unitarias y Robolectric (localización y audio)
gradle :app:testDebugUnitTest
```

---

## Arquitectura y Stack Técnico

- **Lenguaje y concurrencia:** Kotlin, Kotlin Coroutines y `StateFlow` (arquitectura MVVM)
- **Interfaz:** Jetpack Compose, Material Design 3 (Barra inferior adaptable / Navigation Rail), Navigation Compose, Coil Compose
- **Persistencia local:** Room (`HyperDatabase` con KSP) y Jetpack DataStore (`PrivacyPreferences`)
- **APIs del sistema y audio:** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + compresor/limitador DSP PCM de 16 bits en tiempo real, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **Pruebas:** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # Contenedor de app, canales de notificación y recarga de idioma
├── MainActivity.kt                  # Scaffold M3 edge-to-edge, intents de marcación y navegación adaptable
├── InCallActivity.kt                # Pantalla completa de llamada activa sobre pantalla de bloqueo
├── ai/                              # Clasificador de riesgo opcional e inferencia regional localizada
├── audio/                           # CallAudioManager y EnhancedAudioRecordBackend (DSP PCM + AAC)
├── data/                            # Base de datos Room, DAOs, DataStore y sincronización ContactsContract
├── service/                         # HyperInCallService, HyperCallScreeningService y grabador de Accesibilidad
└── ui/                              # ViewModel y pantallas Compose (Recientes, Historial, Contactos, Bóveda, Ajustes)
```

---

## Autor y Licencia

Creado por **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

Repositorio: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

Distribuido bajo la **Licencia MIT**. Consulta [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE) para más detalles.
