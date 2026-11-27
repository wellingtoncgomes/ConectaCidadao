# Documento de Design

## Overview

O **Conecta Cidadão** é um aplicativo Android (Kotlin + Jetpack Compose, `minSdk 24`, `targetSdk 35`, pt-BR) que orienta cidadãos com baixa letramento digital a usar o aplicativo **Meu INSS**. Ele usa um Serviço de Acessibilidade do Android para ler os rótulos e textos visíveis na tela do Meu INSS e exibe uma faixa azul flutuante (overlay) no topo com uma instrução por vez, explicando o que o próximo botão faz antes do toque.

Este documento **documenta a arquitetura já implementada** (nos arquivos fornecidos: `MainActivity.kt`, `StepGuideService.kt`, `NavigationEngine.kt`, `InssNavigationGraph.kt`, `GlobalState.kt`, `ApiService.kt`, `overlay_guide.xml`) e **especifica o que ainda precisa ser construído** (telas de transparência e onboarding, heurística de descarte de dados sensíveis, encaminhamento presencial e entregáveis acadêmicos).

### Objetivos do Design

1. **Dar memória estrutural à IA.** O problema central do MVP é que, hoje, a IA tenta adivinhar o próximo passo a cada tela — frágil, caro (uma chamada de rede por tela) e quebra quando o cidadão volta uma tela. A solução é um **grafo híbrido de navegação** (`Navigation_Graph`): uma semente conhecida dos fluxos principais somada a telas e transições aprendidas em tempo de execução.
2. **Decisão grafo-primeiro, IA só em fallback.** O `Navigation_Engine` decide a instrução a partir do grafo e aciona o `Ai_Service` apenas quando a tela atual não corresponde ao passo esperado. Isso reduz custo e latência e mantém a orientação resiliente quando a IA está fora do ar. (Requisitos 4, 6, 11)
3. **Confiança e privacidade por design.** Consentimento informado antes de qualquer permissão, leitura restrita a rótulos/textos, descarte de conteúdo sensível e escopo de pacotes governamentais. (Requisitos 1, 9)
4. **Tom de neto virtual, pt-BR.** Toda a comunicação é acolhedora, paciente, sem termos técnicos, em português do Brasil. (Requisitos 8)

### Escopo

- **Espinha dorsal de descoberta por busca** (confirmada em teste no dispositivo real): todos os serviços são alcançados por **Dashboard → "Mais Serviços" → "Pesquisar" → digitar o nome do serviço → tocar no resultado**. O botão "Novo Pedido" **não** é o caminho de descoberta.
- Seis fluxos modelados sobre essa espinha dorsal: **extrato de pagamento** (`EXTRATO_PAGAMENTO`), **agendar perícia** (`AGENDAR_PERICIA`), **prova de vida** (`PROVA_VIDA`), **aposentadoria** (`APOSENTADORIA`), **salário-maternidade** (`MATERNIDADE`) e **atualizar dados** (`ATUALIZAR_DADOS`). Diferem apenas no **termo de busca** e na **tela de resultado**.
- `GENERICO` permanece sem fluxo modelado, atendido por contingência de IA.
- Entregáveis acadêmicos: Business Model Canvas, Landing Page e protótipos SVG.

## Architecture

### Camadas

| Camada | Arquivos | Responsabilidade |
|---|---|---|
| 1. UI (Compose) | `MainActivity.kt`, telas novas, tema em `ui/theme/` | Chat_Screen, Tela_Transparencia, Onboarding_Permissao, estados de UI |
| 2. Acessibilidade | `StepGuideService.kt`, `overlay_guide.xml`, `overlay_bg.xml` | Observar telas do Meu INSS, extrair textos, exibir Overlay |
| 3. Domínio de navegação | `NavigationEngine.kt`, `InssNavigationGraph.kt` | Grafo híbrido, decisão de navegação, aprendizado, Movement |
| 4. Estado compartilhado | `GlobalState.kt` | Objetivo atual, histórico, sincronização com o motor, escopo de pacotes |
| 5. IA / Rede | `ApiService.kt` (Retrofit) | Tradução de pedido em `Inss_Goal`, orientação de contingência (VPS Ollama ou Groq) |

O `Navigation_Engine` é um `object` (singleton de processo) porque é compartilhado entre o `StepGuideService` (que roda em processo de serviço) e o restante do app via `GlobalState`.

### Diagrama de Componentes

