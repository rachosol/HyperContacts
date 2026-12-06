<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperContacts Logo" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Datenschutzorientierte Android-Telefon-App mit HyperShield-Spamschutz und privatem Anrufaufnahme-Tresor für Android und Xiaomi HyperOS.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Plattform: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="Lizenz" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="Aktuelle Version" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <a href="README.es.md">Español</a> ·
    <a href="README.pt.md">Português</a> ·
    <a href="README.fr.md">Français</a> ·
    <strong>Deutsch</strong> ·
    <a href="README.it.md">Italiano</a> ·
    <a href="README.zh-CN.md">简体中文</a> ·
    <a href="README.ja.md">日本語</a> ·
    <a href="README.ko.md">한국어</a> ·
    <a href="README.ru.md">Русский</a>
  </p>
</div>

---

## Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="Telefon und Verlauf" width="240" /><br />
        <sub><b>Telefon &amp; Verlauf</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="Vollbild-Anrufanzeige" width="240" /><br />
        <sub><b>Vollbild-Anrufanzeige</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="Aufnahme-Tresor" width="240" /><br />
        <sub><b>Aufnahme-Tresor</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield und Einstellungen" width="240" /><br />
        <sub><b>HyperShield &amp; Einstellungen</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## Hauptfunktionen

- **Duale Telefon- und Spamfilter-Integration:** Arbeitet gleichzeitig als Standard-Telefon-App (`ROLE_DIALER` / `InCallService`) und als Anrufer-ID- & Spam-App (`ROLE_CALL_SCREENING` / `CallScreeningService`) inklusive Vollbild-Anrufanzeige über dem Sperrbildschirm (`InCallActivity`).
- **Intelligenter HyperShield-Filter & interaktiver Simulator (100 % kostenlos offline + optionale Gemini-KI):** Funktioniert **100 % kostenlos und offline** mit der lokalen intelligenten Regel-Engine (STIR/SHAKEN-Verifizierung, Blockierung anonymer Nummern, Auslandspräfix-Filter, Ruhezeiten mit **Ausnahme für Favoriten & VIPs**, benutzerdefinierte Regeln, Whitelist & Blacklist), bietet optional einen eigenen **kostenlosen Google AI Studio Gemini API-Schlüssel** in den Einstellungen, einen **interaktiven Anruffilter-Simulator** mit schrittweiser Auswertung sowie einen **nach Nummern gruppierten Gefiltert-Verlauf** mit chronologischer Detailansicht.
- **Kristallklare Anrufaufnahme (HyperOS 4-kompatibel):** Zeichnet ein- und ausgehende Gespräche über einen dedizierten Vordergrund-`AccessibilityService` + `AudioRecord` (`UNPROCESSED` mit automatischem Fallback auf `VOICE_RECOGNITION`) auf und wendet in Echtzeit einen 16-Bit-PCM-Dynamikkompressor & Auto-Leveler vor der AAC/M4A-Codierung an.
- **Privater Aufnahme-Tresor & Player:** Rein lokale Speicherung im privaten App-Speicher (unsichtbar in öffentlichen Galerien), geschützt per **Biometrie / PIN**, mit sofortigem **Lautsprecher-/Hörer-Umschalter**, **+18 dB Stimmverstärkung**, Geschwindigkeitssteuerung, Dateigrößen-/Dauer-Diagnose und sicherem Teilen per `FileProvider`.
- **Vollbild-Anrufsteuerung:** Live-Gesprächstimer, aktive Aufnahmeanzeige, DTMF-Tastatur, Halten, Anruf hinzufügen, Konferenz zusammenführen, Audioausgabe-Auswahl (*Bluetooth*, *Headset*, *Hörer*, *Lautsprecher*) und konsolidierte dynamische Benachrichtigungen.
- **Moderne Kontakte, Kontoquellen & T9-Wähltastatur:** Lokales Adressbuch mit bidirektionaler Gerätesynchronisierung und echtem Android-Systemlöschen (`ContactsContract`), **Quellen-/Kontoauswahl** (*Google*, *Telefon/Lokal*, *SIM*, *WhatsApp*), Favoriten-/VIP-Karussell, T9-Dialpad und berechtigungsfreiem Android Photo Picker (`PickVisualMedia`).
- **Native Lokalisierung in 10 Sprachen:** Vollständige Unterstützung für Android 13+ App-Sprachen (`locales_config.xml`), CLDR-Pluralregeln und Live-Sprachwechsel ohne Neustart.

---

## Berechtigungen & Datenschutz

HyperContacts folgt einer **100 % lokalen Datenschutzarchitektur**. Kontakte, Anruflisten, Sperrregeln, Reputationslisten und Gesprächsaufnahmen bleiben ausschließlich auf Ihrem Gerät – ohne Tracker oder Cloud-Uploads.

