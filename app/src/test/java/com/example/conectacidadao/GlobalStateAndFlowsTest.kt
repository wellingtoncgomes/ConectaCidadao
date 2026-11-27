package com.example.conectacidadao

import com.example.conectacidadao.navigation.InssGoal
import com.example.conectacidadao.navigation.InssNavigationGraph
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.lifecycle.BeforeProperty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Testes de [GlobalState] (propriedade do limite de histórico) e de exemplo para
 * os fluxos/mapeamentos de [InssNavigationGraph] e [InssGoal].
 *
 * [GlobalState] e [NavigationEngine] são `object` com estado mutável; cada
 * teste/propriedade chama [GlobalState.resetProgress] antes de executar para
 * isolar o estado compartilhado.
 */
class GlobalStateAndFlowsTest {

    @BeforeProperty
    @BeforeEach
    fun isolate() {
        GlobalState.resetProgress()
    }

    // ------------------------------------------------------------------
    // Property 8
    // ------------------------------------------------------------------

    // Feature: conecta-cidadao-mvp, Property 8: Histórico de navegação limitado a 15
    // Após N > 15 chamadas a addNavigationStep com entradas distintas, o
    // navigationHistory nunca excede 15 e preserva as entradas mais recentes.
    // (Valida 5.4)
    @Property(tries = 200)
    fun navigationHistoryIsCappedAt15(
        @ForAll @IntRange(min = 16, max = 60) n: Int
    ) {
        GlobalState.resetProgress()

        // Gera N entradas DISTINTAS (pacote + textos variam por índice), garantindo
        // que cada chamada realmente adiciona uma entrada (o dedup só pula entradas
        // consecutivas idênticas).
        for (i in 0 until n) {
            val pkg = "app.pkg.$i"
            val texts = listOf("tela-$i", "conteudo-${i % 7}")
            GlobalState.addNavigationStep(pkg, texts)
        }

        val history = GlobalState.navigationHistory
        assertTrue(history.size <= 15, "histórico com ${history.size} entradas (esperado <= 15)")
        assertEquals(15, history.size, "com N=$n distintas o histórico deveria estar cheio em 15")

        // Preserva as mais recentes: a última entrada corresponde à última chamada.
        assertEquals("app.pkg.${n - 1}", history.last().packageName)
        assertEquals(listOf("tela-${n - 1}", "conteudo-${(n - 1) % 7}"), history.last().screenTexts)

        // A primeira entrada retida é a (n-15)-ésima (as mais antigas foram descartadas).
        assertEquals("app.pkg.${n - 15}", history.first().packageName)
    }

    // ------------------------------------------------------------------
    // Exemplos JUnit 5 — InssGoal.fromId
    // ------------------------------------------------------------------

    // Valida 3.6
    @Test
    fun fromIdMapsKnownIds() {
        assertEquals(InssGoal.EXTRATO_PAGAMENTO, InssGoal.fromId("extrato"))
        assertEquals(InssGoal.AGENDAR_PERICIA, InssGoal.fromId("pericia"))
        assertEquals(InssGoal.APOSENTADORIA, InssGoal.fromId("aposentadoria"))
        assertEquals(InssGoal.PROVA_VIDA, InssGoal.fromId("prova_vida"))
        assertEquals(InssGoal.ATUALIZAR_DADOS, InssGoal.fromId("atualizar_dados"))
        assertEquals(InssGoal.MATERNIDADE, InssGoal.fromId("maternidade"))
        assertEquals(InssGoal.CALENDARIO_PAGAMENTO, InssGoal.fromId("calendario"))
        assertEquals(InssGoal.GENERICO, InssGoal.fromId("inss_geral"))
    }

    // Valida 3.6
    @Test
    fun fromIdFallsBackToGenericoForUnknownOrNull() {
        assertEquals(InssGoal.GENERICO, InssGoal.fromId(null))
        assertEquals(InssGoal.GENERICO, InssGoal.fromId(""))
        assertEquals(InssGoal.GENERICO, InssGoal.fromId("id-desconhecido"))
        assertEquals(InssGoal.GENERICO, InssGoal.fromId("EXTRATO")) // case-sensitive
    }

    // ------------------------------------------------------------------
    // Exemplos JUnit 5 — fluxos modelados
    // ------------------------------------------------------------------

