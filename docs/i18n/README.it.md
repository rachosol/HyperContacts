<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Logo di HyperContacts" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Dialer Android orientato alla privacy, filtro antispam HyperShield e archivio privato per la registrazione delle chiamate progettato per Android e Xiaomi HyperOS.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Piattaforma: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="Licenza" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="Ultima Release" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <a href="README.es.md">Español</a> ·
    <a href="README.pt.md">Português</a> ·
    <a href="README.fr.md">Français</a> ·
    <a href="README.de.md">Deutsch</a> ·
    <strong>Italiano</strong> ·
    <a href="README.zh-CN.md">简体中文</a> ·
    <a href="README.ja.md">日本語</a> ·
    <a href="README.ko.md">한국어</a> ·
    <a href="README.ru.md">Русский</a>
  </p>
</div>

---

## Screenshot

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="Telefono e Recenti" width="240" /><br />
        <sub><b>Telefono e Recenti</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="Chiamata a schermo intero" width="240" /><br />
        <sub><b>Chiamata a schermo intero</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="Archivio Registrazioni" width="240" /><br />
        <sub><b>Archivio Registrazioni</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield e Impostazioni" width="240" /><br />
        <sub><b>HyperShield e Impostazioni</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## Funzionalità principali

- **Doppia integrazione Telefono e Filtro Spam:** Opera simultaneamente come app Telefono predefinita (`ROLE_DIALER` / `InCallService`) e app ID chiamante e spam (`ROLE_CALL_SCREENING` / `CallScreeningService`), con schermata di chiamata a schermo intero anche su schermo bloccato (`InCallActivity`).
- **Filtro intelligente HyperShield e simulatore interattivo (100% gratis offline + Gemini IA opzionale):** Funziona **100% gratis e offline** grazie al motore locale di regole intelligenti (anti-spoofing STIR/SHAKEN, blocco dei numeri nascosti, filtro prefissi internazionali, Ore di silenzio con **eccezione per Preferiti e VIP**, regole personalizzate e Lista bianca/nera), consente di inserire facoltativamente la propria **chiave API gratuita Google AI Studio (Gemini)** nelle Impostazioni, include un **simulatore interattivo di chiamate in arrivo** con traccia passo passo e cronologia **Filtrati raggruppata per numero** con sequenza cronologica.
- **Registrazione chiamate ad alta chiarezza (Pronta per HyperOS 4):** Acquisisce chiamate in entrata e in uscita tramite `AccessibilityService` in primo piano + `AudioRecord` (`UNPROCESSED` con fallback automatico su `VOICE_RECOGNITION`), applicando compressione dinamica e livellamento automatico PCM a 16 bit in tempo reale prima della codifica AAC/M4A.
- **Archivio privato e lettore integrato:** Salvataggio esclusivamente nella memoria privata dell'app (nascosto dalla galleria pubblica), blocco tramite **Biometria / PIN**, selettore istantaneo **Altoparlante / Auricolare**, **Rinforzo voce (+18 dB)**, controllo velocità, diagnostica dimensione/durata e condivisione sicura via `FileProvider`.
- **Controlli completi di chiamata attiva:** Timer in tempo reale, indicatore di registrazione attiva, tastierino DTMF, Attesa, Aggiungi chiamata, Conferenza, selettore audio (*Bluetooth*, *Cuffie*, *Auricolare*, *Altoparlante*) e notifiche dinamiche unificate.
- **Contatti moderni, fonti account e tastierino T9:** Rubrica locale con sincronizzazione ed eliminazione reale bidirezionale su Android (`ContactsContract`), **selettore di fonti e account** (*Google*, *Telefono/Locale*, *SIM*, *WhatsApp*), carosello Preferiti/VIP, dialer intelligente e Android Photo Picker (`PickVisualMedia`).
- **Localizzazione nativa in 10 lingue:** Supporto completo per la lingua per app su Android 13+ (`locales_config.xml`), plurali grammaticali CLDR e aggiornamento in tempo reale senza riavviare l'app.

---

## Autorizzazioni e Privacy

HyperContacts è progettata con un'architettura **100% locale**. Contatti, registro chiamate, regole di blocco, liste di reputazione e registrazioni restano strettamente sul tuo dispositivo, senza tracker o caricamenti sul cloud.

