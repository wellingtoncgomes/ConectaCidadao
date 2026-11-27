package com.example.conectacidadao.navigation

import android.content.Context
import android.util.Log
import com.google.gson.GsonBuilder
import java.io.File

/**
 * Persistência local do **Grafo_Aprendido** (Requisito 19).
 *
 * Serializa/desserializa, em JSON, os nós (telas) e transições que o
 * [NavigationEngine] aprendeu em runtime. O arquivo vive no **armazenamento
 * interno** do próprio Conecta_App (`context.filesDir`), e NÃO em
 * `getExternalFilesDir(...)`: dados internos não são exportáveis a terceiros
 * nem visíveis a outros apps, o que atende ao requisito de privacidade
 * (Req. 19.4/19.5/19.6).
 *
 * **Isolamento (tarefa 16.1):** este objeto NÃO é integrado ao
 * [NavigationEngine] nem ao `StepGuideService` aqui (isso é a tarefa 16.2) e
 * não possui UI. É apenas o store, compilável e isolado.
 *
 * **Privacidade (Req. 19.4/19.5/19.6):** o store grava apenas o que o motor já
 * aprendeu — assinaturas normalizadas de tela (textos de 2 a 40 caracteres,
 * depois de passarem pelo SensitiveDataFilter no momento da captura) e as
 * contagens de transições. Aqui NÃO existe PII bruta: nenhum campo deste
 * formato expõe senha, CPF digitado ou dados bancários. Não adicione campos que
 * exponham dados sensíveis.
 *
 * **Thread-safety:** os métodos que tocam o arquivo são `@Synchronized` sobre o
 * monitor do objeto, pois podem ser chamados tanto pelo serviço de
 * acessibilidade quanto pela UI.
 */
object LearnedGraphStore {

    /** Tag fixa de Logcat para a persistência do aprendizado de navegação. */
    const val LOG_TAG = "NavLearn"

    /** Nome do arquivo JSON gravado em `context.filesDir`. */
    const val FILE_NAME = "learned_graph.json"

    private val gson = GsonBuilder().setPrettyPrinting().create()

    /**
     * Forma serializável do Grafo_Aprendido.
     *
     * Usa [List] para [screens] na serialização (JSON array estável); o
     * [NavigationEngine] é quem reidrata para um `LinkedHashMap` por assinatura
     * na tarefa 16.2.
     *
     * @param screens      nós aprendidos (assinatura + textos de amostra + nó semente casado)
     * @param transitions  mapa "assinaturaOrigem->assinaturaDestino" => contagem de ocorrências
     * @param savedAt      instante (epoch millis) em que o grafo foi persistido
     */
    data class PersistedGraph(
        val screens: List<LearnedScreen>,
        val transitions: Map<String, Int>,
        val savedAt: Long
    )

    /**
     * Serializa o grafo informado (Gson, pretty printing) e o grava em
     * `context.filesDir/learned_graph.json`. O campo `savedAt` é atualizado para
     * o instante da gravação.
     *
     * Trata exceções logando (não lança), para que uma falha de I/O nunca
     * derrube o fluxo de navegação de quem chamou.
     */
    @Synchronized
    fun save(context: Context, screens: List<LearnedScreen>, transitions: Map<String, Int>) {
        try {
            val snapshot = PersistedGraph(
                screens = screens,
                transitions = transitions,
                savedAt = System.currentTimeMillis()
            )
            val file = File(context.filesDir, FILE_NAME)
            file.writeText(gson.toJson(snapshot))
            Log.d(
                LOG_TAG,
                "SAVE ok -> ${file.absolutePath} " +
                    "(screens=${snapshot.screens.size}, transitions=${snapshot.transitions.size})"
            )
        } catch (e: Exception) {
            Log.e(LOG_TAG, "SAVE falhou: ${e.message}", e)
        }
    }

    /**
     * Lê e desserializa o grafo persistido, se o arquivo existir.
     *
     * @return o [PersistedGraph] carregado, ou `null` quando o arquivo não
     *         existe (nenhum grafo persistido ainda — Req. 19.3) ou em caso de
     *         erro de leitura/desserialização (logado).
     */
    @Synchronized
    fun load(context: Context): PersistedGraph? {
        return try {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) {
                Log.d(LOG_TAG, "LOAD: arquivo inexistente em ${file.absolutePath} (grafo vazio)")
                return null
            }
            val graph = gson.fromJson(file.readText(), PersistedGraph::class.java)
            if (graph == null) {
                Log.w(LOG_TAG, "LOAD: conteúdo nulo/invalido em ${file.absolutePath}")
                return null
            }
            Log.d(
                LOG_TAG,
                "LOAD ok <- ${file.absolutePath} " +
                    "(screens=${graph.screens.size}, transitions=${graph.transitions.size})"
            )
            graph
        } catch (e: Exception) {
            Log.e(LOG_TAG, "LOAD falhou: ${e.message}", e)
            null
        }
    }

    /**
     * Remove o grafo persistido do armazenamento interno, se existir (Req. 19.8).
     * Trata exceções logando (não lança).
     */
    @Synchronized
    fun clear(context: Context) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists()) {
                val deleted = file.delete()
                Log.d(LOG_TAG, "CLEAR ${if (deleted) "ok" else "falhou (delete=false)"} -> ${file.absolutePath}")
            } else {
                Log.d(LOG_TAG, "CLEAR: nada a apagar em ${file.absolutePath}")
            }
        } catch (e: Exception) {
            Log.e(LOG_TAG, "CLEAR falhou: ${e.message}", e)
        }
    }

    /**
     * Caminho absoluto do arquivo de persistência (para debug/UI). Não cria o
     * arquivo.
     */
    fun filePath(context: Context): String =
        File(context.filesDir, FILE_NAME).absolutePath
}
