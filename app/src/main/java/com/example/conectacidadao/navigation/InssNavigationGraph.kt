package com.example.conectacidadao.navigation

/**
 * Grafo de navegação do app Meu INSS.
 *
 * Modelo HÍBRIDO:
 *  - "Semente" (este arquivo): conhecemos antecipadamente a ESPINHA DORSAL DE
 *    DESCOBERTA, comum a todos os serviços. Cada passo descreve COMO reconhecer
 *    a tela (âncoras de texto) e QUAL a instrução para o cidadão.
 *  - "Aprendizado" (NavigationEngine): conforme o usuário navega, novas telas e
 *    transições reais são capturadas pela acessibilidade e anexadas ao grafo.
 *
 * A ideia central é dar MEMÓRIA ESTRUTURAL à IA: em vez de adivinhar o próximo
 * passo a cada tela, o app sabe em que nó o usuário está, qual é o próximo passo
 * esperado para o objetivo dele, e quando ele avançou ou retrocedeu no fluxo.
 *
 * ─────────────────────────────────────────────────────────────────────────────
 * ESPINHA DORSAL DE DESCOBERTA (refinamento da tarefa 15.5 — 2ª captura real)
 * ─────────────────────────────────────────────────────────────────────────────
 * A SEGUNDA captura no dispositivo real (`conecta_screenmap_v2.json`) corrigiu
 * um erro das âncoras anteriores: NÃO existe botão "Pesquisar"/"Pesquisas
 * recentes" na tela de busca. O overlay ficava preso em "toque em Pesquisar"
 * porque esse texto nunca aparecia — a tela nunca casava com o passo de busca.
 *
 * O que a captura mostra de fato:
 *  - Na tela "Mais Serviços" os serviços JÁ aparecem numa LISTA clicável
 *    ("Simular Aposentadoria", "Prova de Vida", "Carteira do Beneficiário",
 *    "Meus Benefícios", "Calendário de Pagamento", "Aposentadorias",
 *    "Benefícios por Incapacidade", "Benefícios Assistenciais",
 *    "Salário-Maternidade", ...). O acesso à busca é o link "Ir para a busca"
 *    no topo (NÃO um botão "Pesquisar").
 *  - A tela de BUSCA real casa por "Buscar Serviço" + "Mostrando N resultados".
 *
 * Por isso a espinha dorsal foi REPENSADA. O caminho PRINCIPAL deixa de obrigar
 * a busca no meio: o cidadão TOCA direto no item da lista em "Mais Serviços".
 *
 *   Passo 1: DASHBOARD      → "toque em 'Mais Serviços' aqui embaixo".
 *   Passo 2: MAIS_SERVICOS  → "toque em '<ITEM DA LISTA>' aqui na lista; se não
 *                             achar, toque na 🔎 busca no topo".
 *   Passo 3: <RESULTADO>    → conclusão acolhedora.
 *
 * A tela de BUSCA ([BUSCA_SERVICO]) continua registrada como NÓ RECONHECÍVEL
 * (âncoras "Buscar Serviço"/"Mostrando"), para que o motor também identifique a
 * tela quando o cidadão optar por usar a lupa — mas ela NÃO é mais um passo
 * OBRIGATÓRIO da sequência. Assim o overlay avança tanto ao tocar no item da
 * lista (passo 2 → resultado) quanto ao abrir a busca (tela reconhecida).
 *
 * O termo que o cidadão digitaria na busca ([InssGoal.searchTerm]) e o nome do
 * item na lista ([InssGoal.listItemLabel]) entram na INSTRUÇÃO do passo 2 — são
 * o que o cidadão VÊ/toca/digita, não âncoras de tela.
 *
 * ÂNCORAS REAIS (pacote `br.gov.dataprev.meuinss`, `conecta_screenmap_v2`):
 *  - Dashboard: "Serviços para você", "Meu Perfil", "Olá, <NOME>".
 *  - "Mais Serviços" (lista): "Destaques", "Mais Serviços", "Todos os Serviços"
 *    e itens exclusivos da lista ("Carteira do Beneficiário",
 *    "Calendário de Pagamento").
 *  - Busca: "Buscar Serviço", "Mostrando".
 *  - Prova de Vida: "Prova de Vida", "É o serviço para consultar a situação da
 *    prova de vida no benefício."
 *  - Extrato: "Extrato de Pagamento de Benefício", "Baixar Documento".
 *  - Perícia: "Benefício por Incapacidade", "Laudo Médico e Avaliação Social".
 *  - Aposentadoria: grupo "Aposentadorias"; serviço "Aposentadoria por Idade".
 *
 * Desambiguação de âncoras (o motor escolhe o nó de MAIOR matchScore):
 *  - DASHBOARD usa âncoras EXCLUSIVAS ("Serviços para você"/"Meu Perfil"), NUNCA
 *    "Mais Serviços" (que também é o título da tela MAIS_SERVICOS).
 *  - A tela de extrato casa por "Extrato de Pagamento de Benefício" (NÃO por
 *    "Extratos e Comprovantes", que também aparece no Dashboard e na lista
 *    "Mais Serviços").
 *
 * Estratégia de matching — OPÇÃO A (sem alterar o motor): o [NavigationEngine]
 * só passa TEXTOS visíveis a [ScreenNode.matches]; os `resourceId` capturados
 * ficam registrados em `resourceIdHints` apenas como DOCUMENTAÇÃO do sinal
 * estável de cada tela. A OPÇÃO B (casar por `resourceId`) fica como recomendação
 * futura.
 *
 * LACUNAS CONHECIDAS do mapa capturado:
 *  - LOGIN/gov.br: a captura começou com o usuário JÁ autenticado, então não há
 *    telas reais de login. As âncoras de login abaixo são conservadoras e seguem
 *    registradas como nós-semente (fora da espinha dorsal) para recaptura futura.
 */

