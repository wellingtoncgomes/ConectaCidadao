# Requirements Document

## Introduction

O **Conecta Cidadão** é um aplicativo Android (Kotlin + Jetpack Compose, minSdk 24, targetSdk 35, idioma pt-BR) que ajuda cidadãos com baixa letramento digital (persona: adultos de 55 a 60 anos, como "Sueli" e "Alaíde") a usar o aplicativo Meu INSS. O Conecta Cidadão usa um Serviço de Acessibilidade do Android para ler os rótulos e textos dos elementos exibidos na tela do Meu INSS e apresenta uma faixa azul flutuante no topo da tela com orientação passo a passo, explicando o que cada botão faz antes do toque. Uma tela de conversa usa um modelo de inteligência artificial para traduzir o pedido em texto livre do cidadão em um objetivo de navegação.

O problema técnico central deste MVP é que a inteligência artificial não possui memória estrutural do Meu INSS: hoje ela tenta adivinhar o próximo passo em cada tela, o que é frágil, caro (uma chamada ao servidor a cada tela) e falha quando o cidadão volta uma tela. A solução é um grafo híbrido de navegação do Meu INSS, composto por uma semente conhecida dos fluxos principais somada a telas e transições aprendidas em tempo de execução por meio do Serviço de Acessibilidade. Um motor de navegação usa esse grafo para saber onde o cidadão está e qual o próximo passo esperado, detecta avanço e retrocesso, e aciona a inteligência artificial apenas como recurso de contingência quando a tela atual não corresponde ao passo esperado.

O escopo deste MVP é restrito ao aplicativo Meu INSS, com dois fluxos totalmente modelados — "extrato de pagamento" e "agendar perícia" — e demais objetivos reconhecidos, porém atendidos por contingência de inteligência artificial. O documento também inclui os entregáveis acadêmicos da disciplina de Empreendedorismo.

Este MVP também contempla o aprendizado de grafo dinâmico **local** (Nível 1 e Nível 2): o Conecta_App aprende telas e transições no próprio aparelho, persiste esse aprendizado no armazenamento interno e o realimenta na decisão de navegação para reduzir chamadas de inteligência artificial em caminhos recorrentes. O aprendizado **coletivo** ou crowd-sourced — envio do aprendizado a um servidor, agregação entre usuários e redistribuição do grafo (Nível 3) — está explicitamente **fora do escopo** deste MVP e fica registrado como evolução futura.

## Glossary