    // Valida 4.5, 4.6, 5.4
    // Espinha dorsal de descoberta (2ª captura): Dashboard → Mais Serviços
    // (toque no item da lista OU 🔎) → tela de resultado do serviço. A busca
    // deixou de ser um passo OBRIGATÓRIO; BUSCA_SERVICO continua um nó
    // reconhecível, mas fora da sequência. A asserção verifica a ORDEM dos
    // screenIds (robusta a mudanças no texto exato das instruções).
    @Test
    fun extratoFlowHasExpectedOrder() {
        val flow = InssNavigationGraph.flowFor(InssGoal.EXTRATO_PAGAMENTO)
        assertTrue(flow.isNotEmpty(), "fluxo de extrato não deveria ser vazio")

        // 3ª captura: Dashboard → Mais Serviços → grupo "Extratos" →
        // "Extrato de Pagamento de Benefício" (escolha de período).
        val expectedScreenIds = listOf(
            InssNavigationGraph.DASHBOARD.id,
            InssNavigationGraph.MAIS_SERVICOS.id,
            InssNavigationGraph.EXTRATO_GRUPO.id,
            InssNavigationGraph.EXTRATO_PAGAMENTO_RESULTADO.id
        )
        assertEquals(expectedScreenIds, flow.map { it.screenId })
        // Toda instrução é não vazia (orientação acolhedora por passo).
        assertTrue(flow.all { it.instruction.isNotBlank() })
        // O primeiro passo instrui "Mais Serviços".
        assertTrue(
            flow.first().instruction.contains("Mais Serviços"),
            "o primeiro passo deveria orientar 'Mais Serviços'"
        )
        // O passo de "Mais Serviços" cita o ITEM REAL da lista (caminho principal).
        assertTrue(
            flow[1].instruction.contains(InssGoal.EXTRATO_PAGAMENTO.listItemLabel),
            "o passo de Mais Serviços deveria citar o item da lista do extrato"
        )
        // ...e a alternativa da busca com o termo certo (🔎).
        assertTrue(
            flow.any { it.instruction.contains(InssGoal.EXTRATO_PAGAMENTO.searchTerm) },
            "o fluxo deveria oferecer a busca com o termo do extrato"
        )
        // No grupo, a instrução aponta o item específico do extrato de pagamento.
        assertTrue(
            flow[2].instruction.contains("Extrato de Pagamento de Benefício"),
            "o passo do grupo deveria apontar 'Extrato de Pagamento de Benefício'"
        )
        // Na tela de resultado, a instrução orienta escolher o período e buscar.
        assertTrue(
            flow.last().instruction.contains("período") &&
                flow.last().instruction.contains("Buscar"),
            "o passo final deveria orientar escolher o período e tocar em 'Buscar'"
        )
    }

    // Valida 4.5, 4.6, 5.4
    @Test
    fun periciaFlowHasExpectedOrder() {
        val flow = InssNavigationGraph.flowFor(InssGoal.AGENDAR_PERICIA)
        assertTrue(flow.isNotEmpty(), "fluxo de perícia não deveria ser vazio")

        // 3ª captura — fluxo PRECISO de Benefício por Incapacidade:
        // Dashboard → Mais Serviços → grupo "Benefícios por Incapacidade" →
        // serviço "Benefício por Incapacidade" → dados do pedido. Paramos na
        // tela de dados (Avançar); NÃO há passo de Confirmar/Enviar.
        val expectedScreenIds = listOf(
            InssNavigationGraph.DASHBOARD.id,
            InssNavigationGraph.MAIS_SERVICOS.id,
            InssNavigationGraph.PERICIA_GRUPO.id,
            InssNavigationGraph.PERICIA_SERVICO.id,
            InssNavigationGraph.PERICIA_DADOS.id
        )
        assertEquals(expectedScreenIds, flow.map { it.screenId })
        assertTrue(flow.all { it.instruction.isNotBlank() })
        assertTrue(
            flow.first().instruction.contains("Mais Serviços"),
            "o primeiro passo deveria orientar 'Mais Serviços'"
        )
        assertTrue(
            flow[1].instruction.contains(InssGoal.AGENDAR_PERICIA.listItemLabel),
            "o passo de Mais Serviços deveria citar o item da lista da perícia"
        )
        assertTrue(
            flow.any { it.instruction.contains(InssGoal.AGENDAR_PERICIA.searchTerm) },
            "o fluxo deveria oferecer a busca com o termo da perícia"
        )
        // O passo do GRUPO orienta tocar no serviço singular 'Benefício por Incapacidade'.
        assertTrue(
            flow[2].instruction.contains("Benefício por Incapacidade"),
            "o passo do grupo deveria orientar 'Benefício por Incapacidade'"
        )
        // O último passo instrui apenas conferir os dados e 'Avançar' — nunca
        // concluir/enviar o pedido real.
        val lastInstruction = flow.last().instruction
        assertTrue(
            lastInstruction.contains("Avançar"),
            "o passo final deveria orientar 'Avançar'"
        )
        assertFalse(
            lastInstruction.contains("Confirmar") ||
                lastInstruction.contains("Enviar") ||
                lastInstruction.contains("Concluir"),
            "o fluxo de perícia NÃO deve instruir a concluir/enviar o pedido real"
        )
    }

