# Implementation Plan: Conecta Cidadão (MVP)

## Overview

Este plano converte o design em passos de implementação incrementais. A **camada de
domínio de navegação já está implementada** (`InssNavigationGraph.kt`,
`NavigationEngine.kt`, `GlobalState.kt`) e o `StepGuideService.kt` já foi refatorado
para usar o motor com fallback de IA (o bug do bloco duplicado que quebrava a
compilação **já foi corrigido**). Essas tarefas aparecem marcadas como concluídas
`[x]`, com uma sub-tarefa de revisão/endurecimento onde faz sentido.

O trabalho restante é, nesta ordem: (1) confirmar que o projeto compila após as
edições; (2) construir as telas Compose que faltam (Transparência, Onboarding,
refino do Chat); (3) privacidade (descarte de dados sensíveis), encaminhamento
presencial e contingência local da IA; (4) strings pt-BR; (5) testes do domínio
referenciando as propriedades de corretude do design; (6) entregáveis acadêmicos
(BMC, landing page, protótipos SVG), que podem ser feitos em paralelo.

Linguagem de implementação: **Kotlin + Jetpack Compose** (conforme o design).

## Diagrama de Dependências (visão geral)

```mermaid
graph TD
    T1_1["1.1 Verificar compilação (gradle)"]
    T1_2["1.2 Revisão domínio NavigationGraph"]
    T1_3["1.3 Revisão NavigationEngine"]
    T1_4["1.4 Revisão GlobalState"]
    T1_5["1.5 Revisão StepGuideService"]
    T2_1["2.1 Strings pt-BR novas"]
    T3_1["3.1 Tela_Transparencia"]
    T3_2["3.2 Gating consentimento"]
    T4_1["4.1 Onboarding_Permissao"]
    T4_2["4.2 Re-checagem ON_RESUME + gating Chat"]
    T5_1["5.1 Refino Chat_Screen (bolhas/estados/48dp)"]
    T5_2["5.2 Mapear intenção -> setGoal"]
    T6_1["6.1 Heurística descarte dados sensíveis"]
    T7_1["7.1 Encaminhamento Atendimento_Presencial"]
    T8_1["8.1 Contingência local da IA no overlay"]
    T9_1["9.1 Setup dependência jqwik"]
    T9_2["9.2 Testes de propriedade NavigationEngine"]
    T9_3["9.3 Testes de propriedade InssNavigationGraph/signature"]
    T9_4["9.4 Testes de exemplo (fluxos/fromId)"]
    T10_1["10.1 Business Model Canvas"]
    T11_1["11.1 Landing page"]
    T12_1["12.1 Protótipos SVG"]

    T1_1 --> T2_1
    T1_1 --> T1_2
    T1_1 --> T1_3
    T1_1 --> T1_4
    T1_1 --> T1_5
    T2_1 --> T3_1
    T3_1 --> T3_2
    T3_2 --> T4_1
    T4_1 --> T4_2
    T4_2 --> T5_1
    T5_1 --> T5_2
    T1_5 --> T6_1
    T2_1 --> T7_1
    T2_1 --> T8_1
    T1_1 --> T9_1
    T9_1 --> T9_2
    T9_1 --> T9_3
    T9_1 --> T9_4
```

## Tasks