- **Conecta_App**: O aplicativo Android Conecta Cidadão como um todo, incluindo suas telas, serviços e estado global.
- **Accessibility_Service**: O Serviço de Acessibilidade do Android implementado em `StepGuideService.kt`, responsável por extrair informações dos elementos de interface do Meu INSS e alimentar o Navigation_Engine.
- **Navigation_Engine**: O motor de navegação implementado em `NavigationEngine.kt`, que mantém o objetivo atual e o índice do passo atual, avalia os textos de tela e decide a instrução a exibir, aprendendo telas e transições em tempo de execução.
- **Navigation_Graph**: O grafo híbrido de navegação do Meu INSS definido em `InssNavigationGraph.kt`, formado pela semente de telas e transições conhecidas somada às telas e transições aprendidas em tempo de execução.
- **Screen_Node**: Um nó do Navigation_Graph que representa uma tela do Meu INSS, identificado por textos-âncora.
- **Flow_Step**: Um passo ordenado de um fluxo modelado, contendo uma instrução empática e o nó de tela esperado.
- **Inss_Goal**: O objetivo de navegação do cidadão, representado pelo enum `InssGoal` (por exemplo, `EXTRATO_PAGAMENTO`, `AGENDAR_PERICIA`, `APOSENTADORIA`, `PROVA_VIDA`, `ATUALIZAR_DADOS`, `MATERNIDADE`).
- **Nav_Decision**: O resultado da avaliação do Navigation_Engine, contendo a instrução, o indicador `needsAi`, o nó correspondente e o movimento detectado.
- **Movement**: A classificação do deslocamento do cidadão entre telas, com os valores `ON_TRACK`, `ADVANCED`, `WENT_BACK` e `UNKNOWN_SCREEN`.
- **Overlay**: A faixa azul flutuante exibida no topo da tela sobre o Meu INSS, que apresenta a instrução atual ao cidadão.
- **Chat_Screen**: A tela de conversa do Conecta_App onde o cidadão descreve em texto livre o que deseja fazer.
- **Ai_Service**: O serviço de inteligência artificial acessado via `ApiService.kt` (Retrofit), configurável entre VPS própria com Ollama (API compatível com OpenAI, modelo `qwen2.5:3b`) e Groq (modelos `llama-3.3-70b` / `llama-3.1-8b`).
- **Global_State**: O estado global do aplicativo definido em `GlobalState.kt`, que sincroniza o objetivo com o Navigation_Engine, faz a correspondência de pacotes de aplicativos governamentais e mantém o histórico de navegação.
- **Onboarding_Permissao**: A sequência de telas que explica e solicita as permissões de Serviço de Acessibilidade e de sobreposição de tela.
- **Tela_Transparencia**: A tela de boas-vindas que explica em linguagem simples o que o Accessibility_Service faz e o que não faz, para obter consentimento informado antes da solicitação de permissão.
- **Neto_Virtual**: O tom de comunicação do Conecta_App: acolhedor, paciente e em linguagem simples, sem termos técnicos.
- **Business_Model_Canvas**: O documento final do Business Model Canvas (versão 2) em markdown, entregável acadêmico da disciplina.
- **Landing_Page**: A página de apresentação estática (HTML/CSS/JS), entregável acadêmico da disciplina.
- **Prototipo_SVG**: Os protótipos de tela em formato SVG importáveis no Figma, entregável acadêmico da disciplina.
- **Atendimento_Presencial**: A orientação para procurar atendimento presencial (CRAS ou INSS) quando a tarefa não puder ser concluída pelo Conecta_App.
- **Modo_Exploracao**: O modo de mapeamento do Conecta_App que, quando ativado, faz o Accessibility_Service registrar as telas e transições reais observadas nos aplicativos governamentais, com o objetivo de capturar as âncoras reais do Meu INSS.
- **Screen_Mapper**: O componente do Conecta_App que coordena a captura, o armazenamento e a exportação das telas e transições observadas durante o Modo_Exploracao.
- **Registro_De_Tela**: O registro de uma tela observada durante o Modo_Exploracao, contendo o nome do pacote, a assinatura da tela, a lista de textos visíveis e a lista de elementos clicáveis.
- **Transicao_De_Tela**: O registro de um deslocamento observado de uma tela de origem para uma tela de destino durante o Modo_Exploracao, incluindo o elemento tocado quando identificável.
- **Mapa_De_Navegacao**: O conjunto estruturado de Registros_De_Tela e Transicoes_De_Tela coletado pelo Screen_Mapper e exportado em formato JSON para permitir a regeneração dos nós-semente e dos fluxos do Navigation_Graph.
- **Grafo_Aprendido**: O conjunto de telas aprendidas (indexadas por assinatura) e de transições aprendidas com suas contagens, acumulado pelo Navigation_Engine em tempo de execução no próprio aparelho, sem conteúdo sensível.
- **Transicao_Aprendida**: Uma transição entre duas telas aprendida pelo Navigation_Engine a partir da observação do deslocamento do cidadão, com uma contagem de ocorrências associada.
- **Limiar_De_Confianca**: O número mínimo de ocorrências observadas que uma Transicao_Aprendida deve atingir para ser considerada confiável pelo Navigation_Engine ao orientar o próximo passo.
- **Learned_Graph_Store**: O componente do Conecta_App responsável por persistir, carregar e limpar o Grafo_Aprendido no armazenamento interno do aplicativo.

## Requirements

### Requisito 1: Consentimento informado e transparência

**História de Usuário:** Como cidadão com baixa letramento digital, quero entender em linguagem simples o que o aplicativo faz com a minha tela antes de conceder permissões, para confiar no aplicativo e dar um consentimento informado.

#### Critérios de Aceitação

1. WHEN o Conecta_App é aberto pela primeira vez, THE Conecta_App SHALL exibir a Tela_Transparencia antes de solicitar qualquer permissão.
2. THE Tela_Transparencia SHALL descrever em linguagem simples que o Accessibility_Service lê apenas rótulos e textos dos botões e elementos de interface para orientar o cidadão.
3. THE Tela_Transparencia SHALL informar que o Conecta_App não lê senhas, não lê o CPF digitado, não lê dados bancários e não armazena dados pessoais.
4. THE Tela_Transparencia SHALL informar que o Conecta_App não solicita a senha do Gov.br.
5. WHEN o cidadão confirma o consentimento na Tela_Transparencia, THE Conecta_App SHALL prosseguir para o Onboarding_Permissao.
6. WHILE o consentimento não foi confirmado na Tela_Transparencia, THE Conecta_App SHALL impedir o início do Onboarding_Permissao.

