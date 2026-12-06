<div align="center">
  <img src="../../app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" alt="Logotipo do HyperContacts" width="112" />
  <h1>HyperContacts</h1>
  <p><strong>Discador Android focado em privacidade, bloqueador de spam HyperShield e cofre privado de gravação de chamadas criado para Android e Xiaomi HyperOS.</strong></p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Plataforma: Android" />
    <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
    <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-0A84FF?style=flat-square" alt="Min SDK 24" />
    <a href="https://github.com/rachosol/HyperContacts/blob/main/LICENSE"><img src="https://img.shields.io/github/license/rachosol/HyperContacts?style=flat-square&color=10B981" alt="Licença" /></a>
    <a href="https://github.com/rachosol/HyperContacts/releases"><img src="https://img.shields.io/github/v/release/rachosol/HyperContacts?style=flat-square&color=6366F1" alt="Última Versão" /></a>
  </p>

  <p>
    <a href="../../README.md">English</a> ·
    <a href="README.es.md">Español</a> ·
    <strong>Português</strong> ·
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

## Capturas de tela

<div align="center">
  <table>
    <tr>
      <td align="center">
        <img src="../screenshots/01_home.png" alt="Telefone e Recentes" width="240" /><br />
        <sub><b>Telefone e Recentes</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/02_incall.png" alt="Chamada em tela cheia" width="240" /><br />
        <sub><b>Chamada em tela cheia</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/03_recordings.png" alt="Cofre de Gravações" width="240" /><br />
        <sub><b>Cofre de Gravações</b></sub>
      </td>
      <td align="center">
        <img src="../screenshots/04_settings.png" alt="HyperShield e Configurações" width="240" /><br />
        <sub><b>HyperShield e Configurações</b></sub>
      </td>
    </tr>
  </table>
</div>

---

## Recursos principais

- **Integração dupla de Telefone e Identificador de Spam:** Opera simultaneamente como aplicativo de telefone padrão (`ROLE_DIALER` / `InCallService`) e identificador de chamadas e spam (`ROLE_CALL_SCREENING` / `CallScreeningService`), com interface em tela cheia sobre a tela de bloqueio (`InCallActivity`).
- **Filtragem inteligente HyperShield e simulador interativo (100% grátis offline + Gemini IA opcional):** Funciona **100% grátis e offline** com o motor local de regras inteligentes (STIR/SHAKEN anti-spoofing, bloqueio de números ocultos, filtro de prefixos internacionais, Horário Silencioso Inteligente com **exceção para Favoritos e VIP**, regras personalizadas e Lista Branca/Negra), oferece opção para adicionar sua própria **API Key gratuita do Google AI Studio (Gemini)** em Configurações, inclui um **simulador interativo de chamadas recebidas** com rastreamento passo a passo e histórico **Filtrado agrupado por número** com linha do tempo cronológica.
- **Cofre de gravação de alta nitidez (Pronto para HyperOS 4):** Captura chamadas recebidas e efetuadas por meio de um `AccessibilityService` em primeiro plano + `AudioRecord` (`UNPROCESSED` com fallback automático para `VOICE_RECOGNITION`), aplicando compressão dinâmica e nivelamento automático PCM de 16 bits em tempo real antes da codificação AAC/M4A.
- **Reprodutor integrado e segurança do cofre:** Armazenamento estritamente local no diretório privado do app (oculto da galeria pública), bloqueio por **Biometria / PIN**, alternância instantânea entre **Alto-falante e Auricular**, **Reforço de voz (+18 dB)**, controle de velocidade, diagnóstico de tamanho/duração e compartilhamento seguro via `FileProvider`.
- **Controles completos de chamada ativa:** Cronômetro em tempo real, indicador visual de gravação, teclado DTMF, Espera, Adicionar chamada, Conferência, seletor de saída de áudio (*Bluetooth*, *Fones*, *Auricular*, *Alto-falante*) e notificações dinâmicas unificadas.
- **Contatos modernos, fontes de conta e discador T9:** Agenda local com sincronização e exclusão real bidirecional no Android (`ContactsContract`), **seletor de fontes e contas** (*Google*, *Telefone/Local*, *SIM*, *WhatsApp*), carrossel de Favoritos/VIP, teclado inteligente e Android Photo Picker (`PickVisualMedia`).
- **Localização nativa em 10 idiomas:** Suporte completo ao Idioma por aplicativo do Android 13+ (`locales_config.xml`), plurais gramaticais CLDR e atualização instantânea sem reiniciar o app.

---

## Permissões e Privacidade

O HyperContacts segue uma arquitetura **100% local-first**. Seus contatos, histórico de chamadas, regras de bloqueio, listas de reputação e gravações permanecem exclusivamente no seu dispositivo, sem rastreadores ou envio para a nuvem.

