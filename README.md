# Lock-In V2

Controle de tempo de tela, sessões de foco e rotinas para Android.

[Baixar Lock-In V2.0.9](https://github.com/daadvi/Lock-In/releases/tag/v2.0.9)

## Novidades da V2

- Nova interface com dock flutuante, cartões individuais de apps, tipografia Chakra Petch e ícones próprios, preservando a logo original.
- Temas claro, escuro e automático, com nove cores de destaque predefinidas.
- Gráficos de barras do uso total e por aplicativo, filtrados por dia, semana, mês e ano.
- Monitoramento mantido ao remover a janela do app pelos Recentes e contagem de uso interrompida com a tela apagada.
- Até três apps liberados durante o Foco e as rotinas, com retorno correto ao bloqueio e listas de escolhas independentes.
- Correções de eventos atrasados de acessibilidade, permissões do Android, contagem e navegação.
- Laranja mais vivo, troca de abas mais rápida e animações suaves na dock, nos pop-ups e no editor de limites.
- Ajustes com cartões padronizados, inclusive Vibração ao tocar, Seu nome e Conta e backup.
- Correção de ANR na tela de bloqueio e maior confiabilidade dos três atalhos do Foco.
- Quando a cota total chega a zero, a tela de bloqueio aparece mesmo se o Android impedir a abertura da atividade. A janela alternativa sai ao trocar de aplicativo.

[Notas da versão atual](docs/releases/v2.0.9.md) · [Notas da V2](docs/releases/v2.0.0.md)

---

## 📱 Capturas de Tela

| Início claro | Início escuro |
|:---:|:---:|
| ![Início claro](screenshots/v2-inicio-claro.png) | ![Início escuro](screenshots/v2-inicio-escuro.png) |

| Gráficos de uso | Três apps liberados no Foco |
|:---:|:---:|
| ![Gráficos de uso](screenshots/v2-estatisticas.png) | ![Foco](screenshots/v2-foco.png) |

| Ajustes: Foco e alertas | Ajustes: Conta e aparência |
|:---:|:---:|
| ![Ajustes: Foco e alertas](screenshots/v2-ajustes-foco.png) | ![Ajustes: Conta e aparência](screenshots/v2-ajustes-conta.png) |

*Capturas reais da interface no emulador Android 15, com dados de teste. Início, gráficos e ajustes foram atualizados na V2.0.5.*

---

## 🚀 Funcionalidades Principais

### ⏱️ Timer Contínuo (v1.3+)
- **Sem pausa**: o tempo conta continuamente enquanto o app monitorado está em foreground
- Não importa se o vídeo está pausado, no feed ou em tela cheia — o tempo sempre conta
- Quando o tempo acaba, o bloqueio é ativado instantaneamente

### 🎯 Modos de Limite
| Modo | Descrição |
|------|-----------|
| **Tempo Absoluto** | Limite total diário (ex: 15 min/dia) |
| **Somente Shorts/Reels** | Limita apenas vídeos curtos (TikTok, Reels, Shorts, Kwai) |
| **Vídeo Longo** | Permite vídeo longo, bloqueia apenas shorts |
| **Por Grupo** | Limite compartilhado entre vários apps (ex: todas as redes sociais = 1h) |

### 📅 Rotinas Inteligentes (v1.2+)
- **Modo Dispositivo Inteiro**: bloqueia o telefone todo em horários definidos
- **Modo Por Apps**: bloqueia **vários apps de uma vez** (seleção múltipla)
- Dias da semana personalizáveis
- Até 3 apps de emergência permitidos durante o bloqueio

### 🏝️ Ilha Flutuante Sempre Visível
- Contador regressivo em tempo real
- Barra de progresso visual
- Cores dinâmicas: verde → âmbar → vermelho (urgente)
- Posicionamento e tamanho personalizáveis
- Modo demo para testes

### 🛡️ Níveis de Bloqueio (Anti-Bypass)
| Nível | Repetições de Senha | Desbloqueios Diários | Proteção Extra |
|-------|---------------------|----------------------|----------------|
| **Básico** | 1 | 3 | — |
| **Determinado** | 3 | 2 | — |
| **Obcecado** | 5 | 1 | **Bloqueio Absoluto de Instalação** (irreversível) |

### 🔐 Frases de Desafio (Desbloqueio Consciente)
- Digitação **exata** (sem tolerância a typos)
- 3 tentativas apenas
- Texto em vermelho **apenas na 1ª falha** nas palavras erradas
- Frases motivacionais personalizáveis

### 🌐 Bloqueio de Sites + DNS
- Lista negra de domínios (funciona em todos os navegadores)
- VPN local (DNS sinkhole) — sem proxy externo
- Detecção de DoH (DNS over HTTPS) e bloqueio automático
- Funciona offline

### 🛑 Proteção Anti-Desinstalação
- Bloqueio na Play Store / instalador do sistema
- Proteção de Admin de Dispositivo
- Modo "Obcecado" = irreversível (só factory reset remove)

### 👥 Modo Amigos (Festa)
- Crie grupos com amigos
- Aprovação mútua para instalar apps ou estender tempo
- Sincronização via ntfy.sh (privado, sem servidor próprio)

---

## 📋 Requisitos
- Android 7.0 (API 24) ou superior
- Permissões necessárias (guiadas na primeira execução):
  - **Acessibilidade** (detectar apps em foreground)
  - **Uso de Apps** (estatísticas de uso)
  - **Sobrepor outros apps** (ilha flutuante)
  - **Notificações** (alertas de tempo)
  - **Admin de Dispositivo** (anti-desinstalação)
  - **VPN** (bloqueio de sites via DNS)

---

## 📥 Instalação

### Opção 1: Download Direto (APK)
1. Baixe `LockIn-2.0.9.apk` em [Lock-In V2.0.9](https://github.com/daadvi/Lock-In/releases/tag/v2.0.9)
2. Permita "Instalar apps desconhecidos" para seu navegador/gerenciador de arquivos
3. Instale e conceda todas as permissões guiadas pelo app

### Opção 2: Compilar do Fonte
```bash
git clone https://github.com/daadvi/Lock-In.git
cd Lock-In
gradle :app:assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

---

## 🎮 Como Usar (Guia Rápido)

### 1. Configurar Limite por App
```
Aba "Apps" → Selecione app → Defina limite (ex: 15 min) → Escolha modo (Absoluto / Shorts / Longo) → Salvar
```

### 2. Criar Rotina (Bloqueio Agendado)
```
Aba "Rotinas" → "+" → Escolha "Apps Específicos" → Marque vários apps → Defina horário/dias → Salvar
```

### 3. Configurar Nível de Bloqueio
```
Aba "Configurações" → "Nível de Bloqueio" → Escolha: Básico / Determinado / Obcecado
```

### 4. Frases de Desafio Personalizadas
```
Configurações → "Frases de Desafio" → Adicione suas frases motivacionais
```

### 4. Bloqueio de Sites
```
Aba "Sites" → "+" → Digite domínio (ex: youtube.com) → Salvar
```

---

## 🏗️ Arquitetura Técnica

### Stack
- **Kotlin** + **Coroutines** + **Flow**
- **Room** (banco de dados local)
- **Hilt** (injeção de dependência)
- **Jetpack Compose** (UI)
- **WorkManager** / **AlarmManager** (agendamento)
- **VpnService** (DNS sinkhole)
- **AccessibilityService** (detecção de foreground)

### Módulos Principais
| Módulo | Responsabilidade |
|--------|------------------|
| `LimitTimerManager` | Timer central, contagem, transições |
| `LockInAccessibilityService` | Detecção de foreground, vídeo, bloqueio |
| `FloatingIslandService` | Overlay persistente (ilha) |
| `FocusTimeManager` | Rotinas, agendamento, alarmes |
| `ScreenTimeManager` | Limite diário de tela |
| `PlayStoreBlacklistManager` | Blacklist de instalação |
| `WebsiteBlacklistManager` / `LockInVpnService` | Bloqueio de sites (DNS) |
| `DailyResetManager` | Reset diário à meia-noite |
| `BankingSecurityHelper` | Isolamento apps bancários |
| `FriendsPartyManager` / `FriendsPartyCloudClient` | Modo amigos (ntfy.sh) |

### Segurança
- **Zero rede síncrona na main thread** (OkHttp + Coroutines IO)
- **SharedPreferences apenas `.apply()`** (async)
- **Room com caches em memória** (evita I/O repetido)
- **StrictMode penalidade log** no build debug
- **KSP** para geração de código (Room, Hilt, Serialization)

---

## 🧪 Testes
```bash
# Testes unitários (Robolectric + JUnit, Gradle 9.3.1 e Java 21)
gradle :app:testDebugUnitTest

# Testes de instrumentação (emulador)
gradle :app:connectedDebugAndroidTest
```

**Cobertura**: 346 testes unitários na V2.0.9, além dos testes de interface no emulador
- Políticas de bloqueio
- Persistência de rotinas
- Recuperação de senha
- Backup/restore
- Edge cases de ANR

---

## 📦 CI/CD
- **GitHub Actions**: build, testes, lint, APK
- **Artifacts**: `LockIn-<versão>.apk` a cada push
- **Release**: APK assinado e notas publicados na página de versões

---

## 📄 Licença
MIT License — veja [LICENSE](LICENSE)

---

## 🤝 Contribuindo
1. Fork o repositório
2. Crie branch: `git checkout -b feature/nova-funcionalidade`
3. Commit: `git commit -m 'feat: descrição da feature'`
4. Push: `git push origin feature/nova-funcionalidade`
5. Abra Pull Request

---

## 📞 Suporte
- **Issues**: [GitHub Issues](https://github.com/daadvi/Lock-In/issues)
- **Discussões**: [GitHub Discussions](https://github.com/daadvi/Lock-In/discussions)

---

## 🙏 Agradecimentos
- Davi Gabriel Vieira Mercês
- Juan Pablo

---

**Lock In** — *Seu tempo, seu controle.* 🔒
