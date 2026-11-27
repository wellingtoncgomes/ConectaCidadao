package com.example.conectacidadao.navigation

import android.util.Log

/**
 * Resultado da avaliação de uma tela pelo motor de navegação.
 *
 * @param instruction  texto a ser exibido no overlay (null = deixa a IA decidir)
 * @param needsAi      true quando a tela não casou com o passo esperado e precisamos
 *                     de orientação dinâmica da IA (fallback)
 * @param matchedNode  nó reconhecido (semente ou aprendido), se houver
 * @param movement     relação da tela atual com o fluxo esperado
 */
data class NavDecision(
    val instruction: String?,
    val needsAi: Boolean,
    val matchedNode: ScreenNode?,
    val movement: Movement
)

enum class Movement {
    ON_TRACK,      // está no passo esperado do fluxo
    ADVANCED,      // pulou para um passo seguinte do fluxo
    WENT_BACK,     // voltou para um passo anterior do fluxo
    UNKNOWN_SCREEN // tela não reconhecida no fluxo atual
}

/**
 * Representa uma tela observada em runtime (capturada pela acessibilidade),
 * identificada por uma assinatura derivada dos textos âncora.
 */
data class LearnedScreen(
    val signature: String,
    val sampleTexts: List<String>,
    val matchedNodeId: String?
)

/**
 * Motor de navegação com memória estrutural.
 *
 * Mantém:
 *  - o objetivo atual do usuário
 *  - o índice do passo atual dentro do fluxo modelado
 *  - o grafo aprendido (nós + transições observadas pela acessibilidade)
 *
 * A instância é um singleton de processo porque precisa ser compartilhada entre
 * o serviço de acessibilidade (que observa as telas) e o restante do app.
 */
object NavigationEngine {

    private const val TAG = "NavEngine"

    /**
     * Limiar_De_Confianca (Req. 20.2): nº mínimo de observações que uma
     * Transicao_Aprendida precisa acumular para ser considerada confiável ao
     * orientar o próximo passo. Um valor baixo demais faria o motor "aprender"
     * o caminho de um único usuário perdido (um desvio pontual) e passar a
     * sugeri-lo como se fosse o fluxo correto; exigir pelo menos 3 ocorrências
     * garante que só caminhos de fato recorrentes alimentem a decisão.
     */
    const val LIMIAR_DE_CONFIANCA = 3

    var currentGoal: InssGoal = InssGoal.GENERICO
        private set

    private var currentStepIndex: Int = 0

    /** Nós aprendidos em runtime, indexados pela assinatura da tela. */
    private val learnedScreens = LinkedHashMap<String, LearnedScreen>()

    /** Transições observadas: "assinaturaA->assinaturaB" => contagem. */
    private val learnedTransitions = LinkedHashMap<String, Int>()

    private var lastSignature: String? = null

    /**
     * Sinalizador de "sujo" (Grafo_Aprendido mudou desde a última persistência).
     *
     * É marcado como `true` sempre que [learnScreen] ou [registerTransition]
     * EFETIVAMENTE alteram o estado em memória (nova tela aprendida ou contagem
     * de transição alterada), e também por [reset] (para que o chamador possa
     * persistir o estado vazio, se quiser). O serviço de acessibilidade consulta
     * e zera esse sinal via [consumeDirty] para só gravar quando houve mudança,
     * evitando uma gravação por evento (Req. 19.4).
     */
    private var dirty: Boolean = false

    /** Define um novo objetivo e reinicia o progresso do fluxo. */
    fun setGoal(goal: InssGoal) {
        currentGoal = goal
        currentStepIndex = 0
        lastSignature = null
        Log.d(TAG, "Objetivo definido: ${goal.label} (fluxo modelado=${InssNavigationGraph.hasModeledFlow(goal)})")
    }

    fun reset() {
        currentGoal = InssGoal.GENERICO
        currentStepIndex = 0
        lastSignature = null
        learnedScreens.clear()
        learnedTransitions.clear()
        // Marca como sujo para que o chamador possa persistir o estado vazio. A
        // remoção do ARQUIVO persistido não acontece aqui (NavigationEngine é um
        // `object` sem Context): quem quiser apagar o arquivo deve chamar
        // LearnedGraphStore.clear(context) (tarefa 16.4).
        dirty = true
    }

