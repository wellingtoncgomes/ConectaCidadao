# Business Model Canvas — Conecta Cidadão (versão 2)

**Projeto:** Conecta Cidadão — aplicativo Android que guia o toque na tela real do Meu INSS por meio de um serviço de acessibilidade, para pessoas com baixa familiaridade digital.
**Público-alvo (persona):** Sueli / Alaíde, 55–60 anos, adulta brasileira com baixa familiaridade digital, que hoje depende de familiares para resolver serviços do INSS.
**Natureza do documento:** entregável acadêmico da disciplina de Empreendedorismo. Reflete a **versão 2** do Business Model Canvas.

---

## Legenda de status

Cada item dos blocos recebe um marcador que indica seu grau de evidência:

| Status | Significado |
|--------|-------------|
| **VAL** | Validado — há evidência que sustenta a afirmação. |
| **HIP** | Hipótese — plausível, mas ainda sem evidência; precisa ser testado. |
| **LAC** | Lacuna — ponto reconhecido como não desenvolvido ou não investigado ainda. |

---

## Os 5 ajustes de coerência (v1 → v2)

Esta versão corrige incoerências identificadas na versão 1 do canvas. Cada linha mostra o que mudou e por quê.

| # | Tema | Versão 1 | Versão 2 (ajuste de coerência) |
|---|------|----------|--------------------------------|
| 1 | **Mercado** | 160 mi / 35 mi / 2,5 mi, sem fonte. | TAM 160 mi mantido; SAM de 14 a 32 mi e SOM de 70 a 160 mil licenças, agora com fontes e premissas explícitas (PNAD TIC, Inaf, base Android). |
| 2 | **Receita** | Marcada como "validada B2C" sem evidência. | Receita rebaixada a **hipótese**, com três alternativas de pagador a testar (opções A, B e C). |
| 3 | **Canais** | WhatsApp bot e PWA como canais principais. | **App Android é o canal principal**: guiar o toque exige serviço de acessibilidade, e WhatsApp/PWA não sobrepõem telas. WhatsApp passa a ser porta de entrada e suporte. |
| 4 | **Usuário vs. pagador** | Usuário = pagador. | Papéis **separados**: usuário final, pagador candidato (familiar) e parceiro institucional (Prefeitura). |
| 5 | **Concorrência** | "Nenhum concorrente". | A **Helô** (assistente de IA do próprio Meu INSS, desde 2026) entra no mapa; o diferencial a validar é **guiar o toque na tela real**. |

---

## Os 9 blocos do Business Model Canvas

### 1. Segmentos de clientes

- Usuário final: adultos brasileiros com baixa familiaridade digital. **(VAL)**
- Pagador candidato: familiar que ajuda hoje. **(HIP)**
- Institucional: Prefeitura e CRAS. **(HIP)**

**Dimensionamento de mercado:**

| Nível | Valor | Base / premissa |
|-------|-------|-----------------|
| TAM | 160 mi | 29% dos brasileiros de 15–64 anos são analfabetos funcionais (Inaf 2024). |
| SAM | 14–32 mi | Recorte por baixa familiaridade digital e acesso (PNAD TIC, Inaf, base Android). |
| SOM | 70–160 mil licenças em 3 anos | ~0,5% do SAM, a validar. |

### 2. Proposta de valor

- Orientação integrada, do serviço certo até a conclusão. **(VAL)**
- Menos medo: explica antes do clique. **(VAL)**
- Autonomia: menos dependência de terceiros. **(VAL)**
- Funciona sobre o app existente, sem mudança no governo. **(HIP)**

A IA atua como um **filho/neto virtual em tempo real**, num arco **Descobrir → Concluir → Ganhar autonomia**. Ela lê a tela pelo serviço de acessibilidade e desenha a orientação por cima, **sem API nem integração com o INSS**.

**Preço dessa vantagem:** se o Meu INSS mudar as telas, os fluxos precisam ser atualizados — por isso a curadoria é uma atividade-chave.

**Âncora (dados):** 25% dos brasileiros de 15–64 anos têm baixo desempenho digital; 51% dos adultos de 50–64 anos são analfabetos funcionais (Inaf 2024).

### 3. Canais **(HIP)**

- App Android (chat e guia na própria tela).
- Cartaz com QR Code em CRAS e postos.
- WhatsApp (entrada e suporte).

**Jornada:** Descoberta (QR/indicação) → Configuração (2 permissões: acessibilidade e sobreposição) → Uso (chat + faixa azul) → Suporte (WhatsApp/presencial).

> O iOS não oferece equivalente direto à sobreposição: começamos pelo Android (a confirmar).

### 4. Relacionamento com o cliente **(HIP)**

Autoatendimento guiado em tom de neto. Três princípios:

