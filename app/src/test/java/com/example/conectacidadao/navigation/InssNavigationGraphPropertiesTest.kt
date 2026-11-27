package com.example.conectacidadao.navigation

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.api.lifecycle.BeforeProperty
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Testes de propriedade (jqwik) para o grafo de navegação ([InssNavigationGraph])
 * e para a estabilidade da assinatura de tela.
 *
 * `signatureOf` é PRIVADO em [NavigationEngine]. A Property 5 valida, portanto, o
 * COMPORTAMENTO OBSERVÁVEL equivalente: duas listas que são permutação/duplicação
 * uma da outra produzem a mesma assinatura e, logo, NÃO criam nós aprendidos
 * distintos (observado via [NavigationEngine.learnedGraphSize]). Nenhum membro
 * privado do código de produção é exposto.
 */
class InssNavigationGraphPropertiesTest {

    @BeforeProperty
    fun isolate() {
        NavigationEngine.reset()
    }

    // ------------------------------------------------------------------
    // Geradores
    // ------------------------------------------------------------------

    /** Âncoras curtas plausíveis (2..40 chars, portanto relevantes para a assinatura). */
    @Provide
    fun anchorTexts(): Arbitrary<List<String>> {
        val anchor = Arbitraries.oneOf(
            Arbitraries.of("CPF", "Novo Pedido", "Extrato", "Perícia", "Entrar", "Data", "Senha", "Buscar", "Meu INSS"),
            Arbitraries.strings().withChars('a', 'z', ' ').ofMinLength(2).ofMaxLength(20)
        )
        // Pelo menos um elemento para garantir uma assinatura não-vazia.
        return anchor.list().ofMinSize(1).ofMaxSize(8)
    }

    /** Pool de âncoras usado para montar ScreenNodes gerados. */
    @Provide
    fun anchorPool(): Arbitrary<String> =
        Arbitraries.of("alpha", "beta", "gamma", "delta", "epsilon", "zeta")

    // ------------------------------------------------------------------
    // Property 5
    // ------------------------------------------------------------------

    // Feature: conecta-cidadao-mvp, Property 5: Assinatura de tela estável sob reordenação e duplicação
    // signatureOf é privado; validamos o efeito observável: a mesma tela em
    // ordens/duplicações diferentes aprende UMA única tela (learnedGraphSize estável),
    // pois gera a mesma assinatura e não cria nó novo. reset() entre as duas montagens.
    // (Valida 5.1)
    @Property(tries = 200)
    fun signatureStableUnderReorderAndDuplication(
        @ForAll("anchorTexts") base: List<String>
    ) {
        // 1) Montagem com a lista base.
        NavigationEngine.reset()
        NavigationEngine.setGoal(InssGoal.GENERICO)
        NavigationEngine.evaluate(base)
        val baseScreens = NavigationEngine.learnedGraphSize().first

        // 2) Montagem com a MESMA tela reordenada (invertida) e com duplicatas.
        //    Determinístico (sem Random) para que falhas reproduzam no shrinking.
        val shuffledWithDupes = (base + base).reversed()
        NavigationEngine.reset()
        NavigationEngine.setGoal(InssGoal.GENERICO)
        NavigationEngine.evaluate(shuffledWithDupes)
        val variantScreens = NavigationEngine.learnedGraphSize().first

        // Mesma assinatura => mesma contagem de nós aprendidos (0 ou 1, mas igual).
        assertEquals(
            baseScreens, variantScreens,
            "reordenar/duplicar a mesma tela mudou a contagem de nós aprendidos"
        )

        // 3) Avaliar as duas variações na MESMA sessão não cria um segundo nó.
        NavigationEngine.reset()
        NavigationEngine.setGoal(InssGoal.GENERICO)
        NavigationEngine.evaluate(base)
        NavigationEngine.evaluate(shuffledWithDupes)
        val combined = NavigationEngine.learnedGraphSize().first
        assertTrue(
            combined <= 1,
            "variações da mesma tela criaram $combined nós (esperado <= 1)"
        )
    }

    // ------------------------------------------------------------------
    // Property 7
    // ------------------------------------------------------------------

    // Feature: conecta-cidadao-mvp, Property 7: ScreenNode.matches respeita AND/OR das âncoras
    // matches == true sse TODAS as anchorsAll estão presentes E (anchorsAny vazio OU
    // ao menos uma anchorsAny presente). Nós sem âncoras nunca casam. Gera nós a partir
    // de um pool e um conjunto de textos presentes. (Valida 4.1, 4.2)
    @Property(tries = 300)
    fun matchesRespectsAndOrSemantics(
        @ForAll allAnchors: List<@net.jqwik.api.constraints.StringLength(min = 3, max = 8) String>,
        @ForAll anyAnchors: List<@net.jqwik.api.constraints.StringLength(min = 3, max = 8) String>,
        @ForAll present: List<@net.jqwik.api.constraints.StringLength(min = 3, max = 8) String>
    ) {
        val node = ScreenNode(
            id = "gen",
            friendlyName = "gerado",
            anchorsAll = allAnchors,
            anchorsAny = anyAnchors
        )
        // Os textos da tela são exatamente os "present" (comparação por substring,
        // case-insensitive, como no código de produção).
        val screenTexts = present

        val haystack = screenTexts.joinToString(" | ") { it.lowercase() }
        val allOk = allAnchors.all { haystack.contains(it.lowercase()) }
        val anyOk = anyAnchors.isEmpty() || anyAnchors.any { haystack.contains(it.lowercase()) }
        val hasAnchors = allAnchors.isNotEmpty() || anyAnchors.isNotEmpty()
        val expected = hasAnchors && allOk && anyOk

        assertEquals(
            expected, node.matches(screenTexts),
            "matches divergiu: all=$allAnchors any=$anyAnchors present=$present"
        )

        // Nó sem nenhuma âncora nunca casa.
        if (!hasAnchors) {
            assertFalse(node.matches(screenTexts))
        }
    }

