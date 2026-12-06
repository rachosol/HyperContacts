<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperContacts ロゴ" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Android および Xiaomi HyperOS 向けに設計された、プライバシー重視の電話アプリ・HyperShield 迷惑電話対策・プライベート通話録音保管庫。</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="プラットフォーム: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="ライセンス" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="最新リリース" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <a href="README.es.md">Español</a> ·
    <a href="README.pt.md">Português</a> ·
    <a href="README.fr.md">Français</a> ·
    <a href="README.de.md">Deutsch</a> ·
    <a href="README.it.md">Italiano</a> ·
    <a href="README.zh-CN.md">简体中文</a> ·
    <strong>日本語</strong> ·
    <a href="README.ko.md">한국어</a> ·
    <a href="README.ru.md">Русский</a>
  </p>
</div>

---

## スクリーンショット

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="電話と履歴" width="240" /><br />
        <sub><b>電話と履歴</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="フルスクリーン通話画面" width="240" /><br />
        <sub><b>フルスクリーン通話画面</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="プライベート録音保管庫" width="240" /><br />
        <sub><b>録音保管庫</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield と設定" width="240" /><br />
        <sub><b>HyperShield と設定</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## 主な機能

- **デフォルト電話＆迷惑電話対策のデュアル統合:** デフォルトの電話アプリ（`ROLE_DIALER` / `InCallService`）および発信者番号・迷惑電話アプリ（`ROLE_CALL_SCREENING` / `CallScreeningService`）として同時に動作し、ロック画面対応のフルスクリーン通話画面（`InCallActivity`）を提供します。
- **HyperShield インテリジェントフィルタ＆対話型シミュレーター（完全無料オフライン + 任意 Gemini AI）：** ローカルのインテリジェントルールエンジンで**完全無料・オフライン**動作（STIR/SHAKEN なりすまし検証、非通知番号ブロック、国際プレフィックスフィルタ、**お気に入り・VIP 許可付きおやすみ時間**、カスタムルール、ホワイトリスト／ブラックリスト）。さらに設定画面で**無料の Google AI Studio（Gemini）APIキー**を任意入力でき、段階別トレース付き**対話型着信シミュレーター**と番号ごとの時系列タイムライン付き**グループ化フィルター履歴**を搭載。
- **高明瞭度な通話録音（HyperOS 4 対応）:** フォアグラウンド `AccessibilityService` と `AudioRecord`（`UNPROCESSED` 優先・`VOICE_RECOGNITION` 自動フォールバック）により発着信を録音し、AAC/M4A エンコード前にリアルタイム 16 ビット PCM ダイナミックレンジコンプレッサー＆自動レベル調整を適用します。
- **プライベート保管庫＆内蔵プレーヤー:** 録音はアプリ専用ローカル領域にのみ保存（公開ギャラリー非表示）され、**生体認証 / PIN ロック**、**スピーカー / 受話口の即時切替**、**+18 dB 音声ブースト**、再生速度変更、ファイルサイズ・長さ診断、`FileProvider` による安全な共有に対応します。
- **フルスクリーン通話コントロール:** リアルタイム通話タイマー、録音インジケーター、DTMF キーパッド、保留、通話追加、グループ通話マージ、音声出力切替（*Bluetooth*・*ヘッドセット*・*受話口*・*スピーカー*）、統合された動的通知を備えています。
- **モダンな連絡先、アカウントソース選択＆ T9 ダイヤラー:** Android システムとの双方向同期・完全削除（`ContactsContract`）、**アカウント／ソースフィルター**（*Google*・*本体/ローカル*・*SIM*・*WhatsApp*）、お気に入り／VIP カルーセル、T9 キーパッド、広範なストレージ権限不要の Android フォトピッカー（`PickVisualMedia`）を搭載。
- **10 言語ネイティブ対応:** Android 13+ のアプリごとの言語設定（`locales_config.xml`）、CLDR 複数形ルール、再起動不要のライブ言語更新に対応しています。

---

## 権限とプライバシー

HyperContacts は **100% ローカルファースト設計** です。連絡先、通話履歴、ブロックルール、評価リスト、通話録音はすべて端末内にのみ保存され、トラッカーやクラウド送信は一切行いません。