### Requisito 2: Onboarding de permissões com estados de sucesso

**História de Usuário:** Como cidadão com baixa letramento digital, quero ser guiado passo a passo para ativar as permissões necessárias e ver quando cada uma foi concedida, para saber que o aplicativo está pronto para me ajudar.

#### Critérios de Aceitação

1. THE Onboarding_Permissao SHALL explicar em linguagem simples a finalidade da permissão de Serviço de Acessibilidade.
2. THE Onboarding_Permissao SHALL explicar em linguagem simples a finalidade da permissão de sobreposição de tela.
3. WHEN o cidadão solicita ativar uma permissão, THE Conecta_App SHALL abrir a tela de configuração do sistema correspondente à permissão.
4. WHEN a permissão de Serviço de Acessibilidade está concedida, THE Onboarding_Permissao SHALL exibir um estado de sucesso para a permissão de Serviço de Acessibilidade.
5. WHEN a permissão de sobreposição de tela está concedida, THE Onboarding_Permissao SHALL exibir um estado de sucesso para a permissão de sobreposição de tela.
6. WHILE qualquer permissão necessária não estiver concedida, THE Conecta_App SHALL indicar quais permissões ainda faltam.
7. WHEN todas as permissões necessárias estão concedidas, THE Conecta_App SHALL habilitar o acesso à Chat_Screen.

### Requisito 3: Tradução do pedido em texto livre para um objetivo

**História de Usuário:** Como cidadão com baixa letramento digital, quero descrever com minhas próprias palavras o que preciso resolver, para que o aplicativo entenda o meu objetivo sem que eu precise conhecer os nomes dos serviços.

#### Critérios de Aceitação

1. THE Chat_Screen SHALL permitir que o cidadão descreva em texto livre o que deseja fazer no Meu INSS.
2. WHEN o cidadão envia uma mensagem na Chat_Screen, THE Ai_Service SHALL traduzir a mensagem em um Inss_Goal.
3. WHEN o Ai_Service retorna um Inss_Goal, THE Conecta_App SHALL registrar o objetivo chamando `Global_State.setGoal` com o identificador de intenção e o resumo.
4. WHEN `Global_State.setGoal` é chamado, THE Global_State SHALL sincronizar o Inss_Goal com o Navigation_Engine.
5. IF o Ai_Service não consegue identificar um Inss_Goal correspondente, THEN THE Chat_Screen SHALL pedir ao cidadão, em linguagem simples, que descreva o pedido de outra forma.
6. THE Chat_Screen SHALL reconhecer os objetivos `EXTRATO_PAGAMENTO`, `AGENDAR_PERICIA`, `APOSENTADORIA`, `PROVA_VIDA`, `ATUALIZAR_DADOS` e `MATERNIDADE`.

### Requisito 4: Decisão de navegação a partir do grafo

**História de Usuário:** Como cidadão com baixa letramento digital, quero receber a orientação certa para a tela em que estou, para avançar na tarefa sem depender de uma resposta de inteligência artificial a cada passo.

#### Critérios de Aceitação

1. WHEN o Accessibility_Service extrai os textos da tela atual, THE Accessibility_Service SHALL fornecer esses textos ao Navigation_Engine.
2. WHEN o Navigation_Engine avalia os textos da tela, THE Navigation_Engine SHALL retornar uma Nav_Decision contendo a instrução, o indicador de necessidade de inteligência artificial, o nó correspondente e o Movement.
3. WHERE a tela atual corresponde ao Flow_Step esperado do Inss_Goal atual, THE Navigation_Engine SHALL retornar a instrução empática do Flow_Step sem acionar o Ai_Service.
4. THE Navigation_Engine SHALL classificar o Movement como `ON_TRACK`, `ADVANCED`, `WENT_BACK` ou `UNKNOWN_SCREEN`.
5. WHEN o cidadão escolhe o objetivo `EXTRATO_PAGAMENTO`, THE Navigation_Engine SHALL conduzir o cidadão pelos Flow_Steps ordenados do fluxo de extrato de pagamento.
6. WHEN o cidadão escolhe o objetivo `AGENDAR_PERICIA`, THE Navigation_Engine SHALL conduzir o cidadão pelos Flow_Steps ordenados do fluxo de agendamento de perícia.