1. Tom de neto.
2. Nunca pede a senha do Gov.br.
3. Sabe passar a vez: encaminha ao atendimento presencial quando necessário.

### 5. Fontes de receita **(HIP)**

Licença anual de acesso paga por familiar ou cidadão. Alternativas: licença institucional e taxa por serviço. (Detalhamento nas opções A, B e C abaixo.)

### 6. Recursos-chave **(HIP)**

- Motor de IA (LLM) em servidor próprio (modelo pequeno na POC; API de modelo maior como alternativa).
- Serviço de acessibilidade e guia sobreposto.
- Dicionário de termos técnicos traduzidos para termos populares.

### 7. Atividades-chave **(HIP)**

- Mapear e atualizar os fluxos do Meu INSS a cada mudança de tela.
- Traduzir termos burocráticos.
- Monitorar onde o usuário trava.
- Articular parcerias com Prefeitura e CRAS.

### 8. Parcerias-chave

- Prefeituras — dados e divulgação; piloto em Campinas. **(HIP)**
- CRAS e postos de saúde — pontos de apoio. **(HIP)**
- Líderes comunitários — confiança no bairro; ainda não procurados. **(LAC)**

> Não depende de convênio com o INSS para funcionar.

### 9. Estrutura de custos **(HIP)**

- Inferência de IA (servidor próprio ou API; custo por conversa a medir).
- Curadoria sempre que o Meu INSS muda de tela.
- Suporte e divulgação.
- LGPD: ler apenas os rótulos dos botões, sem senhas nem dados pessoais.

---

## Opções de receita A / B / C

| Opção | Quem paga e por quê | Principal risco | Teste mais barato |
|-------|---------------------|-----------------|-------------------|
| **A. Licença anual** (familiar ou cidadão) | Filho/nora que gasta tempo ajudando, ou o próprio cidadão; compra autonomia. | Pode morar longe, não decidir, ter renda limitada. | Entrevistar 5 familiares e oferecer a licença numa página simples, contando os cadastros. |
| **B. Licença institucional** | Prefeituras/governos pagam pelo acesso dos moradores (uso grátis para o cidadão); reduz fila e cumpre metas de inclusão digital. | Ciclo de venda longo; convênio/licitação. | Conversar com CRAS/Secretaria; piloto gratuito medindo atendimentos evitados. |
| **C. Cidadão paga por serviço concluído** | Micro-valor por protocolo resolvido. | Renda limitada; estranheza em pagar por serviço gratuito do governo. | Protótipo com cobrança simulada, medindo a aceitação do preço. |

**Critério de decisão:** vale a opção com **disposição real de pagar** (comportamento, não elogio). Se ninguém aceitar, migra-se para a opção B.

### Estimativa de receita (licença anual, 3 preços)

| Cenário de penetração | Nº de licenças | R$ 29/ano | R$ 49/ano | R$ 79/ano |
|-----------------------|---------------:|----------:|----------:|----------:|
| 0,1% SAM A | 14 mil | R$ 406.000 | R$ 686.000 | R$ 1.106.000 |
| 0,5% SAM A | 70 mil | R$ 2.030.000 | R$ 3.430.000 | R$ 5.530.000 |
| 0,5% SAM B | 160 mil | R$ 4.640.000 | R$ 7.840.000 | R$ 12.640.000 |
| 1% SAM B | 320 mil | R$ 9.280.000 | R$ 15.680.000 | R$ 25.280.000 |

**Premissas:** os preços são hipóteses; a penetração de 0,1% a 1% está por validar; o cálculo assume ausência de cancelamentos.

**Não descontado:** taxas de loja (~15%), impostos, custo de IA por licença e custo de aquisição.

---

## As 4 hipóteses de risco

| # | Hipótese | Se estiver errada | Como testar | Sinal de sucesso |
|---|----------|-------------------|-------------|------------------|
| 1 | Alguém aceita pagar. | Sem receita; muda-se de pagador. | Oferta simulada a familiares + conversa com a Prefeitura. | Pelo menos 2 de 5 familiares aceitam o valor simulado. |
| 2 | O público configura sozinho. | Ninguém usa a orientação. | Protótipo: tarefa de ativar as 2 permissões. | 4 de 5 ativam sem ajuda. |
| 3 | Há confiança para dar a permissão. | Recusa da permissão de leitura de tela. | Observar a hesitação e perguntar o que sentiram. | A maioria explica o que o app faz e aceita continuar. |
| 4 | A IA e a faixa acertam. | Orientação errada em serviço sensível. | 30 pedidos simulados, comparando o modelo base com versões melhoradas (prompt, base de fluxos, fine-tuning). | Acerto alto, e o erro nunca leva a uma ação irreversível. |

> **Risco regulatório a verificar antes de publicar:** as lojas de apps restringem serviços de acessibilidade; é preciso justificar o uso e informar o usuário com clareza.