- [x] 1. Camada de domínio de navegação (JÁ IMPLEMENTADA)
  - Grafo híbrido, motor de decisão e estado compartilhado já construídos e integrados ao serviço de acessibilidade.
  - As sub-tarefas abaixo são de **revisão/endurecimento** sobre código existente, não de criação do zero.

  - [x] 1.1 Verificar que o projeto compila após as edições do domínio
    - Rodar o build do Gradle (ex.: `./gradlew assembleDebug` / `gradlew.bat assembleDebug`) e confirmar ausência de erros de compilação, já que `StepGuideService.kt`, `NavigationEngine.kt`, `InssNavigationGraph.kt` e `GlobalState.kt` foram editados.
    - Confirmar que o bug do bloco duplicado em `StepGuideService.onAccessibilityEvent` não voltou (extração/avaliação uma única vez por evento).
    - _Requirements: 4.1, 4.2_

  - [x] 1.2 InssNavigationGraph — nós-semente e dois fluxos modelados (CONCLUÍDO)
    - `ScreenNode` (matches/matchScore AND/OR), `FlowStep`, enum `InssGoal` (+ `fromId`), `seedNodes`, fluxos de extrato e perícia, `flowFor`/`hasModeledFlow`/`nodeById` já implementados em `InssNavigationGraph.kt`.
    - _Requirements: 3.6, 4.5, 4.6_

  - [ ]* 1.3 NavigationEngine — revisão de `evaluate`, `Movement`, aprendizado, `contextForAi`, throttle (CONCLUÍDO — revisar)
    - Revisar `evaluate`, classificação de `Movement`, `learnScreen`/`registerTransition`, `signatureOf`, `contextForAi` em `NavigationEngine.kt`; confirmar aderência às propriedades de corretude do design.
    - _Requirements: 4.2, 4.3, 4.4, 5.1, 5.2, 5.3, 6.1, 6.3_

  - [ ]* 1.4 GlobalState — revisão da sincronização com o motor e limite de histórico (CONCLUÍDO — revisar)
    - Confirmar que `setGoal` resolve o `InssGoal` e chama `NavigationEngine.setGoal`; confirmar teto de 15 entradas em `addNavigationStep`.
    - _Requirements: 3.3, 3.4, 5.4_

  - [ ]* 1.5 StepGuideService — revisão da integração motor + fallback de IA (CONCLUÍDO — revisar)
    - Confirmar filtro de `GOV_APPS`, fluxo grafo-primeiro, throttle de 5000 ms e tratamento de erro da IA sem travar.
    - _Requirements: 6.2, 6.4, 6.5, 9.3, 11.3_

- [x] 2. Base de strings em português (fundação da UI)
  - [x] 2.1 Adicionar strings pt-BR novas e revisar o tom em `strings.xml`
    - Acrescentar textos para Tela_Transparencia, Onboarding_Permissao, mensagens de contingência local, encaminhamento presencial e refino do chat.
    - Revisar strings existentes para o tom do Neto_Virtual (acolhedor, sem termos técnicos), em pt-BR.
    - _Requirements: 8.1, 8.3, 8.4_

- [x] 3. Tela de transparência e consentimento informado
  - [x] 3.1 Implementar `Tela_Transparencia` (Compose)
    - Criar o Composable exibido no primeiro acesso, antes de qualquer permissão.
    - Explicar em linguagem simples que o serviço lê apenas rótulos/textos; deixar explícito o que NÃO faz (senha, CPF digitado, dados bancários, armazenamento) e que não pede a senha do Gov.br.
    - Botão de consentimento que leva ao Onboarding.
    - Alvos de toque ≥ 48 dp.
    - _Requirements: 1.1, 1.2, 1.3, 1.4, 1.5_

  - [x] 3.2 Implementar gating de consentimento
    - Persistir/gerir o estado de consentimento (ex.: estado in-memory + flag) de modo que o início do `Onboarding_Permissao` fique bloqueado enquanto o consentimento não for confirmado.
    - Wiring na navegação entre telas: Transparência → Onboarding.
    - _Requirements: 1.5, 1.6_

  - [ ]* 3.3 Testes de UI da Tela_Transparencia
    - Teste instrumentado (androidTest) verificando presença dos textos obrigatórios e bloqueio de avanço sem consentimento.
    - _Requirements: 1.2, 1.3, 1.6_

- [x] 4. Onboarding de permissões com estados de sucesso
  - [x] 4.1 Implementar `Onboarding_Permissao` (Compose)
    - Explicar finalidade das permissões de Serviço de Acessibilidade e de sobreposição de tela.
    - Botões que abrem `ACTION_ACCESSIBILITY_SETTINGS` e `ACTION_MANAGE_OVERLAY_PERMISSION` (reaproveitar os intents de `MainActivity`).
    - Estados de sucesso por permissão e indicação clara de qual permissão ainda falta.
    - Alvos de toque ≥ 48 dp.
    - _Requirements: 2.1, 2.2, 2.3, 2.4, 2.5, 2.6_

  - [x] 4.2 Re-checagem no `ON_RESUME` e gating da Chat_Screen
    - `LifecycleEventObserver` que reavalia `Settings.canDrawOverlays` e o estado do serviço de acessibilidade ao voltar das Configurações.
    - Habilitar o acesso à `Chat_Screen` somente quando todas as permissões estiverem concedidas; wiring Onboarding → Chat.
    - _Requirements: 2.6, 2.7_

  - [ ]* 4.3 Testes de UI do Onboarding
    - Teste instrumentado verificando estados de sucesso/pendente e gating do Chat.
    - _Requirements: 2.4, 2.5, 2.7_

