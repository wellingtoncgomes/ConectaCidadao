package com.example.conectacidadao.mapping

import android.content.Context
import android.util.Log
import com.google.gson.GsonBuilder
import java.io.File

/**
 * Coletor central do **Modo Exploração** (tarefa 15.1).
 *
 * Mantém, em memória, o mapa de telas e transições do app governamental
 * observado e sabe exportá-lo para JSON no diretório de arquivos externos do
 * próprio Conecta_App (sem exigir permissão de armazenamento — Req. 18.1/18.2).
 *
 * **Isolamento (tarefa 15.1):** este objeto NÃO é integrado ao
 * `StepGuideService` aqui (isso é a tarefa 15.2) nem possui UI (tarefa 15.3). É
 * apenas o modelo + o coletor, compiláveis e isolados.
 *
 * **Thread-safety:** os métodos que mutam estado são chamados tanto pelo serviço
 * de acessibilidade (thread principal) quanto, potencialmente, pela UI. Os
 * métodos mutadores e o export são `@Synchronized` sobre o monitor do objeto
 * para evitar `ConcurrentModificationException`.
 *
 * **Privacidade (Req. 17):** o mapper NUNCA grava valores sensíveis. Quem chama
 * é responsável por filtrar o conteúdo sensível e apenas sinalizar a presença
 * via [ScreenRecord.hasSensitiveField].
 */
object ScreenMapper {

    /** Tag fixa do Logcat para todos os registros do Modo Exploração (Req. 18.3). */
    const val LOG_TAG = "CONECTA_MAP"

    /** Nome do arquivo de exportação em `getExternalFilesDir(null)`. */
    const val MAP_FILE_NAME = "conecta_screenmap.json"

    /**
     * Estado de ativação do Modo Exploração. Desligado por padrão: enquanto
     * `false`, o coletor não deve ser alimentado (a decisão de respeitar esta
     * flag é de quem chama — tarefa 15.2).
     */
    @Volatile
    var enabled: Boolean = false

    // Estruturas internas protegidas pelo monitor do objeto (@Synchronized).
    private val screens = LinkedHashMap<String, ScreenRecord>()
    private val transitions = mutableListOf<TransitionRecord>()

    private val gson = GsonBuilder().setPrettyPrinting().create()

    /**
     * Registra (ou mescla) uma tela pela sua [signature].
     *
     * Dedupe por assinatura (Req. 16.4): se a assinatura já existe, a entrada do
     * mapa NÃO é duplicada; em vez disso os textos e os clicáveis são mesclados
     * (união sem duplicatas), e `hasSensitiveField` acumula por OR lógico — uma
     * vez sensível, permanece sinalizada.
     */
    @Synchronized
    fun recordScreen(
        packageName: String,
        signature: String,
        texts: List<String>,
        clickables: List<ClickableElement>,
        hasSensitiveField: Boolean
    ) {
        val existing = screens[signature]
        val merged: ScreenRecord = if (existing == null) {
            ScreenRecord(
                packageName = packageName,
                signature = signature,
                texts = texts.distinct(),
                clickables = clickables.distinct(),
                hasSensitiveField = hasSensitiveField
            )
        } else {
            ScreenRecord(
                packageName = existing.packageName,
                signature = signature,
                texts = (existing.texts + texts).distinct(),
                clickables = (existing.clickables + clickables).distinct(),
                hasSensitiveField = existing.hasSensitiveField || hasSensitiveField
            )
        }
        screens[signature] = merged

        Log.d(
            LOG_TAG,
            "SCREEN ${if (existing == null) "new" else "merged"} " +
                "pkg=$packageName sig=\"$signature\" " +
                "texts=${merged.texts.size} clickables=${merged.clickables.size} " +
                "sensitive=${merged.hasSensitiveField}\n${gson.toJson(merged)}"
        )
    }

    /**
     * Registra uma transição [fromSignature] → [toSignature].
     *
     * Ignora transições inúteis: quando a origem é `null` (primeira tela
     * observada) ou quando origem e destino são iguais (permanência na mesma
     * tela). Se a mesma transição já existe, incrementa [TransitionRecord.count]
     * em vez de duplicar (Req. 16.5); caso contrário adiciona uma nova com
     * `count = 1`.
     */
    @Synchronized
    fun recordTransition(
        fromSignature: String?,
        toSignature: String,
        tappedElement: String? = null
    ) {
        if (fromSignature == null || fromSignature == toSignature) return

        val index = transitions.indexOfFirst {
            it.fromSignature == fromSignature && it.toSignature == toSignature
        }

        val record: TransitionRecord = if (index >= 0) {
            val current = transitions[index]
            // Preserva um tappedElement já conhecido se o novo vier nulo.
            val updated = current.copy(
                count = current.count + 1,
                tappedElement = tappedElement ?: current.tappedElement
            )
            transitions[index] = updated
            updated
        } else {
            val created = TransitionRecord(
                fromSignature = fromSignature,
                toSignature = toSignature,
                tappedElement = tappedElement,
                count = 1
            )
            transitions.add(created)
            created
        }

        Log.d(
            LOG_TAG,
            "TRANSITION ${if (index >= 0) "++" else "new"} " +
                "from=\"${record.fromSignature}\" to=\"${record.toSignature}\" " +
                "tapped=${record.tappedElement} count=${record.count}"
        )
    }

    /**
     * Snapshot imutável-por-cópia do mapa atual. As coleções retornadas são
     * cópias, de modo que iterar sobre elas fora do lock é seguro.
     */
    @Synchronized
    fun currentMap(): NavigationMap = NavigationMap(
        screens = LinkedHashMap(screens),
        transitions = transitions.toMutableList(),
        capturedAt = System.currentTimeMillis()
    )

    /** Limpa todo o estado capturado (telas e transições). */
    @Synchronized
    fun reset() {
        screens.clear()
        transitions.clear()
        Log.d(LOG_TAG, "RESET — mapa limpo")
    }

    /**
     * Caminho absoluto do arquivo de exportação (para exibir na UI — tarefa
     * 15.3). Não cria o arquivo.
     */
    fun mapFilePath(context: Context): String =
        File(context.getExternalFilesDir(null), MAP_FILE_NAME).absolutePath

    /**
     * Serializa o mapa atual (Gson, pretty printing) e o grava em
     * `getExternalFilesDir(null)/conecta_screenmap.json`.
     *
     * @return o [File] gravado, ou `null` em caso de erro (logado).
     */
    @Synchronized
    fun exportToFile(context: Context): File? {
        return try {
            val dir = context.getExternalFilesDir(null)
            if (dir == null) {
                Log.e(LOG_TAG, "EXPORT falhou: getExternalFilesDir(null) retornou null")
                return null
            }
            // capturedAt atualizado no momento do export.
            val snapshot = NavigationMap(
                screens = LinkedHashMap(screens),
                transitions = transitions.toMutableList(),
                capturedAt = System.currentTimeMillis()
            )
            val file = File(dir, MAP_FILE_NAME)
            file.writeText(gson.toJson(snapshot))
            Log.d(
                LOG_TAG,
                "EXPORT ok -> ${file.absolutePath} " +
                    "(screens=${snapshot.screens.size}, transitions=${snapshot.transitions.size})"
            )
            file
        } catch (e: Exception) {
            Log.e(LOG_TAG, "EXPORT falhou: ${e.message}", e)
            null
        }
    }
}
