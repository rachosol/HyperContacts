<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperContacts 로고" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Android 및 Xiaomi HyperOS를 위해 설계된 개인정보 보호 중심 전화 앱, HyperShield 스팸 차단기 및 비공개 통화 녹음 보관함.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="플랫폼: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="라이선스" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="최신 릴리스" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <a href="README.es.md">Español</a> ·
    <a href="README.pt.md">Português</a> ·
    <a href="README.fr.md">Français</a> ·
    <a href="README.de.md">Deutsch</a> ·
    <a href="README.it.md">Italiano</a> ·
    <a href="README.zh-CN.md">简体中文</a> ·
    <a href="README.ja.md">日本語</a> ·
    <strong>한국어</strong> ·
    <a href="README.ru.md">Русский</a>
  </p>
</div>

---

## 스크린샷

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="전화 및 최근 기록" width="240" /><br />
        <sub><b>전화 및 최근 기록</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="전체 화면 통화 UI" width="240" /><br />
        <sub><b>전체 화면 통화 UI</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="비공개 녹음 보관함" width="240" /><br />
        <sub><b>비공개 녹음 보관함</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield 및 설정" width="240" /><br />
        <sub><b>HyperShield 및 설정</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## 주요 기능

- **기본 전화 및 스팸 필터 이중 통합:** 기본 전화 앱(`ROLE_DIALER` / `InCallService`)과 발신자 표시 및 스팸 앱(`ROLE_CALL_SCREENING` / `CallScreeningService`)으로 동시에 동작하며 잠금 화면 전체 통화 UI(`InCallActivity`)를 제공합니다.
- **HyperShield 지능형 통화 필터 및 인터랙티브 시뮬레이터 (100% 무료 오프라인 + 선택적 Gemini AI):** 로컬 지능형 규칙 엔진을 통해 인터넷 없이 **100% 무료 오프라인**으로 작동하며(STIR/SHAKEN 발신자 변조 방지, 발신번호 표시제한 차단, 국제 전화 접두사 필터, **즐겨찾기·VIP 예외 허용 스마트 방해 금지**, 사용자 지정 규칙, 로컬 허용/차단 목록), 설정에서 **무료 Google AI Studio(Gemini) API 키**를 선택적으로 입력할 수 있습니다. 단계별 분석이 포함된 **수신 전화 필터 시뮬레이터**와 번호별 시간순 타임라인이 있는 **그룹화된 필터링 기록**을 제공합니다.
- **고선명 통화 녹음 (HyperOS 4 최적화):** 포그라운드 `AccessibilityService`와 `AudioRecord`(`UNPROCESSED` 우선, `VOICE_RECOGNITION` 자동 폴백)로 수신/발신 통화를 캡처하며 AAC/M4A 인코딩 전 실시간 16비트 PCM 다이내믹 레인지 컴프레서 및 자동 레벨링을 적용합니다.
- **내장 플레이어 및 보관함 보안:** 앱 전용 로컬 저장소에만 보관(공개 갤러리 비노출), **생체 인증 / PIN 잠금**, 즉시 **스피커 / 수화기 출력 전환**, **+18 dB 음성 증폭**, 재생 속도 조절, 파일 크기/재생 시간 진단 및 `FileProvider` 안전 공유를 제공합니다.
- **전체 화면 통화 제어:** 실시간 통화 타이머, 녹음 상태 표시기, DTMF 키패드, 보류, 통화 추가, 다자간 통화 병합, 오디오 경로 선택(*Bluetooth*, *유선 헤드셋*, *수화기*, *스피커*) 및 통합 동적 알림을 지원합니다.
- **모던 주소록, 계정 출처 선택 및 T9 다이얼패드:** Android 시스템 양방향 동기화 및 실제 삭제(`ContactsContract`), **계정/출처 필터 및 선택 동기화**(*Google*, *휴대전화/로컬*, *SIM*, *WhatsApp*), 즐겨찾기/VIP 캐러셀, T9 키패드, 광범위한 저장소 권한이 필요 없는 Android 사진 선택기(`PickVisualMedia`)를 제공합니다.
- **10개 언어 네이티브 현지화:** Android 13+ 앱별 언어 설정(`locales_config.xml`), CLDR 복수형 규칙 및 앱 재시작 없는 실시간 언어 갱신을 지원합니다.

---

## 권한 및 개인정보 보호

HyperContacts는 **100% 로컬 우선(Local-First) 아키텍처**로 설계되었습니다. 연락처, 통화 기록, 차단 규칙, 평판 목록, 통화 녹음 파일은 모두 기기에만 저장되며 추적기나 클라우드 백업을 사용하지 않습니다.