```mermaid
flowchart TB
    subgraph UI["Camada UI (Compose)"]
        MA["MainActivity / Chat_Screen"]
        TT["Tela_Transparencia (nova)"]
        OB["Onboarding_Permissao (nova)"]
    end

    subgraph ACC["Camada Acessibilidade"]
        SGS["StepGuideService"]
        OV["Overlay (overlay_guide.xml)"]
    end

    subgraph DOM["Domínio de Navegação"]
        NE["NavigationEngine"]
        NG["InssNavigationGraph"]
    end

    GS["GlobalState (estado + GOV_APPS)"]
    API["ApiService (Retrofit: VPS Ollama / Groq)"]
    INSS["App Meu INSS (externo)"]

    MA -->|texto livre| API
    API -->|intent JSON| MA
    MA -->|setGoal| GS
    GS -->|setGoal| NE

    INSS -->|eventos de acessibilidade| SGS
    SGS -->|textos da tela| NE
    NE -->|consulta semente + fluxos| NG
    NE -->|NavDecision| SGS
    SGS -->|instrução grafo-primeiro| OV
    SGS -->|fallback needsAi + contexto| API
    API -->|instrução dinâmica| SGS
    SGS -->|addNavigationStep| GS
    OV -.->|sobre a tela| INSS
```

### Diagramas de Sequência

#### Fluxo de chat / intenção (Requisitos 3, 8)

```mermaid
sequenceDiagram
    participant C as Cidadão
    participant CS as Chat_Screen
    participant API as Ai_Service
    participant GS as GlobalState
    participant NE as NavigationEngine

    C->>CS: digita "quero ver meu extrato"
    CS->>API: GroqRequest (persona + JSON intent)
    API-->>CS: {"response": fala acolhedora, "intent": "extrato"}
    CS->>CS: exibe fala do neto virtual
    CS->>GS: setGoal("extrato", resumo)
    GS->>NE: setGoal(InssGoal.EXTRATO_PAGAMENTO)
    NE->>NE: currentStepIndex = 0
```

#### Orientação na tela — passo esperado (Movement = ON_TRACK) (Requisitos 4, 7)

```mermaid
sequenceDiagram
    participant INSS as Meu INSS
    participant SGS as StepGuideService
    participant NE as NavigationEngine
    participant NG as InssNavigationGraph
    participant OV as Overlay

    INSS->>SGS: onAccessibilityEvent
    SGS->>SGS: extractNodeInfo -> screenTexts
    SGS->>NE: evaluate(screenTexts)
    NE->>NG: nodeById(step).matches(screenTexts)
    NG-->>NE: índice do passo no fluxo
    NE-->>SGS: NavDecision(instruction, needsAi=false, ON_TRACK)
    SGS->>OV: displayMessage(instrução empática)
```

#### Fallback de IA — tela desconhecida (Movement = UNKNOWN_SCREEN) (Requisitos 6, 11)

```mermaid
sequenceDiagram
    participant SGS as StepGuideService
    participant NE as NavigationEngine
    participant API as Ai_Service
    participant OV as Overlay

    SGS->>NE: evaluate(screenTexts)
    NE-->>SGS: NavDecision(instruction=null, needsAi=true, UNKNOWN_SCREEN)
    alt throttle de 5000ms respeitado
        SGS->>NE: contextForAi(screenTexts)
        NE-->>SGS: contexto estruturado (objetivo, passo, transições)
        SGS->>API: GroqRequest (contexto + movementHint)
        alt IA disponível
            API-->>SGS: instrução dinâmica
            SGS->>OV: displayMessage("🤖 ...")
        else IA indisponível
            API-->>SGS: exceção
            SGS->>OV: mensagem de contingência local
        end
    else dentro do throttle
        SGS->>SGS: ignora (não chama IA)
    end
```

#### Retrocesso (Movement = WENT_BACK) (Requisitos 4, 8)

```mermaid
sequenceDiagram
    participant SGS as StepGuideService
    participant NE as NavigationEngine
    participant OV as Overlay

    SGS->>NE: evaluate(screenTexts da tela anterior)
    NE->>NE: indexInFlow < currentStepIndex -> WENT_BACK
    NE->>NE: currentStepIndex = indexInFlow
    NE-->>SGS: NavDecision(instrução tranquilizadora + passo, WENT_BACK)
    SGS->>OV: "Sem problema, você voltou uma etapa... 💙"
```

## Components and Interfaces

### 1. StepGuideService (camada de acessibilidade)

Serviço `AccessibilityService` com papel duplo: **observar** as telas dos apps de governo e alimentar o motor; **exibir** no overlay a instrução do passo atual, chamando a IA só em fallback.