- [x] 5. Refino da Chat_Screen e integração com o objetivo
  - [x] 5.1 Refinar a `Chat_Screen` (bolhas, estados, acessibilidade)
    - Garantir bolhas de conversa com alinhamento usuário/assistente, estado de envio (progress + entrada desabilitada), estado de erro/fallback acolhedor e chips de sugestão.
    - Garantir alvos de toque ≥ 48 dp no botão de envio e nos chips, no tom do Neto_Virtual.
    - _Requirements: 3.1, 7.5, 8.1, 8.3_

  - [x] 5.2 Garantir mapeamento intenção → `InssGoal` e `setGoal`
    - Confirmar/ajustar o fluxo em que a intenção detectada (string da IA ou `inferIntent`) chama `GlobalState.setGoal`, mapeando o id textual para `InssGoal` via `InssGoal.fromId`.
    - Tratar o caso de objetivo não identificável pedindo reformulação em linguagem simples (cai em `GENERICO`).
    - _Requirements: 3.2, 3.3, 3.4, 3.5, 3.6_

  - [ ]* 5.3 Teste de exemplo do parsing/mapeamento de intenção
    - Teste unitário para remoção de cercas de markdown e `inferIntent`/`fromId` (ids conhecidos e desconhecido → `GENERICO`).
    - _Requirements: 3.5, 3.6_

- [x] 6. Privacidade: descarte de dados sensíveis
  - [x] 6.1 Implementar heurística de descarte em `StepGuideService.extractNodeInfo`
    - Ignorar nós que representem senha/CPF digitado/dados bancários com base em sinais: `className` `EditText` com `inputType`/`isPassword`; `resourceId`/`contentDescription` contendo termos como `senha`, `password`, `cpf`, `cartao`, `conta`, `agencia`, `banco`; campos editáveis em telas marcadas `isLogin`.
    - Garantir que esse conteúdo é descartado sem armazenar nem transmitir (não entra em `screenTexts`, histórico ou prompt da IA).
    - _Requirements: 9.1, 9.2, 9.4_

  - [x]* 6.2 Teste unitário da heurística de sensibilidade
    - Extrair a decisão "é sensível?" para uma função pura testável e cobrir casos (campo de senha, CPF, bancário, texto comum).
    - _Requirements: 9.2_

- [x] 7. Encaminhamento ao atendimento presencial
  - [x] 7.1 Implementar orientação de `Atendimento_Presencial`
    - Quando a tarefa do objetivo atual não puder ser concluída pelo app, exibir mensagem acolhedora orientando a procurar CRAS ou INSS (usar string pt-BR da tarefa 2.1), no tom do Neto_Virtual.
    - Integrar como caminho de contingência no overlay/serviço.
    - _Requirements: 10.1, 10.2_

- [x] 8. Resiliência: contingência local da IA
  - [x] 8.1 Mensagens de contingência local no overlay quando a IA está indisponível
    - No `requestAiGuidance`, ao capturar exceção, exibir mensagem local acolhedora: se a tela corresponde a um Flow_Step conhecido, manter a instrução do grafo; se desconhecida, orientar a aguardar ou procurar Atendimento_Presencial — sem travar o app.
    - _Requirements: 6.6, 11.1, 11.2, 11.3_

