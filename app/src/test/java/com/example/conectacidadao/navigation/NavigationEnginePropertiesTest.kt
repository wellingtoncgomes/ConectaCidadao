package com.example.conectacidadao.navigation

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.lifecycle.BeforeProperty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Testes de propriedade (jqwik) para [NavigationEngine].
 *
 * [NavigationEngine] é um `object` (singleton de processo) com estado mutável.
 * Cada propriedade chama [NavigationEngine.reset] no início (via [BeforeProperty])
 * para isolar o estado entre execuções/iterações.
 *
 * Observações de visibilidade: `signatureOf`, `currentStepIndex`, `learnedScreens`
 * e `learnedTransitions` são privados no código de produção. As propriedades que
 * dependem deles validam o COMPORTAMENTO OBSERVÁVEL equivalente via
 * [NavigationEngine.learnedGraphSize] e [NavigationEngine.contextForAi], sem
 * expor membros internos.
 */
class NavigationEnginePropertiesTest {

    @BeforeProperty
    fun isolate() {
        // Isola o estado do singleton antes de CADA propriedade.
        NavigationEngine.reset()
    }

    // ------------------------------------------------------------------
    // Geradores
    // ------------------------------------------------------------------

    /** Textos de tela arbitrários: vazios, espaços, especiais, curtos e longos. */
    @Provide
    fun screenTexts(): Arbitrary<List<String>> {
        val anyText: Arbitrary<String> = Arbitraries.oneOf(
            Arbitraries.strings().ofMinLength(0).ofMaxLength(60),
            Arbitraries.of("", "   ", "\n", "a", "CPF", "Entrar com gov.br", "áéíóú 🙂", "   espaço   "),
            Arbitraries.strings().withChars('a', 'z', '0', '9', ' ', '-', '|').ofMaxLength(80)
        )
        return anyText.list().ofMaxSize(12)
    }

    @Provide
    fun modeledGoals(): Arbitrary<InssGoal> =
        Arbitraries.of(
            InssGoal.EXTRATO_PAGAMENTO,
            InssGoal.AGENDAR_PERICIA,
            InssGoal.PROVA_VIDA,
            InssGoal.APOSENTADORIA,
            InssGoal.MATERNIDADE,
            InssGoal.ATUALIZAR_DADOS,
            InssGoal.CALENDARIO_PAGAMENTO
        )

    // ------------------------------------------------------------------
    // Propriedades
    // ------------------------------------------------------------------

    // Feature: conecta-cidadao-mvp, Property 1: Avaliação é total (nunca lança exceção)
    // Para quaisquer textos de tela e qualquer objetivo, evaluate retorna uma
    // NavDecision válida sem lançar exceção. (Valida 4.2, 11.3)
    @Property(tries = 300)
    fun evaluateIsTotal(
        @ForAll("screenTexts") texts: List<String>,
        @ForAll goal: InssGoal
    ) {
        NavigationEngine.reset()
        NavigationEngine.setGoal(goal)
        // Não deve lançar; o retorno deve ser uma NavDecision com Movement preenchido.
        val decision = NavigationEngine.evaluate(texts)
        assertNotNull(decision)
        assertNotNull(decision.movement)
    }

    // Feature: conecta-cidadao-mvp, Property 2: Classificação coerente do Movement
    // Depois de setGoal num objetivo modelado, alimentar telas na ordem do fluxo
    // produz ADVANCED ao avançar, WENT_BACK ao voltar e ON_TRACK ao repetir o passo
    // atual; currentStepIndex passa a valer o índice casado. (Valida 4.4, 8.2)
    @Property(tries = 200)
    fun movementClassificationIsCoherent(
        @ForAll("modeledGoals") goal: InssGoal,
        // alvo até onde avançar e depois um passo para onde voltar
        @ForAll @IntRange(min = 1, max = 6) advanceTo: Int,
        @ForAll @IntRange(min = 0, max = 6) backTo: Int
    ) {
        NavigationEngine.reset()
        NavigationEngine.setGoal(goal)

        val flow = InssNavigationGraph.flowFor(goal)
        val lastIdx = flow.lastIndex
        val target = advanceTo.coerceAtMost(lastIdx)
        val backTarget = backTo.coerceAtMost(lastIdx)

        // Avança passo a passo de 0 até target -> cada passo deve ser ADVANCED.
        for (i in 1..target) {
            val decision = NavigationEngine.evaluate(textsForStep(flow, i))
            assertEquals(
                Movement.ADVANCED, decision.movement,
                "esperava ADVANCED ao ir para o passo $i em ${goal.id}"
            )
        }

        // Repetir o passo atual (target) -> ON_TRACK.
        run {
            val decision = NavigationEngine.evaluate(textsForStep(flow, target))
            assertEquals(
                Movement.ON_TRACK, decision.movement,
                "esperava ON_TRACK ao repetir o passo $target em ${goal.id}"
            )
        }

        // Ir para backTarget: ADVANCED/WENT_BACK/ON_TRACK conforme a relação com target.
        run {
            val decision = NavigationEngine.evaluate(textsForStep(flow, backTarget))
            val expected = when {
                backTarget > target -> Movement.ADVANCED
                backTarget < target -> Movement.WENT_BACK
                else -> Movement.ON_TRACK
            }
            assertEquals(
                expected, decision.movement,
                "transição $target -> $backTarget em ${goal.id} deveria ser $expected"
            )
        }
    }

