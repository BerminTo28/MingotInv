import java.io.PrintWriter;


public final class RapportsImpression {

    private RapportsImpression() {}

    public static void ecrireStyles(PrintWriter out) {
        out.println("<style>");
        out.println("@media print {");
        out.println("  *, *::before, *::after { "
                + "-webkit-print-color-adjust: exact !important; "
                + "print-color-adjust: exact !important; }");
        out.println("  :root {");
        out.println("    --color-primary:            #0051ff;");
        out.println("    --color-primary-hover:      #264653;");
        out.println("    --color-primary-active:     #1a2f38;");
        out.println("    --color-primary-subtle:     #edf2f7;");
        out.println("    --color-primary-disabled:   #cbd5e0;");
        out.println("    --color-error:              #d32f2f;");
        out.println("    --color-error-hover:        #b71c1c;");
        out.println("    --color-success:            #16a34a;");
        out.println("    --color-success-hover:      #15803d;");
        out.println("    --color-warning:            #e67e22;");
        out.println("    --color-info:               #2a9d8f;");
        out.println("    --color-text-primary:       #2d3748;");
        out.println("    --color-text-secondary:     #4a5568;");
        out.println("    --color-text-disabled:      #718096;");
        out.println("    --color-text-on-primary:    #ffffff;");
        out.println("    --color-background:         #ffffff;");
        out.println("    --color-background-alt:     #ffffff;");
        out.println("    --color-surface:            #ffffff;");
        out.println("    --color-surface-alt:        #f8fafc;");
        out.println("    --color-surface-hover:      #f1f5f9;");
        out.println("    --color-border:             #cbd5e0;");
        out.println("    --color-divider:            #e2e8f0;");
        out.println("    --color-institutional-blue: #0056B3;");
        out.println("    --color-institutional-red:  #B00000;");
        out.println("  }");

        // (c) Masquer le chrome UI
        out.println("  .sidebar, .top-bar, .btn-print, .btn-back, button { display: none !important; }");

        // (d) Neutraliser TOUS les conteneurs flex/scroll → flux bloc paginable
        out.println("  html, body { display: block !important; height: auto !important; "
                + "width: 100% !important; overflow: visible !important; "
                + "margin: 0 !important; padding: 0 !important; "
                + "background: #ffffff !important; color: #2d3748 !important; "
                + "font-family: 'Segoe UI', Arial, sans-serif !important; font-size: 12px !important; }");
        out.println("  form.rapport-form { display: block !important; "
                + "height: auto !important; width: 100% !important; "
                + "margin: 0 !important; padding: 0 !important; }");
        out.println("  .main-content { display: block !important; flex: none !important; "
                + "height: auto !important; width: 100% !important; "
                + "overflow: visible !important; position: static !important; "
                + "background: #ffffff !important; }");
        out.println("  .preview-container { display: block !important; flex: none !important; "
                + "height: auto !important; width: 100% !important; "
                + "overflow: visible !important; padding: 0 !important; "
                + "background: #ffffff !important; }");

        // (e) Pagination « Word-like »
        out.println("  .report-header { page-break-after: avoid !important; "
                + "break-after: avoid !important; background: #ffffff !important; }");
        out.println("  h2, h3, h4 { page-break-after: avoid !important; "
                + "break-after: avoid !important; }");
        out.println("  table { width: 100% !important; border-collapse: collapse !important; "
                + "page-break-inside: auto !important; font-size: 10px !important; }");
        out.println("  thead { display: table-header-group !important; }");
        out.println("  tfoot { display: table-footer-group !important; }");
        out.println("  tr { page-break-inside: avoid !important; "
                + "break-inside: avoid !important; }");
        out.println("  .section-spacer { page-break-inside: auto !important; }");

        // (f) Pied de page fixe (1 par page)
        out.println("  .footer-print { position: fixed !important; "
                + "bottom: 0 !important; left: 0 !important; right: 0 !important; "
                + "background: #f8f9fa !important; border-top: 1px solid #dee2e6 !important; "
                + "padding: 8px 20px !important; font-size: 9px !important; "
                + "color: #6c757d !important; text-align: center !important; "
                + "z-index: 1000 !important; }");

        // (g) Page
        out.println("  @page { margin: 0.5cm; }");

        out.println("}");
        out.println("</style>");
    }