- **Filtragem de pacotes:** em `onAccessibilityEvent`, só processa eventos cujo `packageName` casa com `GlobalState.GOV_APPS` (ou o próprio app, para testes). Caso contrário, oculta o overlay. (Requisito 9.3)
- **Extração de nós (`extractNodeInfo`):** percorre a árvore de `AccessibilityNodeInfo` recursivamente coletando `NodeInfo(text, resourceId, className, isClickable)`. O texto vem de `node.text` ou `contentDescription`. Se o nó de texto não for clicável, verifica ancestrais até **profundidade 2** para marcar como clicável (padrão comum de botões com texto dentro de container clicável). Recicla os nós (`recycle`) para evitar vazamento.
- **Ciclo de evento:** em `TYPE_WINDOW_STATE_CHANGED` / `TYPE_WINDOW_CONTENT_CHANGED`, registra `GlobalState.addNavigationStep(packageName, screenTexts)` e chama `updateInstruction`.
- **updateInstruction:** se o cidadão ainda não definiu objetivo, orienta a usar o chat; senão chama `NavigationEngine.evaluate`. Se `decision.instruction != null`, exibe; se `decision.needsAi` e a tela não é do próprio app, aplica o **throttle de 5000ms** (`AI_CALL_THROTTLE_MS`) antes de chamar a IA. (Requisitos 4.1, 6.2, 6.4)
- **requestAiGuidance:** monta o prompt com o contexto do motor + `movementHint` (texto extra para `WENT_BACK`/`UNKNOWN_SCREEN`) + lista de elementos marcados `[BOTÃO]`/`[TEXTO]`, chama `ApiService` e exibe a instrução limpa com prefixo `🤖`. Erros são capturados e logados sem travar. (Requisitos 6.5, 11.3)
- **Overlay:** `showOverlay` infla `overlay_guide.xml` como `TYPE_ACCESSIBILITY_OVERLAY` no topo; `displayMessage` evita repintura quando a mensagem não muda e respeita o fechamento manual (`isManuallyClosed`); o botão de fechar oculta o overlay. (Requisitos 7.1, 7.3, 7.4)

**Observação de correção:** uma versão anterior continha um bloco duplicado no processamento do evento (dupla extração/avaliação por evento), que gerava chamadas redundantes e piscadas no overlay. Esse bug **já foi corrigido**; o fluxo atual extrai e avalia a tela uma única vez por evento relevante.

### 2. NavigationEngine (domínio)

`object` singleton que mantém o estado de navegação e decide a instrução. Interface pública:

- `setGoal(goal: InssGoal)` — define objetivo, zera `currentStepIndex` e `lastSignature`.
- `reset()` — limpa objetivo, passo, telas e transições aprendidas.
- `evaluate(screenTexts: List<String>): NavDecision` — núcleo da decisão (ver algoritmo abaixo).
- `contextForAi(screenTexts: List<String>): String` — monta o contexto estruturado para o fallback.
- `learnedGraphSize(): Pair<Int, Int>` — telemetria (nós aprendidos, transições).

`NavDecision(instruction, needsAi, matchedNode, movement)` é o contrato de saída. (Requisito 4.2)

### 3. InssNavigationGraph (domínio)

Define a **semente** do grafo: `ScreenNode`s conhecidos, `FlowStep`s ordenados por objetivo e o enum `InssGoal`. Expõe `flowFor(goal)`, `hasModeledFlow(goal)` e `nodeById(id)`.

**Modelo de descoberta por busca.** Os fluxos modelados compartilham a mesma espinha dorsal de três passos — `DASHBOARD` → `MAIS_SERVICOS` → `BUSCA_SERVICO` — e divergem apenas no **termo digitado** e na **tela de resultado** do serviço. Cada `InssGoal` carrega um campo `searchTerm` com o texto que o cidadão digita na busca; esse termo entra na **instrução** do passo de busca, não como âncora de tela (o texto só existe depois que o cidadão digita). Os nós de login (`LOGIN_ENTRAR`, `LOGIN_CPF`) seguem registrados como nós-semente conservadores, fora da espinha dorsal, até uma recaptura do login.

**Desambiguação de âncoras.** Como `evaluate` usa `indexOfFirst` na ordem do fluxo e `matches` casa por substring, as âncoras de cada passo são mutuamente exclusivas: `DASHBOARD` usa "Serviços para você"/"Meu Perfil" (nunca "Mais Serviços", que é o título de `MAIS_SERVICOS`); a tela de extrato casa por "Extrato de Pagamento de Benefício" (não por "Extratos e Comprovantes", reaproveitado no Dashboard).

### 4. GlobalState (estado compartilhado)

- `userIntent`, `userRequestSummary` como `mutableStateOf` para reatividade do Compose.
- `setGoal(intentId, summary)` resolve o `InssGoal` e **sincroniza** o `NavigationEngine.setGoal`. (Requisitos 3.3, 3.4)
- `navigationHistory` com **no máximo 15 entradas** (remove a mais antiga ao exceder). (Requisito 5.4)
- `getNavigationContextForAi()` resume as últimas telas em linguagem amigável.
- `GOV_APPS` — lista de pacotes governamentais aceitos. (Requisito 9.3)

### 5. ApiService (IA / rede)

Interface Retrofit com `getGroqResponse` (endpoint `chat/completions`, padrão OpenAI/Ollama). Configuração em objeto companheiro (detalhada na seção "Camada de IA").

## Data Models

### Grafo de navegação (semente)

#### ScreenNode

```kotlin
data class ScreenNode(
    val id: String,            // identificador estável, ex: "inss_dashboard"
    val friendlyName: String,  // nome legível para logs/contexto da IA
    val anchorsAll: List<String> = emptyList(), // TODAS precisam casar (AND)
    val anchorsAny: List<String> = emptyList(), // PELO MENOS UMA precisa casar (OR)
    val isLogin: Boolean = false,               // telas de autenticação
    val resourceIdHints: List<String> = emptyList() // resourceId estáveis (doc.; Opção A)
)
```