| 権限 | 用途 | 必須 / オプション |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | ローカル連絡先の同期・管理、既知の連絡先や VIP の識別。 | オプション（推奨） |
| `CALL_PHONE` | 履歴・連絡先・ダイヤルパッドから直接発信するため。 | ダイヤラーに必須 |
| `RECORD_AUDIO` | 手動または自動の通話録音で音声を取得するため。 | オプション（録音） |
| `MODIFY_AUDIO_SETTINGS` | 録音再生の出力をスピーカーと受話口で切り替えるため。 | オプション（再生） |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Android 14–16 のバックグラウンドで通話管理と録音を安定動作させるため。 | 通話 / 録音に必須 |
| `POST_NOTIFICATIONS` | 進行中の通話コントロール通知と不審な着信アラートを表示するため。 | オプション（推奨） |
| `USE_BIOMETRIC` | 指紋・顔認証でプライベート録音保管庫をロック解除するため。 | オプション（保管庫ロック） |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | 通話制御および着信前の迷惑電話フィルタリングを行うシステムロール。 | システムロール |
| `BIND_ACCESSIBILITY_SERVICE` | Xiaomi/HyperOS で通話中の音声を取得するために必要。**画面内容や UI データは一切読み取りません。** | オプション（HyperOS 録音） |
| `INTERNET` | ユーザーが任意のリスク診断を実行した場合のみ使用。基本フィルタは 100% オフライン動作。 | オプション |

> **広範なストレージ権限は不要:** 連絡先画像には Android フォトピッカー（`PickVisualMedia`）を使用し、`READ_EXTERNAL_STORAGE` や `READ_MEDIA_IMAGES` は要求しません。

---

## インストールと動作要件

- **最小 OS:** Android 7.0 (API 24)
- **推奨 OS:** Android 13 – Android 16 および **Xiaomi HyperOS 4**
- **APK ダウンロード:** 最新の署名済みリリースを [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases) から入手してください。

### 初期セットアップ（Android / Xiaomi HyperOS 4）
1. **HyperContacts → 設定（シールドタブ）** を開き、**デフォルトの電話アプリ** と **発信者番号・迷惑電話アプリ** のロールを許可します。
2. *（Xiaomi / HyperOS 4 での通話録音）* ユーザー補助サービス **HyperContacts 通話録音** を有効化する前に、**設定 → アプリ → アプリを管理 → HyperContacts → 右上の ⋮ → 制限付き設定を許可** を実行し、その後 **ユーザー補助 → ダウンロードしたアプリ** から有効化してください。
3. *（任意）* HyperOS でバッテリーセーバーを *制限なし* に設定し、*自動起動* を有効にすると安定動作します。

### ソースからビルド
```bash
# デバッグ APK をビルド
gradle :app:assembleDebug

# ユニットテストおよび Robolectric テストを実行
gradle :app:testDebugUnitTest
```

---

## アーキテクチャ・技術スタック

- **言語・非同期処理:** Kotlin、Kotlin Coroutines、`StateFlow`（MVVM アーキテクチャ）
- **UI フレームワーク:** Jetpack Compose、Material Design 3（アダプティブボトムバー / ナビゲーションレール）、Navigation Compose、Coil Compose
- **ローカル永続化:** Room（`HyperDatabase` + KSP）、Jetpack DataStore（`PrivacyPreferences`）
- **システム・オーディオ API:** `InCallService`、`CallScreeningService`、`AccessibilityService`、`RoleManager`、`AudioRecord` + リアルタイム 16-bit PCM DSP コンプレッサー／リミッター、`MediaCodec` / `MediaMuxer`（AAC `.m4a`）、`LoudnessEnhancer`、`BiometricPrompt`、`FileProvider`、`PickVisualMedia`
- **テスト:** JUnit 4、Robolectric、Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # アプリコンテナ、通知チャンネル、ライブ言語更新
├── MainActivity.kt                  # Edge-to-edge M3 UI、発信インテント、アダプティブナビゲーション
├── InCallActivity.kt                # ロック画面対応フルスクリーン通話画面
├── ai/                              # 任意のリスク分類器およびローカライズ地域判定
├── audio/                           # CallAudioManager および EnhancedAudioRecordBackend (PCM DSP + AAC)
├── data/                            # Room DB、DAO、DataStore、ContactsContract 同期
├── service/                         # HyperInCallService、HyperCallScreeningService、録音用ユーザー補助サービス
└── ui/                              # ViewModel および Compose 画面（履歴、フィルター、連絡先、保管庫、設定）
```

---

## 作者とライセンス

作成者: **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

リポジトリ: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

**MIT ライセンス** の下で公開されています。詳細は [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE) をご覧ください。