- [x] 9. Testes do domínio de navegação
  - [x] 9.1 Configurar dependência de testes de propriedade (jqwik)
    - Adicionar `net.jqwik:jqwik` como `testImplementation` em `app/build.gradle.kts` e habilitar a plataforma JUnit 5 para testes unitários.
    - Caso a integração com o toolchain atual se mostre inviável, cair para testes de exemplo JUnit4 (já disponível) e registrar a decisão.
    - _Requirements: 4.2_

  - [x]* 9.2 Testes de propriedade do `NavigationEngine`
    - **Property 1: Avaliação é total (nunca lança exceção)** — _Validates: Requirements 4.2, 11.3_
    - **Property 2: Classificação coerente do Movement (ADVANCED/WENT_BACK/ON_TRACK)** — _Validates: Requirements 4.4, 8.2_
    - **Property 3: Fallback implica tela fora do passo esperado** — _Validates: Requirements 6.1_
    - **Property 4: Instrução do grafo dispensa a IA** — _Validates: Requirements 4.3, 11.1_
    - **Property 6: Aprendizado de tela é idempotente por assinatura** — _Validates: Requirements 5.1_
    - **Property 9: Contexto da IA inclui a contagem de transições aprendidas** — _Validates: Requirements 5.3, 6.3_
    - Cada propriedade em um único teste, ≥ 100 iterações; tag em comentário: `Feature: conecta-cidadao-mvp, Property {n}: {texto}`.

  - [x]* 9.3 Testes de propriedade de `InssNavigationGraph` e `signatureOf`
    - **Property 5: Assinatura de tela é estável sob reordenação e duplicação (`signatureOf`)** — _Validates: Requirements 5.1_
    - **Property 7: Correspondência de nó respeita AND/OR das âncoras (`ScreenNode.matches`)** — _Validates: Requirements 4.1, 4.2_
    - Cada propriedade em um único teste, ≥ 100 iterações; mesma convenção de tag.

  - [x]* 9.4 Testes de propriedade/exemplo de `GlobalState` e fluxos
    - **Property 8: Histórico de navegação é limitado a 15 (`addNavigationStep`)** — _Validates: Requirements 5.4_
    - Exemplo: `InssGoal.fromId` mapeia ids conhecidos e cai em `GENERICO`; fluxos de extrato e perícia produzem as instruções esperadas na ordem (`flowFor`/`hasModeledFlow`).
    - _Requirements: 3.6, 4.5, 4.6, 5.4_

- [x] 10. Checkpoint — garantir que tudo compila e os testes passam
  - Garantir que o build e todos os testes passam; perguntar ao usuário se surgirem dúvidas.

- [x] 11. Entregável acadêmico — Business Model Canvas
  - [x] 11.1 Escrever `docs/business-model-canvas.md`
    - Documento markdown refletindo o BMC versão 2: os 9 blocos, status por item (VAL/HIP/LAC), os 5 ajustes de coerência, as 4 hipóteses de risco e as opções de receita A, B e C.
    - _Requirements: 12.1, 12.2, 12.3, 12.4, 12.5, 12.6_

- [x] 12. Entregável acadêmico — Landing page
  - [x] 12.1 Criar a landing page estática em `landing/`
    - `index.html` + `styles.css` + `script.js` apresentando o problema, a solução (app que guia o toque na tela real do Meu INSS), a persona e uma chamada para ação.
    - Paleta azul institucional `#2C3E50` / destaque `#3498DB`, texto branco.
    - _Requirements: 13.1, 13.2, 13.3, 13.4, 13.5_

- [x] 13. Entregável acadêmico — Protótipos SVG
  - [x] 13.1 Criar os protótipos SVG em `prototypes/`
    - Quatro SVGs importáveis no Figma espelhando as telas: `01-transparencia.svg` (boas-vindas/transparência), `02-onboarding.svg` (permissões), `03-chat.svg` (chat com o neto virtual), `04-overlay-inss.svg` (faixa azul sobre o Meu INSS).
    - Reutilizar a paleta (`#2C3E50`, `#3498DB`, `#FFFFFF`, `#BDC3C7`).
    - _Requirements: 14.1, 14.2, 14.3, 14.4, 14.5_

- [x] 14. Checkpoint final — revisão dos entregáveis
  - Revisar BMC, landing page e protótipos quanto à completude; garantir que o app compila e os testes passam; perguntar ao usuário se surgirem dúvidas.

