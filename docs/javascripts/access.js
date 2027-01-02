// Names for sideways-scrolling tables and code-copy areas, and translate="no" on code.
(function () {
  "use strict";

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
      // Fonts load after this script runs and can change how wide a table is, so measure again then.
      window.addEventListener("load", sync);
      window.addEventListener("resize", sync);
    });
  }

  function setUpCode() {
    document.querySelectorAll(".md-typeset pre, .md-typeset code").forEach(function (el) {
      el.setAttribute("translate", "no");
    });
    document.querySelectorAll(".md-typeset .md-code__nav").forEach(function (nav, index) {
      nav.setAttribute("aria-label", "Code block " + (index + 1));
    });
  }

  function init() {
    setUpTables();
    setUpCode();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