- `matches(screenTexts)` — junta os textos em um "haystack" minúsculo; retorna `true` se todas as `anchorsAll` casam **e** (se houver) pelo menos uma de `anchorsAny` casa. Retorna `false` quando ambas as âncoras estão vazias.
- `matchScore(screenTexts)` — conta quantas âncoras casaram (`anchorsAll` + `anchorsAny`); usado para desempatar qual nó representa melhor a tela (`bestMatchingNode` escolhe o de maior score).

#### FlowStep

```kotlin
data class FlowStep(val screenId: String, val instruction: String)
```

Um passo ordenado de um fluxo: o nó esperado e a instrução empática a exibir quando o cidadão está nele.

#### InssGoal (enum)

Cada objetivo carrega um `searchTerm` — o texto que o cidadão digita na busca de serviços (usado na instrução do passo de busca, não como âncora).

| Constante | id | `searchTerm` | Fluxo modelado? |
|---|---|---|---|
| `EXTRATO_PAGAMENTO` | `extrato` | `extrato de pagamento` | Sim |
| `AGENDAR_PERICIA` | `pericia` | `perícia` | Sim |
| `PROVA_VIDA` | `prova_vida` | `prova de vida` | Sim |
| `APOSENTADORIA` | `aposentadoria` | `aposentadoria` | Sim |
| `MATERNIDADE` | `maternidade` | `salário-maternidade` | Sim |
| `ATUALIZAR_DADOS` | `atualizar_dados` | `atualizar dados` | Sim |
| `GENERICO` | `inss_geral` | `serviços` | Não (fallback IA) |

`InssGoal.fromId(id)` resolve o id textual (vindo da IA) para a constante, caindo em `GENERICO` quando desconhecido. (Requisito 3.6)

### Grafo aprendido (runtime)

#### LearnedScreen

```kotlin
data class LearnedScreen(
    val signature: String,       // assinatura normalizada da tela
    val sampleTexts: List<String>, // amostra (até 8 textos) para depuração
    val matchedNodeId: String?   // id do ScreenNode semente, se reconhecido
)
```

Armazenado em `learnedScreens: LinkedHashMap<String, LearnedScreen>` (indexado pela assinatura). (Requisito 5.1)

#### Transições aprendidas

`learnedTransitions: LinkedHashMap<String, Int>` — chave `"assinaturaA->assinaturaB"` mapeada para a **contagem** de observações daquela transição. Registrada por `registerTransition(from, to)`, ignorando quando `from` é nulo ou igual a `to`. (Requisito 5.2)

#### signatureOf() — assinatura estável de tela

Para que telas iguais gerem a mesma assinatura mesmo com conteúdo dinâmico variável, `signatureOf(screenTexts)`:

1. `trim` em cada texto;
2. filtra textos com **comprimento entre 2 e 40** caracteres (descarta conteúdo longo/variável e ruído de 1 char);
3. converte para **lowercase**;
4. aplica **distinct**;
5. **ordena** (sorted) — torna a assinatura independente da ordem de leitura dos nós;
6. **take 6** — pega os 6 primeiros;
7. junta com `|`.

### Histórico de navegação (GlobalState)

```kotlin
data class ScreenSnapshot(
    val packageName: String,
    val screenTexts: List<String>,
    val timestamp: Long = System.currentTimeMillis()
)
```

`navigationHistory: MutableList<ScreenSnapshot>` com teto de **15** entradas; evita duplicar quando pacote e textos não mudaram. (Requisito 5.4)

## NavigationEngine — Estado e Algoritmo

### Estado

| Campo | Tipo | Papel |
|---|---|---|
| `currentGoal` | `InssGoal` | objetivo atual (default `GENERICO`) |
| `currentStepIndex` | `Int` | índice do passo atual no fluxo modelado |
| `learnedScreens` | `LinkedHashMap<String, LearnedScreen>` | telas aprendidas por assinatura |
| `learnedTransitions` | `LinkedHashMap<String, Int>` | transições observadas com contagem |
| `lastSignature` | `String?` | assinatura da tela anterior (para transição) |

### Algoritmo de evaluate()

1. **Assinatura:** `signature = signatureOf(screenTexts)`.
2. **Aprender:** `matchedNode = bestMatchingNode(screenTexts)` (filtra nós-semente que casam, escolhe o de maior `matchScore`); `learnScreen(signature, screenTexts, matchedNode?.id)`; `registerTransition(lastSignature, signature)`; `lastSignature = signature`. (Requisitos 5.1, 5.2)
3. **Sem fluxo modelado:** se `flowFor(currentGoal)` é vazio, retorna `NavDecision(instruction=null, needsAi=true, matchedNode, movement = ON_TRACK se matchedNode != null senão UNKNOWN_SCREEN)` — delega à IA com contexto rico. (Requisito 6.1)
4. **Índice no fluxo:** `indexInFlow` = primeiro passo cujo `ScreenNode.matches(screenTexts)` é verdadeiro.
5. **Tela fora do fluxo:** se `indexInFlow == -1`, retorna `NavDecision(null, needsAi=true, matchedNode, UNKNOWN_SCREEN)`. (Requisitos 6.1, 11.1 — quando a tela é conhecida o passo é exibido; quando desconhecida, fallback)
6. **Classificar Movement:**
   - `indexInFlow > currentStepIndex` → `ADVANCED`
   - `indexInFlow < currentStepIndex` → `WENT_BACK`
   - caso contrário → `ON_TRACK`
   Atualiza `currentStepIndex = indexInFlow`. (Requisito 4.4)
