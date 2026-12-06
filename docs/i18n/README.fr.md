<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Logo HyperContacts" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Numéroteur Android axé sur la confidentialité, filtre antispam HyperShield et coffre privé d'enregistrement d'appels conçu pour Android et Xiaomi HyperOS.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Plateforme : Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="Licence" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="Dernière version" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <a href="README.es.md">Español</a> ·
    <a href="README.pt.md">Português</a> ·
    <strong>Français</strong> ·
    <a href="README.de.md">Deutsch</a> ·
    <a href="README.it.md">Italiano</a> ·
    <a href="README.zh-CN.md">简体中文</a> ·
    <a href="README.ja.md">日本語</a> ·
    <a href="README.ko.md">한국어</a> ·
    <a href="README.ru.md">Русский</a>
  </p>
</div>

---

## Captures d'écran

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="Téléphone et Récents" width="240" /><br />
        <sub><b>Téléphone et Récents</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="Appel plein écran" width="240" /><br />
        <sub><b>Appel plein écran</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="Coffre d'enregistrements" width="240" /><br />
        <sub><b>Coffre d'enregistrements</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield et Paramètres" width="240" /><br />
        <sub><b>HyperShield et Paramètres</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## Fonctionnalités principales

- **Double intégration Téléphone et Filtre antispam :** Fonctionne simultanément comme application Téléphone par défaut (`ROLE_DIALER` / `InCallService`) et application d'identification et de filtrage de spam (`ROLE_CALL_SCREENING` / `CallScreeningService`), avec affichage plein écran sur l'écran verrouillé (`InCallActivity`).
- **Filtrage intelligent HyperShield et simulateur interactif (100 % gratuit hors ligne + Gemini IA facultatif) :** Fonctionne **100 % gratuitement et hors ligne** grâce au moteur de règles local intelligent (vérification anti-usurpation STIR/SHAKEN, blocage des numéros masqués, préfixes internationaux, Heures silencieuses avec **exception pour les Favoris et VIP**, règles personnalisées et liste blanche/noire), propose en option votre propre **clé API gratuite Google AI Studio (Gemini)** dans les Paramètres, inclut un **simulateur interactif d'appels entrants** avec trace étape par étape et un historique **Filtré regroupé par numéro** avec chronologie détaillée.
- **Enregistrement d'appels haute clarté (Optimisé pour HyperOS 4) :** Capture les appels entrants et sortants via un `AccessibilityService` au premier plan et `AudioRecord` (`UNPROCESSED` avec bascule automatique sur `VOICE_RECOGNITION`), avec compresseur dynamique et nivellement automatique PCM 16 bits en temps réel avant l'encodage AAC/M4A.
- **Coffre privé et lecteur intégré :** Stockage local privé dans le dossier de l'application (invisible dans la galerie publique), verrouillage **Biométrie / PIN**, bascule instantanée **Haut-parleur / Écouteur**, **Renfort vocal (+18 dB)**, vitesse de lecture, diagnostic taille/durée et partage sécurisé via `FileProvider`.
- **Contrôles d'appel complets en plein écran :** Chronomètre en direct, indicateur d'enregistrement actif, clavier DTMF, Mise en attente, Ajout d'appel, Fusion en conférence, sélecteur audio (*Bluetooth*, *Casque*, *Écouteur*, *Haut-parleur*) et notifications dynamiques unifiées.
- **Contacts modernes, sources de comptes et clavier T9 :** Répertoire local avec synchronisation et suppression bidirectionnelle réelle sur Android (`ContactsContract`), **sélecteur de sources et comptes** (*Google*, *Téléphone/Local*, *SIM*, *WhatsApp*), carrousel Favoris/VIP, clavier intelligent et sélecteur de photos sans permission large (`PickVisualMedia`).
- **Localisation native en 10 langues :** Prise en charge de la langue par application Android 13+ (`locales_config.xml`), règles de pluriel CLDR et rafraîchissement à chaud sans redémarrer l'application.

---

## Autorisations et Confidentialité

HyperContacts repose sur une architecture **100 % locale**. Vos contacts, journaux d'appels, règles de blocage, listes de réputation et enregistrements restent strictement sur votre appareil, sans traceur ni sauvegarde cloud.

