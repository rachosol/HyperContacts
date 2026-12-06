<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="HyperContacts 图标" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>专为 Android 与小米澎湃 OS (HyperOS) 打造的隐私优先拨号器、HyperShield 智能拦截与私密通话录音保险库。</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="平台: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="许可证" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="最新版本" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <a href="README.es.md">Español</a> ·
    <a href="README.pt.md">Português</a> ·
    <a href="README.fr.md">Français</a> ·
    <a href="README.de.md">Deutsch</a> ·
    <a href="README.it.md">Italiano</a> ·
    <strong>简体中文</strong> ·
    <a href="README.ja.md">日本語</a> ·
    <a href="README.ko.md">한국어</a> ·
    <a href="README.ru.md">Русский</a>
  </p>
</div>

---

## 应用截图

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="电话与最近通话" width="240" /><br />
        <sub><b>电话与最近通话</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="全屏通话界面" width="240" /><br />
        <sub><b>全屏通话界面</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="私密录音保险库" width="240" /><br />
        <sub><b>私密录音保险库</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield 与设置" width="240" /><br />
        <sub><b>HyperShield 与设置</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## 核心特性

- **默认电话与来电拦截双角色集成：** 同时作为系统默认电话应用（`ROLE_DIALER` / `InCallService`）和默认来电识别与防骚扰应用（`ROLE_CALL_SCREENING` / `CallScreeningService`），支持锁屏全屏通话界面（`InCallActivity`）。
- **HyperShield 智能拦截与交互式模拟器（100% 免费离线 + 可选 Gemini AI）：** 开箱即用，通过本地智能规则引擎**100% 免费且无需联网**运行（STIR/SHAKEN 防伪验证、隐藏号码拦截、国际字冠过滤、智能静音时段与 **收藏夹/VIP 例外**、自定义规则与本地黑白名单），并可在设置中按需填入自己的 **免费 Google AI Studio（Gemini）API 密钥**，配备带分步规则追踪的**交互式来电过滤模拟器**以及**按号码分组的已过滤记录**与时间线视图。
- **高清晰度通话录音（深度适配 HyperOS 4）：** 通过前台无障碍服务（`AccessibilityService`）与 `AudioRecord`（优先 `UNPROCESSED` 音源并自动回退至 `VOICE_RECOGNITION`）录制备份双端语音，并在编码为 AAC/M4A 前进行实时 16 位 PCM 动态范围压缩与自动电平平衡。
- **内置播放器与保险库加密保护：** 录音仅保存在应用私有目录（不会出现在系统相册或媒体库中），支持 **生物识别 / PIN 码锁定**、**扬声器 / 听筒一键切换**、**+18 dB 人声增强**、倍速播放、文件大小与时长诊断以及通过 `FileProvider` 安全分享。
- **全屏通话控制体验：** 实时通话计时器、录音状态指示、DTMF 拨号盘、通话保持、添加通话、多方合并、音频输出切换（*蓝牙*、*有线耳机*、*听筒*、*扬声器*）以及整合式动态通话通知。
- **现代通讯录、账户来源与 T9 智能拨号：** 本地通讯录与 Android 系统双向同步及彻底删除（`ContactsContract`）、**账户来源筛选与同步选择**（*Google*、*本机/本地*、*SIM 卡*、*WhatsApp*）、收藏与 VIP 快捷栏、T9 拨号盘，以及零存储权限的 Android 照片选择器（`PickVisualMedia`）。
- **原生 10 国语言支持：** 支持 Android 13+ 应用内单独语言设置（`locales_config.xml`）、CLDR 复数规则以及切换语言时的实时热刷新。

---

## 权限与隐私说明

HyperContacts 采用 **100% 本地优先架构**。您的联系人、通话记录、自定义拦截规则、信誉名单与通话录音全部保存在本地设备，无任何数据分析追踪器或云端录音上传。