7. **Montar instrução:** base = `flow[indexInFlow].instruction`. Se `WENT_BACK`, prefixa mensagem tranquilizadora ("Sem problema, você voltou uma etapa..."). Retorna `NavDecision(instruction, needsAi=false, matchedNode, movement)`. (Requisitos 4.3, 8.2)

### contextForAi()

Monta texto estruturado com: **OBJETIVO DO CIDADÃO** (`currentGoal.label`), **PASSO ESPERADO AGORA** (nome amigável do nó do `currentStepIndex`, ou aviso de fluxo não modelado), **TELA ATUAL** (até 6 textos) e **TRANSIÇÕES JÁ APRENDIDAS** (quantidade). (Requisito 6.3)

### Throttle de IA

O `StepGuideService` respeita `AI_CALL_THROTTLE_MS = 5000L` entre chamadas consecutivas ao `Ai_Service`, comparando `System.currentTimeMillis()` com `lastAiCallTimestamp`. (Requisito 6.4)

## Camada de IA (ApiService)

- **Transporte:** Retrofit + OkHttp; `connectTimeout`/`readTimeout` de **60 segundos**; `HttpLoggingInterceptor` em nível BODY.
- **Alvo configurável (`USE_VPS`):**
  - `USE_VPS = true` → VPS própria (`http://147.15.106.235:11434/v1/`), modelo `qwen2.5:3b-instruct-q4_K_M`, sem header de autenticação. (Requisito 6.7)
  - `USE_VPS = false` → Groq (`https://api.groq.com/openai/v1/`), modelos `llama-3.3-70b-versatile` (grande) e `llama-3.1-8b-instant` (pequeno), com `Authorization: Bearer <GROQ_API_KEY>`.
- **Seleção de modelo:** `getActiveModel(preferLarge)` — chat de intenção usa `preferLarge = true`; fallback na tela usa o menor (resposta curta).
- **DTOs:** `GroqRequest`/`GroqMessage`/`GroqResponse`, com `response_format = json_object` apenas quando não é VPS.
- **Prompts de sistema:**
  - **Chat (intenção):** persona "neto virtual", exige **JSON** com `response` (fala acolhedora) e `intent` (um dos ids conhecidos). (Requisitos 3.2, 8.3)
  - **Fallback na tela:** persona CONECTA, instrução curta (máx. 12 palavras) com emojis.
- **Retry exponencial:** no chat, até 3 tentativas com backoff `2^attempt * 1000ms`, dentro do limite de 60s dos timeouts. (Requisitos 6.8)
- **Parsing defensivo de JSON:** remove cercas de markdown (```` ```json ```` / ```` ``` ````) antes de desserializar; se o parse falha, usa `inferIntent()` (heurística por palavras-chave) como rede de segurança. (Requisito 3.5 — quando nenhum objetivo é identificável, a conversa pede reformulação / cai em `GENERICO`)

## Design das Telas (Compose) — Novas e Refinadas

### Gatekeeping de navegação

A navegação entre telas segue a regra: **Tela_Transparencia → Onboarding_Permissao → Chat_Screen**. O acesso à etapa seguinte só é liberado quando a anterior é satisfeita.

```mermaid
stateDiagram-v2
    [*] --> Transparencia
    Transparencia --> Onboarding: consentimento confirmado
    Transparencia --> Transparencia: sem consentimento (bloqueado)
    Onboarding --> Chat: acessibilidade + overlay concedidos
    Onboarding --> Onboarding: permissão(ões) faltando
    Chat --> [*]
```

### Tela_Transparencia (nova) — Requisito 1

- Exibida no **primeiro acesso, antes de qualquer permissão** (1.1).
- Explica em linguagem simples que o serviço lê **apenas rótulos e textos** de botões/elementos para orientar (1.2).
- Deixa explícito o que **não** faz: não lê senhas, não lê o CPF digitado, não lê dados bancários, não armazena dados pessoais (1.3) e **não pede a senha do Gov.br** (1.4).
- Botão de consentimento leva ao `Onboarding_Permissao` (1.5). Enquanto não confirmado, o início do onboarding fica **bloqueado** (1.6).

### Onboarding_Permissao (nova) — Requisito 2