- [x] 15. Modo Exploração (mapeamento da árvore de telas real)
  - Objetivo: capturar a árvore REAL de telas e transições do Meu INSS e exportá-la (JSON + Logcat), para regenerar o `InssNavigationGraph` com âncoras reais e corrigir o direcionamento incorreto. Mudanças cirúrgicas sobre o código existente (`StepGuideService.kt`, `NavigationEngine.kt`, `MainActivity.kt`).

  - [x] 15.1 Criar o modelo de dados do mapa e o `ScreenMapper`
    - Criar classes de dados serializáveis (reutilizar Gson, já dependência) em um novo pacote (ex.: `com.example.conectacidadao.mapping`):
      - `ClickableElement(text: String, resourceId: String?, className: String?)`.
      - `ScreenRecord(packageName: String, signature: String, texts: List<String>, clickables: List<ClickableElement>, hasSensitiveField: Boolean)`.
      - `TransitionRecord(fromSignature: String, toSignature: String, tappedElement: String?, count: Int)`.
      - `NavigationMap(screens: Map<String, ScreenRecord>, transitions: List<TransitionRecord>, capturedAt: Long)`.
    - Criar `object ScreenMapper` responsável por: estado de ativação (`enabled: Boolean`), `recordScreen(packageName, signature, texts, clickables, hasSensitiveField)`, `recordTransition(from, to, tappedElement)`, serialização para JSON com Gson e gravação em `context.getExternalFilesDir(null)/conecta_screenmap.json` (sem exigir permissão de armazenamento), e log de cada registro no Logcat sob a tag fixa `CONECTA_MAP`.
    - Dedupe de telas por assinatura (reaproveitar `ScreenRecord` existente quando a assinatura já existir, sem duplicar); incrementar `count` em `TransitionRecord` quando a mesma transição (`fromSignature` → `toSignature`) for observada novamente.
    - _Requirements: 16.1, 16.2, 16.3, 16.4, 16.5, 18.1, 18.2, 18.3, 18.4_

  - [x] 15.2 Integrar a captura no `StepGuideService`
    - Expor `NavigationEngine.signatureFor(texts: List<String>)` como método público (a partir da normalização/`signatureOf` já existente) para garantir que a assinatura capturada seja idêntica à usada pelo motor; usá-la no mapeamento.
    - Em `onAccessibilityEvent`/`updateInstruction`, quando `ScreenMapper.enabled`, além do fluxo normal: montar o `ScreenRecord` a partir da lista `NodeInfo` já extraída (reutilizar `text`/`resourceId`/`className`/`isClickable` → `clickables` só para nós clicáveis) e chamar `ScreenMapper.recordScreen(...)`; registrar a transição a partir da última assinatura observada via `ScreenMapper.recordTransition(lastSignature, currentSignature, tappedElement)`.
    - Privacidade (Req. 17): NÃO gravar valores sensíveis — apenas marcar `hasSensitiveField = true` quando o `SensitiveDataFilter` detectou algum campo sensível na tela; o conteúdo sensível continua descartado como hoje.
    - Não alterar o comportamento de orientação (grafo-primeiro + contingência de IA) quando `ScreenMapper.enabled == false` (Req. 15.4).
    - Operar usando apenas as permissões de Serviço de Acessibilidade e sobreposição já concedidas, sem solicitar novas (Req. 15.5).
    - _Requirements: 16.1, 16.2, 16.3, 17.1, 17.2, 15.1, 15.4, 15.5_

  - [x] 15.3 Tela/controle de ativação do Modo Exploração
    - Adicionar um controle visível de ligar/desligar: um `Switch` numa seção/painel de ajustes do app (nova seção no conteúdo do `MainActivity` em `AppStep.CONTEUDO` ou uma tela de ajustes simples), refletindo em `ScreenMapper.enabled`.
    - Persistir o estado em `SharedPreferences` e restaurar na inicialização; permitir também a ativação como opção de desenvolvedor sob `BuildConfig.DEBUG`.
    - Exibir o caminho do arquivo exportado (`conecta_screenmap.json`) e um botão "Exportar agora" que força a serialização/gravação imediata.
    - Alvos de toque ≥ 48 dp, no tom do Neto_Virtual, em pt-BR.
    - _Requirements: 15.1, 15.2, 15.3, 18.1_

  - [x]* 15.4 Teste unitário do `ScreenMapper`
    - Testar, de forma pura (sem dependências Android): dedupe por assinatura (mesma assinatura não duplica `ScreenRecord`), contagem de transições repetidas (`count` incrementa) e serialização/round-trip JSON. jqwik/JUnit5 já configurados.
    - _Requirements: 16.3, 16.4, 16.5, 18.3, 18.4_

  - [x] 15.5 Regenerar o `InssNavigationGraph` a partir do mapa capturado (BLOQUEADA — depende de dados do usuário)
    - **Pré-requisito externo:** só pode ser executada DEPOIS que o usuário rodar o Modo Exploração no dispositivo real e fornecer o artefato `conecta_screenmap.json`.
    - Converter o `NavigationMap` em nós-semente (`ScreenNode` com âncoras reais, priorizando `resourceId` estável quando houver, com fallback para textos-âncora) e reconstruir os dois fluxos modelados (`EXTRATO_PAGAMENTO`, `AGENDAR_PERICIA`) com `FlowStep`s ordenados e instruções empáticas, substituindo as âncoras adivinhadas em `InssNavigationGraph.kt`.
    - _Requirements: 16.1, 18.4_