| 权限 | 用途说明 | 必需 / 可选 |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | 同步并管理本地通讯录，识别已知联系人及 VIP 联系人。 | 可选（推荐） |
| `CALL_PHONE` | 直接从最近通话、联系人或拨号盘发起呼出电话。 | 拨号器必需 |
| `RECORD_AUDIO` | 用于手动或自动通话录音时采集语音。 | 可选（录音功能） |
| `MODIFY_AUDIO_SETTINGS` | 在播放录音时于扬声器与听筒之间平滑切换输出。 | 可选（播放功能） |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | 在 Android 14–16 后台稳定运行通话管理与录音服务。 | 通话 / 录音必需 |
| `POST_NOTIFICATIONS` | 显示动态通话控制通知及可疑来电提醒。 | 可选（推荐） |
| `USE_BIOMETRIC` | 使用指纹或面容解锁私密录音保险库。 | 可选（保险库锁） |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | 系统角色权限，用于接管通话界面并在响铃前拦截骚扰电话。 | 系统角色 |
| `BIND_ACCESSIBILITY_SERVICE` | 在小米/澎湃 OS 通话期间采集音频所需。**绝不读取屏幕内容或任何界面数据。** | 可选（HyperOS 录音） |
| `INTERNET` | 仅在您主动触发可选风险诊断时使用；核心拦截功能 100% 离线运行。 | 可选 |

> **零宽泛存储权限：** HyperContacts 使用 Android 系统照片选择器（`PickVisualMedia`）设置联系人头像，从不申请 `READ_EXTERNAL_STORAGE` 或 `READ_MEDIA_IMAGES`。

---

## 安装与环境要求

- **最低系统要求：** Android 7.0 (API 24)
- **推荐系统：** Android 13 – Android 16 及 **小米澎湃 OS (HyperOS 4)**
- **下载安装包：** 前往 [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases) 获取最新签名 APK。

### 首次配置指南（Android 与小米 HyperOS 4）
1. 打开 **HyperContacts → 设置（护盾标签页）**，依次授予 **默认电话应用** 与 **来电显示和骚扰电话应用** 角色。
2. *（小米 / HyperOS 4 通话录音）* 在开启 **HyperContacts 通话录音** 无障碍服务前，请先进入 **设置 → 应用设置 → 应用管理 → HyperContacts → 右上角 ⋮ → 允许受限设置**，再前往 **无障碍 → 已下载的应用** 中开启。
3. *（可选）* 在 HyperOS 中将省电策略设为 *无限制* 并开启 *自启动*，确保拦截与录音服务不被系统终止。

### 从源码构建
```bash
# 构建调试版 APK
gradle :app:assembleDebug

# 运行单元测试与 Robolectric 本地化/音频测试
gradle :app:testDebugUnitTest
```

---

## 架构与技术栈

- **语言与并发：** Kotlin、Kotlin Coroutines 与 `StateFlow`（MVVM 架构）
- **界面框架：** Jetpack Compose、Material Design 3（自适应底部导航栏 / 侧边导航栏）、Navigation Compose、Coil Compose
- **本地存储：** Room（`HyperDatabase` + KSP）与 Jetpack DataStore（`PrivacyPreferences`）
- **系统与音频 API：** `InCallService`、`CallScreeningService`、`AccessibilityService`、`RoleManager`、`AudioRecord` + 实时 16 位 PCM DSP 压缩/限幅器、`MediaCodec` / `MediaMuxer`（AAC `.m4a`）、`LoudnessEnhancer`、`BiometricPrompt`、`FileProvider`、`PickVisualMedia`
- **测试框架：** JUnit 4、Robolectric、Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # 应用容器、通知渠道与实时语言刷新
├── MainActivity.kt                  # 沉浸式 M3 主界面、拨号 Intent 与自适应导航
├── InCallActivity.kt                # 锁屏全屏通话界面
├── ai/                              # 可选风险分类器与本地化归属地识别
├── audio/                           # CallAudioManager 与 EnhancedAudioRecordBackend（PCM DSP + AAC）
├── data/                            # Room 数据库、DAO、DataStore 与 ContactsContract 同步
├── service/                         # HyperInCallService、HyperCallScreeningService 与无障碍录音服务
└── ui/                              # ViewModel 与 Compose 页面（通话记录、拦截历史、联系人、保险库、设置）
```

---

## 作者与许可证

作者：**Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

项目地址：[github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

本项目采用 **MIT 许可证** 开源，详情请查阅 [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE)。