/**
 * Objetivos (serviços) que o MVP cobre.
 *
 * @param id            id textual (vindo da IA/heurística)
 * @param label         rótulo amigável
 * @param searchTerm    termo que o cidadão DIGITA na busca de serviços do Meu INSS.
 *                      É usado na instrução (alternativa da 🔎) — não é âncora de
 *                      tela, o texto só existe depois que o cidadão digita.
 * @param listItemLabel nome REAL do item como aparece na LISTA clicável da tela
 *                      "Mais Serviços" (2ª captura). É o caminho PRINCIPAL: o
 *                      cidadão toca neste item. Também não é âncora de tela — é
 *                      o que ele VÊ e toca na lista.
 */
enum class InssGoal(
    val id: String,
    val label: String,
    val searchTerm: String,
    val listItemLabel: String
) {
    EXTRATO_PAGAMENTO("extrato", "Ver extrato de pagamento", "extrato de pagamento", "Extratos e Comprovantes"),
    AGENDAR_PERICIA("pericia", "Agendar perícia médica", "benefício por incapacidade", "Benefícios por Incapacidade"),
    PROVA_VIDA("prova_vida", "Fazer prova de vida", "prova de vida", "Prova de Vida"),
    APOSENTADORIA("aposentadoria", "Pedir aposentadoria", "aposentadoria", "Aposentadorias"),
    MATERNIDADE("maternidade", "Salário-maternidade", "salário-maternidade", "Salário-Maternidade"),
    ATUALIZAR_DADOS("atualizar_dados", "Atualizar dados cadastrais", "atualizar dados", "Atualização de Benefício"),
    CALENDARIO_PAGAMENTO("calendario", "Ver calendário de pagamento", "calendário de pagamento", "Calendário de Pagamento"),

    // Objetivo genérico: reconhecido, mas sem fluxo modelado (fallback da IA).
    GENERICO("inss_geral", "Resolver algo no INSS", "serviços", "Mais Serviços");

    companion object {
        fun fromId(id: String?): InssGoal =
            entries.firstOrNull { it.id == id } ?: GENERICO
    }
}

/**
 * Um nó de tela no grafo.
 *
 * @param id             identificador estável do nó (ex: "inss_dashboard")
 * @param friendlyName   nome legível para logs/contexto da IA
 * @param anchorsAll     TODAS estas âncoras (texto) precisam estar presentes (AND)
 * @param anchorsAny     PELO MENOS UMA destas âncoras (texto) precisa estar presente (OR)
 * @param isLogin        marca telas de autenticação (tratamento especial)
 * @param resourceIdHints `resourceId` estáveis observados nesta tela no mapa real.
 *                        É apenas DOCUMENTAÇÃO do sinal da tela (Opção A); o motor
 *                        atual não casa por resourceId. Útil para uma futura Opção B.
 */