| Autorisation | Utilité | Obligatoire / Optionnelle |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Synchroniser et gérer votre répertoire local et reconnaître les contacts et VIP. | Optionnelle (Recommandée) |
| `CALL_PHONE` | Passer des appels sortants depuis Récents, Contacts ou le Clavier. | Obligatoire pour le Numéroteur |
| `RECORD_AUDIO` | Capturer l'audio vocal pour les enregistrements manuels ou automatiques. | Optionnelle (Enregistrement) |
| `MODIFY_AUDIO_SETTINGS` | Basculer proprement la lecture des enregistrements entre Haut-parleur et Écouteur. | Optionnelle (Lecture) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Maintenir la gestion des appels et l'enregistrement actifs en arrière-plan sur Android 14–16. | Obligatoire pour Appels / Enregistrement |
| `POST_NOTIFICATIONS` | Afficher les contrôles dynamiques d'appel en cours et les alertes d'appels suspects. | Optionnelle (Recommandée) |
| `USE_BIOMETRIC` | Déverrouiller le coffre privé d'enregistrements par empreinte ou reconnaissance faciale. | Optionnelle (Verrouillage) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | Rôles système permettant de gérer les appels et filtrer le spam avant la sonnerie. | Rôle système |
| `BIND_ACCESSIBILITY_SERVICE` | Requis sur Xiaomi/HyperOS pour capter l'audio pendant un appel actif. **Ne lit ni l'écran ni les données de l'interface.** | Optionnelle (Enregistrement HyperOS) |
| `INTERNET` | Utilisée uniquement si vous lancez manuellement le diagnostic de risque assisté ; le filtrage principal fonctionne 100 % hors ligne. | Optionnelle |

> **Aucune permission large de stockage :** HyperContacts utilise l'Android Photo Picker (`PickVisualMedia`) pour les avatars de contacts et ne demande jamais `READ_EXTERNAL_STORAGE` ni `READ_MEDIA_IMAGES`.

---

## Installation et Prérequis

- **Système minimal :** Android 7.0 (API 24)
- **Système recommandé :** Android 13 – Android 16 et **Xiaomi HyperOS 4**
- **Télécharger l'APK :** Récupérez la dernière version signée sur [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases).

### Configuration initiale (Android et Xiaomi HyperOS 4)
1. Ouvrez **HyperContacts → Paramètres (onglet Bouclier)** et activez les rôles **Application Téléphone par défaut** et **Identification de l'appelant et spam**.
2. *(Enregistrement sur Xiaomi / HyperOS 4)* Avant d'activer le service d'accessibilité **Enregistrement d'appels HyperContacts**, ouvrez **Paramètres → Applications → Gérer les applications → HyperContacts → ⋮ (en haut à droite) → Autoriser les paramètres restreints**, puis activez le service dans **Accessibilité → Applications téléchargées**.
3. *(Optionnel)* Définissez la batterie sur *Aucune restriction* et activez *Démarrage automatique* sous HyperOS pour une fiabilité optimale.

### Compiler depuis les sources
```bash
# Compiler l'APK de débogage
gradle :app:assembleDebug

# Exécuter les tests unitaires et Robolectric
gradle :app:testDebugUnitTest
```

---

## Architecture et Stack Technique

- **Langage et concurrence :** Kotlin, Kotlin Coroutines et `StateFlow` (architecture MVVM)
- **Interface utilisateur :** Jetpack Compose, Material Design 3 (Barre inférieure adaptative / Navigation Rail), Navigation Compose, Coil Compose
- **Persistance locale :** Room (`HyperDatabase` avec KSP) et Jetpack DataStore (`PrivacyPreferences`)
- **APIs système et audio :** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + compresseur/limiteur DSP PCM 16 bits temps réel, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **Tests :** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # Conteneur d'application, canaux de notification et actualisation de langue
├── MainActivity.kt                  # Scaffold M3 edge-to-edge, intents d'appel et navigation adaptative
├── InCallActivity.kt                # Écran d'appel actif plein écran sur écran verrouillé
├── ai/                              # Classificateur de risque optionnel et inférence régionale localisée
├── audio/                           # CallAudioManager et EnhancedAudioRecordBackend (DSP PCM + AAC)
├── data/                            # Base Room, DAOs, DataStore et synchronisation ContactsContract
├── service/                         # HyperInCallService, HyperCallScreeningService et enregistreur d'Accessibilité
└── ui/                              # ViewModel et écrans Compose (Récents, Historique, Contacts, Coffre, Paramètres)
```

---

## Auteur et Licence

Créé par **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

Dépôt : [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

Publié sous **Licence MIT**. Voir [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE) pour plus de détails.