- [x] 16. Aprendizado de grafo dinâmico local (persistência + realimentação)
  - Objetivo: implementar os Requisitos 19 e 20 — Nível 1 + Nível 2 do aprendizado **local**. Persistir o grafo aprendido (`learnedScreens` + `learnedTransitions`) no armazenamento INTERNO do app e recarregá-lo ao iniciar o serviço; e usar transições aprendidas confiáveis (com `Limiar_De_Confianca`) para orientar o próximo passo antes de acionar a IA. Mudanças cirúrgicas sobre o código existente (`NavigationEngine.kt`, `StepGuideService.kt`, `MainActivity.kt`). O aprendizado coletivo / crowd-sourced (Nível 3) está **fora de escopo**.

  - [x] 16.1 Criar o `Learned_Graph_Store` (persistência JSON no armazenamento interno)
    - Criar `app/src/main/java/com/example/conectacidadao/navigation/LearnedGraphStore.kt` como `object` responsável por serializar/desserializar o Grafo_Aprendido num arquivo JSON dentro do armazenamento **interno** do app (`context.filesDir`, por exemplo `conecta_learned_graph.json`) — **NÃO** usar `getExternalFilesDir`, para que o arquivo não seja exportável a terceiros (Req. 19.6 / escopo local).
    - Definir um modelo serializável próprio do store (ex.: `data class PersistedGraph(val screens: List<LearnedScreen>, val transitions: Map<String, Int>, val savedAt: Long)`), reutilizando `LearnedScreen(signature, sampleTexts, matchedNodeId)` já existente.
    - Métodos: `save(context, screens: List<LearnedScreen>, transitions: Map<String, Int>)`, `load(context): Pair<List<LearnedScreen>, Map<String, Int>>` (retornando listas/mapas vazios quando o arquivo não existir ou falhar a leitura) e `clear(context)` que remove o arquivo persistido.
    - Usar Gson (já disponível transitivamente via `retrofit-gson`). Garantir thread-safety das operações de arquivo (ex.: `synchronized` sobre um lock do próprio `object`) e tratamento de exceção sem travar.
    - _Requirements: 19.1, 19.2, 19.3, 19.4, 19.5_

  - [x] 16.2 Integrar a persistência ao `NavigationEngine` (load no início, save debounced, save final)
    - Em `NavigationEngine.kt`, expor métodos de hidratação/persistência SEM `Context`: `loadLearned(screens: List<LearnedScreen>, transitions: Map<String, Int>)` que preenche `learnedScreens`/`learnedTransitions` internos; `snapshotLearned(): Pair<List<LearnedScreen>, Map<String, Int>>` que devolve **cópias** para gravação; e um sinalizador de "sujo" (ex.: `hasPendingChanges()` / flag interna marcada em `learnScreen`/`registerTransition`) para que o serviço saiba quando agendar a gravação.
    - Em `StepGuideService.kt` (`onServiceConnected`): chamar `LearnedGraphStore.load(context)` e injetar no motor via `NavigationEngine.loadLearned(...)` ANTES de começar a orientar; durante o uso, após `evaluate` aprender algo novo, agendar um `save` **debounced** (intervalo de no mínimo 5000 ms — Req. 19.4) via coroutine no `serviceScope`, chamando `LearnedGraphStore.save(context, ...)` com o `snapshotLearned()`; em `onDestroy`, forçar um `save` final (cancelando o debounce pendente e gravando a última versão).
    - Preservar `reset()` limpando apenas a memória; adicionar o caminho de limpeza do persistido (orquestrado por quem tem `Context`): `LearnedGraphStore.clear(context)` seguido de `NavigationEngine.reset()`.
    - **IMPORTANTE:** não alterar a semântica de `evaluate`/decisão nesta sub-tarefa — apenas carregar/salvar. Preservar o filtro LGPD (tarefa 6.1), a contingência local (8.1), o encaminhamento presencial (7.1) e a captura do Modo Exploração (15.2) exatamente como estão.
    - _Requirements: 19.1, 19.2, 19.3, 19.4_

  - [x] 16.3 Realimentar a decisão com transições aprendidas confiáveis (`Limiar_De_Confianca`)
    - Em `NavigationEngine.evaluate`: quando a tela atual **não** casa com nenhum `Flow_Step` do objetivo modelado (hoje retorna `needsAi = true`), ANTES de delegar à IA, verificar se existe uma `Transicao_Aprendida` a partir da assinatura atual (ou da última) cuja contagem `>= LIMIAR_DE_CONFIANCA` (definir constante, ex.: `const val LIMIAR_DE_CONFIANCA = 3`). Se existir uma próxima tela aprendida provável, produzir uma `NavDecision` com `needsAi = false` e uma instrução baseada nela, no tom do Neto_Virtual (ex.: "Pelo que aprendi aqui com você, o próximo passo costuma ser …" usando os `sampleTexts` da tela de destino aprendida).
    - Garantir a ordem de prioridade: `Flow_Step` da semente **>** transição aprendida confiável **>** IA. A instrução da semente nunca é sobreposta pelo aprendizado (Req. 20.4). Se nenhuma transição atingir o limiar, manter `needsAi = true` com o contexto estruturado (fallback de IA atual — Req. 20.3).
    - _Requirements: 20.1, 20.2, 20.3, 20.4, 20.5_

  - [x] 16.4 Controle de limpar o aprendizado na UI
    - No `ExplorationPanel` de "Ajustes avançados" (`MainActivity`), adicionar um botão "Limpar aprendizado" que executa a limpeza do Grafo_Aprendido persistido: `LearnedGraphStore.clear(context)` + `NavigationEngine.reset()`, exibindo um `Toast` de confirmação acolhedor (Neto_Virtual, pt-BR).
    - Alvo de toque ≥ 48 dp; reutilizar o painel de ajustes avançados existente.
    - _Requirements: 19.5, 19.7, 19.8_

  - [x]* 16.5 Testes do aprendizado local
    - **Property 10: Round-trip de serialização do Grafo_Aprendido** — _Validates: Requirements 19.1_
      - Testar de forma pura (sem `Context`) a (de)serialização Gson de `PersistedGraph` (ou função equivalente extraída), garantindo que `screens`/`transitions` sobrevivem ao ciclo serializar→desserializar.
    - **Property 11: Transição aprendida só orienta ao atingir o `Limiar_De_Confianca`** — _Validates: Requirements 20.2_
      - Em telas fora do fluxo modelado: alimentar a mesma transição `< LIMIAR_DE_CONFIANCA` ⇒ `needsAi` permanece `true`; alimentar `>= LIMIAR_DE_CONFIANCA` ⇒ passa a orientar sem IA (`needsAi == false`). Resetar o singleton `NavigationEngine` entre testes. jqwik/JUnit5 já configurados.
    - _Requirements: 19.1, 20.2_

