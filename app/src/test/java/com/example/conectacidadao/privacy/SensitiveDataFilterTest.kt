package com.example.conectacidadao.privacy

import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.Label
import net.jqwik.api.Property
import net.jqwik.api.constraints.AlphaChars

/**
 * Testes unitários da heurística pura [SensitiveDataFilter.isSensitive] (tarefa 6.2).
 *
 * Framework: jqwik (JUnit 5 Platform). A plataforma JUnit 5 já está habilitada via
 * `useJUnitPlatform()` (tarefa 9.1) e `net.jqwik:jqwik` é o único motor/API de teste
 * JVM no classpath. Por isso usamos a API do jqwik (`@Example` para casos de exemplo e
 * `@Property` para a propriedade), em vez de `org.junit.jupiter.api.*`, que NÃO está
 * no classpath (jqwik traz seu próprio motor e não a API do Jupiter nem o AssertJ).
 * As asserções usam helpers locais mínimos que lançam [AssertionError].
 *
 * _Validates: Requirements 9.2_
 */
class SensitiveDataFilterTest {

    // --- Asserções mínimas (sem dependência além do jqwik no classpath) ---------------------

    private fun assertTrue(actual: Boolean, message: String) {
        if (!actual) throw AssertionError("Esperado true: $message")
    }

    private fun assertFalse(actual: Boolean, message: String) {
        if (actual) throw AssertionError("Esperado false: $message")
    }

    /** Helper que aplica valores "neutros" por padrão, deixando o teste focar no sinal relevante. */
    private fun sensitive(
        className: String? = null,
        isPassword: Boolean = false,
        resourceId: String? = null,
        contentDescription: String? = null,
        hint: String? = null,
        isEditable: Boolean = false,
        isOnLoginScreen: Boolean = false
    ): Boolean = SensitiveDataFilter.isSensitive(
        className = className,
        isPassword = isPassword,
        resourceId = resourceId,
        contentDescription = contentDescription,
        hint = hint,
        isEditable = isEditable,
        isOnLoginScreen = isOnLoginScreen
    )

    // --- Casos exigidos pela tarefa 6.2 -----------------------------------------------------

    @Example
    @Label("Campo marcado como senha pelo sistema é sensível")
    fun passwordFieldIsSensitive() {
        assertTrue(
            sensitive(className = "android.widget.EditText", isPassword = true),
            "campo de senha (isPassword=true)"
        )
    }

    @Example
    @Label("EditText editável em tela de login é sensível (CPF/senha de autenticação)")
    fun editTextOnLoginScreenIsSensitive() {
        assertTrue(
            sensitive(
                className = "android.widget.EditText",
                isEditable = true,
                isOnLoginScreen = true
            ),
            "EditText editável em tela de login"
        )
    }

    @Example
    @Label("resourceId contendo 'cpf' é sensível")
    fun resourceIdWithCpfIsSensitive() {
        assertTrue(sensitive(resourceId = "com.inss.app:id/campo_cpf"), "resourceId com 'cpf'")
    }

    @Example
    @Label("hint contendo 'senha' é sensível")
    fun hintWithSenhaIsSensitive() {
        assertTrue(sensitive(hint = "Digite sua senha"), "hint com 'senha'")
    }

    @Example
    @Label("contentDescription com termo bancário ('agencia') é sensível")
    fun contentDescriptionWithBankTermIsSensitive() {
        assertTrue(sensitive(contentDescription = "Número da agencia"), "contentDescription com 'agencia'")
    }

    @Example
    @Label("Outros termos bancários (conta, cartao, banco) também são sensíveis")
    fun otherBankTermsAreSensitive() {
        assertTrue(sensitive(contentDescription = "Saldo da conta"), "termo 'conta'")
        assertTrue(sensitive(resourceId = "numero_do_cartao"), "termo 'cartao'")
        assertTrue(sensitive(hint = "Selecione o banco"), "termo 'banco'")
    }

    @Example
    @Label("Elemento comum (botão 'Novo Pedido') não é sensível")
    fun commonButtonIsNotSensitive() {
        assertFalse(
            sensitive(
                className = "android.widget.Button",
                isPassword = false,
                resourceId = "btn_novo_pedido",
                contentDescription = "Novo Pedido",
                isEditable = false,
                isOnLoginScreen = false
            ),
            "botão comum sem termos sensíveis"
        )
    }

    @Example
    @Label("EditText editável FORA de login e sem termos sensíveis não é sensível")
    fun editTextOutsideLoginWithoutTermsIsNotSensitive() {
        assertFalse(
            sensitive(
                className = "android.widget.EditText",
                isEditable = true,
                resourceId = "campo_observacao",
                hint = "Escreva um comentario",
                isOnLoginScreen = false
            ),
            "EditText editável fora de login sem termos sensíveis"
        )
    }

    @Example
    @Label("Entradas totalmente nulas/neutras não são sensíveis")
    fun emptyNeutralNodeIsNotSensitive() {
        assertFalse(sensitive(), "nó totalmente neutro")
    }

    // --- Propriedade (jqwik) ----------------------------------------------------------------

    /**
     * Feature: conecta-cidadao-mvp — isPassword=true sempre implica sensível,
     * independentemente dos demais sinais do nó (reflete a regra "sinal mais forte").
     */
    @Property(tries = 200)
    @Label("isPassword=true sempre torna o nó sensível")
    fun passwordAlwaysSensitive(
        @ForAll @AlphaChars className: String,
        @ForAll @AlphaChars resourceId: String,
        @ForAll isEditable: Boolean,
        @ForAll isOnLoginScreen: Boolean
    ) {
        assertTrue(
            sensitive(
                className = className,
                isPassword = true,
                resourceId = resourceId,
                isEditable = isEditable,
                isOnLoginScreen = isOnLoginScreen
            ),
            "isPassword=true deve ser sensível independentemente de className=$className, resourceId=$resourceId"
        )
    }
}
