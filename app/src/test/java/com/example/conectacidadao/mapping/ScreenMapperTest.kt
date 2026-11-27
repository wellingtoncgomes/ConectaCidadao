package com.example.conectacidadao.mapping

import com.google.gson.Gson
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.AlphaChars
import net.jqwik.api.constraints.NotBlank
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Testes unitários JVM-puros do [ScreenMapper] (tarefa 15.4).
 *
 * Cobre a lógica SEM dependência de Android/Context:
 *  - dedupe por assinatura (merge de textos/clickables + OR de hasSensitiveField);
 *  - contagem de transições e regras de descarte (from == null / from == to);
 *  - serialização JSON via Gson diretamente sobre [ScreenMapper.currentMap].
 *
 * Os métodos [ScreenMapper.exportToFile] / [ScreenMapper.mapFilePath] dependem de
 * `Context` e NÃO são exercidos aqui. As chamadas internas a `android.util.Log.d`
 * funcionam no teste JVM porque o módulo usa
 * `testOptions.unitTests.isReturnDefaultValues = true`, fazendo o `Log` retornar
 * valores padrão em vez de lançar "not mocked".
 *
 * Validates: Requirements 16.3, 18.3
 */
class ScreenMapperTest {

    @BeforeEach
    fun setUp() {
        // Isola o estado do object singleton entre os testes.
        ScreenMapper.reset()
    }

    // ---------------------------------------------------------------------
    // 1. Dedupe por assinatura
    // ---------------------------------------------------------------------

    @Test
    fun `recordScreen com mesma signature faz dedupe e mescla conteudo`() {
        val pkg = "br.gov.inss.meuinss"
        val sig = "sig-home"

        ScreenMapper.recordScreen(
            packageName = pkg,
            signature = sig,
            texts = listOf("Início", "Benefícios", "Início"), // duplicata interna
            clickables = listOf(
                ClickableElement("Extrato", "pkg:id/extrato", "android.widget.Button"),
                ClickableElement("Extrato", "pkg:id/extrato", "android.widget.Button") // duplicata interna
            ),
            hasSensitiveField = false
        )

        ScreenMapper.recordScreen(
            packageName = "pacote-ignorado", // deve preservar o packageName original
            signature = sig,
            texts = listOf("Benefícios", "Simular"), // "Benefícios" já existe
            clickables = listOf(
                ClickableElement("Extrato", "pkg:id/extrato", "android.widget.Button"), // já existe
                ClickableElement("Simular", "pkg:id/simular", "android.widget.Button")   // novo
            ),
            hasSensitiveField = true
        )

        val map = ScreenMapper.currentMap()

        // Dedupe por assinatura: uma única tela.
        assertEquals(1, map.screens.size)

        val record = map.screens.getValue(sig)

        // packageName do primeiro registro é preservado no merge.
        assertEquals(pkg, record.packageName)

        // Textos: união sem duplicatas, preservando ordem de primeira ocorrência.
        assertEquals(listOf("Início", "Benefícios", "Simular"), record.texts)

        // Clickables: união sem duplicatas (igualdade por data class).
        assertEquals(
            listOf(
                ClickableElement("Extrato", "pkg:id/extrato", "android.widget.Button"),
                ClickableElement("Simular", "pkg:id/simular", "android.widget.Button")
            ),
            record.clickables
        )

        // hasSensitiveField acumula por OR lógico (false || true == true).
        assertTrue(record.hasSensitiveField)
    }

    // ---------------------------------------------------------------------
    // 2. Telas distintas
    // ---------------------------------------------------------------------

    @Test
    fun `recordScreen com signatures diferentes cria telas distintas`() {
        ScreenMapper.recordScreen("pkg", "sig-A", listOf("A"), emptyList(), false)
        ScreenMapper.recordScreen("pkg", "sig-B", listOf("B"), emptyList(), false)

        val map = ScreenMapper.currentMap()

        assertEquals(2, map.screens.size)
        assertTrue(map.screens.containsKey("sig-A"))
        assertTrue(map.screens.containsKey("sig-B"))
    }

    // ---------------------------------------------------------------------
    // 3. Contagem de transições + regras de descarte
    // ---------------------------------------------------------------------

    @Test
    fun `recordTransition repetida incrementa count ao inves de duplicar`() {
        ScreenMapper.recordTransition("A", "B")
        ScreenMapper.recordTransition("A", "B")

        val transitions = ScreenMapper.currentMap().transitions

        assertEquals(1, transitions.size)
        val t = transitions.single()
        assertEquals("A", t.fromSignature)
        assertEquals("B", t.toSignature)
        assertEquals(2, t.count)
    }