    // ------------------------------------------------------------------
    // Persistência (hidratação/snapshot) — tarefa 16.2
    //
    // Estes métodos expõem APENAS os dados aprendidos; NÃO acessam arquivos.
    // NavigationEngine é um `object` sem Context, então a leitura/escrita em
    // disco fica inteiramente a cargo do StepGuideService + LearnedGraphStore.
    // Nenhum deles altera a semântica de evaluate/decisão.
    // ------------------------------------------------------------------

    /**
     * Reidrata o Grafo_Aprendido a partir dos dados persistidos (Req. 19.2).
     *
     * Idempotente e com MERGE seguro sobre o que já estiver em memória:
     *  - Telas: indexadas por assinatura. Se a assinatura ainda não existe, é
     *    adicionada; se já existe, o estado atual é mantido (a tela aprendida em
     *    runtime tem a mesma assinatura, então não há perda de informação).
     *  - Transições: para cada chave "origem->destino", mantém-se a MAIOR
     *    contagem entre a persistida e a já presente em memória (max). Escolhi
     *    `max` (em vez de soma) para que recarregar o mesmo arquivo várias vezes
     *    seja idempotente — somar infla as contagens a cada load e distorceria o
     *    Limiar_De_Confianca da tarefa 16.3.
     *
     * Só marca [dirty] se o merge de fato introduziu/alterou algo (evita gravar
     * de volta um estado idêntico ao recém-carregado).
     */
    fun loadLearned(screens: List<LearnedScreen>, transitions: Map<String, Int>) {
        var changed = false

        for (screen in screens) {
            val sig = screen.signature
            if (sig.isBlank()) continue
            if (!learnedScreens.containsKey(sig)) {
                learnedScreens[sig] = screen
                changed = true
            }
        }

        for ((key, count) in transitions) {
            if (key.isBlank() || count <= 0) continue
            val existing = learnedTransitions[key]
            if (existing == null || count > existing) {
                learnedTransitions[key] = count
                changed = true
            }
        }

        if (changed) dirty = true
        Log.d(
            TAG,
            "loadLearned: +telas=${screens.size} +transicoes=${transitions.size} " +
                "=> grafo agora (${learnedScreens.size}, ${learnedTransitions.size})"
        )
    }

    /**
     * Devolve CÓPIAS imutáveis do Grafo_Aprendido atual para gravação segura.
     *
     * As cópias evitam `ConcurrentModificationException` caso o grafo continue
     * sendo atualizado (pelo serviço de acessibilidade) enquanto o snapshot é
     * serializado numa thread de I/O.
     */
    fun snapshotLearned(): Pair<List<LearnedScreen>, Map<String, Int>> {
        val screens = learnedScreens.values.toList()
        val transitions = LinkedHashMap(learnedTransitions)
        return screens to transitions
    }

    /**
     * Retorna se há mudanças pendentes e, em seguida, ZERA o sinal. O chamador
     * (StepGuideService) usa isto para decidir quando agendar uma persistência
     * debounced, sem gravar a cada evento (Req. 19.4).
     */
    fun consumeDirty(): Boolean {
        val wasDirty = dirty
        dirty = false
        return wasDirty
    }