- Explica a finalidade da permissão de **Serviço de Acessibilidade** (2.1) e de **sobreposição de tela** (2.2) em linguagem simples.
- Cada botão abre a tela de configuração do sistema correspondente (`ACTION_ACCESSIBILITY_SETTINGS` e `ACTION_MANAGE_OVERLAY_PERMISSION`) (2.3).
- **Estados de sucesso** por permissão: quando concedida, mostra ícone/rótulo de "ativado" (2.4, 2.5); enquanto faltar alguma, indica claramente qual falta (2.6).
- **Re-checagem no `ON_RESUME`:** um `LifecycleEventObserver` reavalia `Settings.canDrawOverlays(context)` (e, de forma análoga, o estado do serviço de acessibilidade) ao voltar das Configurações — padrão já usado em `MainActivity`. Quando tudo concedido, habilita o acesso à `Chat_Screen` (2.7).

### Chat_Screen (refinada) — Requisitos 3, 8

- Caixa de texto livre + envio; bolhas de conversa (`ChatBubble`) com alinhamento usuário/assistente.
- **Estados:** envio em progresso (`CircularProgressIndicator` no botão, entrada desabilitada) e erro/fallback (mensagem local acolhedora quando a IA falha).
- **Chips de sugestão** ("Quero ver meu extrato de pagamento", "Preciso agendar uma perícia médica") para reduzir atrito de digitação da persona sênior.
- **Alvos de toque ≥ 48 dp** nos controles interativos. (Requisito 7.5 aplicado também à UI principal; o botão de envio e chips devem respeitar o mínimo)
- Ao receber `intent`, chama `GlobalState.setGoal(intent, texto)` (3.3).

### Overlay (existente) — Requisito 7

- Layout `overlay_guide.xml`: `LinearLayout` horizontal com ícone de info (tint `#3498DB`), `TextView` (`guide_text`, texto branco) e `ImageButton` de fechar (`close_button`), fundo `overlay_bg.xml`.
- **Uma instrução por vez** no topo, sobre o Meu INSS (7.1); texto explica o que o próximo botão faz (7.2).
- Botão de fechar dispensa a faixa e marca `isManuallyClosed` (7.3, 7.4).
- Recomendação: garantir que o `close_button` ofereça alvo efetivo de **≥ 48 dp** (hoje 32 dp de ícone — aumentar a área tocável do controle). (Requisito 7.5)

## Privacidade e LGPD por Design — Requisito 9

- **Leitura mínima:** o `Accessibility_Service` coleta apenas `text`/`contentDescription` de rótulos e botões necessários à orientação (9.1).
- **Descarte de conteúdo sensível (a implementar):** heurística em `extractNodeInfo` para **ignorar** nós que representem senha, CPF digitado ou dados bancários, com base em sinais como:
  - `className` contendo `EditText` com `isPassword`/`inputType` de senha;
  - `resourceId`/`contentDescription` contendo termos como `senha`, `password`, `cpf`, `cartao`, `conta`, `agencia`, `banco`;
  - campos de entrada editáveis em telas marcadas `isLogin`.
  Esse conteúdo é **descartado sem armazenar nem transmitir** (9.2). Em caso de dúvida, o campo editável de autenticação é tratado como sensível.
- **Nunca pedir a senha do Gov.br:** nenhuma tela do Conecta_App solicita senha; o app apenas orienta o toque na tela real do Meu INSS (9.4, 1.4).
- **Escopo de pacotes:** apenas `GlobalState.GOV_APPS` são processados; qualquer outro pacote faz o overlay se ocultar (9.3).
- **Sem persistência de dados pessoais:** textos de tela existem apenas em memória (histórico de até 15 entradas) e não são gravados em disco.

## Mapeamento dos Fluxos Modelados — Requisitos 4.5, 4.6

### Espinha dorsal de descoberta por busca (comum a todos os serviços)

Confirmada em teste no dispositivo real. Os três primeiros passos são idênticos para todo serviço; apenas o passo 3 (termo digitado) e o passo 4 (tela de resultado) variam por objetivo.

| Passo | ScreenNode (id) | Âncoras de reconhecimento | Instrução (resumo) |
|---|---|---|---|
| 1 | `inss_dashboard` | "Serviços para você", "Meu Perfil" | Toque em "Mais Serviços" aqui embaixo. |
| 2 | `inss_mais_servicos` | "Mais Serviços", "Todos os Serviços" | Toque em "Pesquisar". |
| 3 | `inss_busca_servico` | "Pesquisar", "Pesquisas recentes" | Digite "\<searchTerm\>" e toque no resultado. |
| 4 | tela de resultado do serviço | (ver tabela abaixo) | Conclusão acolhedora do serviço. |

> O **termo de busca** do passo 3 vem de `InssGoal.searchTerm` e entra na instrução (o cidadão digita; não é âncora de tela).

### Passo de resultado por objetivo