| Berechtigung | Zweck | Erforderlich / Optional |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Lokales Adressbuch synchronisieren sowie bekannte Kontakte und VIPs erkennen. | Optional (Empfohlen) |
| `CALL_PHONE` | Ausgehende Anrufe direkt aus Verlauf, Kontakten oder Wähltastatur starten. | Erforderlich für Dialer |
| `RECORD_AUDIO` | Sprachaudio für manuelle oder automatische Anrufaufnahmen erfassen. | Optional (Aufnahme) |
| `MODIFY_AUDIO_SETTINGS` | Wiedergabe von Aufnahmen sauber zwischen Lautsprecher und Hörer umschalten. | Optional (Wiedergabe) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Stabile Anrufsteuerung und Aufnahme im Hintergrund unter Android 14–16 gewährleisten. | Erforderlich für Anrufe / Aufnahme |
| `POST_NOTIFICATIONS` | Dynamische Anrufsteuerungen und Warnungen bei verdächtigen Anrufen anzeigen. | Optional (Empfohlen) |
| `USE_BIOMETRIC` | Privaten Aufnahme-Tresor per Fingerabdruck oder Gesichtserkennung entsperren. | Optional (Tresor-Sperre) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | Systemrollen zur Anrufverwaltung und Spamfilterung vor dem Klingeln. | Systemrolle |
| `BIND_ACCESSIBILITY_SERVICE` | Auf Xiaomi/HyperOS für Audioaufnahmen während aktiver Anrufe erforderlich. **Liest keine Bildschirminhalte oder UI-Daten.** | Optional (HyperOS-Aufnahme) |
| `INTERNET` | Wird nur verwendet, wenn Sie manuell die optionale Risiko-Diagnose auslösen; der Kernfilter läuft 100 % offline. | Optional |

> **Keine umfassenden Speicherberechtigungen:** HyperContacts nutzt den modernen Android Photo Picker (`PickVisualMedia`) für Kontaktbilder und fordert niemals `READ_EXTERNAL_STORAGE` oder `READ_MEDIA_IMAGES` an.

---

## Installation & Voraussetzungen

- **Mindestsystem:** Android 7.0 (API 24)
- **Empfohlen:** Android 13 – Android 16 & **Xiaomi HyperOS 4**
- **APK herunterladen:** Die neueste signierte Version finden Sie unter [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases).

### Ersteinrichtung (Android & Xiaomi HyperOS 4)
1. Öffnen Sie **HyperContacts → Einstellungen (Schild-Tab)** und weisen Sie die Rollen **Standard-Telefon-App** und **Anrufer-ID & Spam-App** zu.
2. *(Anrufaufnahme unter Xiaomi / HyperOS 4)* Öffnen Sie vor dem Aktivieren des Bedienungshilfe-Dienstes **HyperContacts Anrufaufnahme** bitte **Einstellungen → Apps → Apps verwalten → HyperContacts → ⋮ (oben rechts) → Eingeschränkte Einstellungen zulassen**, und aktivieren Sie anschließend den Dienst unter **Bedienungshilfen → Heruntergeladene Apps**.
3. *(Optional)* Deaktivieren Sie Akku-Einschränkungen (*Keine Einschränkungen* + *Autostart*) unter HyperOS für maximale Zuverlässigkeit.

### Aus dem Quellcode erstellen
```bash
# Debug-APK erstellen
gradle :app:assembleDebug

# Unit- und Robolectric-Tests ausführen
gradle :app:testDebugUnitTest
```

---

## Architektur & Tech-Stack

- **Sprache & Nebenläufigkeit:** Kotlin, Kotlin Coroutines & `StateFlow` (MVVM-Architektur)
- **UI-Framework:** Jetpack Compose, Material Design 3 (Adaptive Navigation Bar / Rail), Navigation Compose, Coil Compose
- **Lokale Speicherung:** Room (`HyperDatabase` mit KSP) & Jetpack DataStore (`PrivacyPreferences`)
- **System- & Audio-APIs:** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + Echtzeit-16-Bit-PCM-DSP-Kompressor/Limiter, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **Tests:** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # App-Container, Benachrichtigungskanäle & Live-Sprachwechsel
├── MainActivity.kt                  # Edge-to-Edge M3 Scaffold, Wähl-Intents & adaptive Navigation
├── InCallActivity.kt                # Vollbild-Anruf-Activity über dem Sperrbildschirm
├── ai/                              # Optionaler Risikoklassifikator & lokalisierte Regionserkennung
├── audio/                           # CallAudioManager & EnhancedAudioRecordBackend (PCM DSP + AAC)
├── data/                            # Room-DB, DAOs, DataStore & ContactsContract-Synchronisierung
├── service/                         # HyperInCallService, HyperCallScreeningService & Accessibility-Recorder
└── ui/                              # ViewModel & Compose-Screens (Verlauf, Filter, Kontakte, Tresor, Einstellungen)
```

---

## Autor & Lizenz

Erstellt von **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

Repository: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

Lizenziert unter der **MIT-Lizenz**. Siehe [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE) für Details.
