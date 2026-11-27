package com.example.conectacidadao.navigation

import com.example.conectacidadao.navigation.LearnedGraphStore.PersistedGraph
import com.google.gson.Gson
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Testes do aprendizado local (tarefa 16.5).
 *
 * Cobre dois eixos:
 *
 *  (a) **Round-trip de serialização do Grafo_Aprendido (Req. 19.1).**
 *      A persistência real ([LearnedGraphStore.save]/[LearnedGraphStore.load])
 *      depende de um `android.content.Context` (grava em `context.filesDir`),
 *      o que exigiria Robolectric ou um teste instrumentado para exercitar o
 *      arquivo. Em teste de unidade JVM-puro, validamos o que de fato garante a
 *      persistência correta: que o FORMATO serializado — o
 *      [LearnedGraphStore.PersistedGraph] — faz round-trip via Gson (o mesmo
 *      serializador usado por [LearnedGraphStore]) sem perder nem distorcer os
 *      nós aprendidos e as contagens de transições. O save/load com `File`
 *      ficaria coberto por um teste Robolectric/instrumentado separado.
 *
 *  (b) **Limiar_De_Confianca (Req. 20.2).** Comportamento observável do
 *      [NavigationEngine]: uma Transicao_Aprendida só orienta o próximo passo
 *      quando sua contagem atinge [NavigationEngine.LIMIAR_DE_CONFIANCA] (= 3).
 *      Abaixo do limiar o motor delega à IA (needsAi == true); no/ acima do
 *      limiar ele orienta pela transição aprendida (needsAi == false, com
 *      instrução não nula).
 *
 * [NavigationEngine] é um `object` (singleton de processo) com estado mutável;
 * cada teste chama [NavigationEngine.reset] em [BeforeEach] para isolar o estado.
 */
class LearnedGraphTest {

    @BeforeEach
    fun isolate() {
        NavigationEngine.reset()
    }

    // ------------------------------------------------------------------
    // (a) Round-trip de serialização — Req. 19.1
    // ------------------------------------------------------------------

    @Test
    fun persistedGraphRoundTripsThroughGson() {
        // Monta um Grafo_Aprendido representativo: duas telas (uma com nó-semente
        // casado, outra sem) e duas transições com contagens distintas.
        val screenA = LearnedScreen(
            signature = "campo-a|tela-origem",
            sampleTexts = listOf("Tela origem", "Campo A"),
            matchedNodeId = InssNavigationGraph.DASHBOARD.id
        )
        val screenB = LearnedScreen(
            signature = "campo-b|tela-destino",
            sampleTexts = listOf("Tela destino", "Campo B"),
            matchedNodeId = null
        )
        val transitions = mapOf(
            "campo-a|tela-origem->campo-b|tela-destino" to 3,
            "campo-b|tela-destino->campo-a|tela-origem" to 1
        )
        val original = PersistedGraph(
            screens = listOf(screenA, screenB),
            transitions = transitions,
            savedAt = 1_726_000_000_000L
        )

        // Gson é o mesmo serializador usado pelo LearnedGraphStore.
        val gson = Gson()
        val json = gson.toJson(original)
        val restored = gson.fromJson(json, PersistedGraph::class.java)

        assertNotNull(restored, "fromJson não deveria retornar null para um grafo válido")

        // Metadados e tamanhos preservados.
        assertEquals(original.savedAt, restored.savedAt, "savedAt deveria sobreviver ao round-trip")
        assertEquals(original.screens.size, restored.screens.size, "nº de telas deveria ser preservado")

        // Conteúdo das telas equivalente (data class => equals estrutural).
        assertEquals(original.screens, restored.screens, "as telas aprendidas deveriam voltar equivalentes")

        // Mapa de transições equivalente em conteúdo (chaves e contagens).
        assertEquals(
            original.transitions,
            restored.transitions,
            "o mapa de transições (chaves e contagens) deveria voltar equivalente"
        )
    }

    // ------------------------------------------------------------------
    // (b) Limiar_De_Confianca no NavigationEngine — Req. 20.2
    // ------------------------------------------------------------------

    @Test
    fun learnedTransitionBelowThresholdFallsBackToAi() {
        // Pré-condição do cenário: o limiar é 3 (documentado em produção).
        assertEquals(3, NavigationEngine.LIMIAR_DE_CONFIANCA)

        // Objetivo SEM fluxo modelado => evaluate cai no ramo flow.isEmpty(),
        // onde a decisão depende exclusivamente da Transicao_Aprendida confiável.
        val signatureA = NavigationEngine.signatureFor(textsA)
        val signatureB = NavigationEngine.signatureFor(textsB)
        val screenB = LearnedScreen(signatureB, textsB, matchedNodeId = null)

        // Contagem 2 < LIMIAR_DE_CONFIANCA(3): transição pouco observada.
        NavigationEngine.loadLearned(
            screens = listOf(screenB),
            transitions = mapOf("$signatureA->$signatureB" to 2)
        )
        NavigationEngine.setGoal(InssGoal.GENERICO)

        // Primeira (e única) chamada em A: lastSignature começa null, então
        // registerTransition(null, A) é no-op e NÃO infla a contagem de A->B.
        // confidentNextFrom(A) consulta "A->B" com a contagem injetada (2).
        val decision = NavigationEngine.evaluate(textsA)

        assertTrue(
            decision.needsAi,
            "transição abaixo do limiar não deveria orientar; esperado needsAi=true"
        )
    }

    @Test
    fun learnedTransitionAtThresholdGuidesWithoutAi() {
        assertEquals(3, NavigationEngine.LIMIAR_DE_CONFIANCA)

        val signatureA = NavigationEngine.signatureFor(textsA)
        val signatureB = NavigationEngine.signatureFor(textsB)
        val screenB = LearnedScreen(signatureB, textsB, matchedNodeId = null)

        // Contagem 3 == LIMIAR_DE_CONFIANCA(3): transição confiável.
        NavigationEngine.loadLearned(
            screens = listOf(screenB),
            transitions = mapOf("$signatureA->$signatureB" to 3)
        )
        NavigationEngine.setGoal(InssGoal.GENERICO)

        val decision = NavigationEngine.evaluate(textsA)

        assertFalse(
            decision.needsAi,
            "transição no limiar deveria orientar sem IA; esperado needsAi=false"
        )
        assertNotNull(
            decision.instruction,
            "ao orientar por transição aprendida, a instrução não deveria ser nula"
        )
    }

    private companion object {
        // Textos âncora de telas fictícias "origem" (A) e "destino" (B). Cada um
        // tem ao menos um texto de 2..40 chars, garantindo assinatura NÃO vazia
        // (signatureOf filtra por comprimento). Não casam com nenhum nó-semente,
        // mas isso é irrelevante para GENERICO, cujo fluxo é vazio.
        val textsA = listOf("tela-origem", "campo-a")
        val textsB = listOf("tela-destino", "campo-b")
    }
}
