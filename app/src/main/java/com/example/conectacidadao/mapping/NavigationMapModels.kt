package com.example.conectacidadao.mapping

/**
 * Modelo de dados do **Modo Exploração** (tarefa 15.1).
 *
 * Estas classes são serializáveis por Gson (que o projeto já usa em
 * `MainActivity`) sem anotações adicionais: usamos apenas tipos primitivos,
 * `String`, `List`/`MutableList` e `Map`/`MutableMap`, que o Gson mapeia
 * diretamente para JSON.
 *
 * O objetivo é capturar a árvore REAL de telas e transições do Meu INSS para
 * reconstruir o [com.example.conectacidadao.navigation.InssNavigationGraph] com
 * âncoras reais (Req. 16, 18).
 */

/**
 * Um elemento clicável observado em uma tela.
 *
 * @param text rótulo visível do elemento (pode ser vazio quando só há
 *   `contentDescription`/`resourceId`).
 * @param resourceId id do recurso (ex.: `com.pacote:id/botao_extrato`), quando
 *   disponível — é a âncora mais estável para regenerar o grafo.
 * @param className nome da classe da view (ex.: `android.widget.Button`), quando
 *   disponível.
 */
data class ClickableElement(
    val text: String,
    val resourceId: String?,
    val className: String?
)

/**
 * Registro de uma tela observada (nó do [NavigationMap]).
 *
 * A identidade da tela é a [signature] — a MESMA assinatura normalizada que o
 * [com.example.conectacidadao.navigation.NavigationEngine] usa, de modo que o
 * mapa capturado seja diretamente comparável ao grafo do motor (dedupe por
 * assinatura, Req. 16.4).
 *
 * @param packageName pacote do app governamental observado.
 * @param signature assinatura normalizada da tela (chave de dedupe).
 * @param texts textos visíveis (já sem conteúdo sensível — Req. 17).
 * @param clickables elementos clicáveis candidatos a âncora.
 * @param hasSensitiveField `true` quando o `SensitiveDataFilter` detectou algum
 *   campo sensível na tela; o valor sensível NUNCA é gravado (Req. 17.2).
 */
data class ScreenRecord(
    val packageName: String,
    val signature: String,
    val texts: List<String>,
    val clickables: List<ClickableElement>,
    val hasSensitiveField: Boolean
)

/**
 * Registro de uma transição observada entre duas telas (aresta do
 * [NavigationMap]).
 *
 * @param fromSignature assinatura da tela de origem.
 * @param toSignature assinatura da tela de destino.
 * @param tappedElement rótulo do elemento tocado que provocou a transição,
 *   quando identificável (Req. 16.3); `null` caso contrário.
 * @param count número de vezes que esta transição (`from` → `to`) foi observada
 *   (Req. 16.5).
 */
data class TransitionRecord(
    val fromSignature: String,
    val toSignature: String,
    val tappedElement: String?,
    val count: Int
)

/**
 * Snapshot exportável do mapa de navegação capturado.
 *
 * @param screens telas indexadas por assinatura (dedupe por chave, Req. 16.4).
 * @param transitions transições observadas, com contagem de ocorrências.
 * @param capturedAt instante (epoch millis) em que o snapshot foi gerado.
 */
data class NavigationMap(
    val screens: MutableMap<String, ScreenRecord>,
    val transitions: MutableList<TransitionRecord>,
    val capturedAt: Long
)