| Objetivo | `searchTerm` | ScreenNode de resultado (id) | Âncoras do resultado |
|---|---|---|---|
| `EXTRATO_PAGAMENTO` | `extrato de pagamento` | `inss_extrato_resultado` | "Extrato de Pagamento de Benefício", "Baixar Documento" |
| `AGENDAR_PERICIA` | `perícia` | `inss_pericia_resultado` | "Benefício por Incapacidade", "Laudo Médico e Avaliação Social" |
| `PROVA_VIDA` | `prova de vida` | `inss_prova_vida_resultado` | "Prova de Vida", "É o serviço para consultar a situação da prova de vida no benefício." |
| `APOSENTADORIA` | `aposentadoria` | `inss_aposentadoria_resultado` | "Aposentadoria por Idade", "Aposentadoria por Tempo de Contribuição" |
| `MATERNIDADE` | `salário-maternidade` | `inss_salario_maternidade` | "Salário-Maternidade Urbano", "Certidão de Nascimento" |
| `ATUALIZAR_DADOS` | `atualizar dados` | `inss_atualizar_dados` | "Atualizar Dados", "Confirmar atualização" |

**Prova de vida** passou a ter fluxo modelado: no teste real, "Preciso fazer a prova de vida" caía no fallback de IA (que falhou) por não haver fluxo. Agora é coberta pela mesma espinha dorsal de busca.

Apenas `GENERICO` **não tem fluxo modelado** e é conduzido pelo fallback de IA com o contexto estruturado do motor.

## Error Handling

Tratamento de Erros e Resiliência — Requisitos 6, 10, 11

| Cenário | Comportamento |
|---|---|
| IA indisponível, tela é `Flow_Step` conhecido | Exibe a instrução do grafo (sem rede). (11.1) |
| IA indisponível, tela desconhecida | Overlay mostra contingência local: aguardar ou procurar Atendimento_Presencial. (6.6, 11.2) |
| Falha ao obter orientação | App continua sem travar; exceção capturada/logada. (11.3) |
| Chamada de IA no chat falha | Retry exponencial (até 3x, ≤ 60s); se persistir, fallback por palavra-chave e `setGoal(GENERICO)`. (6.8, 3.5) |
| Tarefa não concluível pelo app | Orienta Atendimento_Presencial (CRAS/INSS) no tom do neto virtual. (10.1, 10.2) |
| Permissões revogadas em runtime | Re-checagem no `ON_RESUME` reexibe o onboarding e indica o que falta. (2.6) |
| Overlay dispensado pelo cidadão | Permanece oculto (`isManuallyClosed`) até novo objetivo/mudança de mensagem. (7.4) |
| Pacote não governamental em foco | Overlay oculto; nenhum texto processado. (9.3) |

## Correctness Properties

*Uma propriedade é uma característica ou comportamento que deve ser verdadeiro em todas as execuções válidas de um sistema — essencialmente, uma afirmação formal sobre o que o sistema deve fazer. Propriedades servem de ponte entre especificações legíveis por humanos e garantias de correção verificáveis por máquina.*

O núcleo testável por propriedades é o domínio de navegação (`NavigationEngine` + `InssNavigationGraph`): são funções puras/determinísticas sobre listas de textos, com invariantes claras e espaço de entrada amplo. As camadas de UI (Compose), acessibilidade (efeitos colaterais do Android) e rede (IA) são cobertas por testes de exemplo/integração, não por PBT.

### Property 1: Avaliação é total (nunca lança exceção)

*Para qualquer* lista de textos de tela (incluindo vazia, com espaços, caracteres especiais, textos muito longos ou muito curtos) e qualquer `InssGoal`, `NavigationEngine.evaluate` sempre retorna uma `NavDecision` válida sem lançar exceção.

**Validates: Requirements 4.2, 11.3**

### Property 2: Classificação coerente do Movement

*Para qualquer* fluxo modelado e qualquer passo atual, quando a tela casa com um passo de índice `i`, o `Movement` retornado é `ADVANCED` se `i > currentStepIndex`, `WENT_BACK` se `i < currentStepIndex` e `ON_TRACK` se `i == currentStepIndex`; e `currentStepIndex` passa a valer `i`.

**Validates: Requirements 4.4, 8.2**

### Property 3: Fallback implica tela fora do passo esperado

*Para qualquer* avaliação em que `needsAi` é verdadeiro sob um objetivo com fluxo modelado, a tela atual **não** corresponde a nenhum `Flow_Step` do fluxo (nenhum passo casou).

**Validates: Requirements 6.1**

### Property 4: Instrução do grafo dispensa a IA

*Para qualquer* avaliação em que a tela corresponde ao `Flow_Step` esperado do objetivo atual, a `NavDecision` traz `instruction` não nula e `needsAi` falso (nenhuma chamada ao `Ai_Service`).

**Validates: Requirements 4.3, 11.1**

### Property 5: Assinatura de tela é estável sob reordenação e duplicação

*Para qualquer* lista de textos, `signatureOf` produz a mesma assinatura independentemente da ordem dos textos e da presença de duplicatas (resultado é ordenado, distinto e limitado a 6 itens de 2 a 40 caracteres).

**Validates: Requirements 5.1**

