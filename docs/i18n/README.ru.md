<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Логотип HyperContacts" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Приватная звонилка для Android, интеллектуальный антиспам-фильтр HyperShield и защищённое хранилище записей разговоров для Android и Xiaomi HyperOS.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Платформа: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="Лицензия" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="Последний релиз" /></a>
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
    <a href="README.ko.md">한국어</a> ·
    <strong>Русский</strong>
  </p>
</div>

---

## Скриншоты

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="Телефон и Недавние" width="240" /><br />
        <sub><b>Телефон и Недавние</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="Полноэкранный вызов" width="240" /><br />
        <sub><b>Полноэкранный вызов</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="Хранилище записей" width="240" /><br />
        <sub><b>Хранилище записей</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield и Настройки" width="240" /><br />
        <sub><b>HyperShield и Настройки</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## Основные возможности

- **Одновременная работа как «Телефон» и «Антиспам»:** Выступает сразу в ролях приложения телефона по умолчанию (`ROLE_DIALER` / `InCallService`) и определителя спама (`ROLE_CALL_SCREENING` / `CallScreeningService`) с полноэкранным экраном вызова поверх экрана блокировки (`InCallActivity`).
- **Интеллектуальная фильтрация HyperShield и интерактивный симулятор (100% бесплатно офлайн + опциональный Gemini ИИ):** Работает **100% бесплатно и без интернета** на базе локального умного движка правил (STIR/SHAKEN против подмены, блокировка скрытых номеров, международные префиксы, «Тихие часы» с **исключением для Избранных и VIP**, свои правила, белый/чёрный списки), позволяет по желанию добавить собственный **бесплатный API-ключ Google AI Studio (Gemini)** в настройках, включает **интерактивный симулятор входящих вызовов** с пошаговым разбором и **сгруппированную историю фильтрации** с подробной хронологией по каждому номеру.
- **Чёткая запись разговоров (Оптимизировано для HyperOS 4):** Записывает входящие и исходящие вызовы через выделенный foreground-сервис `AccessibilityService` и `AudioRecord` (`UNPROCESSED` с автоматическим откатом на `VOICE_RECOGNITION`), применяя в реальном времени 16-битный PCM-компрессор динамического диапазона и автовыравнивание перед кодированием в AAC/M4A.
- **Защищённое хранилище и встроенный плеер:** Файлы хранятся строго в приватной папке приложения (скрыты от публичной галереи), защищены **биометрией / PIN-кодом**, поддерживают мгновенное переключение **Динамик / Разговорный динамик**, **усиление голоса (+18 дБ)**, скорость воспроизведения, диагностику размера/длительности и безопасную отправку через `FileProvider`.
- **Полноэкранное управление вызовом:** Таймер разговора в реальном времени, индикатор активной записи, клавиатура DTMF, Удержание, Добавление вызова, Конференц-связь, выбор аудиовыхода (*Bluetooth*, *Гарнитура*, *Динамик*, *Громкая связь*) и единые динамические уведомления.
- **Современные контакты, источники аккаунтов и T9-клавиатура:** Локальная книга с двусторонней синхронизацией и реальным удалением из системы Android (`ContactsContract`), **селектор источников и аккаунтов** (*Google*, *Телефон/Локально*, *SIM*, *WhatsApp*), лента Избранных и VIP, умный номеронабиратель и Android Photo Picker (`PickVisualMedia`).
- **Нативная локализация на 10 языках:** Поддержка выбора языка для приложения в Android 13+ (`locales_config.xml`), славянские и CLDR-формы множественного числа и мгновенное обновление интерфейса без перезапуска.

---

## Разрешения и конфиденциальность

HyperContacts построен по принципу **100 % локальной обработки**. Ваши контакты, журнал вызовов, правила блокировки, списки репутации и записи разговоров остаются исключительно на вашем устройстве — без трекеров и облачной выгрузки записей.