    // Feature: conecta-cidadao-mvp, Property 7 (matchScore): o score cresce (não diminui)
    // ao adicionar uma âncora do nó que ainda não estava presente na tela.
    @Property(tries = 200)
    fun matchScoreGrowsWithMorePresentAnchors(
        @ForAll("anchorPool") a1: String,
        @ForAll("anchorPool") a2: String,
        @ForAll("anchorPool") a3: String
    ) {
        val node = ScreenNode(
            id = "score",
            friendlyName = "score",
            anchorsAll = listOf(a1),
            anchorsAny = listOf(a2, a3)
        )

        val empty = emptyList<String>()
        val withA1 = listOf(a1)
        val allThree = listOf(a1, a2, a3)

        val scoreEmpty = node.matchScore(empty)
        val scoreA1 = node.matchScore(withA1)
        val scoreAll = node.matchScore(allThree)

        assertTrue(scoreEmpty == 0, "sem âncoras presentes o score deveria ser 0")
        assertTrue(scoreA1 >= scoreEmpty, "adicionar a1 não deveria reduzir o score")
        assertTrue(scoreAll >= scoreA1, "ter todas as âncoras não deveria reduzir o score")
    }

    // Feature: conecta-cidadao-mvp, Property 7 (nós reais): matches dos ScreenNodes-semente.
    // Verifica, para cada nó real do grafo, a equivalência com a semântica AND/OR.
    @Property(tries = 200)
    fun realSeedNodesRespectAndOr(
        @ForAll("anchorTexts") noise: List<String>
    ) {
        for (node in InssNavigationGraph.seedNodes) {
            // Caso positivo: fornece todas as anchorsAll + uma anchorsAny (quando houver) + ruído.
            val positive = buildList {
                addAll(node.anchorsAll)
                node.anchorsAny.firstOrNull()?.let { add(it) }
                addAll(noise)
            }
            // Só podemos afirmar o match quando a condição AND/OR é de fato satisfeita.
            val haystack = positive.joinToString(" | ") { it.lowercase() }
            val allOk = node.anchorsAll.all { haystack.contains(it.lowercase()) }
            val anyOk = node.anchorsAny.isEmpty() || node.anchorsAny.any { haystack.contains(it.lowercase()) }
            if (allOk && anyOk && (node.anchorsAll.isNotEmpty() || node.anchorsAny.isNotEmpty())) {
                assertTrue(node.matches(positive), "nó real ${node.id} deveria casar com suas âncoras")
            }

            // Caso negativo: tela sem nenhuma das âncoras do nó -> não casa.
            val negative = noise.filter { text ->
                node.anchorsAll.none { text.lowercase().contains(it.lowercase()) } &&
                    node.anchorsAny.none { text.lowercase().contains(it.lowercase()) }
            }
            val negHaystack = negative.joinToString(" | ") { it.lowercase() }
            val negAllPresent = node.anchorsAll.isNotEmpty() &&
                node.anchorsAll.all { negHaystack.contains(it.lowercase()) }
            val negAnyPresent = node.anchorsAny.any { negHaystack.contains(it.lowercase()) }
            if (!negAllPresent && !negAnyPresent) {
                // Com anchorsAll não vazio, basta faltar uma delas para não casar;
                // com apenas anchorsAny, nenhuma presente também não casa.
                if (node.anchorsAll.isNotEmpty() || node.anchorsAny.isNotEmpty()) {
                    assertFalse(
                        node.matches(negative),
                        "nó real ${node.id} não deveria casar sem suas âncoras"
                    )
                }
            }
        }
    }

    // Feature: conecta-cidadao-mvp, Property 7 (positivo/negativo determinístico):
    // nó com uma anchorsAll obrigatória casa quando ela está presente e não casa quando ausente.
    @Property(tries = 100)
    fun generatedNodeMatchesWhenRequiredAnchorPresent(
        @ForAll("anchorPool") all: String,
        @ForAll("anchorPool") any: String
    ) {
        val node = ScreenNode(id = "c", friendlyName = "c", anchorsAll = listOf(all), anchorsAny = listOf(any))

        // Tela com a âncora obrigatória presente (e uma anchorsAny): deve casar.
        assertTrue(node.matches(listOf(all, any)))
        // Tela sem a âncora obrigatória: não deve casar.
        assertFalse(node.matches(listOf("outro-texto-qualquer")))
    }
}