    // Feature: conecta-cidadao-mvp, Property 3: Fallback implica tela fora do passo esperado
    // Quando evaluate retorna needsAi=true para um objetivo modelado, a tela atual
    // NÃO corresponde a nenhum FlowStep do fluxo (nenhum passo casou). (Valida 6.1)
    @Property(tries = 300)
    fun fallbackImpliesOffFlowScreen(
        @ForAll("modeledGoals") goal: InssGoal,
        @ForAll("screenTexts") texts: List<String>
    ) {
        NavigationEngine.reset()
        NavigationEngine.setGoal(goal)

        val decision = NavigationEngine.evaluate(texts)
        if (decision.needsAi) {
            val flow = InssNavigationGraph.flowFor(goal)
            val anyStepMatches = flow.any { step ->
                InssNavigationGraph.nodeById(step.screenId)?.matches(texts) == true
            }
            assertFalse(
                anyStepMatches,
                "needsAi=true mas algum passo do fluxo ${goal.id} casou com a tela"
            )
        }
    }

    // Feature: conecta-cidadao-mvp, Property 4: Instrução do grafo dispensa a IA
    // Quando a tela corresponde ao passo esperado, a NavDecision tem needsAi=false
    // e instruction != null. (Valida 4.3, 11.1)
    @Property(tries = 200)
    fun graphInstructionSkipsAi(
        @ForAll("modeledGoals") goal: InssGoal,
        @ForAll @IntRange(min = 0, max = 6) stepRaw: Int
    ) {
        NavigationEngine.reset()
        NavigationEngine.setGoal(goal)

        val flow = InssNavigationGraph.flowFor(goal)
        val step = stepRaw.coerceAtMost(flow.lastIndex)

        val decision = NavigationEngine.evaluate(textsForStep(flow, step))
        // Confirma que a tela realmente casa com um passo (pré-condição do cenário).
        assertTrue(
            flow.any { InssNavigationGraph.nodeById(it.screenId)?.matches(textsForStep(flow, step)) == true },
            "o texto gerado deveria casar com um passo do fluxo"
        )
        assertFalse(decision.needsAi, "tela casando com passo não deveria precisar da IA")
        assertNotNull(decision.instruction)
    }

    // Feature: conecta-cidadao-mvp, Property 6: Aprendizado de tela é idempotente por assinatura
    // Avaliar a MESMA tela várias vezes não aumenta a contagem de telas aprendidas
    // além de 1 para aquela assinatura (observado via learnedGraphSize). (Valida 5.1)
    @Property(tries = 200)
    fun screenLearningIsIdempotentPerSignature(
        @ForAll("screenTexts") texts: List<String>,
        @ForAll @IntRange(min = 1, max = 8) repetitions: Int
    ) {
        NavigationEngine.reset()
        NavigationEngine.setGoal(InssGoal.GENERICO)

        repeat(repetitions) {
            NavigationEngine.evaluate(texts)
        }

        val learnedScreens = NavigationEngine.learnedGraphSize().first
        // A mesma tela gera a mesma assinatura: no máximo 1 nó aprendido
        // (0 quando a assinatura fica em branco por não haver texto âncora válido).
        assertTrue(
            learnedScreens <= 1,
            "mesma tela avaliada $repetitions vezes gerou $learnedScreens nós aprendidos"
        )
    }