| Разрешение | Назначение | Обязательно / Опционально |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Синхронизация и управление локальной книгой контактов, определение известных и VIP-номеров. | Опционально (Рекомендуется) |
| `CALL_PHONE` | Совершение исходящих вызовов из Недавних, Контактов и Номеронабирателя. | Обязательно для звонилки |
| `RECORD_AUDIO` | Захват речи для ручной или автоматической записи разговоров. | Опционально (Запись) |
| `MODIFY_AUDIO_SETTINGS` | Корректное переключение воспроизведения записей между громкой связью и разговорным динамиком. | Опционально (Воспроизведение) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Стабильная работа управления вызовами и записи в фоне на Android 14–16. | Обязательно для вызовов / записи |
| `POST_NOTIFICATIONS` | Отображение динамического управления вызовом и предупреждений о подозрительных звонках. | Опционально (Рекомендуется) |
| `USE_BIOMETRIC` | Разблокировка приватного хранилища записей отпечатком пальца или лицом. | Опционально (Блокировка) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | Системные роли для управления вызовами и фильтрации спама до звонка. | Системная роль |
| `BIND_ACCESSIBILITY_SERVICE` | Требуется на Xiaomi/HyperOS для захвата аудио во время активного звонка. **Не читает экран и данные интерфейса.** | Опционально (Запись в HyperOS) |
| `INTERNET` | Используется только при ручном запуске опциональной диагностики риска; основной фильтр работает на 100 % офлайн. | Опционально |

> **Без широкого доступа к файлам:** Для аватаров контактов используется системный Android Photo Picker (`PickVisualMedia`) — разрешения `READ_EXTERNAL_STORAGE` и `READ_MEDIA_IMAGES` не запрашиваются.

---

## Установка и требования

- **Минимальная ОС:** Android 7.0 (API 24)
- **Рекомендуемая ОС:** Android 13 – Android 16 и **Xiaomi HyperOS 4**
- **Скачать APK:** Загрузите последний подписанный релиз в разделе [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases).

### Первоначальная настройка (Android и Xiaomi HyperOS 4)
1. Откройте **HyperContacts → Настройки (вкладка «Щит»)** и назначьте роли **Приложение телефона по умолчанию** и **Определитель номера и спама**.
2. *(Запись звонков на Xiaomi / HyperOS 4)* Перед включением службы спецвозможностей **Запись вызовов HyperContacts** перейдите в **Настройки → Приложения → Все приложения → HyperContacts → ⋮ (справа сверху) → Разрешить настройки с ограниченным доступом**, затем включите службу в разделе **Спецвозможности → Скачанные приложения**.
3. *(Опционально)* В настройках батареи HyperOS выберите *Нет ограничений* и включите *Автозапуск* для бесперебойной фильтрации и записи.

### Сборка из исходного кода
```bash
# Собрать отладочный APK
gradle :app:assembleDebug

# Запустить модульные и Robolectric-тесты
gradle :app:testDebugUnitTest
```

---

## Архитектура и стек технологий

- **Язык и асинхронность:** Kotlin, Kotlin Coroutines и `StateFlow` (архитектура MVVM)
- **Интерфейс:** Jetpack Compose, Material Design 3 (адаптивная нижняя панель / Navigation Rail), Navigation Compose, Coil Compose
- **Локальное хранилище:** Room (`HyperDatabase` с KSP) и Jetpack DataStore (`PrivacyPreferences`)
- **Системные и аудио API:** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + DSP-компрессор/лимитер 16-бит PCM в реальном времени, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **Тестирование:** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # Контейнер приложения, каналы уведомлений и смена языка на лету
├── MainActivity.kt                  # Edge-to-edge M3 Scaffold, интенты набора и адаптивная навигация
├── InCallActivity.kt                # Полноэкранный экран вызова поверх экрана блокировки
├── ai/                              # Опциональный классификатор рисков и локализованное определение региона
├── audio/                           # CallAudioManager и EnhancedAudioRecordBackend (PCM DSP + AAC)
├── data/                            # Room БД, DAO, DataStore и синхронизация ContactsContract
├── service/                         # HyperInCallService, HyperCallScreeningService и сервис записи
└── ui/                              # ViewModel и экраны Compose (Недавние, История, Контакты, Хранилище, Настройки)
```

---

## Автор и лицензия

Создано **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

Репозиторий: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

Распространяется под **лицензией MIT**. Подробнее см. в файле [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE).