| 권한 | 용도 | 필수 / 선택 |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | 로컬 주소록 동기화·관리 및 저장된 연락처·VIP 식별. | 선택 (권장) |
| `CALL_PHONE` | 최근 기록, 연락처 또는 다이얼패드에서 직접 전화를 발신. | 다이얼러 필수 |
| `RECORD_AUDIO` | 수동 또는 자동 통화 녹음을 위한 음성 오디오 캡처. | 선택 (녹음) |
| `MODIFY_AUDIO_SETTINGS` | 녹음 재생 시 스피커와 수화기 간 오디오 출력 전환. | 선택 (재생) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Android 14–16 백그라운드에서 통화 제어 및 녹음을 안정적으로 유지. | 통화 / 녹음 필수 |
| `POST_NOTIFICATIONS` | 진행 중인 통화 제어 알림 및 의심 전화 경고 표시. | 선택 (권장) |
| `USE_BIOMETRIC` | 지문 또는 얼굴 인식으로 비공개 녹음 보관함 잠금 해제. | 선택 (보관함 잠금) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | 통화 관리 및 벨이 울리기 전 스팸 필터링을 위한 시스템 역할. | 시스템 역할 |
| `BIND_ACCESSIBILITY_SERVICE` | Xiaomi/HyperOS 통화 중 오디오 캡처에 필요. **화면 내용이나 UI 데이터는 읽지 않습니다.** | 선택 (HyperOS 녹음) |
| `INTERNET` | 사용자가 선택적 위험 진단을 직접 실행할 때만 사용되며 기본 필터링은 100% 오프라인 동작. | 선택 |

> **광범위한 저장소 권한 없음:** HyperContacts는 연락처 아바타 선택에 Android 사진 선택기(`PickVisualMedia`)를 사용하며 `READ_EXTERNAL_STORAGE` 또는 `READ_MEDIA_IMAGES`를 요청하지 않습니다.

---

## 설치 및 요구 사항

- **최소 OS:** Android 7.0 (API 24)
- **권장 OS:** Android 13 – Android 16 및 **Xiaomi HyperOS 4**
- **APK 다운로드:** [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases)에서 최신 서명 버전을 다운로드하세요.

### 초기 설정 (Android 및 Xiaomi HyperOS 4)
1. **HyperContacts → 설정 (방패 탭)**을 열고 **기본 전화 앱**과 **발신자 표시 및 스팸 앱** 역할을 부여하세요.
2. *(Xiaomi / HyperOS 4 통화 녹음)* **HyperContacts 통화 녹음** 접근성 서비스를 켜기 전에 **설정 → 앱 → 앱 관리 → HyperContacts → 오른쪽 상단 ⋮ → 제한된 설정 허용**을 먼저 활성화한 뒤 **접근성 → 다운로드한 앱**에서 서비스를 켜세요.
3. *(선택)* HyperOS에서 배터리 절약을 *제한 없음*으로 설정하고 *자동 실행*을 켜면 안정적으로 작동합니다.

### 소스에서 빌드
```bash
# 디버그 APK 빌드
gradle :app:assembleDebug

# 단위 테스트 및 Robolectric 테스트 실행
gradle :app:testDebugUnitTest
```

---

## 아키텍처 및 기술 스택

- **언어 및 비동기:** Kotlin, Kotlin Coroutines & `StateFlow` (MVVM 아키텍처)
- **UI 프레임워크:** Jetpack Compose, Material Design 3 (적응형 하단 바 / 내비게이션 레일), Navigation Compose, Coil Compose
- **로컬 저장소:** Room (`HyperDatabase` + KSP) & Jetpack DataStore (`PrivacyPreferences`)
- **시스템 및 오디오 API:** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + 실시간 16비트 PCM DSP 컴프레서/리미터, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **테스트:** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # 앱 컨테이너, 알림 채널 및 실시간 언어 갱신
├── MainActivity.kt                  # Edge-to-edge M3 스캐폴드, 다이얼 인텐트 및 적응형 내비게이션
├── InCallActivity.kt                # 잠금 화면 지원 전체 화면 통화 액티비티
├── ai/                              # 선택적 위험 분류기 및 현지화 지역 추론
├── audio/                           # CallAudioManager 및 EnhancedAudioRecordBackend (PCM DSP + AAC)
├── data/                            # Room DB, DAO, DataStore 및 ContactsContract 동기화
├── service/                         # HyperInCallService, HyperCallScreeningService 및 접근성 녹음 서비스
└── ui/                              # ViewModel 및 Compose 화면 (최근 기록, 필터 기록, 연락처, 보관함, 설정)
```

---

## 작성자 및 라이선스

제작: **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

저장소: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

**MIT 라이선스**에 따라 배포됩니다. 자세한 내용은 [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE)를 참조하세요.