data class ScreenNode(
    val id: String,
    val friendlyName: String,
    val anchorsAll: List<String> = emptyList(),
    val anchorsAny: List<String> = emptyList(),
    val isLogin: Boolean = false,
    val resourceIdHints: List<String> = emptyList()
) {
    /** Verifica se os textos visíveis na tela casam com a assinatura deste nó. */
    fun matches(screenTexts: List<String>): Boolean {
        if (anchorsAll.isEmpty() && anchorsAny.isEmpty()) return false
        val haystack = screenTexts.joinToString(" | ") { it.lowercase() }

        val allOk = anchorsAll.all { anchor ->
            haystack.contains(anchor.lowercase())
        }
        val anyOk = anchorsAny.isEmpty() || anchorsAny.any { anchor ->
            haystack.contains(anchor.lowercase())
        }
        return allOk && anyOk
    }

    /** Quantas âncoras casaram — usado para escolher o "melhor" nó quando há empate. */
    fun matchScore(screenTexts: List<String>): Int {
        val haystack = screenTexts.joinToString(" | ") { it.lowercase() }
        val allHits = anchorsAll.count { haystack.contains(it.lowercase()) }
        val anyHits = anchorsAny.count { haystack.contains(it.lowercase()) }
        return allHits + anyHits
    }
}

/**
 * Um passo dentro de um fluxo (objetivo).
 *
 * @param screenId    id do ScreenNode esperado nesse passo
 * @param instruction instrução acolhedora mostrada no overlay quando o usuário está neste passo
 */
data class FlowStep(
    val screenId: String,
    val instruction: String
)

object InssNavigationGraph {

    // ---------------------------------------------------------------------
    // 1) NÓS DE TELA CONHECIDOS (semente) — ÂNCORAS REAIS
    // ---------------------------------------------------------------------

    val LOGIN_ENTRAR = ScreenNode(
        id = "inss_login_entrar",
        friendlyName = "Login — Entrar com gov.br",
        // LACUNA: login não foi capturado (usuário já estava autenticado).
        // Âncoras conservadoras do fluxo público gov.br/Meu INSS. Fora da
        // espinha dorsal de descoberta (serve só para reconhecer a tela).
        anchorsAny = listOf("Entrar com gov.br", "Acessar sua conta", "Digite seu CPF"),
        isLogin = true
    )

    val LOGIN_CPF = ScreenNode(
        id = "inss_login_cpf",
        friendlyName = "Login — Informar CPF",
        // LACUNA: tela de CPF do login não capturada; âncoras conservadoras.
        anchorsAll = listOf("CPF"),
        anchorsAny = listOf("Continuar", "Próxima", "Avançar"),
        isLogin = true
    )

    val DASHBOARD = ScreenNode(
        id = "inss_dashboard",
        friendlyName = "Tela inicial (Dashboard) do Meu INSS",
        // Âncoras EXCLUSIVAS do dashboard. NÃO usamos "Mais Serviços" aqui (é o
        // título da tela MAIS_SERVICOS) nem "Extratos e Comprovantes" (reaproveitado
        // noutros lugares), para não haver colisão de nós na espinha dorsal.
        //
        // Removida "Novo Pedido": o mapa real mostra que ela ALSO aparece na tela
        // "Mais Serviços" (assim como "Simular Aposentadoria"/"Consultar Pedidos"),
        // então é AMBÍGUA e inflava o score do Dashboard em telas que não são o
        // Dashboard. Ficam só as âncoras de fato exclusivas desta tela.
        anchorsAny = listOf(
            "Serviços para você",
            "Meu Perfil"
        )
    )

    val MAIS_SERVICOS = ScreenNode(
        id = "inss_mais_servicos",
        friendlyName = "Lista 'Mais Serviços' (catálogo de serviços)",
        // Tela aberta pelo botão "Mais Serviços" do Dashboard. A 2ª captura mostra
        // que os serviços JÁ aparecem numa LISTA clicável aqui. Usamos âncoras
        // RICAS e majoritariamente EXCLUSIVAS desta tela (seções/itens que NÃO
        // existem no Dashboard): quanto mais casarem, maior o matchScore — assim,
        // na tela real (que também mostra alguns textos genéricos), MAIS_SERVICOS
        // vence o DASHBOARD pela especificidade. "Mais Serviços" (título) fica por
        // último na lista — é compartilhado com o botão do Dashboard, então sozinho
        // não deve ganhar do Dashboard.
        anchorsAny = listOf(
            "Destaques",
            "Todos os Serviços",
            "Carteira do Beneficiário",
            "Calendário de Pagamento",
            "Mais Serviços"
        ),
        resourceIdHints = listOf("primary_button_footer")
    )