    @Test
    fun `recordTransition ignora origem nula e autotransicao`() {
        ScreenMapper.recordTransition(null, "B")  // origem nula: ignorada
        ScreenMapper.recordTransition("C", "C")    // from == to: ignorada

        assertTrue(ScreenMapper.currentMap().transitions.isEmpty())
    }

    @Test
    fun `recordTransition preserva tappedElement conhecido quando novo vem nulo`() {
        ScreenMapper.recordTransition("A", "B", tappedElement = "Extrato")
        ScreenMapper.recordTransition("A", "B", tappedElement = null)

        val t = ScreenMapper.currentMap().transitions.single()
        assertEquals(2, t.count)
        assertEquals("Extrato", t.tappedElement)
    }

    // ---------------------------------------------------------------------
    // 4. Transições distintas
    // ---------------------------------------------------------------------

    @Test
    fun `transicoes distintas sao registradas separadamente com count 1`() {
        ScreenMapper.recordTransition("A", "B")
        ScreenMapper.recordTransition("B", "C")

        val transitions = ScreenMapper.currentMap().transitions

        assertEquals(2, transitions.size)
        assertTrue(transitions.all { it.count == 1 })

        val ab = transitions.single { it.fromSignature == "A" && it.toSignature == "B" }
        val bc = transitions.single { it.fromSignature == "B" && it.toSignature == "C" }
        assertEquals(1, ab.count)
        assertEquals(1, bc.count)
    }

    // ---------------------------------------------------------------------
    // 5. Serialização JSON (Gson, round-trip)
    // ---------------------------------------------------------------------

    @Test
    fun `currentMap serializa para JSON e faz round-trip equivalente`() {
        ScreenMapper.recordScreen(
            packageName = "br.gov.inss.meuinss",
            signature = "sig-home",
            texts = listOf("Início", "Benefícios"),
            clickables = listOf(
                ClickableElement("Extrato", "pkg:id/extrato", "android.widget.Button")
            ),
            hasSensitiveField = true
        )
        ScreenMapper.recordScreen(
            packageName = "br.gov.inss.meuinss",
            signature = "sig-extrato",
            texts = listOf("Extrato de pagamentos"),
            clickables = emptyList(),
            hasSensitiveField = false
        )
        ScreenMapper.recordTransition("sig-home", "sig-extrato", tappedElement = "Extrato")

        val gson = Gson()
        val original = ScreenMapper.currentMap()

        val json = gson.toJson(original)
        assertFalse(json.isBlank(), "JSON serializado não deve ser vazio")

        val restored = gson.fromJson(json, NavigationMap::class.java)
        assertNotNull(restored)

        // Telas equivalentes após round-trip.
        assertEquals(original.screens.size, restored.screens.size)
        assertEquals(original.screens, restored.screens)

        // Transições equivalentes após round-trip.
        assertEquals(original.transitions.size, restored.transitions.size)
        assertEquals(original.transitions, restored.transitions)

        // capturedAt (primitivo long) preservado.
        assertEquals(original.capturedAt, restored.capturedAt)
    }

    // ---------------------------------------------------------------------
    // Propriedade (jqwik): dedupe é idempotente
    // ---------------------------------------------------------------------

    /**
     * Registrar a MESMA tela N vezes é equivalente a registrá-la uma vez:
     * continua existindo exatamente uma entrada e o conteúdo permanece igual
     * ao primeiro registro (textos/clickables sem duplicação).
     *
     * Validates: Requirements 16.3
     */
    @Property(tries = 50)
    fun dedupeIdempotente(
        @ForAll @NotBlank @AlphaChars signature: String,
        @ForAll @AlphaChars text: String,
        @ForAll repeticoes: Int
    ) {
        ScreenMapper.reset()
        val n = (Math.floorMod(repeticoes, 5)) + 1 // 1..5 repetições
        repeat(n) {
            ScreenMapper.recordScreen(
                packageName = "pkg",
                signature = signature,
                texts = listOf(text),
                clickables = emptyList(),
                hasSensitiveField = false
            )
        }

        val map = ScreenMapper.currentMap()
        assertEquals(1, map.screens.size)
        assertEquals(listOf(text), map.screens.getValue(signature).texts)
    }
}