    /**
     * Avalia a tela atual e decide a instrução.
     *
     * @param screenTexts textos visíveis capturados pela acessibilidade
     */
    fun evaluate(screenTexts: List<String>): NavDecision {
        val signature = signatureOf(screenTexts)

        // 1) Registra aprendizado (nó + transição a partir da tela anterior)
        val matchedNode = bestMatchingNode(screenTexts)
        learnScreen(signature, screenTexts, matchedNode?.id)
        registerTransition(lastSignature, signature)
        lastSignature = signature

        // 2) Sem fluxo modelado => tenta realimentar pela Transicao_Aprendida
        //    confiável; só delega à IA se não houver (Req. 20.1/20.3). Não há
        //    semente de fluxo aqui, então o aprendido é aceitável (Req. 20.5).
        val flow = InssNavigationGraph.flowFor(currentGoal)
        if (flow.isEmpty()) {
            val movement = if (matchedNode != null) Movement.ON_TRACK else Movement.UNKNOWN_SCREEN
            val learnedNext = confidentNextFrom(signature)
            if (learnedNext != null) {
                Log.d(TAG, "Objetivo sem fluxo: orientando por transição aprendida confiável.")
                return NavDecision(
                    instruction = learnedInstructionFor(learnedNext),
                    needsAi = false,
                    matchedNode = matchedNode,
                    movement = movement
                )
            }
            return NavDecision(
                instruction = null,
                needsAi = true,
                matchedNode = matchedNode,
                movement = movement
            )
        }

        // 3) Em que passo do fluxo esta tela está?
        //
        // Seleção por ESPECIFICIDADE (correção do bug de matching): algumas telas
        // reais exibem, além do seu próprio conteúdo, textos de outra tela do
        // fluxo (ex.: "Mais Serviços" também mostra âncoras genéricas do Dashboard
        // como "Novo Pedido"/"Simular Aposentadoria"). O `indexOfFirst` ingênuo
        // casava o PRIMEIRO passo na ordem do fluxo (Dashboard, por 1 âncora
        // genérica) e travava o motor numa etapa anterior.
        //
        // Em vez disso, coletamos TODOS os passos cujo nó casa e escolhemos o de
        // MAIOR matchScore (quantas âncoras daquele nó aparecem na tela). Em
        // empate de score, preferimos o MAIOR índice no fluxo, favorecendo o
        // progresso em vez de ficar preso num passo anterior genérico. Assim, na
        // tela "Mais Serviços" o nó MAIS_SERVICOS (várias categorias casando,
        // score alto) vence o nó DASHBOARD (score baixo).
        val indexInFlow = flow.indices
            .filter { i ->
                InssNavigationGraph.nodeById(flow[i].screenId)?.matches(screenTexts) == true
            }
            .maxWithOrNull(
                compareBy<Int> { i ->
                    InssNavigationGraph.nodeById(flow[i].screenId)?.matchScore(screenTexts) ?: 0
                }.thenBy { i -> i }
            )
            ?: -1

        if (indexInFlow == -1) {
            // Tela não pertence ao fluxo conhecido. A semente (Flow_Step) já foi
            // consultada acima e NÃO casou, então a prioridade da semente está
            // preservada (Req. 20.4). Antes de acionar a IA, tenta a
            // Transicao_Aprendida confiável a partir desta tela (Req. 20.1).
            val learnedNext = confidentNextFrom(signature)
            if (learnedNext != null) {
                Log.d(TAG, "Tela fora do fluxo de ${currentGoal.id}: orientando por transição aprendida confiável.")
                return NavDecision(
                    instruction = learnedInstructionFor(learnedNext),
                    needsAi = false,
                    matchedNode = matchedNode,
                    movement = Movement.UNKNOWN_SCREEN
                )
            }
            // Sem transição confiável => fallback IA (Req. 20.3).
            Log.d(TAG, "Tela fora do fluxo de ${currentGoal.id}. Acionando IA.")
            return NavDecision(
                instruction = null,
                needsAi = true,
                matchedNode = matchedNode,
                movement = Movement.UNKNOWN_SCREEN
            )
        }

        // 4) Detecta avanço / retrocesso / permanência
        val movement = when {
            indexInFlow > currentStepIndex -> Movement.ADVANCED
            indexInFlow < currentStepIndex -> Movement.WENT_BACK
            else -> Movement.ON_TRACK
        }
        currentStepIndex = indexInFlow

        val baseInstruction = flow[indexInFlow].instruction
        val instruction = when (movement) {
            Movement.WENT_BACK ->
                "Sem problema, você voltou uma etapa. Vamos de novo, com calma. 💙\n$baseInstruction"
            else -> baseInstruction
        }

        Log.d(TAG, "Passo $indexInFlow/${flow.lastIndex} | movimento=$movement")
        return NavDecision(
            instruction = instruction,
            needsAi = false,
            matchedNode = matchedNode,
            movement = movement
        )
    }

    /** Monta um resumo de contexto para a IA, incluindo o que já foi aprendido. */
    fun contextForAi(screenTexts: List<String>): String {
        val flow = InssNavigationGraph.flowFor(currentGoal)
        val expected = flow.getOrNull(currentStepIndex)
        val expectedScreen = expected?.let { InssNavigationGraph.nodeById(it.screenId)?.friendlyName }

        return buildString {
            appendLine("OBJETIVO DO CIDADÃO: ${currentGoal.label}")
            if (expectedScreen != null) {
                appendLine("PASSO ESPERADO AGORA: $expectedScreen")
            } else {
                appendLine("PASSO ESPERADO AGORA: (fluxo não modelado — guiar pelo objetivo)")
            }
            appendLine("TELA ATUAL (textos): ${screenTexts.take(6).joinToString(", ")}")
            if (learnedTransitions.isNotEmpty()) {
                appendLine("TRANSIÇÕES JÁ APRENDIDAS: ${learnedTransitions.size}")
            }
        }.trim()
    }

