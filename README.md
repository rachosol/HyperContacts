<div align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperContacts Logo" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Privacy-first Android Dialer, HyperShield Spam Blocker &amp; Private Call Recording Vault crafted for Android &amp; Xiaomi HyperOS.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Platform: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="License" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="Latest Release" /></a>
  </p>

  <p>
    <strong>English</strong> ·
    <a href="docs/i18n/README.es.md">Español</a> ·
    <a href="docs/i18n/README.pt.md">Português</a> ·
    <a href="docs/i18n/README.fr.md">Français</a> ·
    <a href="docs/i18n/README.de.md">Deutsch</a> ·
    <a href="docs/i18n/README.it.md">Italiano</a> ·
    <a href="docs/i18n/README.zh-CN.md">简体中文</a> ·
    <a href="docs/i18n/README.ja.md">日本語</a> ·
    <a href="docs/i18n/README.ko.md">한국어</a> ·
    <a href="docs/i18n/README.ru.md">Русский</a>
  </p>
</div>

---

## Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="docs/screenshots/01_home.png" alt="Phone & Recents" width="240" /><br />
        <sub><b>Phone &amp; Recents</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/02_incall.png" alt="Full-Screen Active Call" width="240" /><br />
        <sub><b>Full-Screen In-Call UI</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/03_recordings.png" alt="Private Recording Vault" width="240" /><br />
        <sub><b>Recording Vault</b></sub>
      </td>
      <td align="center">
        <img src="docs/screenshots/04_settings.png" alt="HyperShield & Settings" width="240" /><br />
        <sub><b>HyperShield &amp; Settings</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## Key Features

- **Full Default Phone & Caller ID Integration:** Operates simultaneously as your Default Phone app (`ROLE_DIALER` / `InCallService`) and Default Caller ID & Spam app (`ROLE_CALL_SCREENING` / `CallScreeningService`) with full lock-screen call display (`InCallActivity`).
- **HyperShield Intelligent Call Filtering & Interactive Simulator (100% Free Offline + Optional Gemini AI):** Works **100% free and offline** out of the box using the local intelligent rule engine (STIR/SHAKEN anti-spoofing, hidden/private number rejection, international prefix filtering, Smart Quiet Hours with **Favorites & VIP bypass**, custom rules, and local Whitelist/Blacklist), with an **optional Google AI Studio Gemini API Key** setting in Privacy for cloud AI risk scoring, an **interactive incoming call filter simulator** with step-by-step trace, and a **grouped Filtered History** view with chronological per-number timelines.
- **High-Clarity Call Recording Vault (HyperOS 4 Ready):** Captures incoming and outgoing calls via a dedicated foreground `AccessibilityService` + `AudioRecord` (`UNPROCESSED` source with automatic `VOICE_RECOGNITION` fallback), applying real-time 16-bit PCM Dynamic Range Compression & Auto-Leveling before AAC/M4A encoding.
- **Built-In Vault Player & Security:** Stored privately inside app-local storage (hidden from public media galleries), locked behind **Biometric / PIN authentication**, with instant **Speaker / Earpiece output switching**, **+18 dB Voice Boost**, playback speed controls, file size/duration diagnostics, and secure `FileProvider` sharing.
- **Full-Screen Active Call Controls:** Real-time call timer, live recording status indicator, DTMF keypad, Hold, Add Call, Conference Merge, audio route selector (*Bluetooth*, *Headset*, *Earpiece*, *Speaker*), and consolidated dynamic notifications.
- **Modern Contacts, Account Sources & Smart Dialer:** Local contacts directory with bidirectional Android system sync and real deletion (`ContactsContract`), an **account/source selector** (*Google*, *Phone/Local*, *SIM*, *WhatsApp*), Favorites/VIP carousel, T9 dialpad, and zero-permission Android Photo Picker (`PickVisualMedia`).
- **Native 10-Language Per-App Localization:** Built-in support for Android 13+ Per-App Language (`locales_config.xml`), CLDR grammatical plurals, and live configuration refresh without restarting the app.

---

## Permissions & Privacy