- [x] 17. Demo web para apresentação (simulação do produto no navegador)
  - [x] 17.1 Criar uma demo web interativa em `landing/demo/` (`index.html` + `styles.css` + `script.js`) que SIMULA o Conecta Cidadão guiando o cidadão no Meu INSS, para a banca ver sem instalar o app.
    - Mostrar um "celular" na tela com uma réplica das telas do Meu INSS (telas **fake**, mesma origem — **nada** de embutir o site real/iframe externo) e a **FAIXA AZUL** do Conecta sobreposta no topo exibindo a instrução de cada passo.
    - Reproduzir 3 fluxos reais já modelados no `InssNavigationGraph`: `EXTRATO_PAGAMENTO`, `AGENDAR_PERICIA` (Benefício por Incapacidade) e `CALENDARIO_PAGAMENTO`. As instruções da faixa azul devem ser as **mesmas do grafo** (tom do Neto_Virtual).
    - Avanço **AUTOMÁTICO** passo a passo (pequeno atraso entre passos) e também controles manuais (**Próximo / Anterior / Reiniciar**) para o apresentador narrar; incluir um **seletor** para escolher qual dos 3 fluxos demonstrar.
    - Paleta institucional: faixa `#2C3E50` com borda `#3498DB` e texto branco (igual ao overlay real); telas do INSS em tom claro.
    - Estática (HTML/CSS/JS puro, **sem** dependências/CDN), responsiva, em pt-BR e acessível (contraste adequado, fontes grandes).
    - É um **ARTEFATO DE APRESENTAÇÃO** (não é o app real); deixar isso claro num rótulo discreto "Demonstração simulada".
    - _Requirements: 13 (apresentação do projeto); relacionado a 4/7 (fluxos e overlay) como referência visual._