    // Feature: conecta-cidadao-mvp, Property 9: Contexto da IA inclui a contagem de transições
    // Quando há transições aprendidas (>0), contextForAi menciona a contagem exata.
    // Alinhado ao texto real "TRANSIÇÕES JÁ APRENDIDAS: N". (Valida 5.3, 6.3)
    @Property(tries = 200)
    fun contextForAiReflectsTransitionCount(
        @ForAll("modeledGoals") goal: InssGoal,
        @ForAll @IntRange(min = 2, max = 6) walkTo: Int
    ) {
        NavigationEngine.reset()
        NavigationEngine.setGoal(goal)

        val flow = InssNavigationGraph.flowFor(goal)
        val target = walkTo.coerceAtMost(flow.lastIndex)

        // Caminha por passos distintos para gerar transições (assinaturas distintas).
        for (i in 0..target) {
            NavigationEngine.evaluate(textsForStep(flow, i))
        }

        val learnedTransitions = NavigationEngine.learnedGraphSize().second
        val context = NavigationEngine.contextForAi(textsForStep(flow, target))

        assertTrue(context.contains("OBJETIVO DO CIDADÃO:"), "contexto deveria citar o objetivo")
        if (learnedTransitions > 0) {
            assertTrue(
                context.contains("TRANSIÇÕES JÁ APRENDIDAS: $learnedTransitions"),
                "contexto deveria conter a contagem de transições ($learnedTransitions):\n$context"
            )
        } else {
            assertFalse(
                context.contains("TRANSIÇÕES JÁ APRENDIDAS:"),
                "sem transições, o contexto não deveria mencionar a contagem"
            )
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * Produz textos de tela que casam, de forma UNÍVOCA, com o nó do passo [index]
     * do fluxo. Usamos FRASES LITERAIS do mapa real (v3) que contêm as âncoras
     * EXCLUSIVAS de cada nó; como cada frase só existe em uma tela, apenas um
     * passo do fluxo casa e o motor cai exatamente neste passo.
     */
    private fun textsForStep(flow: List<FlowStep>, index: Int): List<String> {
        // Frases REAIS do mapa v3, escolhidas para casar UNÍVOCAMENTE com um
        // único nó do fluxo (cada frase longa é exclusiva de uma tela), de modo
        // que o passo casado em evaluate caia exatamente neste passo.
        val nodeId = flow[index].screenId
        return when (nodeId) {
            // Espinha dorsal: âncoras UNÍVOCAS por passo (nenhuma é substring das
            // âncoras de outro nó), de modo que o passo casado em evaluate caia
            // exatamente neste passo.
            InssNavigationGraph.DASHBOARD.id -> listOf("Serviços para você")
            InssNavigationGraph.MAIS_SERVICOS.id -> listOf("Todos os Serviços")
            // 2ª captura: a tela de busca casa por "Buscar Serviço" (NÃO mais por
            // "Pesquisar"/"Pesquisas recentes"). BUSCA_SERVICO deixou de ser passo
            // obrigatório dos fluxos, mas segue nó-semente reconhecível.
            InssNavigationGraph.BUSCA_SERVICO.id -> listOf("Buscar Serviço")
            // Telas de resultado por serviço (3ª captura: âncoras REAIS e
            // UNÍVOCAS — cada frase casa apenas com um nó do grafo):
            // Extrato: grupo "Extratos" → resultado "Escolha um período...".
            InssNavigationGraph.EXTRATO_GRUPO.id ->
                listOf("Para quem deseja extratos de contribuições, pagamentos ou demais informações de benefício.")
            InssNavigationGraph.EXTRATO_PAGAMENTO_RESULTADO.id ->
                listOf("Escolha um período para buscar os pagamentos.")
            // Perícia: grupo → serviço → dados (paramos em 'Avançar'). Âncoras
            // EXCLUSIVAS por tela (texto literal do mapa v3): na tela do serviço
            // SÓ PERICIA_SERVICO casa; na tela do grupo SÓ PERICIA_GRUPO casa.
            InssNavigationGraph.PERICIA_GRUPO.id ->
                listOf("Para segurados do INSS incapacitados para o trabalho ou atividade habitual.")
            InssNavigationGraph.PERICIA_SERVICO.id ->
                listOf(
                    "A perícia pode ser realizada de duas formas:",
                    "Durante o pedido, o próprio sistema informará se será necessário agendar uma perícia presencial."
                )
            InssNavigationGraph.PERICIA_DADOS.id ->
                listOf("Complete os dados para criar o pedido.", "Contato do Titular")
            // Calendário de Pagamento:
            InssNavigationGraph.CALENDARIO_RESULTADO.id ->
                listOf("É o serviço para consultar as datas de pagamento de um benefício durante o ano corrente.")
            InssNavigationGraph.PROVA_VIDA_RESULTADO.id -> listOf("Prova de Vida")
            InssNavigationGraph.APOSENTADORIA_RESULTADO.id -> listOf("Aposentadoria por Idade")
            InssNavigationGraph.MATERNIDADE_RESULTADO.id -> listOf("Salário-Maternidade Urbano")
            InssNavigationGraph.ATUALIZAR_DADOS_RESULTADO.id -> listOf("Confirmar atualização")
            // Nós de login (fora da espinha dorsal, mas mantidos por segurança):
            InssNavigationGraph.LOGIN_ENTRAR.id -> listOf("Entrar com gov.br")
            InssNavigationGraph.LOGIN_CPF.id -> listOf("CPF", "Avançar")
            else -> error("nó inesperado no fluxo: $nodeId")
        }
    }
}