HyperContacts is engineered with a **100% local-first privacy architecture**. Your contacts, call logs, custom blocking rules, reputation lists, and call recordings remain strictly on your device. No analytics trackers or cloud backups of your recordings exist.

| Permission | Purpose | Required / Optional |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Sync and manage your local address book and identify known callers & VIPs. | Optional (Recommended) |
| `CALL_PHONE` | Place outgoing calls directly from Recents, Contacts, or the Dialpad. | Required for Dialer |
| `RECORD_AUDIO` | Capture voice audio for manual or automated call recordings. | Optional (Recording) |
| `MODIFY_AUDIO_SETTINGS` | Route recording playback cleanly between Speaker and Earpiece. | Optional (Playback) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Keep active call handling and call recording reliable in the background on Android 14–16. | Required for Calls / Recording |
| `POST_NOTIFICATIONS` | Display dynamic ongoing call controls and suspicious-call alerts. | Optional (Recommended) |
| `USE_BIOMETRIC` | Unlock the Private Call Recording Vault using fingerprint or face authentication. | Optional (Vault Lock) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | System roles allowing HyperContacts to manage calls and filter spam before ringing. | System Role |
| `BIND_ACCESSIBILITY_SERVICE` | Required on Xiaomi/HyperOS to capture call audio during active calls. **Does not read screen content or UI data.** | Optional (HyperOS Recording) |
| `INTERNET` | Used only if you explicitly invoke optional AI risk diagnostics; core screening works 100% offline with local heuristics. | Optional |

> **Zero Broad Storage Permissions:** HyperContacts uses the modern Android Photo Picker (`PickVisualMedia`) for contact avatars and never requests `READ_EXTERNAL_STORAGE` or `READ_MEDIA_IMAGES`.

---

## Installation & Requirements

- **Minimum OS:** Android 7.0 (API 24)
- **Recommended OS:** Android 13 – Android 16 & **Xiaomi HyperOS 4**
- **Download APK:** Get the latest signed release from [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases).

### First-Time Setup (Android & Xiaomi HyperOS 4)
1. Open **HyperContacts → Settings (Shield tab)** and grant the **Default Phone App** and **Caller ID & Spam App** roles.
2. *(Xiaomi / HyperOS 4 Call Recording)* Before enabling the **HyperContacts Call Recording** accessibility service, open **Settings → Apps → Manage apps → HyperContacts → ⋮ (top right) → Allow restricted settings**, then enable the service in **Accessibility → Downloaded apps**.
3. *(Optional)* Disable battery restrictions (*No restrictions* + *Autostart*) on HyperOS so incoming call screening and recording are never killed by the system.

### Build from Source
```bash
# Build debug APK
gradle :app:assembleDebug

# Run unit & Robolectric localization/audio tests
gradle :app:testDebugUnitTest
```

---

## Architecture & Tech Stack

- **Language & Concurrency:** Kotlin, Kotlin Coroutines & `StateFlow` (MVVM architecture)
- **UI Framework:** Jetpack Compose, Material Design 3 (Adaptive Bottom Bar / Navigation Rail), Navigation Compose, Coil Compose
- **Local Persistence:** Room (`HyperDatabase` with KSP) & Jetpack DataStore (`PrivacyPreferences`)
- **Android System & Audio APIs:** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + real-time 16-bit PCM DSP Compressor/Limiter, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **Testing:** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # App container, notification channels & live locale refresh
├── MainActivity.kt                  # Edge-to-edge M3 scaffold, dial intents & adaptive navigation
├── InCallActivity.kt                # Full-screen lock-screen active call activity
├── ai/                              # Optional risk classifier & locale-aware region inference
├── audio/                           # CallAudioManager & EnhancedAudioRecordBackend (PCM DSP + AAC)
├── data/                            # Room DB, DAOs, DataStore preferences & ContactsContract sync
├── service/                         # HyperInCallService, HyperCallScreeningService & Accessibility recorder
└── ui/                              # ViewModel, Compose screens (Recents, History, Contacts, Vault, Settings)
```

---

## Author & License

Created by **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

Repository: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

Licensed under the **MIT License**. See [LICENSE](LICENSE) for details.