    val BUSCA_SERVICO = ScreenNode(
        id = "inss_busca_servico",
        friendlyName = "Busca de serviços (Buscar Serviço)",
        // CORREÇÃO (2ª captura): a tela de busca real NÃO tem "Pesquisar" nem
        // "Pesquisas recentes" — ela mostra o título "Buscar Serviço" e o contador
        // "Mostrando N resultados". Era essa divergência que prendia o overlay em
        // "toque em Pesquisar": o texto nunca aparecia e a tela nunca casava.
        // Mantido como NÓ RECONHECÍVEL (para quando o cidadão usa a 🔎), mas fora
        // da sequência obrigatória dos fluxos.
        anchorsAny = listOf(
            "Buscar Serviço",
            "Mostrando"
        )
    )

    // ── EXTRATO DE PAGAMENTO (3ª captura `conecta_screenmap_v3`) ─────────────
    // A tela "Extratos e Comprovantes" é um GRUPO: lista vários extratos. É o
    // primeiro destino ao tocar no item da lista "Mais Serviços". Depois, o
    // cidadão toca em "Extrato de Pagamento de Benefício" e chega à tela de
    // RESULTADO (escolha de período).

    val EXTRATO_GRUPO = ScreenNode(
        id = "inss_extrato_grupo",
        friendlyName = "Extratos e Comprovantes (grupo)",
        // Âncora EXCLUSIVA: a frase longa só aparece nesta tela de grupo. O
        // título curto "Extratos" foi removido como âncora — ele é compartilhado
        // (Dashboard/Mais Serviços também o exibem) e apenas inflava o matchScore
        // sem agregar especificidade. Texto literal do mapa v3.
        anchorsAny = listOf(
            "Para quem deseja extratos de contribuições, pagamentos"
        )
    )

    val EXTRATO_PAGAMENTO_RESULTADO = ScreenNode(
        id = "inss_extrato_pagamento_resultado",
        friendlyName = "Extrato de Pagamento de Benefício (resultado)",
        // Âncora EXCLUSIVA: a frase "Escolha um período para buscar os
        // pagamentos" só aparece nesta tela de resultado. O título curto
        // "Extrato de Pagamento de Benefício" foi removido como âncora — ele
        // também aparece na tela de DADOS da perícia e noutros lugares, então
        // inflava o score sem exclusividade. NÃO usa "Baixar Documento"
        // (compartilhado com Calendário). Texto literal do mapa v3.
        anchorsAny = listOf(
            "Escolha um período para buscar os pagamentos"
        ),
        resourceIdHints = listOf("primary_button_footer")
    )

    // ── BENEFÍCIO POR INCAPACIDADE / PERÍCIA (3ª captura) ────────────────────
    // Refinamento da imprecisão anterior. O fluxo real tem TRÊS telas:
    //  1) GRUPO "Benefícios por Incapacidade" (lista de serviços de incapacidade)
    //  2) SERVIÇO "Benefício por Incapacidade" (explica as duas formas de perícia)
    //  3) DADOS do pedido ("Complete os dados para criar o pedido." / "Contato
    //     do Titular") — paramos aqui: NÃO instruímos a concluir/enviar o pedido.

    val PERICIA_GRUPO = ScreenNode(
        id = "inss_pericia_grupo",
        friendlyName = "Benefícios por Incapacidade (grupo)",
        // CORREÇÃO DO BUG DE MATCHING (overlay preso no grupo):
        // Usamos APENAS frases longas EXCLUSIVAS da tela de GRUPO, que NÃO
        // aparecem na tela de SERVIÇO. Removemos o título curto "Benefícios por
        // Incapacidade" como âncora: embora o plural não seja substring do
        // singular, títulos curtos inflam o matchScore e aproximam os scores dos
        // dois nós, aumentando o risco de o motor escolher o nó errado em
        // empates. A frase longa a seguir só existe nesta tela (grupo), portanto
        // garante que, na tela do SERVIÇO, PERICIA_GRUPO tenha score 0.
        // Texto literal do mapa v3 (respeitando acentuação).
        anchorsAny = listOf(
            "Para segurados do INSS incapacitados para o trabalho ou atividade habitual"
        )
    )

