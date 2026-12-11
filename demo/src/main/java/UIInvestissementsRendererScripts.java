
public final class UIInvestissementsRendererScripts {

    private UIInvestissementsRendererScripts() { }

    public static String js() {
        StringBuilder sb = new StringBuilder(2048);
        sb.append("document.addEventListener('DOMContentLoaded', function() {");
        sb.append("  var form = document.getElementById('filtersForm');");
        sb.append("  document.querySelectorAll('.auto-filter').forEach(function(sel) {");
        sb.append("    sel.addEventListener('change', function() {");
        sb.append("      if (sel.getAttribute('data-reset-sub') === 'true') {");
        sb.append("        var b = document.getElementById('bailleur'); if (b) b.value = '';");
        sb.append("        var a = document.getElementById('activite'); if (a) a.value = '';");
        sb.append("      } else if (sel.getAttribute('data-reset-activite') === 'true') {");
        sb.append("        var a = document.getElementById('activite'); if (a) a.value = '';");
        sb.append("      }");
        sb.append("      if (form) form.submit();");
        sb.append("    });");
        sb.append("  });");
        sb.append("  document.querySelectorAll('[data-auto-hide]').forEach(function(el) {");
        sb.append("    var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        sb.append("    setTimeout(function() {");
        sb.append("      el.style.transition = 'opacity 0.5s ease, transform 0.5s ease';");
        sb.append("      el.style.opacity = '0';");
        sb.append("      el.style.transform = 'translateY(-8px)';");
        sb.append("      setTimeout(function() { el.style.display = 'none'; }, 500);");
        sb.append("    }, delay);");
        sb.append("  });");
        sb.append("});");
        return sb.toString();
    }
}