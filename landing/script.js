/* ==========================================================================
   Conecta Cidadão — Landing page
   Interações leves, sem dependências externas:
   1) Animação de aparição ao rolar (reveal).
   2) Rolagem suave para os links de âncora do menu.
   Tudo é progressivo: se o JS falhar, o conteúdo continua visível e legível.
   ========================================================================== */

(function () {
  "use strict";

  // Preferência do usuário por menos movimento.
  var prefersReducedMotion = window.matchMedia(
    "(prefers-reduced-motion: reduce)"
  ).matches;

  /* --------------------------------------------------------------------- *
   * 1) Animação de aparição ao rolar.
   *    Usa IntersectionObserver quando disponível; caso contrário,
   *    mostra tudo imediatamente (fallback seguro).
   * --------------------------------------------------------------------- */
  function initReveal() {
    var elements = document.querySelectorAll(".reveal");
    if (!elements.length) {
      return;
    }

    if (prefersReducedMotion || !("IntersectionObserver" in window)) {
      elements.forEach(function (el) {
        el.classList.add("is-visible");
      });
      return;
    }

    var observer = new IntersectionObserver(
      function (entries, obs) {
        entries.forEach(function (entry) {
          if (entry.isIntersecting) {
            entry.target.classList.add("is-visible");
            obs.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.15, rootMargin: "0px 0px -8% 0px" }
    );

    elements.forEach(function (el) {
      observer.observe(el);
    });
  }

  /* --------------------------------------------------------------------- *
   * 2) Rolagem suave nos links de âncora internos.
   *    O CSS já aplica scroll-behavior: smooth; aqui garantimos o foco
   *    no destino para leitores de tela e navegação por teclado.
   * --------------------------------------------------------------------- */
  function initSmoothAnchors() {
    var links = document.querySelectorAll('a[href^="#"]');

    links.forEach(function (link) {
      link.addEventListener("click", function (event) {
        var targetId = link.getAttribute("href");
        if (!targetId || targetId === "#") {
          return;
        }

        var target = document.querySelector(targetId);
        if (!target) {
          return;
        }

        event.preventDefault();
        target.scrollIntoView({
          behavior: prefersReducedMotion ? "auto" : "smooth",
          block: "start"
        });

        // Move o foco para o destino sem adicionar outline permanente.
        var hadTabindex = target.hasAttribute("tabindex");
        if (!hadTabindex) {
          target.setAttribute("tabindex", "-1");
        }
        target.focus({ preventScroll: true });
        if (!hadTabindex) {
          target.addEventListener(
            "blur",
            function removeTabindex() {
              target.removeAttribute("tabindex");
              target.removeEventListener("blur", removeTabindex);
            }
          );
        }
      });
    });
  }

  function init() {
    initReveal();
    initSmoothAnchors();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