    val PERICIA_SERVICO = ScreenNode(
        id = "inss_pericia_servico",
        friendlyName = "Benefício por Incapacidade (serviço)",
        // CORREÇÃO DO BUG DE MATCHING: âncoras EXCLUSIVAS da tela de SERVIÇO,
        // frases longas que NÃO aparecem na tela de GRUPO. Não usamos mais o
        // título curto "Benefício por Incapacidade" (singular) — ele é fraco e
        // só servia de reforço. Com estas duas frases, na tela do SERVIÇO
        // PERICIA_SERVICO casa (score > 0) e PERICIA_GRUPO NÃO casa (score 0),
        // então o motor AVANÇA do grupo para o serviço. Texto literal do mapa v3.
        anchorsAny = listOf(
            "A perícia pode ser realizada de duas formas",
            "Durante o pedido, o próprio sistema informará se será necessário agendar uma perícia presencial"
        ),
        resourceIdHints = listOf("primary_button_footer")
    )

    val PERICIA_DADOS = ScreenNode(
        id = "inss_pericia_dados",
        friendlyName = "Perícia — Complete os dados / Contato do Titular",
        // Tela de preenchimento do pedido. Âncoras REAIS exclusivas deste passo.
        anchorsAny = listOf(
            "Complete os dados para criar o pedido",
            "Contato do Titular"
        ),
        resourceIdHints = listOf("field-celular", "field-email", "primary_button_footer")
    )

    // ── CALENDÁRIO DE PAGAMENTO (3ª captura) ─────────────────────────────────
    val CALENDARIO_RESULTADO = ScreenNode(
        id = "inss_calendario_resultado",
        friendlyName = "Calendário de Pagamento (resultado)",
        // Âncora EXCLUSIVA: a frase "consultar as datas de pagamento de um
        // benefício" só aparece nesta tela. O título curto "Calendário de
        // Pagamento" foi removido como âncora — ele é o próprio item da lista em
        // "Mais Serviços", então era compartilhado e inflava o score. Ação:
        // "Baixar Documento". Texto literal do mapa v3.
        anchorsAny = listOf(
            "consultar as datas de pagamento de um benefício"
        ),
        resourceIdHints = listOf("primary_button_footer")
    )

    val PROVA_VIDA_RESULTADO = ScreenNode(
        id = "inss_prova_vida_resultado",
        friendlyName = "Prova de Vida",
        // Tela do serviço Prova de Vida (resultado da busca). Texto fixo real.
        anchorsAny = listOf(
            "Prova de Vida",
            "É o serviço para consultar a situação da prova de vida no benefício."
        )
    )

    val APOSENTADORIA_RESULTADO = ScreenNode(
        id = "inss_aposentadoria_resultado",
        friendlyName = "Aposentadoria (grupo/serviço)",
        // 2ª captura: existe o GRUPO "Aposentadorias" e o serviço específico
        // "Aposentadoria por Idade Rural". Âncoras conservadoras a partir desses
        // títulos reais — cobrem tanto o grupo quanto a tela de um serviço de
        // aposentadoria por idade.
        anchorsAny = listOf(
            "Aposentadorias",
            "Aposentadoria por Idade"
        )
    )

    val MATERNIDADE_RESULTADO = ScreenNode(
        id = "inss_salario_maternidade",
        friendlyName = "Salário-Maternidade",
        // Bem representado no mapa: "Salário-Maternidade Urbano", "Informações do
        // Requerente", "Certidão de Nascimento".
        anchorsAny = listOf(
            "Salário-Maternidade Urbano",
            "Salário-Maternidade",
            "Certidão de Nascimento"
        ),
        resourceIdHints = listOf(
            "salmater-matricula",
            "salmater-data-nascimento",
            "salmater-data-registro",
            "salmater-data-atestado"
        )
    )

    val ATUALIZAR_DADOS_RESULTADO = ScreenNode(
        id = "inss_atualizar_dados",
        friendlyName = "Atualizar Dados (contato/endereço)",
        // Bem representado: "Atualizar Dados", "Informações de Contato",
        // "Confirmar atualização".
        anchorsAny = listOf(
            "Atualizar Dados",
            "Informações de Contato",
            "Confirmar atualização",
            "Deseja atualizar seus dados de contato?"
        ),
        resourceIdHints = listOf(
            "logradouro-end-principal",
            "municipio-end-principal",
            "uf-end-principal",
            "tel-telResidencial",
            "ddiCelular"
        )
    )