## Notes

- Tarefas marcadas com `*` são opcionais (testes) e podem ser puladas para um MVP mais rápido; tarefas sem `*` devem ser implementadas.
- Tarefas marcadas `[x]` referem-se à camada de domínio **já implementada**; as sub-tarefas de revisão (1.3–1.5) são opcionais e servem para endurecimento.
- A tarefa 1.1 (verificar compilação via Gradle) vem primeiro porque os arquivos do domínio foram editados.
- Os entregáveis acadêmicos (tarefas 11, 12, 13) **não são código Kotlin** e podem ser feitos em paralelo entre si, após a fundação de strings.
- Cada teste de propriedade referencia explicitamente uma propriedade do `design.md` e valida cláusulas de requisito específicas.
- Como o ambiente é Android, **não** execute servidores/watchers de longa duração; rode os testes/builds em modo único (ex.: `gradlew.bat test`).
- Modo Exploração (grupo 15): as tarefas **15.1, 15.2 e 15.3** podem ser implementadas e compiladas desde já; elas são sequenciais porque tocam arquivos/contratos relacionados (modelo → integração no serviço → UI de ativação).
- A captura do Modo Exploração **não altera** o fluxo normal de orientação quando o modo está desativado (`ScreenMapper.enabled == false`).
- A tarefa **15.5 está BLOQUEADA** aguardando o artefato `conecta_screenmap.json` gerado pelo usuário no dispositivo real; por isso **não entra no Task Dependency Graph** (dependência externa/usuário), ficando documentada aqui como tarefa sem wave.
- Aprendizado local (grupo 16): o aprendizado **coletivo / crowd-sourced (Nível 3)** — envio a servidor, agregação entre usuários e redistribuição do grafo — está **fora do escopo** deste MVP e fica registrado como evolução futura.
- A persistência do Grafo_Aprendido é **debounced** (intervalo de no mínimo 5000 ms) para evitar uma gravação por evento, com um `save` final forçado no `onDestroy` do serviço.
- A **semente** (`Flow_Step` do `InssNavigationGraph`) tem **prioridade** sobre o aprendizado: a ordem de decisão é `Flow_Step` da semente > `Transicao_Aprendida` confiável (`>= LIMIAR_DE_CONFIANCA`) > contingência de IA.
- O arquivo do Grafo_Aprendido é gravado no armazenamento **interno** (`context.filesDir`), separado do `conecta_screenmap.json` do Modo Exploração (externo), para não ser exportável a terceiros.
- A tarefa **17.1 (demo web)** é um **entregável de apresentação independente** (HTML/CSS/JS estático em `landing/demo/`), **não é o app real** e não tem dependência com as demais tarefas de código Kotlin; aparece como uma wave opcional no final do Task Dependency Graph.

## Task Dependency Graph

```json
{
  "waves": [
    { "id": 0, "tasks": ["1.1"] },
    { "id": 1, "tasks": ["1.2", "1.3", "1.4", "1.5", "2.1", "9.1"] },
    { "id": 2, "tasks": ["3.1", "6.1", "7.1", "8.1", "9.2", "9.3", "9.4", "11.1", "12.1", "13.1"] },
    { "id": 3, "tasks": ["3.2", "3.3", "6.2"] },
    { "id": 4, "tasks": ["4.1"] },
    { "id": 5, "tasks": ["4.2", "4.3"] },
    { "id": 6, "tasks": ["5.1"] },
    { "id": 7, "tasks": ["5.2", "5.3"] },
    { "id": 8, "tasks": ["15.1"] },
    { "id": 9, "tasks": ["15.2", "15.4"] },
    { "id": 10, "tasks": ["15.3"] },
    { "id": 11, "tasks": ["16.1"] },
    { "id": 12, "tasks": ["16.2"] },
    { "id": 13, "tasks": ["16.3", "16.4"] },
    { "id": 14, "tasks": ["16.5"] },
    { "id": 15, "tasks": ["17.1"] }
  ]
}
```