    // Valida 4.5, 4.6
    // CALENDARIO_PAGAMENTO é um novo objetivo modelado (3ª captura).
    @Test
    fun calendarioFlowHasExpectedOrder() {
        val flow = InssNavigationGraph.flowFor(InssGoal.CALENDARIO_PAGAMENTO)
        assertTrue(flow.isNotEmpty(), "calendário deveria ter fluxo modelado")

        val expectedScreenIds = listOf(
            InssNavigationGraph.DASHBOARD.id,
            InssNavigationGraph.MAIS_SERVICOS.id,
            InssNavigationGraph.CALENDARIO_RESULTADO.id
        )
        assertEquals(expectedScreenIds, flow.map { it.screenId })
        assertTrue(flow.all { it.instruction.isNotBlank() })
        assertTrue(
            flow[1].instruction.contains(InssGoal.CALENDARIO_PAGAMENTO.listItemLabel),
            "o passo de Mais Serviços deveria citar 'Calendário de Pagamento' na lista"
        )
        assertTrue(
            flow.last().instruction.contains("Baixar Documento"),
            "o passo final deveria orientar 'Baixar Documento'"
        )
    }

    // Valida 4.5, 4.6
    // Prova de Vida passou a ter fluxo modelado (antes caía no fallback).
    @Test
    fun provaVidaFlowHasExpectedOrder() {
        val flow = InssNavigationGraph.flowFor(InssGoal.PROVA_VIDA)
        assertTrue(flow.isNotEmpty(), "prova de vida deveria ter fluxo modelado")

        val expectedScreenIds = listOf(
            InssNavigationGraph.DASHBOARD.id,
            InssNavigationGraph.MAIS_SERVICOS.id,
            InssNavigationGraph.PROVA_VIDA_RESULTADO.id
        )
        assertEquals(expectedScreenIds, flow.map { it.screenId })
        assertTrue(flow.all { it.instruction.isNotBlank() })
        assertTrue(
            flow[1].instruction.contains(InssGoal.PROVA_VIDA.listItemLabel),
            "o passo de Mais Serviços deveria citar 'Prova de Vida' na lista"
        )
        assertTrue(
            flow.any { it.instruction.contains(InssGoal.PROVA_VIDA.searchTerm) },
            "o fluxo deveria oferecer a busca com o termo 'prova de vida'"
        )
    }

    // Valida 4.5, 4.6
    @Test
    fun hasModeledFlowOnlyForModeledGoals() {
        // Conjunto de objetivos MODELADOS após o refinamento 15.5.
        val modeled = listOf(
            InssGoal.EXTRATO_PAGAMENTO,
            InssGoal.AGENDAR_PERICIA,
            InssGoal.PROVA_VIDA,
            InssGoal.APOSENTADORIA,
            InssGoal.MATERNIDADE,
            InssGoal.ATUALIZAR_DADOS,
            InssGoal.CALENDARIO_PAGAMENTO
        )
        modeled.forEach { goal ->
            assertTrue(
                InssNavigationGraph.hasModeledFlow(goal),
                "${goal.id} deveria ter fluxo modelado"
            )
            assertTrue(
                InssNavigationGraph.flowFor(goal).isNotEmpty(),
                "${goal.id} deveria ter passos"
            )
        }

        // GENERICO permanece SEM fluxo modelado (fallback da IA).
        assertFalse(InssNavigationGraph.hasModeledFlow(InssGoal.GENERICO))
        assertTrue(InssNavigationGraph.flowFor(InssGoal.GENERICO).isEmpty())
    }
}