    public static void ecrireScript(PrintWriter out) {
        out.println("<script>");
        out.println("function printReport() {");
        out.println("    try {");
        out.println("        var preview = document.getElementById('previewContainer');");
        out.println("        if (!preview) { alert('Conteneur de rapport introuvable.'); return; }");
        out.println("        var canvases = preview.querySelectorAll('canvas');");
        out.println("        var canvasData = [];");
        out.println("        canvases.forEach(function(canvas) {");
        out.println("            var origWidth = canvas.width;");
        out.println("            var origHeight = canvas.height;");
        out.println("            canvas.width = 900; canvas.height = 500;");
        out.println("            var chartInstance = (typeof Chart !== 'undefined') ? Chart.getChart(canvas) : null;");
        out.println("            if (chartInstance) { chartInstance.resize(900, 500); chartInstance.update(); }");
        out.println("            var dataUrl = canvas.toDataURL('image/png');");
        out.println("            var img = document.createElement('img');");
        out.println("            img.src = dataUrl;");
        out.println("            img.style.cssText = 'width:100%;max-width:950px;height:auto;display:block;margin:15px auto;';");
        out.println("            canvas.parentNode.replaceChild(img, canvas);");
        out.println("            canvasData.push({ canvas: canvas, img: img, origWidth: origWidth, origHeight: origHeight, chart: chartInstance });");
        out.println("        });");

        out.println("        setTimeout(function() {");

        // -- Extraire le HTML + restaurer les canvas dans la page d'origine
        out.println("            var content = preview.innerHTML;");
        out.println("            canvasData.forEach(function(item) {");
        out.println("                var parent = item.img.parentNode;");
        out.println("                if (!parent) return;");
        out.println("                parent.replaceChild(item.canvas, item.img);");
        out.println("                item.canvas.width = item.origWidth;");
        out.println("                item.canvas.height = item.origHeight;");
        out.println("                if (item.chart) { item.chart.resize(item.origWidth, item.origHeight); item.chart.update(); }");
        out.println("            });");

        // -- Ouvrir la fenêtre d'impression
        out.println("            var printWindow = window.open('', '_blank', 'width=1000,height=800,menubar=no,toolbar=no,location=no,status=no,scrollbars=yes');");
        out.println("            if (!printWindow) { alert('Veuillez autoriser les popups pour imprimer le rapport.'); return; }");

        // -- Copier TOUS les <style> de la page (dont le @media print ci-dessus)
        out.println("            var styles = document.querySelectorAll('style');");
        out.println("            var styleText = '';");
        out.println("            styles.forEach(function(s) { styleText += s.innerHTML; });");

        // -- Injecter directement une palette light (aperçu avant impression)
        out.println("            styleText += ':root { "
                + "--color-primary:#0051ff;--color-primary-hover:#264653;--color-primary-active:#1a2f38;"
                + "--color-primary-subtle:#edf2f7;--color-primary-disabled:#cbd5e0;"
                + "--color-error:#d32f2f;--color-error-hover:#b71c1c;"
                + "--color-success:#16a34a;--color-success-hover:#15803d;--color-warning:#e67e22;--color-info:#2a9d8f;"
                + "--color-text-primary:#2d3748;--color-text-secondary:#4a5568;--color-text-disabled:#718096;"
                + "--color-text-on-primary:#ffffff;"
                + "--color-background:#ffffff;--color-background-alt:#ffffff;--color-surface:#ffffff;"
                + "--color-surface-alt:#f8fafc;--color-surface-hover:#f1f5f9;"
                + "--color-border:#cbd5e0;--color-divider:#e2e8f0;"
                + "--color-institutional-blue:#0056B3;--color-institutional-red:#B00000; } ';");

        // -- Reset body / form / conteneurs DANS le popup (aperçu avant impression)
        out.println("            styleText += 'html, body { display:block !important; height:auto !important; "
                + "overflow:visible !important; margin:0; padding:20px; "
                + "background:#ffffff !important; color:#2d3748 !important; "
                + "font-family:Segoe UI,Arial,sans-serif; font-size:12px; } ';");
        out.println("            styleText += 'form.rapport-form { display:block !important; "
                + "height:auto !important; width:100% !important; margin:0 !important; } ';");
        out.println("            styleText += '.sidebar, .top-bar, .btn-print, .btn-back, button "
                + "{ display:none !important; } ';");
        out.println("            styleText += '.main-content { display:block !important; "
                + "flex:none !important; height:auto !important; "
                + "overflow:visible !important; width:100% !important; } ';");
        out.println("            styleText += '.preview-container { display:block !important; "
                + "flex:none !important; height:auto !important; "
                + "overflow:visible !important; padding:0 !important; } ';");

        // -- Pagination dans le popup
        out.println("            styleText += 'table { width:100% !important; border-collapse:collapse !important; font-size:10px !important; } ';");
        out.println("            styleText += 'table, th, td { border:1px solid #ccc; padding:8px; } ';");
        out.println("            styleText += 'thead { display:table-header-group !important; } ';");
        out.println("            styleText += 'tfoot { display:table-footer-group !important; } ';");
        out.println("            styleText += 'tr { page-break-inside:avoid !important; break-inside:avoid !important; } ';");
        out.println("            styleText += 'h2, h3, h4 { page-break-after:avoid !important; break-after:avoid !important; "
                + "text-align:center !important; border:none !important; } ';");
        out.println("            styleText += 'th, td { text-align:center !important; vertical-align:middle !important; } ';");
        out.println("            styleText += 'img { max-width:100% !important; height:auto !important; "
                + "display:block; margin:15px auto; } ';");
        out.println("            styleText += '.section-spacer { margin-top:30px; } ';");
        out.println("            styleText += '.footer-print { position:fixed !important; bottom:0; left:0; right:0; "
                + "background:#f8f9fa !important; border-top:1px solid #dee2e6 !important; "
                + "padding:8px 20px; font-size:9px; color:#6c757d !important; "
                + "text-align:center !important; z-index:1000; } ';");
        out.println("            styleText += '@page { margin:0.5cm; } ';");

        // -- Écrire le document et imprimer
        out.println("            printWindow.document.write('<!DOCTYPE html><html><head><title>Rapport DASIP</title><style>' + styleText + '</style></head><body>' + content + '</body></html>');");
        out.println("            printWindow.document.close();");
        out.println("            printWindow.focus();");
        out.println("            setTimeout(function() {");
        out.println("                printWindow.print();");
        out.println("                printWindow.onafterprint = function() { printWindow.close(); };");
        out.println("            }, 500);");
        out.println("        }, 300);");
        out.println("    } catch (e) {");
        out.println("        alert('Erreur lors de l\\'impression : ' + e.message);");
        out.println("    }");
        out.println("}");
        out.println("</script>");
    }
}