| Autorizzazione | Finalità | Obbligatoria / Opzionale |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Sincronizzare e gestire la rubrica locale e riconoscere contatti noti e VIP. | Opzionale (Consigliata) |
| `CALL_PHONE` | Effettuare chiamate da Recenti, Contatti o dal Tastierino. | Obbligatoria per Dialer |
| `RECORD_AUDIO` | Acquisire l'audio vocale per registrazioni manuali o automatiche. | Opzionale (Registrazione) |
| `MODIFY_AUDIO_SETTINGS` | Alternare la riproduzione delle registrazioni tra Altoparlante e Auricolare. | Opzionale (Riproduzione) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Mantenere affidabili gestione chiamate e registrazione in background su Android 14–16. | Obbligatoria per Chiamate / Registrazione |
| `POST_NOTIFICATIONS` | Mostrare controlli dinamici della chiamata in corso e avvisi di chiamate sospette. | Opzionale (Consigliata) |
| `USE_BIOMETRIC` | Sbloccare l'Archivio Privato con impronta digitale o riconoscimento facciale. | Opzionale (Blocco Archivio) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | Ruoli di sistema per gestire le chiamate e filtrare lo spam prima dello squillo. | Ruolo di sistema |
| `BIND_ACCESSIBILITY_SERVICE` | Necessaria su Xiaomi/HyperOS per acquisire l'audio durante una chiamata attiva. **Non legge il contenuto dello schermo né i dati dell'interfaccia.** | Opzionale (Registrazione HyperOS) |
| `INTERNET` | Usata solo se avvii manualmente la diagnostica del rischio; il filtro principale funziona al 100% offline. | Opzionale |

> **Zero permessi estesi di archiviazione:** HyperContacts utilizza Android Photo Picker (`PickVisualMedia`) per gli avatar dei contatti e non richiede mai `READ_EXTERNAL_STORAGE` né `READ_MEDIA_IMAGES`.

---

## Installazione e Requisiti

- **Sistema minimo:** Android 7.0 (API 24)
- **Sistema consigliato:** Android 13 – Android 16 e **Xiaomi HyperOS 4**
- **Scarica APK:** Ottieni l'ultima versione firmata su [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases).

### Configurazione iniziale (Android e Xiaomi HyperOS 4)
1. Apri **HyperContacts → Impostazioni (scheda Scudo)** e concedi i ruoli **App Telefono predefinita** e **ID chiamante e spam**.
2. *(Registrazione su Xiaomi / HyperOS 4)* Prima di attivare il servizio di accessibilità **Registrazione chiamate HyperContacts**, apri **Impostazioni → App → Gestisci app → HyperContacts → ⋮ (in alto a destra) → Consenti impostazioni con restrizioni**, quindi attiva il servizio in **Accessibilità → App scaricate**.
3. *(Opzionale)* Imposta il risparmio energetico su *Nessuna restrizione* e attiva *Avvio automatico* su HyperOS per la massima affidabilità.

### Compilazione dal codice sorgente
```bash
# Compila APK di debug
gradle :app:assembleDebug

# Esegui test unitari e Robolectric
gradle :app:testDebugUnitTest
```

---

## Architettura e Stack Tecnico

- **Linguaggio e concorrenza:** Kotlin, Kotlin Coroutines e `StateFlow` (architettura MVVM)
- **Interfaccia:** Jetpack Compose, Material Design 3 (Barra inferiore adattiva / Navigation Rail), Navigation Compose, Coil Compose
- **Persistenza locale:** Room (`HyperDatabase` con KSP) e Jetpack DataStore (`PrivacyPreferences`)
- **API di sistema e audio:** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + compressore/limitatore DSP PCM 16-bit in tempo reale, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **Test:** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # Container app, canali di notifica e aggiornamento lingua in tempo reale
├── MainActivity.kt                  # Scaffold M3 edge-to-edge, intent di chiamata e navigazione adattiva
├── InCallActivity.kt                # Schermata chiamata attiva a schermo intero su blocco schermo
├── ai/                              # Classificatore di rischio opzionale e inferenza regionale localizzata
├── audio/                           # CallAudioManager e EnhancedAudioRecordBackend (DSP PCM + AAC)
├── data/                            # Database Room, DAO, DataStore e sincronizzazione ContactsContract
├── service/                         # HyperInCallService, HyperCallScreeningService e registratore Accessibilità
└── ui/                              # ViewModel e schermate Compose (Recenti, Cronologia, Contatti, Archivio, Impostazioni)
```

---

## Autore e Licenza

Creato da **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

Repository: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

Rilasciato con **Licenza MIT**. Consulta [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE) per i dettagli.