### Requisito 5: Aprendizado do grafo em tempo de execução

**História de Usuário:** Como mantenedor do Conecta Cidadão, quero que o aplicativo descubra telas e transições reais do Meu INSS durante o uso, para ampliar o mapa de navegação sem depender de um mapa pré-existente.

#### Critérios de Aceitação

1. WHEN o Navigation_Engine recebe os textos de uma tela ainda não presente no Navigation_Graph, THE Navigation_Engine SHALL registrar a tela como um Screen_Node aprendido a partir de sua assinatura.
2. WHEN o cidadão transita de uma tela para outra, THE Navigation_Engine SHALL registrar a transição entre os Screen_Nodes correspondentes.
3. THE Navigation_Engine SHALL incluir a quantidade de transições aprendidas no contexto estruturado destinado ao Ai_Service.
4. THE Global_State SHALL manter o histórico de navegação com no máximo 15 entradas.

### Requisito 6: Contingência de inteligência artificial com contexto estruturado

**História de Usuário:** Como cidadão com baixa letramento digital, quero que o aplicativo me oriente mesmo em telas que ele ainda não conhece, para não ficar sem ajuda em nenhum momento.

#### Critérios de Aceitação

1. IF a tela atual não corresponde ao Flow_Step esperado do Inss_Goal atual, THEN THE Navigation_Engine SHALL indicar na Nav_Decision que a inteligência artificial é necessária.
2. WHEN a Nav_Decision indica que a inteligência artificial é necessária, THE Accessibility_Service SHALL chamar o Ai_Service com o contexto estruturado.
3. THE Navigation_Engine SHALL compor o contexto estruturado com o objetivo atual, o passo esperado, a tela atual, a quantidade de transições aprendidas e a indicação de Movement.
4. THE Accessibility_Service SHALL respeitar um intervalo mínimo de 5000 milissegundos entre chamadas consecutivas ao Ai_Service.
5. WHEN o Ai_Service retorna uma orientação, THE Overlay SHALL exibir a orientação recebida ao cidadão.
6. IF o Ai_Service está indisponível, THEN THE Overlay SHALL exibir uma mensagem de contingência local sem interromper o funcionamento do Conecta_App.
7. WHERE a configuração `USE_VPS` está ativa, THE Ai_Service SHALL usar a VPS própria com o modelo `qwen2.5:3b`; caso contrário, THE Ai_Service SHALL usar o Groq.
8. IF uma chamada ao Ai_Service falha durante a conversa, THEN THE Ai_Service SHALL repetir a chamada com recuo exponencial dentro do limite de 60 segundos.

### Requisito 7: Exibição da faixa azul (Overlay)

**História de Usuário:** Como cidadão com baixa letramento digital, quero ver uma única orientação clara no alto da tela do Meu INSS, para saber exatamente o que fazer em seguida.

#### Critérios de Aceitação

1. WHILE o Conecta_App está orientando um Inss_Goal, THE Overlay SHALL exibir uma única instrução por vez no topo da tela sobre o Meu INSS.
2. THE Overlay SHALL explicar o que o próximo botão faz antes do toque.
3. THE Overlay SHALL fornecer um controle para o cidadão dispensar a faixa azul.
4. WHEN o cidadão dispensa o Overlay, THE Overlay SHALL deixar de ser exibido sobre o Meu INSS.
5. THE Overlay SHALL apresentar alvos de toque com no mínimo 48 dp.

### Requisito 8: Tom de comunicação do neto virtual

**História de Usuário:** Como cidadão com baixa letramento digital, quero receber mensagens acolhedoras e sem termos técnicos, para me sentir tranquilo ao usar o aplicativo.

#### Critérios de Aceitação

1. THE Conecta_App SHALL apresentar todas as orientações ao cidadão em linguagem simples, sem termos técnicos.
2. WHEN o Movement é classificado como `WENT_BACK`, THE Overlay SHALL exibir uma mensagem tranquilizadora que reconhece o retorno à tela anterior.
3. THE Chat_Screen SHALL se comunicar no tom do Neto_Virtual, acolhedor e paciente.
4. THE Conecta_App SHALL apresentar toda a interface e todas as mensagens em português do Brasil.