### Property 6: Aprendizado de tela é idempotente por assinatura

*Para qualquer* sequência de avaliações, telas com a mesma assinatura são registradas uma única vez em `learnedScreens` (reavaliar a mesma tela não cria novo nó aprendido).

**Validates: Requirements 5.1**

### Property 7: Correspondência de nó respeita AND/OR das âncoras

*Para qualquer* `ScreenNode` e conjunto de textos, `matches` é verdadeiro se e somente se todas as `anchorsAll` estão presentes e (não havendo `anchorsAny` ou havendo pelo menos uma presente); nós sem âncoras nunca casam.

**Validates: Requirements 4.1, 4.2**

### Property 8: Histórico de navegação é limitado a 15

*Para qualquer* sequência de chamadas a `addNavigationStep`, o `navigationHistory` nunca excede 15 entradas e preserva as mais recentes.

**Validates: Requirements 5.4**

### Property 9: Contexto da IA inclui a contagem de transições aprendidas

*Para qualquer* estado com transições aprendidas, o texto de `contextForAi` inclui a quantidade de transições já aprendidas junto ao objetivo e ao passo esperado.

**Validates: Requirements 5.3, 6.3**

## Testing Strategy

### Abordagem dupla

- **Testes de propriedade (PBT):** cobrem as invariantes universais do domínio de navegação (Propriedades 1–9), onde o comportamento varia com a entrada e 100+ iterações revelam casos de borda (textos vazios, acentuação, ordem, duplicatas, fluxos em diferentes passos).
- **Testes de exemplo / integração:** cobrem UI, acessibilidade e rede, onde o comportamento não varia significativamente com a entrada ou depende de serviços externos.

### Testes unitários e de propriedade do domínio

- **Biblioteca PBT:** usar **jqwik** (JUnit 5) para Kotlin/JVM — **não** implementar PBT do zero. Cada teste de propriedade roda **no mínimo 100 iterações**.
- **Tag obrigatória** em cada teste de propriedade (comentário): **Feature: conecta-cidadao-mvp, Property {número}: {texto da propriedade}**.
- Cada propriedade do design é implementada por **um único** teste baseado em propriedade.
- Alvos: `ScreenNode.matches`/`matchScore`, `signatureOf`, classificação de `Movement`, `flowFor`/`hasModeledFlow`, `learnScreen`/`registerTransition`, limite do histórico em `GlobalState`.

### Testes de exemplo (unitários)

- `InssGoal.fromId` mapeia ids conhecidos e cai em `GENERICO` para desconhecidos.
- Fluxos de extrato e perícia: sequência de telas-semente produz as instruções esperadas na ordem.
- Parsing defensivo de JSON do chat (remoção de cercas de markdown; fallback para `inferIntent`).

### Testes de integração e validação manual

- **IA (chat e fallback):** 1–3 exemplos representativos com `ApiService`/mock verificando mapeamento de intenção e tratamento de indisponibilidade (retry/backoff, mensagem de contingência).
- **Acessibilidade/Overlay:** teste instrumentado básico de exibição/ocultação e de fechamento manual; verificação do ciclo `onAccessibilityEvent`.
- **Validação manual com o app real do Meu INSS** para **refinar as âncoras** (`anchorsAll`/`anchorsAny`) dos `ScreenNode`s conforme os textos reais capturados.

## Entregáveis Acadêmicos (design leve) — Requisitos 12, 13, 14

### Estrutura de pastas proposta

```
docs/
  business-model-canvas.md     # Requisito 12
landing/                       # Requisito 13
  index.html
  styles.css
  script.js
prototypes/                    # Requisito 14 (importáveis no Figma)
  01-transparencia.svg
  02-onboarding.svg
  03-chat.svg
  04-overlay-inss.svg
```

### Business Model Canvas (`docs/business-model-canvas.md`) — Requisito 12

Documento markdown refletindo a **versão 2**, com os **9 blocos**, status por item marcado como **VAL/HIP/LAC**, os **5 ajustes de coerência**, as **4 hipóteses de risco** e as **opções de receita A, B e C**.

### Landing Page (`landing/`) — Requisito 13

Página estática (HTML/CSS/JS) apresentando: o **problema**, a **solução** (app que guia o toque na tela real do Meu INSS), a **persona** e uma **chamada para ação**.

### Protótipos SVG (`prototypes/`) — Requisito 14

Quatro SVGs importáveis no Figma, **espelhando as telas Compose**: Tela_Transparencia, Onboarding_Permissao, Chat_Screen (neto virtual) e a faixa azul sobre o Meu INSS.

### Paleta de cores

Consistente com o overlay existente:

| Uso | Cor |
|---|---|
| Azul institucional (fundo/faixa) | `#2C3E50` |
| Azul de destaque (ícone/ação) | `#3498DB` |
| Texto sobre azul | `#FFFFFF` |
| Ícone secundário / fechar | `#BDC3C7` |

As telas SVG e a Landing Page reutilizam essa paleta para manter identidade visual coerente com o app.
