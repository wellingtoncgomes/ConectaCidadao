/* ==========================================================================
   Conecta Cidadão — Demonstração web (simulação, telas fake do Meu INSS)
   HTML/CSS/JS puro, sem dependências. Abre em file:// sem servidor.

   As instruções da FAIXA AZUL são as MESMAS do grafo de navegação real
   (InssNavigationGraph.kt), fluxos EXTRATO_PAGAMENTO, AGENDAR_PERICIA e
   CALENDARIO_PAGAMENTO. Cada passo = uma tela fake + a instrução do FlowStep.
   O "target" marca o elemento que a instrução manda tocar.
   ========================================================================== */
(function () {
  "use strict";

  var AUTO_DELAY = 3500; // ~3,5s por passo (avanço automático)

  // ----------------------------------------------------------------------
  // Telas fake do Meu INSS. Cada "builder" devolve o HTML da tela.
  // O parâmetro targetKey indica qual elemento destacar (contorno/brilho)
  // naquele passo. O item destacado vira clicável e avança a demo.
  // ----------------------------------------------------------------------
  function el(tag, attrs, html) {
    var node = document.createElement(tag);
    if (attrs) {
      Object.keys(attrs).forEach(function (k) {
        if (k === "class") node.className = attrs[k];
        else node.setAttribute(k, attrs[k]);
      });
    }
    if (html != null) node.innerHTML = html;
    return node;
  }

  // Monta um item de lista; marca como target quando key === targetKey.
  function item(container, key, targetKey, icon, label) {
    var isTarget = key === targetKey;
    var btn = el("div", {
      class: "inss-item" + (isTarget ? " target" : ""),
      role: isTarget ? "button" : null,
      tabindex: isTarget ? "0" : null,
      "aria-label": isTarget ? "Tocar em " + label : null,
      "data-target": isTarget ? "1" : null
    });
    btn.innerHTML =
      '<span class="inss-ico" aria-hidden="true">' + icon + "</span>" +
      "<span>" + label + "</span>" +
      '<span class="inss-arrow" aria-hidden="true">›</span>' +
      (isTarget ? '<span class="inss-tap-hint" aria-hidden="true">👆</span>' : "");
    container.appendChild(btn);
    return btn;
  }

  // ----- Telas reutilizáveis -------------------------------------------
  function screenDashboard(targetKey) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span aria-hidden="true">☰</span> Meu INSS'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-greeting" }, "Olá, Sueli 👋"));
    body.appendChild(el("p", { class: "inss-section-title" }, "Serviços para você"));

    var grid = el("div", { class: "inss-grid" });
    [["📄", "Extratos e Comprovantes"], ["💳", "Meu Perfil"],
     ["📅", "Meus Benefícios"], ["🔔", "Novidades"]].forEach(function (s) {
      var c = el("div", { class: "inss-item" });
      c.innerHTML = '<span class="inss-ico" aria-hidden="true">' + s[0] +
        '</span><span>' + s[1] + "</span>";
      grid.appendChild(c);
    });
    body.appendChild(grid);

    item(body, "mais", targetKey, "➕", "Mais Serviços");
    root.appendChild(body);
    return root;
  }

  function screenMaisServicos(targetKey, listLabel) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span class="inss-back" aria-hidden="true">‹</span> Mais Serviços'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-section-title" }, "Todos os Serviços"));
    // Lista real de serviços; destaca o item do fluxo atual.
    var servicos = [
      ["calendario", "📅", "Calendário de Pagamento"],
      ["extratos", "📄", "Extratos e Comprovantes"],
      ["incapacidade", "🩺", "Benefícios por Incapacidade"],
      ["carteira", "🪪", "Carteira do Beneficiário"],
      ["aposentadoria", "👵", "Aposentadorias"]
    ];
    servicos.forEach(function (s) {
      item(body, s[0] === listLabel ? targetKey : s[0], targetKey, s[1], s[2]);
    });
    root.appendChild(body);
    return root;
  }

  // Extrato — grupo "Extratos e Comprovantes"
  function screenExtratoGrupo(targetKey) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span class="inss-back" aria-hidden="true">‹</span> Extratos e Comprovantes'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-note" },
      "Para quem deseja extratos de contribuições, pagamentos e comprovantes."));
    item(body, "extrato_pag", targetKey, "💰", "Extrato de Pagamento de Benefício");
    item(body, "cnis", targetKey, "📑", "Extrato de Contribuições (CNIS)");
    item(body, "ir", targetKey, "🧾", "Comprovante de Rendimentos (IR)");
    root.appendChild(body);
    return root;
  }

  // Extrato — resultado (escolha de período + Buscar)
  function screenExtratoResultado(targetKey) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span class="inss-back" aria-hidden="true">‹</span> Extrato de Pagamento'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-note" },
      "Escolha um período para buscar os pagamentos."));
    body.appendChild(fieldBlock("Ano", "2024"));
    body.appendChild(fieldBlock("Período", "Janeiro a Dezembro"));
    body.appendChild(primary(targetKey, "buscar", "Buscar"));
    root.appendChild(body);
    return root;
  }

  // Perícia — grupo "Benefícios por Incapacidade"
  function screenPericiaGrupo(targetKey) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span class="inss-back" aria-hidden="true">‹</span> Benefícios por Incapacidade'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-note" },
      "Para segurados do INSS incapacitados para o trabalho ou atividade habitual."));
    item(body, "beneficio", targetKey, "🩺", "Benefício por Incapacidade");
    item(body, "bpc", targetKey, "♿", "BPC / LOAS");
    root.appendChild(body);
    return root;
  }

  // Perícia — serviço (explica as duas formas de perícia)
  function screenPericiaServico(targetKey) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span class="inss-back" aria-hidden="true">‹</span> Benefício por Incapacidade'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-note" },
      "A perícia pode ser realizada de duas formas. Durante o pedido, o próprio " +
      "sistema informará se será necessário agendar uma perícia presencial."));
    body.appendChild(primary(targetKey, "avancar1", "Avançar"));
    root.appendChild(body);
    return root;
  }

  // Perícia — dados do pedido (Contato do Titular) — PARA aqui (sem enviar)
  function screenPericiaDados(targetKey) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span class="inss-back" aria-hidden="true">‹</span> Benefício por Incapacidade'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-section-title" }, "Complete os dados"));
    body.appendChild(el("p", { class: "inss-section-title" }, "Contato do Titular"));
    body.appendChild(fieldBlock("Celular", "(11) 9 ••••-••••"));
    body.appendChild(fieldBlock("E-mail", "s••••@email.com"));
    body.appendChild(primary(targetKey, "avancar2", "Avançar"));
    root.appendChild(body);
    return root;
  }

  // Calendário — resultado (Baixar Documento)
  function screenCalendario(targetKey) {
    var root = el("div", { class: "screen-fade" });
    root.appendChild(el("div", { class: "inss-topbar" },
      '<span class="inss-back" aria-hidden="true">‹</span> Calendário de Pagamento'));
    var body = el("div", { class: "inss-body" });
    body.appendChild(el("p", { class: "inss-note" },
      "É o serviço para consultar as datas de pagamento de um benefício."));
    body.appendChild(fieldBlock("Final do benefício", "Dígito 1"));
    body.appendChild(primary(targetKey, "baixar", "Baixar Documento"));
    root.appendChild(body);
    return root;
  }

  function fieldBlock(label, value) {
    var f = el("div", { class: "inss-field" });
    f.innerHTML = '<span class="inss-field-label">' + label +
      '</span><span class="inss-field-value">' + value + "</span>";
    return f;
  }

  function primary(targetKey, key, label) {
    var isTarget = key === targetKey;
    var btn = el("button", {
      class: "inss-primary" + (isTarget ? " target" : ""),
      type: "button",
      "aria-label": isTarget ? "Tocar em " + label : label,
      "data-target": isTarget ? "1" : null
    }, label + (isTarget ? ' <span class="inss-tap-hint" aria-hidden="true">👆</span>' : ""));
    return btn;
  }

  // Tela final de conclusão acolhedora
  function screenDone(message) {
    var root = el("div", { class: "screen-fade inss-done" });
    root.innerHTML =
      '<div class="inss-done-emoji" aria-hidden="true">🎉</div>' +
      "<h3>Pronto! Você conseguiu 😊</h3>" +
      "<p>" + message + "</p>";
    return root;
  }

  // ----------------------------------------------------------------------
  // FLUXOS — instruções COPIADAS do InssNavigationGraph.kt (texto exato).
  // Cada passo: { band: instrução da faixa azul, render: tela, target: chave }
  // ----------------------------------------------------------------------
  // Textos do grafo (discoveryHead / FlowStep):
  var BAND_DASHBOARD = "Para isso, toque em 'Mais Serviços' aqui embaixo. 😊";

  function bandMaisServicos(listItemLabel, searchTerm) {
    // Mesma composição do discoveryHead no grafo.
    return "Toque em '" + listItemLabel + "' aqui na lista. 👆 " +
      "Se não achar, toque na 🔎 busca no topo e digite '" + searchTerm + "'.";
  }

  var FLOWS = {
    // EXTRATO_PAGAMENTO
    extrato: {
      label: "Ver extrato de pagamento",
      doneMessage: "Você chegou ao extrato de pagamento. Da próxima vez, resolve sozinha!",
      steps: [
        { band: BAND_DASHBOARD,
          render: function () { return screenDashboard("mais"); }, target: "mais" },
        { band: bandMaisServicos("Extratos e Comprovantes", "extrato de pagamento"),
          render: function () { return screenMaisServicos("extratos", "extratos"); }, target: "extratos" },
        { band: "Toque em 'Extrato de Pagamento de Benefício'. 👆",
          render: function () { return screenExtratoGrupo("extrato_pag"); }, target: "extrato_pag" },
        { band: "Escolha o período e toque em 'Buscar' para ver seus pagamentos. 😊",
          render: function () { return screenExtratoResultado("buscar"); }, target: "buscar" }
      ]
    },

    // AGENDAR_PERICIA (Benefício por Incapacidade) — para antes de enviar
    pericia: {
      label: "Benefício por incapacidade",
      doneMessage: "Seus dados de contato estão prontos. Daqui, é só avançar com calma — estou com você.",
      steps: [
        { band: BAND_DASHBOARD,
          render: function () { return screenDashboard("mais"); }, target: "mais" },
        { band: bandMaisServicos("Benefícios por Incapacidade", "benefício por incapacidade"),
          render: function () { return screenMaisServicos("incapacidade", "incapacidade"); }, target: "incapacidade" },
        { band: "Toque em 'Benefício por Incapacidade' para começar. 👆",
          render: function () { return screenPericiaGrupo("beneficio"); }, target: "beneficio" },
        { band: "Vou te ajudar a pedir. O sistema vai dizer se precisa de perícia presencial. Toque para avançar. 😊",
          render: function () { return screenPericiaServico("avancar1"); }, target: "avancar1" },
        { band: "Confira seus dados de contato e toque em 'Avançar'. Estou com você. 😊",
          render: function () { return screenPericiaDados("avancar2"); }, target: "avancar2" }
      ]
    },

    // CALENDARIO_PAGAMENTO
    calendario: {
      label: "Ver calendário de pagamento",
      doneMessage: "O calendário de pagamento está pronto para baixar. Viu como é simples?",
      steps: [
        { band: BAND_DASHBOARD,
          render: function () { return screenDashboard("mais"); }, target: "mais" },
        { band: bandMaisServicos("Calendário de Pagamento", "calendário de pagamento"),
          render: function () { return screenMaisServicos("calendario", "calendario"); }, target: "calendario" },
        { band: "Toque em 'Baixar Documento' para ver o calendário de pagamento. 😊",
          render: function () { return screenCalendario("baixar"); }, target: "baixar" }
      ]
    }
  };

  // ----------------------------------------------------------------------
  // Motor da demo
  // ----------------------------------------------------------------------
  var state = {
    flow: "extrato",
    index: 0,
    paused: false,
    timer: null,
    done: false
  };

  var dom = {
    band: document.getElementById("blue-band-text"),
    screen: document.getElementById("inss-screen"),
    stepCurrent: document.getElementById("step-current"),
    stepTotal: document.getElementById("step-total"),
    progressBar: document.getElementById("progress-bar"),
    progressFill: document.getElementById("progress-fill"),
    dots: document.getElementById("progress-dots"),
    btnPrev: document.getElementById("btn-prev"),
    btnNext: document.getElementById("btn-next"),
    btnPause: document.getElementById("btn-pause"),
    btnPauseLabel: document.getElementById("btn-pause-label"),
    btnRestart: document.getElementById("btn-restart"),
    tabs: Array.prototype.slice.call(document.querySelectorAll(".tab"))
  };

  function steps() { return FLOWS[state.flow].steps; }
  function totalStages() { return steps().length + 1; } // +1 = tela de conclusão

  function clearTimer() {
    if (state.timer) { clearTimeout(state.timer); state.timer = null; }
  }

  function scheduleAuto() {
    clearTimer();
    if (state.paused || state.done) return;
    state.timer = setTimeout(next, AUTO_DELAY);
  }

  function render() {
    var flow = FLOWS[state.flow];
    var stepsArr = flow.steps;

    // Conteúdo da tela + faixa azul
    dom.screen.innerHTML = "";
    if (state.done) {
      dom.band.textContent = "Pronto! Você conseguiu 😊";
      dom.screen.appendChild(screenDone(flow.doneMessage));
    } else {
      var step = stepsArr[state.index];
      dom.band.textContent = step.band;
      dom.screen.appendChild(step.render());
      bindTarget();
    }

    // Progresso
    var stageNow = state.done ? totalStages() : state.index + 1;
    dom.stepCurrent.textContent = stageNow;
    dom.stepTotal.textContent = totalStages();
    var pct = (stageNow / totalStages()) * 100;
    dom.progressFill.style.width = pct + "%";
    dom.progressBar.setAttribute("aria-valuemax", totalStages());
    dom.progressBar.setAttribute("aria-valuenow", stageNow);
    renderDots(stageNow);

    // Botões
    dom.btnPrev.disabled = state.index === 0 && !state.done;
    dom.btnNext.disabled = state.done;
  }

  function renderDots(stageNow) {
    dom.dots.innerHTML = "";
    for (var i = 1; i <= totalStages(); i++) {
      var li = document.createElement("li");
      if (i < stageNow) li.className = "is-done";
      else if (i === stageNow) li.className = "is-current";
      dom.dots.appendChild(li);
    }
  }

  // O elemento destacado também avança a demo (clique ou Enter/Espaço).
  function bindTarget() {
    var target = dom.screen.querySelector('[data-target="1"]');
    if (!target) return;
    target.addEventListener("click", onTargetActivate);
    target.addEventListener("keydown", function (e) {
      if (e.key === "Enter" || e.key === " " || e.key === "Spacebar") {
        e.preventDefault();
        onTargetActivate();
      }
    });
  }

  function onTargetActivate() { next(); }

  function next() {
    if (state.done) return;
    if (state.index < steps().length - 1) {
      state.index++;
    } else {
      state.done = true;
    }
    render();
    scheduleAuto();
  }

  function prev() {
    if (state.done) {
      state.done = false;
      // volta para o último passo real
      state.index = steps().length - 1;
    } else if (state.index > 0) {
      state.index--;
    }
    render();
    scheduleAuto();
  }

  function restart() {
    state.index = 0;
    state.done = false;
    render();
    scheduleAuto();
  }

  function setFlow(flowKey) {
    state.flow = flowKey;
    state.index = 0;
    state.done = false;
    dom.tabs.forEach(function (t) {
      var active = t.getAttribute("data-flow") === flowKey;
      t.classList.toggle("is-active", active);
      t.setAttribute("aria-selected", active ? "true" : "false");
    });
    render();
    scheduleAuto();
  }

  function togglePause() {
    state.paused = !state.paused;
    dom.btnPause.setAttribute("aria-pressed", state.paused ? "true" : "false");
    dom.btnPauseLabel.textContent = state.paused ? "Continuar" : "Pausar";
    if (state.paused) clearTimer();
    else scheduleAuto();
  }

  // ----------------------------------------------------------------------
  // Eventos dos controles
  // ----------------------------------------------------------------------
  dom.btnNext.addEventListener("click", next);
  dom.btnPrev.addEventListener("click", prev);
  dom.btnRestart.addEventListener("click", restart);
  dom.btnPause.addEventListener("click", togglePause);
  dom.tabs.forEach(function (t) {
    t.addEventListener("click", function () { setFlow(t.getAttribute("data-flow")); });
  });

  // Se o utilizador prefere menos movimento, começa pausado (sem auto-avanço).
  if (window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
    state.paused = true;
    dom.btnPause.setAttribute("aria-pressed", "true");
    dom.btnPauseLabel.textContent = "Continuar";
  }

  // Início
  render();
  scheduleAuto();
})();