### Requisito 9: Proteção de dados pessoais (LGPD)

**História de Usuário:** Como cidadão com baixa letramento digital, quero ter certeza de que meus dados sensíveis não são capturados pelo aplicativo, para usar o Meu INSS com segurança.

#### Critérios de Aceitação

1. THE Accessibility_Service SHALL ler apenas os rótulos e textos dos botões e elementos de interface necessários para orientar o cidadão.
2. IF um elemento de interface contém senha, CPF digitado, dados bancários ou dados pessoais sensíveis, THEN THE Accessibility_Service SHALL descartar esse conteúdo sem armazená-lo nem transmiti-lo.
3. THE Conecta_App SHALL restringir a correspondência de pacotes aos aplicativos governamentais definidos em `Global_State`.
4. THE Conecta_App SHALL manter o funcionamento sem solicitar a senha do Gov.br em nenhuma tela.

### Requisito 10: Encaminhamento ao atendimento presencial

**História de Usuário:** Como cidadão com baixa letramento digital, quero ser orientado a procurar ajuda presencial quando a tarefa não puder ser concluída pelo aplicativo, para não ficar sem solução.

#### Critérios de Aceitação

1. IF a tarefa do Inss_Goal atual não pode ser concluída pelo Conecta_App, THEN THE Conecta_App SHALL orientar o cidadão a procurar Atendimento_Presencial no CRAS ou no INSS.
2. THE orientação de Atendimento_Presencial SHALL ser apresentada no tom do Neto_Virtual, acolhedor e sem termos técnicos.

### Requisito 11: Resiliência da experiência de orientação

**História de Usuário:** Como cidadão com baixa letramento digital, quero que o aplicativo continue funcionando mesmo quando a inteligência artificial estiver fora do ar, para não perder a orientação no meio da tarefa.

#### Critérios de Aceitação

1. IF o Ai_Service está indisponível e a tela atual corresponde a um Flow_Step conhecido, THEN THE Navigation_Engine SHALL exibir a instrução do Flow_Step a partir do Navigation_Graph.
2. IF o Ai_Service está indisponível e a tela atual é desconhecida, THEN THE Overlay SHALL exibir uma mensagem de contingência local que orienta o cidadão a aguardar ou procurar Atendimento_Presencial.
3. WHEN ocorre uma falha ao obter orientação, THE Conecta_App SHALL continuar em funcionamento sem travar.

### Requisito 12: Entregável acadêmico — Business Model Canvas

**História de Usuário:** Como estudante da disciplina de Empreendedorismo, quero um Business Model Canvas finalizado em markdown, para entregar o documento final do projeto.

#### Critérios de Aceitação

1. THE Business_Model_Canvas SHALL ser um documento em markdown que reflete a versão 2 do Business Model Canvas.
2. THE Business_Model_Canvas SHALL definir os 9 blocos do modelo.
3. THE Business_Model_Canvas SHALL marcar o status de cada item como VAL, HIP ou LAC.
4. THE Business_Model_Canvas SHALL incorporar os 5 ajustes de coerência.
5. THE Business_Model_Canvas SHALL registrar as 4 hipóteses de risco.
6. THE Business_Model_Canvas SHALL apresentar as opções de receita A, B e C.

### Requisito 13: Entregável acadêmico — Landing page

**História de Usuário:** Como estudante da disciplina de Empreendedorismo, quero uma landing page estática, para apresentar o projeto publicamente como parte da entrega.

#### Critérios de Aceitação

1. THE Landing_Page SHALL ser uma página estática construída com HTML, CSS e JavaScript.
2. THE Landing_Page SHALL apresentar o problema atendido pelo Conecta Cidadão.
3. THE Landing_Page SHALL apresentar a solução como um aplicativo que guia o toque na tela real do Meu INSS.
4. THE Landing_Page SHALL apresentar a persona do projeto.
5. THE Landing_Page SHALL apresentar uma chamada para ação.

### Requisito 14: Entregável acadêmico — Protótipos SVG

**História de Usuário:** Como estudante da disciplina de Empreendedorismo, quero protótipos de tela em SVG importáveis no Figma, para apresentar o desenho das telas principais na entrega.

