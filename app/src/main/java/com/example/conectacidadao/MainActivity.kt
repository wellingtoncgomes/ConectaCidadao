package com.example.conectacidadao

import android.util.Log
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.delay
import android.provider.Settings
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.text.TextUtils
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.conectacidadao.mapping.ScreenMapper
import com.example.conectacidadao.navigation.InssGoal
import com.example.conectacidadao.navigation.LearnedGraphStore
import com.example.conectacidadao.navigation.NavigationEngine
import com.example.conectacidadao.ui.OnboardingScreen
import com.example.conectacidadao.ui.TransparencyScreen
import com.example.conectacidadao.ui.theme.ConectaCidadaoTheme
import com.google.gson.Gson
import kotlinx.coroutines.launch

data class ChatMessage(val text: String, val isUser: Boolean)

/**
 * Etapas de tela do Conecta_App, controladas por uma máquina de estados simples
 * no topo da UI (ver [MainActivity.onCreate]).
 *
 * Fluxo atual (tarefa 3.2): TRANSPARENCIA -> CONTEUDO.
 *
 * A tarefa 4.1 deve inserir a etapa ONBOARDING **entre** TRANSPARENCIA e CONTEUDO,
 * de modo que o fluxo passe a ser TRANSPARENCIA -> ONBOARDING -> CONTEUDO:
 *  - adicionar o valor ONBOARDING ao enum;
 *  - em [MainActivity.onCreate], o callback `onConsent` da Tela_Transparencia deve
 *    avançar para [AppStep.ONBOARDING] (em vez de [AppStep.CONTEUDO]);
 *  - o Onboarding_Permissao, ao concluir (todas as permissões concedidas, Req 2.7),
 *    deve avançar para [AppStep.CONTEUDO].
 */
enum class AppStep { TRANSPARENCIA, ONBOARDING, CONTEUDO }

/**
 * Persistência do consentimento informado (Req 1.1, 1.5, 1.6) em SharedPreferences.
 *
 * Uma vez que o cidadão confirma o consentimento na Tela_Transparencia, a flag fica
 * gravada e a tela de transparência não é exibida novamente em aberturas futuras
 * ("primeiro acesso", Req 1.1).
 */
object ConsentStore {
    private const val PREFS_NAME = "conecta_prefs"
    private const val KEY_CONSENT_GIVEN = "consent_given"

    /** Retorna true se o cidadão já confirmou o consentimento em algum momento. */
    fun get(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CONSENT_GIVEN, false)

    /** Persiste o estado de consentimento. */
    fun set(context: Context, granted: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CONSENT_GIVEN, granted)
            .apply()
    }
}

/**
 * Persistência do estado do **Modo Exploração / Mapeamento** (tarefa 15.3) em
 * SharedPreferences.
 *
 * Reutiliza o MESMO arquivo de preferências do [ConsentStore]
 * (`conecta_prefs`), apenas com uma chave nova (`exploration_enabled`), para não
 * multiplicar arquivos de prefs. O valor persistido é a única fonte de verdade
 * do estado entre execuções; na inicialização do app ele é lido e aplicado em
 * [ScreenMapper.enabled] (ver [MainActivity.onCreate]). Como [ScreenMapper] é um
 * `object` de processo, basta definir `enabled` no início do app para que o
 * [StepGuideService] (mesmo processo) passe a enxergar o valor correto a cada
 * evento de acessibilidade.
 */
object ExplorationStore {
    private const val PREFS_NAME = "conecta_prefs"
    private const val KEY_EXPLORATION_ENABLED = "exploration_enabled"

    /** Lê o estado persistido do Modo Exploração (padrão: desligado). */
    fun get(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_EXPLORATION_ENABLED, false)

    /** Persiste o estado do Modo Exploração. */
    fun set(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_EXPLORATION_ENABLED, enabled)
            .apply()
    }
}