    /** Todos os nós-semente conhecidos. */
    val seedNodes: List<ScreenNode> = listOf(
        LOGIN_ENTRAR,
        LOGIN_CPF,
        DASHBOARD,
        MAIS_SERVICOS,
        BUSCA_SERVICO,
        EXTRATO_GRUPO,
        EXTRATO_PAGAMENTO_RESULTADO,
        PERICIA_GRUPO,
        PERICIA_SERVICO,
        PERICIA_DADOS,
        CALENDARIO_RESULTADO,
        PROVA_VIDA_RESULTADO,
        APOSENTADORIA_RESULTADO,
        MATERNIDADE_RESULTADO,
        ATUALIZAR_DADOS_RESULTADO
    )

    // ---------------------------------------------------------------------
    // 2) FLUXOS MODELADOS — ESPINHA DORSAL DE DESCOBERTA
    // ---------------------------------------------------------------------
    // Caminho PRINCIPAL (2ª captura): Dashboard → Mais Serviços (TOQUE no item
    // da lista; se não achar, 🔎 busca) → tela de resultado. A tela de BUSCA
    // ([BUSCA_SERVICO]) permanece como NÓ RECONHECÍVEL fora da sequência
    // obrigatória — quando o cidadão usa a lupa, o motor reconhece a tela mesmo
    // sem ela ser um passo do fluxo.

    /**
     * Monta a espinha dorsal de descoberta para um objetivo:
     *   Dashboard → Mais Serviços (toque no item OU 🔎) → tela de resultado.
     *
     * O passo de MAIS_SERVICOS cita DUAS formas, batendo com o que o cidadão vê:
     * o nome real do item na lista ([listItemLabel]) e, como alternativa, a lupa
     * de busca ([searchTerm]). Não há mais um passo OBRIGATÓRIO de "Pesquisar"
     * (que não existe na tela real).
     *
     * @param listItemLabel nome do item na lista "Mais Serviços" (toque principal)
     * @param searchTerm    termo da busca alternativa (quando o item não é achado)
     * @param resultStep    passo final com a tela de resultado e a conclusão
     */
    private fun discoveryBackbone(
        listItemLabel: String,
        searchTerm: String,
        resultStep: FlowStep
    ): List<FlowStep> = listOf(
        FlowStep(
            DASHBOARD.id,
            "Para isso, toque em 'Mais Serviços' aqui embaixo. 😊"
        ),
        FlowStep(
            MAIS_SERVICOS.id,
            "Toque em '$listItemLabel' aqui na lista. 👆 " +
                "Se não achar, toque na 🔎 busca no topo e digite '$searchTerm'."
        ),
        resultStep
    )

    // Cabeçalho comum (Dashboard → Mais Serviços) usado pelos fluxos que têm
    // MAIS de uma tela depois do catálogo (extrato e perícia da 3ª captura).
    private fun discoveryHead(
        listItemLabel: String,
        searchTerm: String
    ): List<FlowStep> = listOf(
        FlowStep(
            DASHBOARD.id,
            "Para isso, toque em 'Mais Serviços' aqui embaixo. 😊"
        ),
        FlowStep(
            MAIS_SERVICOS.id,
            "Toque em '$listItemLabel' aqui na lista. 👆 " +
                "Se não achar, toque na 🔎 busca no topo e digite '$searchTerm'."
        )
    )

    // EXTRATO_PAGAMENTO (3ª captura): Dashboard → Mais Serviços → grupo
    // "Extratos" → "Extrato de Pagamento de Benefício" (escolha de período).
    private val extratoFlow = discoveryHead(
        listItemLabel = InssGoal.EXTRATO_PAGAMENTO.listItemLabel,
        searchTerm = InssGoal.EXTRATO_PAGAMENTO.searchTerm
    ) + listOf(
        FlowStep(
            EXTRATO_GRUPO.id,
            "Toque em 'Extrato de Pagamento de Benefício'. 👆"
        ),
        FlowStep(
            EXTRATO_PAGAMENTO_RESULTADO.id,
            "Escolha o período e toque em 'Buscar' para ver seus pagamentos. 😊"
        )
    )