#### Critérios de Aceitação

1. THE Prototipo_SVG SHALL ser fornecido em formato SVG importável no Figma.
2. THE Prototipo_SVG SHALL incluir a tela de boas-vindas e transparência.
3. THE Prototipo_SVG SHALL incluir a tela de onboarding de permissões.
4. THE Prototipo_SVG SHALL incluir a Chat_Screen com o Neto_Virtual.
5. THE Prototipo_SVG SHALL incluir a faixa azul sobre o Meu INSS.

### Requisito 15: Modo Exploração — ativação e escopo

**História de Usuário:** Como mantenedor do Conecta Cidadão, quero ativar um modo de mapeamento que capture as telas e transições reais do Meu INSS, para substituir as âncoras adivinhadas do grafo-semente por âncoras reais.

#### Critérios de Aceitação

1. WHILE o Modo_Exploracao está ativo, THE Accessibility_Service SHALL registrar as telas e transições observadas nos aplicativos governamentais definidos em Global_State.
2. THE Conecta_App SHALL oferecer um controle de ativação do Modo_Exploracao em formato de switch visível em uma tela de ajustes.
3. WHERE `BuildConfig.DEBUG` está ativo, THE Conecta_App SHALL disponibilizar a ativação do Modo_Exploracao como opção de desenvolvedor.
4. WHILE o Modo_Exploracao está desativado, THE Conecta_App SHALL manter o comportamento de orientação com grafo-primeiro e contingência de inteligência artificial inalterado.
5. THE Modo_Exploracao SHALL operar utilizando apenas as permissões de Serviço de Acessibilidade e de sobreposição de tela já concedidas, sem solicitar novas permissões.

### Requisito 16: Modo Exploração — captura da árvore de telas

**História de Usuário:** Como mantenedor do Conecta Cidadão, quero capturar a árvore real de telas e transições durante a navegação, para reconstruir o mapa de navegação do Meu INSS a partir de dados reais.

#### Critérios de Aceitação

1. WHILE o Modo_Exploracao está ativo, WHEN o Accessibility_Service observa uma tela de um aplicativo governamental, THE Screen_Mapper SHALL registrar um Registro_De_Tela contendo o nome do pacote, a assinatura da tela, a lista de textos visíveis e a lista de elementos clicáveis com o texto, o resourceId e o className disponíveis.
2. WHILE o Modo_Exploracao está ativo, WHEN o cidadão transita de uma tela de origem para uma tela de destino, THE Screen_Mapper SHALL registrar uma Transicao_De_Tela da tela de origem para a tela de destino.
3. WHERE o elemento tocado na transição é identificável, THE Screen_Mapper SHALL incluir o elemento tocado no Registro da Transicao_De_Tela.
4. IF uma tela observada possui a mesma assinatura de um Registro_De_Tela já existente no Mapa_De_Navegacao, THEN THE Screen_Mapper SHALL reutilizar o Registro_De_Tela existente sem criar um registro duplicado.
5. WHEN uma Transicao_De_Tela já registrada é observada novamente, THE Screen_Mapper SHALL incrementar a contagem de ocorrências da Transicao_De_Tela correspondente.

### Requisito 17: Modo Exploração — privacidade (LGPD)

**História de Usuário:** Como cidadão com baixa letramento digital, quero ter certeza de que o modo de mapeamento não grava meus dados sensíveis, para usar o Meu INSS com segurança mesmo durante a captura.

#### Critérios de Aceitação

1. WHILE o Modo_Exploracao está ativo, IF um elemento de interface contém senha, CPF digitado ou dados bancários, THEN THE Screen_Mapper SHALL descartar esse conteúdo conforme o SensitiveDataFilter sem gravá-lo no Mapa_De_Navegacao.
2. WHERE uma tela observada contém um campo sensível, THE Screen_Mapper SHALL registrar a presença do campo sensível no Registro_De_Tela sem gravar o valor digitado.

### Requisito 18: Modo Exploração — exportação do mapa

**História de Usuário:** Como mantenedor do Conecta Cidadão, quero exportar o mapa capturado em um formato estruturado e inspecioná-lo em tempo real, para regenerar os nós-semente e os fluxos do grafo com âncoras reais.

#### Critérios de Aceitação