| Permissão | Finalidade | Obrigatória / Opcional |
| :--- | :--- | :--- |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Sincronizar e gerenciar a agenda local e identificar contatos conhecidos e VIPs. | Opcional (Recomendado) |
| `CALL_PHONE` | Realizar chamadas diretamente de Recentes, Contatos ou do Discador. | Obrigatória para Discador |
| `RECORD_AUDIO` | Capturar áudio de voz para gravações manuais ou automáticas. | Opcional (Gravação) |
| `MODIFY_AUDIO_SETTINGS` | Alternar corretamente a saída da reprodução entre Alto-falante e Auricular. | Opcional (Reprodução) |
| `FOREGROUND_SERVICE` (`microphone`, `phoneCall`) | Manter chamadas ativas e gravações estáveis em segundo plano no Android 14–16. | Obrigatória para Chamadas / Gravação |
| `POST_NOTIFICATIONS` | Exibir controles dinâmicos de chamada ativa e alertas de chamadas suspeitas. | Opcional (Recomendado) |
| `USE_BIOMETRIC` | Desbloquear o Cofre Privado de Gravações com impressão digital ou biometria facial. | Opcional (Bloqueio do Cofre) |
| `BIND_INCALL_SERVICE` / `BIND_SCREENING_SERVICE` | Funções do sistema que permitem gerenciar chamadas e filtrar spam antes de tocar. | Função do sistema |
| `BIND_ACCESSIBILITY_SERVICE` | Necessária no Xiaomi/HyperOS para capturar áudio durante chamadas ativas. **Não lê o conteúdo da tela nem dados da interface.** | Opcional (Gravação no HyperOS) |
| `INTERNET` | Usada apenas se você executar voluntariamente o diagnóstico de risco; a filtragem principal funciona 100% offline. | Opcional |

> **Zero permissões amplas de armazenamento:** O HyperContacts usa o Android Photo Picker (`PickVisualMedia`) para avatares de contato e nunca solicita `READ_EXTERNAL_STORAGE` ou `READ_MEDIA_IMAGES`.

---

## Instalação e Requisitos

- **Sistema mínimo:** Android 7.0 (API 24)
- **Sistema recomendado:** Android 13 – Android 16 e **Xiaomi HyperOS 4**
- **Baixar APK:** Obtenha a versão assinada mais recente em [**GitHub Releases**](https://github.com/rachosol/HyperContacts/releases).

### Configuração inicial (Android e Xiaomi HyperOS 4)
1. Abra **HyperContacts → Configurações (aba Escudo)** e conceda as funções de **App de Telefone padrão** e **Identificador de chamadas e spam**.
2. *(Gravação no Xiaomi / HyperOS 4)* Antes de ativar o serviço de acessibilidade **Gravação de chamadas HyperContacts**, acesse **Configurações → Apps → Gerenciar apps → HyperContacts → ⋮ (canto superior direito) → Permitir configurações restritas**, e ative o serviço em **Acessibilidade → Apps baixados**.
3. *(Opcional)* Defina a economia de bateria como *Sem restrições* e habilite *Início automático* no HyperOS para garantir o filtro e a gravação contínuos.

### Compilar a partir do código-fonte
```bash
# Compilar APK de depuração
gradle :app:assembleDebug

# Executar testes unitários e Robolectric
gradle :app:testDebugUnitTest
```

---

## Arquitetura e Stack Técnico

- **Linguagem e concorrência:** Kotlin, Kotlin Coroutines e `StateFlow` (arquitetura MVVM)
- **Interface:** Jetpack Compose, Material Design 3 (Barra inferior adaptável / Navigation Rail), Navigation Compose, Coil Compose
- **Persistência local:** Room (`HyperDatabase` com KSP) e Jetpack DataStore (`PrivacyPreferences`)
- **APIs do sistema e áudio:** `InCallService`, `CallScreeningService`, `AccessibilityService`, `RoleManager`, `AudioRecord` + compressor/limitador DSP PCM de 16 bits em tempo real, `MediaCodec` / `MediaMuxer` (AAC `.m4a`), `LoudnessEnhancer`, `BiometricPrompt`, `FileProvider`, `PickVisualMedia`
- **Testes:** JUnit 4, Robolectric, Coroutines Test

```text
app/src/main/java/com/example/
├── HyperContactsApp.kt              # Contêiner do app, canais de notificação e atualização de idioma
├── MainActivity.kt                  # Scaffold M3 edge-to-edge, intents de discagem e navegação adaptável
├── InCallActivity.kt                # Tela cheia de chamada ativa sobre tela de bloqueio
├── ai/                              # Classificador de risco opcional e inferência regional localizada
├── audio/                           # CallAudioManager e EnhancedAudioRecordBackend (DSP PCM + AAC)
├── data/                            # Banco Room, DAOs, DataStore e sincronização ContactsContract
├── service/                         # HyperInCallService, HyperCallScreeningService e gravador de Acessibilidade
└── ui/                              # ViewModel e telas Compose (Recentes, Histórico, Contatos, Cofre, Ajustes)
```

---

## Autor e Licença

Criado por **Ramiro Choperena** — [github.com/rachosol](https://github.com/rachosol)

Repositório: [github.com/rachosol/HyperContacts](https://github.com/rachosol/HyperContacts)

Licenciado sob a **Licença MIT**. Consulte [LICENSE](https://github.com/rachosol/HyperContacts/blob/main/LICENSE) para mais detalhes.
