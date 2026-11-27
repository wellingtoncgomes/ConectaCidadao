package com.example.conectacidadao

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.util.Log
import com.example.conectacidadao.mapping.ClickableElement
import com.example.conectacidadao.mapping.ScreenMapper
import com.example.conectacidadao.navigation.LearnedGraphStore
import com.example.conectacidadao.navigation.Movement
import com.example.conectacidadao.navigation.NavigationEngine
import com.example.conectacidadao.privacy.SensitiveDataFilter
import kotlinx.coroutines.*

/**
 * Serviço de acessibilidade do Conecta Cidadão.
 *
 * Papel duplo:
 *  1) OBSERVAR as telas dos apps de governo (Meu INSS) e alimentar o
 *     NavigationEngine, que mantém o grafo/memória de navegação.
 *  2) EXIBIR no overlay a instrução certa para o passo atual do objetivo do
 *     usuário. Só chama a IA quando o motor não reconhece a tela (fallback).
 */
class StepGuideService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var guideTextView: TextView? = null
    private var lastMessage: String? = null
    private var isManuallyClosed = false

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var lastAiCallTimestamp = 0L
    private val AI_CALL_THROTTLE_MS = 5000L // 5 segundos entre análises de IA

    // Encaminhamento ao atendimento presencial (Req. 10): quando o cidadão fica
    // REPETIDAMENTE em telas desconhecidas (fora de qualquer passo modelado),
    // entendemos que a tarefa não pôde ser concluída pelo app e, em vez de
    // insistir na contingência genérica de IA, oferecemos orientação acolhedora
    // para procurar o CRAS ou a agência do INSS.
    private var consecutiveUnknownScreens: Int = 0
    private var lastIntentForReferral: String? = null
    private val IN_PERSON_UNKNOWN_SCREEN_THRESHOLD = 3

    // Modo Exploração (Req. 15/16): última assinatura capturada, usada apenas
    // para registrar a transição tela->tela quando ScreenMapper.enabled == true.
    // Não influencia o fluxo de orientação; é puramente aditivo.
    private var lastCapturedSignature: String? = null

    // Persistência do Grafo_Aprendido (Req. 19). Gravação DEBOUNCED: cada vez que
    // o motor sinaliza mudança, cancelamos o job pendente e reagendamos uma única
    // gravação após PERSIST_DEBOUNCE_MS, evitando uma escrita por evento (19.4).
    private var persistJob: Job? = null
    private val PERSIST_DEBOUNCE_MS = 5000L

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        // Req. 19.2/19.3: carrega o Grafo_Aprendido previamente persistido ANTES
        // de começar a orientar. Se não houver arquivo, load() retorna null e o
        // motor simplesmente começa vazio (primeira execução).
        val persisted = LearnedGraphStore.load(this)
        if (persisted != null) {
            NavigationEngine.loadLearned(persisted.screens, persisted.transitions)
            Log.d(
                "StepGuideIA",
                "Grafo_Aprendido carregado: telas=${persisted.screens.size}, " +
                    "transicoes=${persisted.transitions.size}"
            )
        } else {
            Log.d("StepGuideIA", "Nenhum Grafo_Aprendido persistido; iniciando vazio.")
        }
        // O load pode ter marcado o motor como "sujo"; consumimos aqui para não
        // regravar imediatamente o que acabou de ser lido.
        NavigationEngine.consumeDirty()

        showOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: ""

        // Só processa apps de governo (ou o próprio app, para testes)
        val isGovApp = GlobalState.GOV_APPS.any { packageName.contains(it) }
        if (!isGovApp && packageName != this.packageName) {
            if (lastMessage != null) hideOverlay()
            return
        }

        val rootNode = rootInActiveWindow ?: return

        val screenInfo = mutableListOf<NodeInfo>()
        val isOnLoginScreen = isLoginScreen(rootNode)
        val sensitiveFlag = booleanArrayOf(false)
        extractNodeInfo(rootNode, screenInfo, isOnLoginScreen, sensitiveFlag)
        val screenTexts = screenInfo.map { it.text }

        // Registra a navegação (histórico + grafo aprendido pelo motor)
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            GlobalState.addNavigationStep(packageName, screenTexts)
        }

        Log.d(
            "StepGuideIA",
            "App: $packageName | Histórico: ${GlobalState.navigationHistory.size} | Grafo: ${NavigationEngine.learnedGraphSize()}"
        )

        updateInstruction(packageName, screenInfo)

        // Modo Exploração (Req. 15/16/17): captura ADITIVA da árvore real de
        // telas/transições. Só roda quando habilitado explicitamente; quando
        // ScreenMapper.enabled == false NADA acima ou abaixo muda (Req. 15.4).
        if (ScreenMapper.enabled) {
            captureForExploration(packageName, screenInfo, screenTexts, sensitiveFlag[0])
        }

        // Persistência do Grafo_Aprendido (Req. 19.1/19.4): se o motor aprendeu
        // algo novo neste evento, agenda uma gravação debounced (não grava a cada
        // evento). A escrita em disco acontece em Dispatchers.IO (ver persistNow).
        if (NavigationEngine.consumeDirty()) {
            scheduleDebouncedPersist()
        }

        rootNode.recycle()
    }

    /**
     * Agenda uma gravação DEBOUNCED do Grafo_Aprendido (Req. 19.4).
     *
     * Cancela qualquer gravação pendente e reagenda uma única após
     * [PERSIST_DEBOUNCE_MS]. Assim, uma rajada de eventos que aprendem telas
     * resulta em UMA gravação, no mínimo 5000 ms depois da última mudança.
     */
    private fun scheduleDebouncedPersist() {
        persistJob?.cancel()
        persistJob = serviceScope.launch {
            delay(PERSIST_DEBOUNCE_MS)
            persistNow()
        }
    }

    /**
     * Grava o snapshot atual do Grafo_Aprendido no armazenamento interno.
     *
     * Usa [NavigationEngine.snapshotLearned] (cópias imutáveis) e delega a
     * escrita ao [LearnedGraphStore] em [Dispatchers.IO], para não bloquear a
     * main thread perceptivelmente.
     */
    private suspend fun persistNow() {
        val (screens, transitions) = NavigationEngine.snapshotLearned()
        withContext(Dispatchers.IO) {
            LearnedGraphStore.save(this@StepGuideService, screens, transitions)
        }
    }

    /**
     * Captura ADITIVA do Modo Exploração (tarefa 15.2).
     *
     * Monta um registro de tela a partir da lista de nós já extraída e o entrega
     * ao [ScreenMapper], além de registrar a transição desde a última tela
     * capturada. Usa a MESMA assinatura normalizada do motor
     * ([NavigationEngine.signatureFor]) para que o mapa capturado corresponda ao
     * grafo avaliado.
     *
     * Privacidade (Req. 17): os valores sensíveis já foram descartados em
     * [extractNodeInfo]; aqui apenas propagamos [hasSensitiveField] para
     * sinalizar que a tela continha algum campo sensível, sem gravar seu valor.
     *
     * Não interfere na orientação (overlay/IA): é chamado após [updateInstruction]
     * e só quando `ScreenMapper.enabled == true`.
     */
    private fun captureForExploration(
        packageName: String,
        screenInfo: List<NodeInfo>,
        screenTexts: List<String>,
        hasSensitiveField: Boolean
    ) {
        val signature = NavigationEngine.signatureFor(screenTexts)
        if (signature.isBlank()) return

        val clickables = screenInfo
            .filter { it.isClickable }
            .map { ClickableElement(it.text, it.resourceId, it.className) }

        ScreenMapper.recordScreen(
            packageName = packageName,
            signature = signature,
            texts = screenTexts,
            clickables = clickables,
            hasSensitiveField = hasSensitiveField
        )

        // tappedElement fica null por ora: não há forma confiável de saber qual
        // elemento foi tocado apenas pelos eventos de janela observados.
        ScreenMapper.recordTransition(
            fromSignature = lastCapturedSignature,
            toSignature = signature
        )

        lastCapturedSignature = signature
    }

    private data class NodeInfo(
        val text: String,
        val resourceId: String?,
        val className: String?,
        val isClickable: Boolean
    )

    /**
     * Heurística leve para saber se a tela atual é de login/autenticação.
     * Baseia-se em âncoras textuais típicas do fluxo gov.br/Meu INSS. É usada
     * para tratar campos editáveis desta tela como sensíveis (CPF/senha).
     */
    private fun isLoginScreen(root: AccessibilityNodeInfo): Boolean {
        val loginAnchors = listOf("entrar com gov.br", "gov.br", "senha", "cpf")
        val hits = mutableListOf<String>()
        collectTextsForLoginCheck(root, hits)
        val haystack = hits.joinToString(" ").lowercase()
        return loginAnchors.any { haystack.contains(it) }
    }

    private fun collectTextsForLoginCheck(node: AccessibilityNodeInfo, out: MutableList<String>) {
        if (out.size > 40) return
        val text = node.text?.toString() ?: node.contentDescription?.toString()
        if (!text.isNullOrBlank()) out.add(text)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectTextsForLoginCheck(child, out)
            child.recycle()
        }
    }

    private fun extractNodeInfo(
        node: AccessibilityNodeInfo,
        infoList: MutableList<NodeInfo>,
        isOnLoginScreen: Boolean,
        sensitiveFlag: BooleanArray
    ) {
        val text = node.text?.toString() ?: node.contentDescription?.toString()
        val className = node.className?.toString()
        val resId = node.viewIdResourceName

        // Privacidade (LGPD — Req. 9)
        val isSensitive = SensitiveDataFilter.isSensitive(
            className = className,
            isPassword = node.isPassword,
            resourceId = resId,
            contentDescription = node.contentDescription?.toString(),
            hint = hintTextOf(node),
            isEditable = node.isEditable,
            isOnLoginScreen = isOnLoginScreen
        )

        // Modo Exploração (Req. 17): sinaliza a PRESENÇA de um campo sensível na
        // tela sem jamais gravar seu valor. O texto sensível continua sendo
        // descartado abaixo (não entra em infoList/screenTexts/histórico/IA).
        if (isSensitive) {
            sensitiveFlag[0] = true
        }

        if (!isSensitive && !text.isNullOrBlank()) {
            var clickable = node.isClickable
            if (!clickable) {
                var parent = node.parent
                var depth = 0
                while (parent != null && depth < 2) {
                    if (parent.isClickable) {
                        clickable = true
                        parent.recycle()
                        break
                    }
                    val nextParent = parent.parent
                    parent.recycle()
                    parent = nextParent
                    depth++
                }
            }
            infoList.add(NodeInfo(text, resId, className, clickable))
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                extractNodeInfo(child, infoList, isOnLoginScreen, sensitiveFlag)
                child.recycle()
            }
        }
    }

    private fun hintTextOf(node: AccessibilityNodeInfo): String? {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            node.hintText?.toString()
        } else {
            null
        }
    }

    private fun updateInstruction(packageName: String, screenInfo: List<NodeInfo>) {
        if (GlobalState.userIntent == null && GlobalState.userRequestSummary.isNullOrBlank()) {
            displayMessage("💬 Me conte no app Conecta o que você precisa, aí eu te guio por aqui. 😊")
            return
        }

        val screenTexts = screenInfo.map { it.text }
        val decision = NavigationEngine.evaluate(screenTexts)

        val currentIntent = GlobalState.userIntent
        if (currentIntent != lastIntentForReferral) {
            lastIntentForReferral = currentIntent
            consecutiveUnknownScreens = 0
        }
        if (decision.movement == Movement.UNKNOWN_SCREEN) {
            consecutiveUnknownScreens++
        } else {
            consecutiveUnknownScreens = 0
        }

        when {
            decision.instruction != null -> displayMessage(decision.instruction)

            decision.needsAi && packageName != this.packageName &&
                consecutiveUnknownScreens >= IN_PERSON_UNKNOWN_SCREEN_THRESHOLD -> {
                displayMessage(inPersonReferralMessage())
            }

            decision.needsAi && packageName != this.packageName -> {
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastAiCallTimestamp > AI_CALL_THROTTLE_MS) {
                    lastAiCallTimestamp = currentTime
                    requestAiGuidance(screenInfo, decision.movement)
                }
            }
        }
    }

    private fun inPersonReferralMessage(): String {
        return "Parece que estamos com dificuldade nessa tela. Se preferir, você pode ligar no 135 ou ir ao CRAS mais próximo para ajuda presencial. 😊"
    }

    private fun requestAiGuidance(screenInfo: List<NodeInfo>, movement: Movement) {
        val screenTexts = screenInfo.map { it.text }
        val engineContext = NavigationEngine.contextForAi(screenTexts)

        val screenElements = screenInfo
            .filter { it.text.length > 1 }
            .take(25)
            .joinToString("\n") {
                if (it.isClickable) "- [BOTÃO]: ${it.text}" else "- [TEXTO]: ${it.text}"
            }

        serviceScope.launch {
            try {
                val movementHint = when (movement) {
                    Movement.WENT_BACK -> "ATENÇÃO: o usuário parece ter voltado uma tela — seja extra gentil e reoriente."
                    Movement.UNKNOWN_SCREEN -> "A tela atual não faz parte do fluxo conhecido — descubra o próximo passo lógico."
                    else -> ""
                }

                val userPrompt = """
                    $engineContext

                    $movementHint

                    ELEMENTOS NA TELA AGORA:
                    $screenElements

                    O que o cidadão deve fazer AGORA nesta tela para atingir o objetivo?
                    Seja direto e cite o nome do botão se ele estiver visível.
                """.trimIndent()

                Log.d("StepGuideIA", "Fallback IA | movimento=$movement")

                val request = GroqRequest(
                    model = ApiService.getActiveModel(preferLarge = false),
                    messages = listOf(
                        GroqMessage(
                            role = "system",
                            content = "Você é o CONECTA, assistente paciente para idosos. Dê instruções curtas (máx 12 palavras) com emojis. Responda APENAS a instrução."
                        ),
                        GroqMessage(role = "user", content = userPrompt)
                    ),
                    maxTokens = 80,
                    temperature = 0.3
                )

                val response = ApiService.create().getGroqResponse(ApiService.getAuthHeader(), request)
                val aiInstruction = response.choices.firstOrNull()?.message?.content

                if (!aiInstruction.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        val cleanInstruction = aiInstruction
                            .replace("\"", "")
                            .replace("Instrução:", "")
                            .trim()
                        displayMessage("🤖 $cleanInstruction")
                    }
                }
            } catch (e: Exception) {
                Log.e("StepGuideIA", "Erro na IA dinâmica: ${e.message}")
            }
        }
    }

    private fun displayMessage(message: String) {
        if (message != lastMessage) {
            Log.d("StepGuideIA", "Exibindo: $message")
            lastMessage = message
            isManuallyClosed = false
            guideTextView?.text = message
            overlayView?.visibility = View.VISIBLE
        } else if (!isManuallyClosed) {
            overlayView?.visibility = View.VISIBLE
        }
    }

    private fun hideOverlay() {
        lastMessage = null
        isManuallyClosed = false
        overlayView?.visibility = View.GONE
    }

    private fun showOverlay() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP
        params.y = 100

        val inflater = LayoutInflater.from(this)
        overlayView = inflater.inflate(R.layout.overlay_guide, null)

        guideTextView = overlayView?.findViewById(R.id.guide_text)
        val closeButton = overlayView?.findViewById<android.widget.ImageButton>(R.id.close_button)

        closeButton?.setOnClickListener {
            overlayView?.visibility = View.GONE
            isManuallyClosed = true
        }

        overlayView?.visibility = View.GONE
        windowManager?.addView(overlayView, params)
    }

    override fun onDestroy() {
        super.onDestroy()

        // Save FINAL do Grafo_Aprendido (Req. 19.1): cancela o debounce pendente
        // e grava a última versão ANTES de encerrar o escopo de coroutines. Como
        // estamos no shutdown do serviço, a gravação é síncrona no próprio thread
        // (LearnedGraphStore.save faz I/O de arquivo e trata exceções sozinho).
        persistJob?.cancel()
        val (screens, transitions) = NavigationEngine.snapshotLearned()
        LearnedGraphStore.save(this, screens, transitions)

        serviceScope.cancel()
        overlayView?.let { windowManager?.removeView(it) }
    }

    override fun onInterrupt() {}
}