/**
 * Indica se o [StepGuideService] (Serviço de Acessibilidade do Conecta_App) está
 * habilitado nas configurações do sistema.
 *
 * Lê `Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES`, que é a lista (separada por
 * `:`) dos serviços de acessibilidade ativos, e procura o nosso [ComponentName]
 * (`com.example.conectacidadao/.StepGuideService`). Serve para o Onboarding_Permissao
 * mostrar o estado de sucesso da permissão de acessibilidade (Req 2.4).
 *
 * A re-checagem no ON_RESUME fica a cargo da tarefa 4.2; aqui apenas computamos o
 * valor atual quando chamado.
 */
fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expected = ComponentName(context, StepGuideService::class.java)
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    val colonSplitter = TextUtils.SimpleStringSplitter(':')
    colonSplitter.setString(enabledServices)
    while (colonSplitter.hasNext()) {
        val componentName = ComponentName.unflattenFromString(colonSplitter.next())
        if (componentName != null && componentName == expected) {
            return true
        }
    }
    return false
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Modo Exploração (tarefa 15.3): restaura o estado persistido ANTES de
        // compor a UI. Como ScreenMapper é um object de processo, aplicar o valor
        // aqui já basta para o StepGuideService (mesmo processo) enxergá-lo a cada
        // evento. Em builds de desenvolvimento (BuildConfig.DEBUG) mantemos o valor
        // salvo pelo usuário — o switch no painel continua sendo o controle visível.
        ScreenMapper.enabled = ExplorationStore.get(this)

        setContent {
            ConectaCidadaoTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current

                // Estado reativo das duas permissões necessárias (Req 2.6/2.7). Elas
                // precisam ser reavaliadas no ON_RESUME, pois o cidadão ativa as
                // permissões em telas do sistema (Configurações) e volta ao app — a
                // composição inicial sozinha não capturaria essa mudança.
                var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
                var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }

                // Estado inicial inteligente (Req 1.1): decidido uma única vez, com
                // base no consentimento persistido + nas permissões já concedidas.
                //  - sem consentimento                 -> TRANSPARENCIA
                //  - consentido, mas faltam permissões  -> ONBOARDING
                //  - consentido e tudo concedido        -> CONTEUDO
                // rememberSaveable preserva a etapa atual através de rotações/
                // recriações de configuração; o init lambda lê os valores uma vez.
                var step by rememberSaveable {
                    mutableStateOf(
                        when {
                            !ConsentStore.get(context) -> AppStep.TRANSPARENCIA
                            Settings.canDrawOverlays(context) &&
                                isAccessibilityServiceEnabled(context) -> AppStep.CONTEUDO
                            else -> AppStep.ONBOARDING
                        }
                    )
                }

                // Re-checagem no ON_RESUME (tarefa 4.2): ao voltar das Configurações
                // do sistema, reavalia AMBAS as permissões para que o Onboarding
                // reflita o estado real (estados de sucesso + botão Continuar).
                //
                // Decisão de projeto — avanço MANUAL, não automático: mesmo que ambas
                // as permissões passem a estar concedidas enquanto o cidadão está no
                // ONBOARDING, NÃO avançamos sozinhos para CONTEUDO. O avanço fica a
                // cargo do toque explícito em "Continuar". Isso mantém o fluxo
                // previsível para a persona (55–60 anos): a tela não "salta" sob o
                // dedo do cidadão quando ele retorna das Configurações; ele confirma
                // que terminou. O botão Continuar já reflete, em tempo real, que está
                // habilitado.
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasOverlay = Settings.canDrawOverlays(context)
                            hasAccessibility = isAccessibilityServiceEnabled(context)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // Gating de consentimento (Req 1.6): enquanto o consentimento não
                    // for confirmado, apenas a Tela_Transparencia é renderizada; o
                    // conteúdo seguinte (incluindo o painel de permissões) fica bloqueado.
                    when (step) {
                        AppStep.TRANSPARENCIA -> TransparencyScreen(
                            onConsent = {
                                // Req 1.5: ao consentir, persiste e avança para o
                                // Onboarding_Permissao (TRANSPARENCIA -> ONBOARDING).
                                ConsentStore.set(context, true)
                                step = AppStep.ONBOARDING
                            },
                            modifier = Modifier.padding(innerPadding)
                        )

                        AppStep.ONBOARDING -> OnboardingScreen(
                            // Req 2.4/2.5/2.6: estados reativos — reavaliados no
                            // ON_RESUME — para que os estados de sucesso e o habilitar
                            // do botão Continuar reajam ao voltar das Configurações.
                            hasAccessibilityPermission = hasAccessibility,
                            hasOverlayPermission = hasOverlay,
                            onOpenAccessibilitySettings = { openAccessibilitySettings() },
                            onOpenOverlaySettings = { openOverlaySettings() },
                            // Req 2.7 (gating da Chat_Screen): só libera o avanço para
                            // o conteúdo quando AMBAS as permissões estão concedidas.
                            onContinue = {
                                if (hasAccessibility && hasOverlay) step = AppStep.CONTEUDO
                            },
                            modifier = Modifier.padding(innerPadding)
                        )

                        AppStep.CONTEUDO -> MainContent(
                            modifier = Modifier.padding(innerPadding),
                            onOpenSettings = { openAccessibilitySettings() },
                            onOpenOverlaySettings = { openOverlaySettings() }
                        )
                    }
                }
            }
        }
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
        )
    }
}

