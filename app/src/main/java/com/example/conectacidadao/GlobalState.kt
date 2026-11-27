package com.example.conectacidadao

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.conectacidadao.navigation.InssGoal
import com.example.conectacidadao.navigation.NavigationEngine

/**
 * Singleton para manter o estado global da aplicação e sincronizar
 * o Chatbot com o Serviço de Acessibilidade.
 *
 * O "cérebro" de navegação vive no NavigationEngine (grafo + memória).
 * Este GlobalState guarda o estado leve de UI e delega as decisões de fluxo
 * ao motor, garantindo que chat e acessibilidade falem a mesma língua.
 */
data class ScreenSnapshot(
    val packageName: String,
    val screenTexts: List<String>,
    val timestamp: Long = System.currentTimeMillis()
)

object GlobalState {
    // Objetivo principal detectado pela IA (id textual — ex: "extrato")
    var userIntent by mutableStateOf<String?>(null)

    // Descrição do que o usuário quer (ex: "Quero ver por que minha aposentadoria atrasou")
    var userRequestSummary by mutableStateOf<String?>(null)

    // Rastreia passos concluídos (compatibilidade com telas antigas)
    var completedSteps = mutableSetOf<String>()

    // Histórico de telas visitadas para compor a "árvore" de navegação
    var navigationHistory = mutableListOf<ScreenSnapshot>()

    /**
     * Define o objetivo do usuário e sincroniza o NavigationEngine.
     * Chamado pelo chat quando a IA (ou o fallback) identifica a intenção.
     */
    fun setGoal(intentId: String?, summary: String?) {
        val goal = InssGoal.fromId(intentId)
        userIntent = goal.id
        userRequestSummary = summary
        completedSteps.clear()
        NavigationEngine.setGoal(goal)
    }

    fun resetProgress() {
        userIntent = null
        userRequestSummary = null
        completedSteps.clear()
        navigationHistory.clear()
        NavigationEngine.reset()
    }

    fun addNavigationStep(packageName: String, texts: List<String> = emptyList()) {
        val snapshot = ScreenSnapshot(packageName, texts)
        val last = navigationHistory.lastOrNull()
        if (last?.packageName != packageName || last.screenTexts != texts) {
            navigationHistory.add(snapshot)
            if (navigationHistory.size > 15) navigationHistory.removeAt(0)
        }
    }

    fun getNavigationContextForAi(): String {
        if (navigationHistory.isEmpty()) return "Usuário acabou de abrir o app."

        return navigationHistory.takeLast(5).joinToString("\n") { step ->
            val friendlyName = when {
                step.packageName.contains("meuinss") -> "Meu INSS"
                step.packageName.contains("meugovbr") -> "Gov.br"
                else -> step.packageName.substringAfterLast(".")
            }
            val screenDesc = if (step.screenTexts.isEmpty()) "Tela inicial ou ícones"
            else step.screenTexts.take(3).joinToString(", ")

            "- No app $friendlyName, ele viu: $screenDesc"
        }
    }

    val GOV_APPS = listOf(
        "com.meuinss",
        "meuinss",
        "meugovbr",
        "br.gov.meugovbr",
        "br.gov.dataprev.meuinss",
        "br.gov.economia.meugovbr"
    )
}
