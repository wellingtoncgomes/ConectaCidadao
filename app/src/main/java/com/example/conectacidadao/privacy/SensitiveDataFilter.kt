package com.example.conectacidadao.privacy

/**
 * Heurística de descarte de dados pessoais sensíveis (LGPD — Requisito 9).
 *
 * A decisão "este nó da tela é sensível?" é isolada aqui como uma FUNÇÃO PURA
 * ([isSensitive]) que recebe apenas sinais primitivos extraídos de um
 * `AccessibilityNodeInfo`. Assim ela pode ser testada sem instanciar classes do
 * Android (ver tarefa 6.2), e o `StepGuideService` apenas a consulta ao percorrer
 * a árvore de acessibilidade.
 *
 * Quando um nó é considerado sensível, o `StepGuideService` NÃO adiciona o texto
 * desse nó à lista de textos da tela — logo ele não entra em `screenTexts`, não
 * é registrado no histórico (`GlobalState`) e não é enviado no prompt da IA.
 * (Requisitos 9.1, 9.2, 9.4)
 */
object SensitiveDataFilter {

    /**
     * Termos que, aparecendo em `resourceId`, `contentDescription` ou `hint`,
     * indicam campos de senha, CPF, dados bancários ou autenticação.
     * Comparação feita sempre em minúsculas e sem acentos.
     */
    private val SENSITIVE_TERMS = listOf(
        "senha", "password", "pwd", "pass",
        "cpf",
        "cartao", "cartão",
        "conta",
        "agencia", "agência",
        "banco", "bank",
        "pin",
        "codigo", "código",
        "token",
        "cvv", "cvc",
        "login", "autenticacao", "autenticação"
    )

    /**
     * Decide se o conteúdo de um nó deve ser descartado por ser sensível.
     *
     * @param className        nome da classe da view (ex.: "android.widget.EditText").
     * @param isPassword       `node.isPassword` — campo marcado como senha pelo sistema.
     * @param resourceId       `node.viewIdResourceName`.
     * @param contentDescription descrição de conteúdo do nó.
     * @param hint             texto de dica do campo (hint), quando disponível.
     * @param isEditable       `node.isEditable` — campo de entrada de texto.
     * @param isOnLoginScreen  se a tela atual foi classificada como tela de login.
     * @return `true` se o conteúdo deve ser descartado (não lido, não armazenado,
     *         não transmitido); `false` caso contrário.
     */
    fun isSensitive(
        className: String?,
        isPassword: Boolean,
        resourceId: String?,
        contentDescription: String?,
        hint: String?,
        isEditable: Boolean,
        isOnLoginScreen: Boolean
    ): Boolean {
        // Sinal mais forte: o próprio sistema marcou o campo como senha.
        if (isPassword) return true

        val isEditText = className?.contains("EditText", ignoreCase = true) == true
        val isInputField = isEditText || isEditable

        // Campo editável em tela de login é tratado conservadoramente como sensível
        // (CPF/senha de autenticação). Em caso de dúvida, descartamos.
        if (isInputField && isOnLoginScreen) return true

        // Termos sensíveis em identificadores/descrições/hints.
        if (matchesSensitiveTerm(resourceId) ||
            matchesSensitiveTerm(contentDescription) ||
            matchesSensitiveTerm(hint)
        ) {
            return true
        }

        return false
    }

    private fun matchesSensitiveTerm(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        val normalized = value.lowercase()
        return SENSITIVE_TERMS.any { normalized.contains(it) }
    }
}