@Composable
fun MainContent(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    var chatInput by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    // Controla a abertura do ModalBottomSheet de ajustes (antigo ExplorationPanel),
    // agora acionado pelo ícone de ajustes no cabeçalho.
    var showSettings by remember { mutableStateOf(false) }
    val chatMessages = remember {
        mutableStateListOf(ChatMessage(context.getString(R.string.chat_welcome), false))
    }
    val listState = rememberLazyListState()

    // Rola para a última mensagem sempre que a lista muda
    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) listState.animateScrollToItem(chatMessages.lastIndex)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Cabeçalho: título à esquerda, ícone de ajustes à direita. O chat ganha
        // protagonismo — o painel de permissões saiu (já concedidas no Onboarding)
        // e os ajustes avançados foram para um ModalBottomSheet acionado aqui.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.main_title),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.main_subtitle),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Alvo de toque >= 48 dp (Req 7.5) e contentDescription para leitores de tela.
            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = stringResource(R.string.settings_icon_desc),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Aviso discreto de permissão (regressão): só aparece se a Janela de Ajuda
        // (sobreposição) tiver sido revogada depois do Onboarding. Um toque leva o
        // cidadão direto para a tela do sistema para reativar.
        if (!hasOverlayPermission) {
            Spacer(Modifier.height(8.dp))
            PermissionRevokedWarning(onOpenOverlaySettings = onOpenOverlaySettings)
        }

        Spacer(Modifier.height(12.dp))

        // Sugestões rápidas
        Text(
            text = stringResource(R.string.chat_suggestions_title),
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        QuickSuggestions(enabled = !isSending) { suggestion ->
            chatInput = suggestion
        }

        Spacer(Modifier.height(8.dp))

        // Área de chat
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(chatMessages) { message -> ChatBubble(message) }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val inputDesc = stringResource(R.string.chat_input_desc)
                    OutlinedTextField(
                        value = chatInput,
                        onValueChange = { chatInput = it },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .semantics { contentDescription = inputDesc },
                        placeholder = { Text(stringResource(R.string.chat_hint), fontSize = 15.sp) },
                        textStyle = LocalTextStyle.current.copy(fontSize = 16.sp),
                        maxLines = 2,
                        shape = RoundedCornerShape(24.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    // Alvo de toque >= 48 dp (Req 7.5) para a persona sênior.
                    IconButton(
                        onClick = {
                            if (chatInput.isNotBlank() && !isSending) {
                                val userText = chatInput
                                chatMessages.add(ChatMessage(userText, true))
                                chatInput = ""
                                isSending = true
                                scope.launch {
                                    sendToAi(context, userText, chatMessages)
                                    isSending = false
                                }
                            }
                        },
                        enabled = chatInput.isNotBlank() && !isSending,
                        modifier = Modifier.size(48.dp)
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.chat_btn_send),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    // ModalBottomSheet com os ajustes avançados (antigo ExplorationPanel). Abre a
    // partir do ícone de ajustes no cabeçalho e some ao arrastar para baixo ou
    // tocar fora. Mantém a tela de chat limpa para a persona sênior.
    if (showSettings) {
        SettingsSheet(
            onDismiss = { showSettings = false },
            onOpenAccessibilitySettings = onOpenSettings
        )
    }
}

/**
 * ModalBottomSheet (Material3) que hospeda TODO o conteúdo do antigo
 * [ExplorationPanel]: switch Modo Mapeamento, contagens, caminhos, Exportar,
 * Limpar mapa e Limpar aprendizado. Movê-lo para um sheet tira o peso do topo
 * da tela de chat sem perder nenhum controle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    onDismiss: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_sheet_title),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))

            // Atalho discreto para reabrir a leitura da tela (acessibilidade),
            // caso o cidadão precise reativá-la. Alvo de toque >= 48 dp.
            OutlinedButton(
                onClick = onOpenAccessibilitySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.btn_activate_accessibility), fontSize = 14.sp)
            }

            Spacer(Modifier.height(12.dp))
            ExplorationPanel()
        }
    }
}

/**
 * Aviso discreto de uma linha (regressão de permissão): se a permissão da Janela
 * de Ajuda (sobreposição) for revogada depois do Onboarding, mostramos um
 * [AssistChip] clicável que leva o cidadão direto para a tela do sistema para
 * reativar. Quando a permissão está concedida, nada é mostrado. Alvo de toque
 * >= 48 dp e texto em pt-BR no tom do Neto_Virtual.
 */
@Composable
private fun PermissionRevokedWarning(onOpenOverlaySettings: () -> Unit) {
    AssistChip(
        onClick = onOpenOverlaySettings,
        modifier = Modifier.heightIn(min = 48.dp),
        leadingIcon = {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.error
            )
        },
        label = {
            Text(
                text = stringResource(R.string.permission_revoked_warning),
                fontSize = 14.sp
            )
        }
    )
}

/**
 * Painel de "Ajustes avançados (mapeamento)" — controle visível do **Modo
 * Exploração** (tarefa 15.3, Req. 15.1/15.2/18.1).
 *
 * Decisão de exibição (documentada): o painel é mostrado SEMPRE, dentro de um
 * `Card` recolhível e discreto (fechado por padrão), tanto em builds de
 * desenvolvimento quanto de produção. O enunciado pede um switch "visível", e a
 * forma pragmática para o MVP é um cartão recolhível — não polui a tela da
 * persona sênior (fica fechado), mas continua acessível sem telas extras. Em
 * `BuildConfig.DEBUG` o cartão já abre expandido, funcionando como a "opção de
 * desenvolvedor" pedida.
 *
 * O switch reflete e altera [ScreenMapper.enabled] imediatamente e persiste em
 * [ExplorationStore] (SharedPreferences, arquivo `conecta_prefs`). "Exportar
 * agora" chama [ScreenMapper.exportToFile] e dá feedback via `Toast`.
 */
@Composable
private fun ExplorationPanel() {
    val context = LocalContext.current

    // Estado da UI espelha o object de processo; `enabled` vem do que foi
    // restaurado em onCreate a partir do ExplorationStore.
    var mappingEnabled by remember { mutableStateOf(ScreenMapper.enabled) }
    var expanded by remember { mutableStateOf(BuildConfig.DEBUG) }

    // Contagens exibidas; recalculadas ao recompor e após exportar/limpar.
    var refreshTick by remember { mutableStateOf(0) }
    val currentMap = remember(refreshTick, mappingEnabled) { ScreenMapper.currentMap() }
    val screenCount = currentMap.screens.size
    val transitionCount = currentMap.transitions.size

    val filePath = remember { ScreenMapper.mapFilePath(context) }

    // Caminho do arquivo do GRAFO APRENDIDO persistido (Learned_Graph_Store) —
    // coisa diferente do mapa de exploração acima. Usado pelo botão "Limpar
    // aprendizado" (tarefa 16.4, Req 19.7/19.8).
    val learningFilePath = remember { LearnedGraphStore.filePath(context) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp)) {
            // Cabeçalho clicável para recolher/expandir — alvo de toque >= 48 dp.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.exploration_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
            }

            if (expanded) {
                Spacer(Modifier.height(8.dp))

                // Switch "Modo Mapeamento" — reflete e altera ScreenMapper.enabled
                // imediatamente e persiste em SharedPreferences.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.exploration_switch_label),
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = mappingEnabled,
                        onCheckedChange = { checked ->
                            mappingEnabled = checked
                            ScreenMapper.enabled = checked
                            ExplorationStore.set(context, checked)
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Contagem atual de telas/transições capturadas.
                Text(
                    text = stringResource(
                        R.string.exploration_counts,
                        screenCount,
                        transitionCount
                    ),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))

                // Caminho do arquivo de exportação.
                Text(
                    text = stringResource(R.string.exploration_file_label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = filePath,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))

                // Botões "Exportar agora" e "Limpar", alvos de toque >= 48 dp.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val file = ScreenMapper.exportToFile(context)
                            refreshTick++
                            val msg = if (file != null) {
                                context.getString(R.string.exploration_export_ok, file.absolutePath)
                            } else {
                                context.getString(R.string.exploration_export_fail)
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.exploration_export_btn), fontSize = 14.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            ScreenMapper.reset()
                            refreshTick++
                            Toast.makeText(
                                context,
                                context.getString(R.string.exploration_reset_ok),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.exploration_reset_btn), fontSize = 14.sp)
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Instrução curta em pt-BR de como usar e puxar o arquivo via adb.
                Text(
                    text = stringResource(R.string.exploration_instructions),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // ===========================================================
                // Controle do GRAFO APRENDIDO persistido (Learned_Graph_Store)
                // — tarefa 16.4, Req 19.7/19.8. É SEPARADO e diferente do mapa
                // de exploração/captura acima (ScreenMapper). Aqui limpamos o
                // aprendizado que o app guardou dos caminhos do cidadão.
                // ===========================================================
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.exploration_learning_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(8.dp))

                // Caminho do arquivo do aprendizado, para dar visibilidade de que
                // este controle age sobre OUTRO arquivo (não o mapa de exploração).
                Text(
                    text = stringResource(R.string.exploration_learning_path_label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = learningFilePath,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))

                // Botão "Limpar aprendizado" — apaga o grafo aprendido persistido
                // (arquivo) e zera a memória do motor. Alvo de toque >= 48 dp.
                OutlinedButton(
                    onClick = {
                        LearnedGraphStore.clear(context)
                        NavigationEngine.reset()
                        Toast.makeText(
                            context,
                            context.getString(R.string.exploration_learning_cleared),
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.exploration_clear_learning), fontSize = 14.sp)
                }
            }
        }
    }
}