1. WHEN o Screen_Mapper captura dados durante o Modo_Exploracao, THE Screen_Mapper SHALL exportar o Mapa_De_Navegacao em formato JSON para um arquivo no diretório de arquivos externos do Conecta_App.
2. THE Screen_Mapper SHALL gravar o arquivo do Mapa_De_Navegacao sem exigir permissão de armazenamento adicional.
3. WHEN o Screen_Mapper registra um Registro_De_Tela ou uma Transicao_De_Tela, THE Screen_Mapper SHALL emitir o registro no Logcat sob a tag fixa `CONECTA_MAP`.
4. THE Mapa_De_Navegacao exportado SHALL estruturar os Registros_De_Tela com suas âncoras candidatas e as Transicoes_De_Tela entre os Registros_De_Tela, de forma a permitir a regeneração dos nós-semente e dos fluxos do Navigation_Graph.

### Requisito 19: Persistência do grafo aprendido (aprendizado local)

**História de Usuário:** Como cidadão com baixa letramento digital, quero que o aplicativo lembre dos caminhos que já aprendeu comigo no meu próprio aparelho, para me orientar melhor nas próximas vezes sem recomeçar do zero.

#### Critérios de Aceitação

1. WHEN o Grafo_Aprendido é atualizado durante o uso, THE Navigation_Engine SHALL persistir o Grafo_Aprendido no armazenamento interno do Conecta_App por meio do Learned_Graph_Store.
2. WHEN o Accessibility_Service é iniciado, THE Conecta_App SHALL carregar o Grafo_Aprendido previamente persistido por meio do Learned_Graph_Store.
3. IF nenhum Grafo_Aprendido persistido existe no armazenamento interno, THEN THE Learned_Graph_Store SHALL iniciar o Grafo_Aprendido vazio.
4. WHERE o Grafo_Aprendido recebe atualizações frequentes, THE Learned_Graph_Store SHALL persistir as alterações de forma agrupada em intervalos de no máximo 5000 milissegundos para evitar uma gravação por evento.
5. THE Learned_Graph_Store SHALL persistir o Grafo_Aprendido usando apenas as assinaturas normalizadas de tela compostas por textos de 2 a 40 caracteres, sem conteúdo descartado pelo SensitiveDataFilter.
6. THE Grafo_Aprendido persistido SHALL excluir senha, CPF digitado e dados bancários.
7. THE Conecta_App SHALL oferecer um controle para limpar o Grafo_Aprendido persistido.
8. WHEN o cidadão aciona o controle de limpar o Grafo_Aprendido, THE Learned_Graph_Store SHALL remover o Grafo_Aprendido persistido do armazenamento interno e reiniciar o Grafo_Aprendido vazio.

### Requisito 20: Realimentação da decisão por transições aprendidas (confiança)

**História de Usuário:** Como cidadão com baixa letramento digital, quero que o aplicativo use o que já aprendeu nas telas que ainda não estão mapeadas, para me orientar mais rápido e depender menos da inteligência artificial nos caminhos repetidos.

#### Critérios de Aceitação

1. WHERE a tela atual não corresponde a nenhum Flow_Step do Inss_Goal atual E existe uma Transicao_Aprendida a partir da tela atual com contagem maior ou igual ao Limiar_De_Confianca, THE Navigation_Engine SHALL orientar o próximo passo com base na Transicao_Aprendida antes de acionar o Ai_Service.
2. THE Navigation_Engine SHALL considerar uma Transicao_Aprendida confiável somente quando a contagem de ocorrências da Transicao_Aprendida for maior ou igual ao Limiar_De_Confianca.
3. IF a tela atual não corresponde a nenhum Flow_Step do Inss_Goal atual E nenhuma Transicao_Aprendida a partir da tela atual atinge o Limiar_De_Confianca, THEN THE Navigation_Engine SHALL indicar na Nav_Decision que a inteligência artificial é necessária com o contexto estruturado.
4. WHERE a tela atual corresponde a um Flow_Step do Inss_Goal atual, THE Navigation_Engine SHALL retornar a instrução do Flow_Step da semente com prioridade sobre qualquer Transicao_Aprendida.
5. WHILE o Conecta_App orienta caminhos recorrentes cobertos por Transicoes_Aprendidas confiáveis, THE Navigation_Engine SHALL reduzir a frequência de chamadas ao Ai_Service em relação ao comportamento sem realimentação de aprendizado.