    // ------------------------------------------------------------------
    // Aprendizado
    // ------------------------------------------------------------------

    private fun bestMatchingNode(screenTexts: List<String>): ScreenNode? {
        return InssNavigationGraph.seedNodes
            .filter { it.matches(screenTexts) }
            .maxByOrNull { it.matchScore(screenTexts) }
    }

    private fun learnScreen(signature: String, texts: List<String>, matchedNodeId: String?) {
        if (signature.isBlank()) return
        if (!learnedScreens.containsKey(signature)) {
            learnedScreens[signature] = LearnedScreen(signature, texts.take(8), matchedNodeId)
            dirty = true
            Log.d(TAG, "Nova tela aprendida (${learnedScreens.size}): $signature")
        }
    }

    /**
     * Realimentação por aprendizado (Req. 20.1/20.2): dada a assinatura da tela
     * atual, encontra o destino mais provável entre as Transicoes_Aprendidas
     * confiáveis que partem dela.
     *
     * Confiável = contagem observada >= [LIMIAR_DE_CONFIANCA]. Entre as
     * candidatas, escolhe a de MAIOR contagem (o caminho mais percorrido a
     * partir desta tela). Retorna o [LearnedScreen] de destino, ou `null` quando
     * não há nenhuma transição confiável a partir da assinatura (ou o destino
     * ainda não é uma tela conhecida).
     */
    private fun confidentNextFrom(signature: String): LearnedScreen? {
        if (signature.isBlank()) return null
        val prefix = "$signature->"
        val best = learnedTransitions.entries
            .filter { it.key.startsWith(prefix) && it.value >= LIMIAR_DE_CONFIANCA }
            .maxByOrNull { it.value }
            ?: return null
        val destinationSignature = best.key.removePrefix(prefix)
        return learnedScreens[destinationSignature]
    }

    /**
     * Monta, em tom de "neto virtual", a orientação do próximo passo a partir de
     * um destino aprendido, usando um dos [LearnedScreen.sampleTexts] do destino.
     * Escolhe o primeiro texto curto e significativo; se nenhum servir, recorre a
     * uma formulação genérica.
     */
    private fun learnedInstructionFor(destination: LearnedScreen): String {
        val hint = destination.sampleTexts
            .map { it.trim() }
            .firstOrNull { it.length in 2..40 }
            ?: "siga para a próxima tela"
        return "Pelo que aprendi com outras vezes, o próximo passo costuma ser: " +
            "\"$hint\". Vamos por ali? 😊"
    }

    private fun registerTransition(from: String?, to: String) {
        if (from == null || from == to) return
        val key = "$from->$to"
        learnedTransitions[key] = (learnedTransitions[key] ?: 0) + 1
        dirty = true
    }

    /**
     * Assinatura estável de uma tela: pega os textos mais relevantes (curtos/âncora),
     * ordena e normaliza. Telas iguais geram a mesma assinatura mesmo com pequenas
     * variações de conteúdo dinâmico.
     */
    /**
     * Versão pública de [signatureOf] para que o Modo Exploração
     * (`StepGuideService` + `ScreenMapper`) use EXATAMENTE a mesma normalização
     * de assinatura do motor, garantindo que a tela capturada corresponda à
     * tela avaliada. Não altera a lógica existente.
     */
    fun signatureFor(screenTexts: List<String>): String = signatureOf(screenTexts)

    private fun signatureOf(screenTexts: List<String>): String {
        return screenTexts
            .map { it.trim() }
            .filter { it.length in 2..40 }      // ignora textos muito longos (conteúdo variável)
            .map { it.lowercase() }
            .distinct()
            .sorted()
            .take(6)
            .joinToString("|")
    }

    /** Snapshot do grafo aprendido — útil para debug/telemetria. */
    fun learnedGraphSize(): Pair<Int, Int> = learnedScreens.size to learnedTransitions.size
}