/** Chips de sugestão para reduzir o atrito de digitar (persona sênior). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSuggestions(enabled: Boolean, onClick: (String) -> Unit) {
    // Strings revisadas no tom do Neto_Virtual (tarefa 2.1), em pt-BR.
    val suggestions = listOf(
        stringResource(R.string.chat_suggestion_extrato),
        stringResource(R.string.chat_suggestion_pericia),
        stringResource(R.string.chat_suggestion_aposentadoria),
        stringResource(R.string.chat_suggestion_prova_vida)
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        suggestions.forEach { s ->
            SuggestionChip(
                onClick = { if (enabled) onClick(s) },
                enabled = enabled,
                // Alvo de toque >= 48 dp e texto legível (>= 15 sp) para a persona
                // sênior (Req 7.5 / legibilidade).
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text(s, fontSize = 15.sp) }
            )
        }
    }
}

/**
 * Envia o texto do usuário para a IA, processa o JSON e sincroniza o objetivo
 * com o NavigationEngine (via GlobalState.setGoal).
 */
private suspend fun sendToAi(
    context: android.content.Context,
    userText: String,
    chatMessages: MutableList<ChatMessage>
) {
    try {
        val systemPrompt = """
            Você é o Conecta, um assistente brasileiro extremamente gentil, humano e paciente.
            Sua missão é ajudar idosos a navegarem no aplicativo do INSS com carinho.

            DIRETRIZES DE PERSONA:
            - Fale como um neto ajudando um avô: "Oi! Sou o Conecta, vamos resolver isso juntos? 😊"
            - Sempre mencione a "faixinha azul": "Fique de olho na faixinha azul no topo, ela mostra onde tocar."
            - Seja encorajador: "Não se preocupe, estou aqui com você o tempo todo."

            REGRAS TÉCNICAS:
            - Responda APENAS com um objeto JSON válido.
            - Campo "response": sua fala acolhedora (use emojis).
            - Campo "intent": escolha um: "aposentadoria", "extrato", "pericia", "prova_vida", "atualizar_dados", "maternidade".
        """.trimIndent()

        val groqRequest = GroqRequest(
            model = ApiService.getActiveModel(preferLarge = true),
            messages = listOf(
                GroqMessage(role = "system", content = systemPrompt),
                GroqMessage(role = "user", content = userText)
            ),
            // Só força json_object em provedores que comprovadamente o aceitam (OpenAI).
            // Groq (gpt-oss) pode retornar 400 ao forçar; parsing tem fallback via inferIntent.
            responseFormat = if (ApiService.supportsJsonResponseFormat()) GroqResponseFormat(type = "json_object") else null,
            maxTokens = 150,
            temperature = 0.3
        )

        val apiService = ApiService.create()

        // Retry com backoff exponencial para 503/timeouts
        var rawResponse: GroqResponse? = null
        var lastException: Exception? = null
        val maxAttempts = 3
        for (attempt in 1..maxAttempts) {
            try {
                rawResponse = apiService.getGroqResponse(ApiService.getAuthHeader(), groqRequest)
                lastException = null
                break
            } catch (e: Exception) {
                lastException = e
                Log.w("ConectaAI", "Groq attempt $attempt failed: ${e.message}")
                if (attempt < maxAttempts) {
                    val backoffMillis = Math.pow(2.0, attempt.toDouble()).toLong() * 1000L
                    delay(backoffMillis)
                }
            }
        }

        if (rawResponse == null) throw lastException ?: Exception("Erro na API do Groq")

        var content = rawResponse.choices.firstOrNull()?.message?.content ?: ""
        Log.d("ConectaAI", "Raw Groq Response: $content")

        if (content.contains("```json")) {
            content = content.substringAfter("```json").substringBeforeLast("```").trim()
        } else if (content.contains("```")) {
            content = content.substringAfter("```").substringBeforeLast("```").trim()
        }

        val aiResult = try {
            Gson().fromJson(content, AiIntentResponse::class.java)
        } catch (e: Exception) {
            Log.e("ConectaAI", "JSON Parsing failed for: $content", e)
            AiIntentResponse(content.take(200), inferIntent(content))
        }

        chatMessages.add(ChatMessage(aiResult.response, false))

        val finalIntent = aiResult.intent ?: inferIntent(userText) ?: InssGoal.GENERICO.id
        Log.d("ConectaAI", "Setting Intent: $finalIntent")
        // Sincroniza o objetivo com o NavigationEngine (Req 3.3/3.4). Ids desconhecidos
        // são resolvidos para InssGoal.GENERICO por InssGoal.fromId, de modo que o
        // Accessibility_Service sempre tem um objetivo com que trabalhar.
        GlobalState.setGoal(finalIntent, userText)

        // Req 3.5: quando o pedido não corresponde a nenhum objetivo conhecido (cai em
        // GENERICO), pedimos — em linguagem simples e acolhedora (Neto_Virtual) — que o
        // cidadão descreva de outro jeito, com exemplos. A mensagem entra como uma bolha
        // do assistente, complementando (sem contradizer) a fala da IA.
        if (InssGoal.fromId(finalIntent) == InssGoal.GENERICO) {
            chatMessages.add(ChatMessage(context.getString(R.string.ai_response_unknown), false))
        }

    } catch (e: Exception) {
        Log.e("ConectaAI", "Groq Call failed after retries", e)
        // Fallback acolhedor no tom do Neto_Virtual (Req 8.1/8.3). Para pedidos
        // reconhecidos, mantemos uma orientação útil e carinhosa; para os demais,
        // reutilizamos a string revisada chat_error_fallback (tarefa 2.1).
        val fallbackText = when {
            userText.lowercase().contains("extrato") ->
                "Vou te ajudar a ver seu extrato. Abra o app do Meu INSS e siga a faixinha azul. 😊"
            userText.lowercase().contains("perícia") || userText.lowercase().contains("pericia") ->
                "Vamos agendar sua perícia juntos. Abra o Meu INSS e siga a faixinha azul. 😊"
            else -> context.getString(R.string.chat_error_fallback)
        }
        chatMessages.add(ChatMessage(fallbackText, false))
        val fallbackIntent = inferIntent(userText) ?: InssGoal.GENERICO.id
        GlobalState.setGoal(fallbackIntent, userText)

        // Req 3.5 (também no caminho de contingência): se nem o inferIntent reconheceu
        // o objetivo (GENERICO), pedimos a reformulação em linguagem simples.
        if (InssGoal.fromId(fallbackIntent) == InssGoal.GENERICO) {
            chatMessages.add(ChatMessage(context.getString(R.string.ai_response_unknown), false))
        }
    }
}