    // AGENDAR_PERICIA (3ª captura) — fluxo PRECISO de Benefício por Incapacidade.
    // Dashboard → Mais Serviços → grupo "Benefícios por Incapacidade" → serviço
    // "Benefício por Incapacidade" → dados do pedido (Contato do Titular).
    // IMPORTANTE: paramos em "Avançar" na tela de dados. NÃO modelamos passo de
    // Confirmar/Enviar — não instruímos o cidadão a CONCLUIR um pedido real.
    private val periciaFlow = discoveryHead(
        listItemLabel = InssGoal.AGENDAR_PERICIA.listItemLabel,
        searchTerm = InssGoal.AGENDAR_PERICIA.searchTerm
    ) + listOf(
        FlowStep(
            PERICIA_GRUPO.id,
            "Toque em 'Benefício por Incapacidade' para começar. 👆"
        ),
        FlowStep(
            PERICIA_SERVICO.id,
            "Vou te ajudar a pedir. O sistema vai dizer se precisa de perícia presencial. Toque para avançar. 😊"
        ),
        FlowStep(
            PERICIA_DADOS.id,
            "Confira seus dados de contato e toque em 'Avançar'. Estou com você. 😊"
        )
    )

    private val provaVidaFlow = discoveryBackbone(
        listItemLabel = InssGoal.PROVA_VIDA.listItemLabel,
        searchTerm = InssGoal.PROVA_VIDA.searchTerm,
        resultStep = FlowStep(
            PROVA_VIDA_RESULTADO.id,
            "✅ Chegamos na Prova de Vida! Toque aqui para ver a situação e seguir as orientações. Você conseguiu! 😊"
        )
    )

    private val aposentadoriaFlow = discoveryBackbone(
        listItemLabel = InssGoal.APOSENTADORIA.listItemLabel,
        searchTerm = InssGoal.APOSENTADORIA.searchTerm,
        resultStep = FlowStep(
            APOSENTADORIA_RESULTADO.id,
            "🎉 Aqui está a aposentadoria! Escolha a opção que combina com você e siga com calma. Estou aqui. 😊"
        )
    )

    private val maternidadeFlow = discoveryBackbone(
        listItemLabel = InssGoal.MATERNIDADE.listItemLabel,
        searchTerm = InssGoal.MATERNIDADE.searchTerm,
        resultStep = FlowStep(
            MATERNIDADE_RESULTADO.id,
            "🎉 Chegamos no salário-maternidade! Preencha os dados com calma. Você está indo muito bem! 😊"
        )
    )

    private val atualizarDadosFlow = discoveryBackbone(
        listItemLabel = InssGoal.ATUALIZAR_DADOS.listItemLabel,
        searchTerm = InssGoal.ATUALIZAR_DADOS.searchTerm,
        resultStep = FlowStep(
            ATUALIZAR_DADOS_RESULTADO.id,
            "🎉 Pronto! Aqui você atualiza seus dados. Confira e toque em 'Confirmar atualização'. 😊"
        )
    )

    // CALENDARIO_PAGAMENTO (3ª captura): Dashboard → Mais Serviços →
    // "Calendário de Pagamento" (baixar documento com as datas).
    private val calendarioFlow = discoveryBackbone(
        listItemLabel = InssGoal.CALENDARIO_PAGAMENTO.listItemLabel,
        searchTerm = InssGoal.CALENDARIO_PAGAMENTO.searchTerm,
        resultStep = FlowStep(
            CALENDARIO_RESULTADO.id,
            "Toque em 'Baixar Documento' para ver o calendário de pagamento. 😊"
        )
    )

    private val flows: Map<InssGoal, List<FlowStep>> = mapOf(
        InssGoal.EXTRATO_PAGAMENTO to extratoFlow,
        InssGoal.AGENDAR_PERICIA to periciaFlow,
        InssGoal.PROVA_VIDA to provaVidaFlow,
        InssGoal.APOSENTADORIA to aposentadoriaFlow,
        InssGoal.MATERNIDADE to maternidadeFlow,
        InssGoal.ATUALIZAR_DADOS to atualizarDadosFlow,
        InssGoal.CALENDARIO_PAGAMENTO to calendarioFlow
    )

    /** Retorna a sequência de passos modelada para um objetivo, ou lista vazia. */
    fun flowFor(goal: InssGoal): List<FlowStep> = flows[goal] ?: emptyList()

    /** True se o objetivo tem fluxo detalhado (não depende só da IA). */
    fun hasModeledFlow(goal: InssGoal): Boolean = flows.containsKey(goal)

    /** Busca um nó-semente pelo id. */
    fun nodeById(id: String): ScreenNode? = seedNodes.firstOrNull { it.id == id }
}
