# Conecta Cidadão

> Assistente que guia pessoas idosas a usar o aplicativo **Meu INSS** passo a passo, desenhando uma **faixa azul** sobre a própria tela para mostrar, em linguagem simples, exatamente onde tocar — como um "neto virtual" ao lado.

---

## O problema

Muitas pessoas idosas têm baixa familiaridade digital e enfrentam barreiras concretas ao tentar resolver serviços no Meu INSS:

- **Não sabem qual serviço buscar.** Mesmo com o objetivo claro na cabeça ("ver meu extrato", "marcar perícia"), não reconhecem o nome técnico do serviço dentro do app.
- **Travam no uso.** Senhas, termos burocráticos e o medo de "clicar no botão errado" paralisam a navegação.
- **Dependem de terceiros.** Acabam recorrendo a filhos, netos ou atravessadores para tarefas que poderiam fazer sozinhas.

**Persona — Sueli / Alaíde (55–60 anos):** recebe benefício, tem smartphone, mas sente insegurança ao navegar sozinha. Quer autonomia sem precisar "incomodar os filhos" toda vez.

---

## A solução

**Conecta Cidadão** é um aplicativo Android que, por meio do **Serviço de Acessibilidade** do próprio sistema, **lê os rótulos da tela do Meu INSS** e desenha uma **faixa azul sobreposta** indicando o próximo toque — sempre com um texto em tom acolhedor, de "neto virtual".

- Cobre **descoberta** (ajuda a descobrir qual serviço resolve o objetivo) **+ uso** (conduz toque a toque até concluir).
- **Nunca pede a senha do Gov.br.** A orientação acontece por cima da tela; o login é feito pela própria pessoa, no app oficial.

---

## Arquitetura

O projeto é organizado em camadas com responsabilidades bem separadas:

- **UI (Jetpack Compose)** — telas de **chat** (onde a pessoa descreve o objetivo), **transparência** (o que o app faz e não faz) e **onboarding** (concessão de permissões).
- **AccessibilityService (`StepGuideService`)** — lê os rótulos da tela ativa do Meu INSS e desenha a faixa azul sobreposta guiando o toque.
- **Domínio de navegação** — grafo híbrido `InssNavigationGraph` + `NavigationEngine`, responsável por decidir o próximo passo com base no estado da tela e na memória aprendida.
- **IA** — detecta o objetivo da pessoa a partir do chat e serve de **fallback** quando o app chega a uma tela desconhecida.

### Grafo híbrido

A navegação é **grafo-primeiro, IA só como fallback**:

1. Parte de uma **semente** (grafo modelado manualmente para os fluxos principais).
2. **Aprende em runtime**: telas reais encontradas no uso enriquecem o grafo.
3. A decisão do próximo passo é tomada primeiro pelo grafo; a IA só entra quando o grafo não cobre a tela atual.

### Modo Exploração

Captura as telas reais do Meu INSS durante o uso para **refinar o grafo** — identificando rótulos e transições que a semente ainda não conhece.

### Aprendizado local persistente

O conhecimento adquirido (`LearnedGraphStore`) é **guardado localmente no dispositivo**, de modo que o app fica mais preciso a cada uso, sem depender de servidor.

---

## Fluxos cobertos

| Fluxo | Status |
| --- | --- |
| Extrato de Pagamento | Modelado no grafo |
| Benefício por Incapacidade (perícia) | Modelado no grafo |
| Calendário de Pagamento | Modelado no grafo |
| Demais serviços | Atendidos via fallback de IA |

---

## Tecnologias

- **Linguagem:** Kotlin
- **UI:** Jetpack Compose + Material 3
- **Sobreposição/guia:** AccessibilityService do Android
- **Rede:** Retrofit + OkHttp + Gson
- **IA:** API compatível com o padrão OpenAI (**Groq** ou **OpenAI**, configurável em `ApiService`)
- **SDK:** `minSdk 24`, `targetSdk 35`, `compileSdk 35`
- **JDK:** 17

---

## Como rodar

**Pré-requisitos:** Android Studio, JDK 17 e Android SDK 35.

1. Clone o repositório.
2. Crie o arquivo `local.properties` na raiz com o caminho do SDK e a chave de IA, por exemplo:

   ```properties
   sdk.dir=C:\\Users\\SEU_USUARIO\\AppData\\Local\\Android\\Sdk
   GROQ_API_KEY=suachaveaqui
   ```

   > A chave de IA **NÃO vai para o repositório** — `local.properties` está no `.gitignore`.

3. Compile e instale:

   ```bash
   ./gradlew.bat assembleDebug
   ./gradlew.bat installDebug
   ```

4. No dispositivo, conceda as **2 permissões** necessárias:
   - **Serviço de Acessibilidade** (para ler os rótulos e desenhar a faixa).
   - **Sobreposição sobre outros apps** (para exibir a faixa azul por cima do Meu INSS).

---

## Demonstração

- **Landing page:** [`landing/index.html`](landing/index.html)
- **Demo web interativa:** [`landing/demo/index.html`](landing/demo/index.html) — simula o app no navegador, **sem precisar instalar** nada.

---

## Entregáveis acadêmicos

Projeto desenvolvido na disciplina de **Empreendedorismo**.

- **Business Model Canvas:** [`docs/business-model-canvas.md`](docs/business-model-canvas.md)
- **Landing page:** [`landing/`](landing/)
- **Protótipos (SVG):** [`prototypes/`](prototypes/)

---

## Privacidade e LGPD

- O app lê **apenas os rótulos** da tela, e só para orientar o próximo toque.
- **Senha, CPF e dados bancários são descartados** — nunca são armazenados nem enviados.
- Os **mapas de captura** do Modo Exploração (que contêm dados reais do dispositivo de teste) **NÃO são versionados** (ficam fora do controle de versão via `.gitignore`).

---

## Aviso

Projeto **acadêmico / MVP**. **Não é afiliado ao INSS nem a qualquer órgão do governo.**