private fun inferIntent(content: String): String? {
    val low = content.lowercase()
    return when {
        low.contains("aposentadoria") -> "aposentadoria"
        low.contains("extrato") || low.contains("pagamento") -> "extrato"
        low.contains("perícia") || low.contains("pericia") || low.contains("médico") -> "pericia"
        low.contains("prova de vida") -> "prova_vida"
        low.contains("atualizar") || low.contains("cadastro") -> "atualizar_dados"
        low.contains("maternidade") -> "maternidade"
        else -> null
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    val alignment = if (message.isUser) Alignment.End else Alignment.Start
    val bgColor = if (message.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val textColor = if (message.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
    val shape = if (message.isUser) {
        RoundedCornerShape(16.dp, 16.dp, 0.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)
    }

    // Semântica de acessibilidade: identifica de quem é a bolha para leitores de tela.
    val bubbleRoleDesc = if (message.isUser) {
        stringResource(R.string.chat_bubble_user_desc)
    } else {
        stringResource(R.string.chat_bubble_assistant_desc)
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alignment) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(bgColor)
                .padding(12.dp)
                .semantics { contentDescription = bubbleRoleDesc }
        ) {
            // Texto legível para a persona sênior (16 sp).
            Text(text = message.text, color = textColor, fontSize = 16.sp)
        }
    }
}
