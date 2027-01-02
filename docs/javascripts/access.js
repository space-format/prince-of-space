// Names for header buttons, sideways-scrolling tables and code blocks that the theme leaves unnamed.
(function () {
  "use strict";

  function nameHeaderButtons() {
    var names = { drawer: "Navigation menu", "search-toggle": "Search" };
    Object.keys(names).forEach(function (component) {
      var button = document.querySelector('[data-md-component="' + component + '"]');
      if (button && !button.getAttribute("aria-label") && !button.textContent.trim()) {
        button.setAttribute("aria-label", names[component]);
      }
    });
  }

  function tableName(wrap, index) {
    var node = wrap;
    while (node && node !== document.body) {
      var prev = node.previousElementSibling;
      while (prev) {
        if (/^H[1-6]$/.test(prev.tagName)) {
          var clone = prev.cloneNode(true);
          clone.querySelectorAll(".headerlink").forEach(function (a) { a.remove(); });
          var text = clone.textContent.trim();
          if (text) return "Table: " + text;
        }
        prev = prev.previousElementSibling;
      }
      node = node.parentElement;
    }
    return "Table " + index;
  }

  function setUpTables() {
    document.querySelectorAll(".md-typeset__scrollwrap").forEach(function (wrap, index) {
      var name = tableName(wrap, index + 1);
      function sync() {
        // Chrome and Firefox make a sideways-scrolling region focusable; this does the same where the theme does not.
        if (wrap.scrollWidth > wrap.clientWidth) {
          wrap.tabIndex = 0;
          wrap.setAttribute("role", "region");
          wrap.setAttribute("aria-label", name);
        } else {
          wrap.removeAttribute("tabindex");
          wrap.removeAttribute("role");
          wrap.removeAttribute("aria-label");
        }
      }
      sync();
      window.addEventListener("resize", sync);
    });
  }

  function setUpCode() {
    document.querySelectorAll(".md-typeset pre, .md-typeset code, .md-typeset kbd, .md-typeset samp").forEach(function (el) {
      el.setAttribute("translate", "no");
    });
    document.querySelectorAll(".md-typeset .md-code__nav").forEach(function (nav, index) {
      var block = nav.closest(".highlight");
      var code = block && block.querySelector("code");
      var match = code && /language-([\w+-]+)/.exec(code.className);
      nav.setAttribute("aria-label", "Code block " + (index + 1) + (match ? " (" + match[1] + ")" : ""));
    });
  }

  function init() {
    nameHeaderButtons();
    setUpTables();
    setUpCode();
  }

  // The theme builds its header buttons in its own script, so name them once the page has loaded.
  if (document.readyState === "complete") {
    init();
  } else {
    window.addEventListener("load", init);
  }
})();
