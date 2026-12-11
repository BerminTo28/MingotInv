import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class UIDashboardReamenagement {

    private UIDashboardReamenagement() {}

    public static class MinRow {
        public String code;
        public String libelle;
        public long   cede;         
        public long   recu;      
        public int    nbTransferts;
        public int    nbIntra;
        public int    nbInter;
        public long   allocations;  
        public double ratio;        
        public long   net; 
    }

    public static class DetailRow {
        public String date;
        public String exercice;
        public String type;
        public String projetSource;
        public String alineaSource;
        public String projetDest;
        public String alineaDest;
        public long   montant;
        public String motif;
    }

    public static void render(PrintWriter out,
                              ThemeDefined theme,
                              ThemeConfig cfg,
                              String ctx,
                              User currentUser,
                              List<MinRow> rows,
                              Map<String, List<DetailRow>> detailsByMin,
                              String ministereSel,
                              String exerciceSel,
                              String typeSel,
                              String mesureSel,
                              Map<String, String> exOptions,
                              String jsonRoot,
                              long totalCede,
                              long totalRecu,
                              int totalNb,
                              int nbMins) {

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + cfg.getMode().name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Dashboard réaménagements par ministère</title>");
        out.println("<script src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.0/dist/chart.umd.min.js\"></script>");
        out.println("<script src=\"https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2.2.0/dist/chartjs-plugin-datalabels.min.js\"></script>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        out.println("<style>");
        out.println(":root{");
        out.print(DashboardReamenagementOthers.buildCssVars(theme));
        out.println("}");
        out.println(CSS);
        out.println("</style>");
        out.println("</head>");
        out.println("<body>");
        out.println("<div class=\"app-container\">");

        // ---------- Barre supérieure ----------
        out.println("<header class=\"topbar\">");
        out.println("<div class=\"topbar-title\">");
        out.println("<h1>🏛️ Réaménagements par ministère</h1>");
        out.println("<p>Vue consolidée des transferts budgétaires INTRA / INTER</p>");
        out.println("</div>");
        out.println("<div class=\"topbar-actions\">");
        out.println("<a href=\"" + DashboardReamenagementOthers.esc(ctx) + "/graphique\" class=\"btn btn-ghost\">📊 Vue graphique</a>");
        out.println("<a href=\"" + DashboardReamenagementOthers.esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        out.println("</div>");
        out.println("</header>");

        // ---------- Filtres ----------
        out.println("<section class=\"filters-section\">");
        out.println("<form method=\"GET\" id=\"filtersForm\" action=\"" + DashboardReamenagementOthers.esc(ctx) + "/dashboard-reamenagements\" class=\"filters-row\">");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"exercice\">Exercice fiscal</label>");
        out.println("<select id=\"exercice\" name=\"exercice\" class=\"auto-filter\">");
        out.println(exOptions.isEmpty() ? "<option value=\"\">Tous les exercices</option>" : "");
        for (Map.Entry<String, String> e : exOptions.entrySet()) {
            out.println("<option value=\"" + DashboardReamenagementOthers.esc(e.getKey()) + "\""
                    + (e.getKey().equals(exerciceSel) ? " selected" : "") + ">"
                    + DashboardReamenagementOthers.esc(e.getValue()) + "</option>");
        }
        out.println("</select></div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"type\">Type</label>");
        out.println("<select id=\"type\" name=\"type\" class=\"auto-filter\">");
        printOption(out, "Tous", "Tous (INTRA + INTER)", typeSel);
        printOption(out, "INTRA", "INTRA : même projet", typeSel);
        printOption(out, "INTER", "INTER : entre projets", typeSel);
        out.println("</select></div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"mesure\">Mesure</label>");
        out.println("<select id=\"mesure\" name=\"mesure\" class=\"auto-filter\">");
        printOption(out, "Montant transféré", "Montant transféré", mesureSel);
        printOption(out, "Nombre de transferts", "Nombre de transferts", mesureSel);
        out.println("</select></div>");

        out.println("<div class=\"filter-field wide\">");
        out.println("<label for=\"q\">Recherche ministère</label>");
        out.println("<input type=\"text\" id=\"q\" name=\"q\" placeholder=\"Filtrer par nom ou code…\" "
                + "value=\"" + DashboardReamenagementOthers.esc(ministereSel) + "\">");
        out.println("</div>");

        out.println("<div class=\"filter-buttons\">");
        out.println("<a href=\"" + DashboardReamenagementOthers.esc(ctx) + "/dashboard-reamenagements\" class=\"btn-filter btn-filter-secondary\">Réinitialiser</a>");
        out.println("</div>");
        out.println("<div class=\"header-actions\">");
        out.println("<span class=\"info-badge\">🏛️ " + nbMins + " ministère(s)</span>");
        out.println("<span class=\"info-badge\">🔁 " + totalNb + " réaménagement(s)</span>");
        out.println("</div>");
        out.println("</form>");
        out.println("</section>");

        // ---------- KPI globaux ----------
        out.println("<div class=\"kpi-grid\">");
        kpi(out, "k1", "📤", "Total cédé", DashboardReamenagementOthers.fmtCompact(totalCede) + " Gdes", "tous ministères");
        kpi(out, "k2", "📥", "Total reçu", DashboardReamenagementOthers.fmtCompact(totalRecu) + " Gdes", "tous ministères");
        kpi(out, "k3", "🔁", "Réaménagements", DashboardReamenagementOthers.fmtInt(totalNb), "dans la sélection");
        kpi(out, "k4", "🏛️", "Ministères concernés", DashboardReamenagementOthers.fmtInt(nbMins), "source ou destination");
        out.println("</div>");

        // ---------- Graphiques ----------
        out.println("<div class=\"charts-grid\">");
        chartCard(out, "span-6", "Top 10 cédants", "Montants sortants par ministère", "cCede");
        chartCard(out, "span-6", "Top 10 receveurs", "Montants entrants par ministère", "cRecu");
        chartCard(out, "span-12", "Flux net par ministère", "Reçu − Cédé (positif = bénéficiaire net)", "cNet");
        out.println("</div>");

        // ---------- Tableau de synthèse ----------
        out.println("<div class=\"card table-card\">");
        out.println("<div class=\"card-head\">");
        out.println("<div><h3>📋 Synthèse par ministère</h3>");
        out.println("<p>Cliquez sur une ligne pour voir le détail des réaménagements</p></div>");
        out.println("<input type=\"text\" id=\"tableSearch\" class=\"table-search\" placeholder=\"Filtrer…\">");
        out.println("</div>");
        out.println("<div class=\"table-wrap\"><table class=\"data-table\" id=\"synthTable\">");
        out.println("<thead><tr>"
                + "<th data-sort=\"libelle\">Ministère</th>"
                + "<th data-sort=\"cede\" class=\"right\">Cédé (Gdes)</th>"
                + "<th data-sort=\"recu\" class=\"right\">Reçu (Gdes)</th>"
                + "<th data-sort=\"net\" class=\"right\">Net (Gdes)</th>"
                + "<th data-sort=\"nbTransferts\" class=\"right\">Nb</th>"
                + "<th data-sort=\"nbIntra\" class=\"right\">INTRA</th>"
                + "<th data-sort=\"nbInter\" class=\"right\">INTER</th>"
                + "<th data-sort=\"allocations\" class=\"right\">Allocations</th>"
                + "<th data-sort=\"ratio\" class=\"right\">Ratio %</th>"
                + "<th></th></tr></thead><tbody>");

        if (rows.isEmpty()) {
            out.println("<tr><td colspan=\"10\" class=\"empty-cell\">Aucun réaménagement pour cette sélection.</td></tr>");
        } else {
            for (MinRow r : rows) {
                String netCls = r.net > 0 ? "net-pos" : (r.net < 0 ? "net-neg" : "");
                out.println("<tr data-code=\"" + DashboardReamenagementOthers.esc(r.code) + "\" class=\"synth-row\">");
                out.println("<td><span class=\"min-name\">" + DashboardReamenagementOthers.esc(r.libelle) + "</span>"
                        + "<span class=\"min-code\">" + DashboardReamenagementOthers.esc(r.code) + "</span></td>");
                out.println("<td class=\"right num\">" + DashboardReamenagementOthers.fmtInt(r.cede) + "</td>");
                out.println("<td class=\"right num\">" + DashboardReamenagementOthers.fmtInt(r.recu) + "</td>");
                out.println("<td class=\"right num " + netCls + "\">"
                        + (r.net > 0 ? "+" : "") + DashboardReamenagementOthers.fmtInt(r.net) + "</td>");
                out.println("<td class=\"right num\">" + r.nbTransferts + "</td>");
                out.println("<td class=\"right num\">" + r.nbIntra + "</td>");
                out.println("<td class=\"right num\">" + r.nbInter + "</td>");
                out.println("<td class=\"right num\">" + DashboardReamenagementOthers.fmtInt(r.allocations) + "</td>");
                out.println("<td class=\"right num\">" + String.format(Locale.FRANCE, "%.1f", r.ratio) + "</td>");
                out.println("<td class=\"right\"><button type=\"button\" class=\"icon-btn\" title=\"Voir le détail\">▸</button></td>");
                out.println("</tr>");
                // Ligne détail (cachée)
                out.println("<tr class=\"detail-row\" data-parent=\"" + DashboardReamenagementOthers.esc(r.code) + "\" style=\"display:none;\">");
                out.println("<td colspan=\"10\">");
                out.println("<div class=\"detail-panel\">");
                out.println("<h4>Détail des réaménagements — " + DashboardReamenagementOthers.esc(r.libelle) + "</h4>");
                List<DetailRow> dets = detailsByMin.getOrDefault(r.code, new ArrayList<>());
                if (dets.isEmpty()) {
                    out.println("<div class=\"detail-empty\">Aucun réaménagement détaillé.</div>");
                } else {
                    out.println("<table class=\"detail-table\"><thead><tr>"
                            + "<th>Date</th><th>Exercice</th><th>Type</th>"
                            + "<th>Projet source</th><th>Alinéa src</th>"
                            + "<th>Projet dest.</th><th>Alinéa dst</th>"
                            + "<th class=\"right\">Montant</th><th>Motif</th>"
                            + "</tr></thead><tbody>");
                    for (DetailRow d : dets) {
                        out.println("<tr>");
                        out.println("<td>" + DashboardReamenagementOthers.esc(d.date) + "</td>");
                        out.println("<td>" + DashboardReamenagementOthers.esc(d.exercice) + "</td>");
                        out.println("<td><span class=\"badge " + ("INTER".equals(d.type) ? "badge-inter" : "badge-intra") + "\">"
                                + DashboardReamenagementOthers.esc(d.type) + "</span></td>");
                        out.println("<td><span class=\"code-cell\">" + DashboardReamenagementOthers.esc(d.projetSource) + "</span></td>");
                        out.println("<td><span class=\"code-cell\">" + DashboardReamenagementOthers.esc(d.alineaSource) + "</span></td>");
                        out.println("<td><span class=\"code-cell\">" + DashboardReamenagementOthers.esc(d.projetDest) + "</span></td>");
                        out.println("<td><span class=\"code-cell\">" + DashboardReamenagementOthers.esc(d.alineaDest) + "</span></td>");
                        out.println("<td class=\"right num\">" + DashboardReamenagementOthers.fmtInt(d.montant) + "</td>");
                        out.println("<td class=\"motif\" title=\"" + DashboardReamenagementOthers.esc(d.motif) + "\">"
                                + DashboardReamenagementOthers.esc(d.motif) + "</td>");
                        out.println("</tr>");
                    }
                    out.println("</tbody></table>");
                }
                out.println("</div>");
                out.println("</td></tr>");
            }
        }
        out.println("</tbody></table></div>");
        out.println("</div>");

        // ---------- Footer ----------
        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + DashboardReamenagementOthers.esc(DashboardReamenagementOthers.safe(currentUser.getNom(), ""))
                + " " + DashboardReamenagementOthers.esc(DashboardReamenagementOthers.safe(currentUser.getPrenom(), ""))
                + "</strong></span>");
        out.println("<span>DASIP - République d'Haïti</span>");
        out.println("</div>");

        out.println("</div>");

        // ---------- Scripts ----------
        out.println("<script>");
        out.println("var D = " + jsonRoot + ";");
        out.println(JS);
        out.println("</script>");
        out.println("</body>");
        out.println("</html>");
    }

    private static void printOption(PrintWriter out, String value, String label, String selected) {
        out.println("<option value=\"" + DashboardReamenagementOthers.esc(value) + "\""
                + (value.equals(selected) ? " selected" : "") + ">"
                + DashboardReamenagementOthers.esc(label) + "</option>");
    }

    private static void kpi(PrintWriter out, String cls, String icon, String label, String value, String sub) {
        out.println("<div class=\"kpi " + cls + "\">");
        out.println("<div class=\"kpi-top\"><span class=\"kpi-label\">" + DashboardReamenagementOthers.esc(label) + "</span>"
                + "<span class=\"kpi-icon\">" + icon + "</span></div>");
        out.println("<div class=\"kpi-value\">" + DashboardReamenagementOthers.esc(value) + "</div>");
        out.println("<div class=\"kpi-sub\">" + DashboardReamenagementOthers.esc(sub) + "</div>");
        out.println("</div>");
    }

    private static void chartCard(PrintWriter out, String span, String title, String subtitle, String canvasId) {
        out.println("<div class=\"card chart-card " + span + "\">");
        out.println("<div class=\"card-head\"><div><h3>" + DashboardReamenagementOthers.esc(title) + "</h3>"
                + "<p>" + DashboardReamenagementOthers.esc(subtitle) + "</p></div>");
        out.println("<button type=\"button\" class=\"icon-btn\" title=\"Exporter PNG\" "
                + "onclick=\"exportChart('" + canvasId + "')\">📥</button></div>");
        out.println("<div class=\"chart-wrap\"><canvas id=\"" + canvasId + "\"></canvas></div>");
        out.println("</div>");
    }

    // ============================================================
    //  CSS (Adapté pour s'ouvrir au maximum de la largeur de l'écran)
    // ============================================================
    private static final String CSS = """
        *{box-sizing:border-box;margin:0;padding:0;}
        html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;width:100%;overflow-x:hidden;}
        
        /* 💡 Modifié : width: 100% et max-width: 100% pour occuper tout l'espace disponible */
        .app-container{display:flex;flex-direction:column;width:100%;max-width:100%;margin:0;padding:12px 24px 20px;gap:14px;}

        .topbar{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;
                background:linear-gradient(135deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);
                border-radius:14px;padding:16px 20px;box-shadow:0 2px 0 var(--primaire-ombre),0 8px 20px color-mix(in srgb,var(--primaire) 25%,transparent);width:100%;}
        .topbar h1{font-size:18px;font-weight:800;}
        .topbar p{font-size:12px;opacity:.9;margin-top:2px;}
        .topbar-actions{display:flex;gap:8px;flex-wrap:wrap;}
        .btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;
             text-decoration:none;border:none;cursor:pointer;font-family:inherit;white-space:nowrap;transition:all .15s;}
        .btn-ghost{background:color-mix(in srgb,var(--text-on-primary) 18%,transparent);color:var(--text-on-primary);
                   border:1px solid color-mix(in srgb,var(--text-on-primary) 30%,transparent);}
        .btn-ghost:hover{background:color-mix(in srgb,var(--text-on-primary) 28%,transparent);transform:translateY(-1px);}

        .filters-section{position:sticky;top:0;z-index:30;width:100%;}
        .filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 12px;background:var(--card);padding:10px 16px;
                     border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);width:100%;}
        .filter-field{display:flex;flex-direction:column;gap:3px;flex:1 1 210px;min-width:160px;}
        .filter-field.wide{flex:2 1 300px;min-width:240px;}
        .filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:.5px;}
        .filter-field select,.filter-field input{padding:8px 10px;border:1.5px solid var(--border);border-radius:9px;
                 font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:600;
                 transition:all .15s;box-shadow:inset 0 1px 2px var(--shadow);width:100%;}
        .filter-field select:focus,.filter-field input:focus{outline:none;border-color:var(--primaire);background:var(--card);}
        .filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto;}
        .btn-filter{display:inline-flex;align-items:center;justify-content:center;padding:9px 14px;border-radius:9px;
                    font-size:11.5px;font-weight:800;letter-spacing:.4px;cursor:pointer;border:none;text-decoration:none;
                    text-transform:uppercase;transition:all .15s;white-space:nowrap;}
        .btn-filter-secondary{background:var(--card);color:var(--primaire);border:1.5px solid var(--primaire);
                             box-shadow:0 2px 0 var(--primaire);}
        .btn-filter-secondary:hover{background:var(--primaire-leger);transform:translateY(-1px);}
        .header-actions{display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-left:auto;}
        .info-badge{background:var(--primaire-leger);color:var(--primaire);padding:6px 13px;border-radius:50px;
                    font-size:11px;font-weight:700;border:1px solid var(--border);}

        .kpi-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:14px;width:100%;}
        .kpi{--accent:var(--primaire);position:relative;background:var(--card);border:1px solid var(--border);border-radius:14px;
             padding:14px 14px 12px 18px;overflow:hidden;box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);
             transition:transform .18s,box-shadow .18s;}
        .kpi::before{content:'';position:absolute;left:0;top:0;bottom:0;width:5px;background:var(--accent);}
        .kpi:hover{transform:translateY(-3px);box-shadow:0 3px 0 var(--accent),0 12px 26px var(--shadow);}
        .kpi.k2{--accent:var(--success);} .kpi.k3{--accent:var(--warning);} .kpi.k4{--accent:var(--info);}
        .kpi-top{display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;}
        .kpi-label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:.5px;}
        .kpi-icon{width:30px;height:30px;border-radius:9px;display:flex;align-items:center;justify-content:center;
                  background:color-mix(in srgb,var(--accent) 16%,var(--card));font-size:15px;}
        .kpi-value{font-size:21px;font-weight:800;color:var(--text);font-variant-numeric:tabular-nums;line-height:1.1;white-space:nowrap;}
        .kpi-sub{font-size:11px;color:var(--muted);margin-top:5px;}

        .charts-grid{display:grid;grid-template-columns:repeat(12,minmax(0,1fr));gap:14px;width:100%;}
        .span-6{grid-column:span 6;} .span-12{grid-column:span 12;}
        .card{background:var(--card);border:1px solid var(--border);border-radius:14px;padding:16px 18px 18px;
              box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-width:0;width:100%;}
        .card-head{display:flex;justify-content:space-between;align-items:flex-start;gap:10px;margin-bottom:12px;}
        .card-head h3{font-size:13.5px;font-weight:800;color:var(--text);}
        .card-head p{font-size:11px;color:var(--muted);margin-top:2px;}
        .chart-wrap{position:relative;width:100%;height:310px;}
        .chart-card.span-12 .chart-wrap{height:350px;}

        .icon-btn{display:inline-flex;align-items:center;justify-content:center;width:30px;height:30px;border-radius:8px;
                  background:var(--bg);border:1px solid var(--border);cursor:pointer;font-size:13px;
                  transition:all .15s;color:var(--text);flex-shrink:0;}
        .icon-btn:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);}

        .table-search{padding:7px 12px;border:1.5px solid var(--border);border-radius:8px;font-size:12px;font-family:inherit;
                      background:var(--bg);color:var(--text);min-width:240px;}
        .table-search:focus{outline:none;border-color:var(--primaire);background:var(--card);}

        .table-wrap{overflow:auto;border-radius:10px;border:1px solid var(--border);width:100%;}
        .data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}
        .data-table thead th{position:sticky;top:0;background:var(--thead-bg);color:var(--thead-text);padding:10px 10px;
                             text-align:left;font-weight:700;text-transform:uppercase;font-size:10px;letter-spacing:.3px;
                             cursor:pointer;user-select:none;}
        .data-table thead th:hover{background:var(--primaire-fonce);}
        .data-table thead th.right{text-align:right;}
        .data-table td{padding:10px 10px;border-bottom:1px solid var(--border);background:var(--card);white-space:nowrap;}
        .data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:700;}
        .data-table .num{font-variant-numeric:tabular-nums;}
        .data-table tbody tr.synth-row{cursor:pointer;transition:background .15s;}
        .data-table tbody tr.synth-row:hover td{background:var(--primaire-leger);}
        .data-table tbody tr.synth-row.open td{background:var(--primaire-leger);}
        .min-name{font-weight:700;color:var(--text);display:block;}
        .min-code{font-size:10.5px;color:var(--muted);font-family:'Courier New',monospace;}
        .net-pos{color:var(--success);} .net-neg{color:var(--error);}
        .empty-cell{text-align:center;padding:30px;color:var(--muted);}

        .detail-row td{padding:0 !important;background:var(--bg-alt) !important;white-space:normal !important;}
        .detail-panel{padding:14px 16px;}
        .detail-panel h4{font-size:13px;color:var(--text);margin-bottom:10px;border-bottom:1px dashed var(--border);padding-bottom:6px;}
        .detail-empty{padding:14px;color:var(--muted);font-size:12px;}
        .detail-table{width:100%;border-collapse:collapse;font-size:11.5px;}
        .detail-table th{background:var(--card);color:var(--muted);padding:7px 6px;text-align:left;
                         font-weight:700;text-transform:uppercase;font-size:9.5px;letter-spacing:.3px;border-bottom:1px solid var(--border);}
        .detail-table th.right{text-align:right;}
        .detail-table td{padding:7px 6px;border-bottom:1px solid var(--border);background:var(--bg-alt);}
        .detail-table td.right{text-align:right;font-variant-numeric:tabular-nums;font-weight:700;}
        .detail-table .motif{max-width:300px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}
        .code-cell{font-family:'Courier New',monospace;font-size:11px;background:var(--card);padding:2px 6px;
                   border-radius:5px;border:1px solid var(--border);font-weight:600;}
        .badge{padding:2px 8px;border-radius:20px;font-size:10.5px;font-weight:700;}
        .badge-intra{background:var(--info-subtle);color:var(--info-active);}
        .badge-inter{background:var(--warning-subtle);color:var(--warning-active);}

        .page-footer{display:flex;justify-content:space-between;align-items:center;padding:8px 4px 0;
                     font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;width:100%;}
        .page-footer strong{color:var(--text);}

        @media(max-width:1100px){.span-6{grid-column:span 12;} .kpi-grid{grid-template-columns:repeat(2,minmax(0,1fr));}}
        @media(max-width:700px){.kpi-grid{grid-template-columns:1fr;} .filter-field,.filter-field.wide{flex:1 1 100%;}}
        """;

    // ============================================================
    //  JS
    // ============================================================
    private static final String JS = """
        (function() {
          var css = getComputedStyle(document.documentElement);
          function cv(n){ return css.getPropertyValue(n).trim(); }
          var C = { text: cv('--text'), muted: cv('--muted'), border: cv('--border'), card: cv('--card'),
                    primary: cv('--primaire'), accent: cv('--secondaire'), success: cv('--success'),
                    error: cv('--error'), info: cv('--info'), warning: cv('--warning'), onPrimary: cv('--text-on-primary') };

          Chart.register(ChartDataLabels);
          Chart.defaults.font.family = "'Inter','Segoe UI',Arial,sans-serif";
          Chart.defaults.font.size = 11;
          Chart.defaults.color = C.muted;
          Chart.defaults.borderColor = C.border;
          Chart.defaults.plugins.datalabels.display = false;

          Chart.register({ id:'bgFill', beforeDraw:function(c){
            var x = c.canvas.getContext('2d'); x.save(); x.globalCompositeOperation='destination-over';
            x.fillStyle = C.card; x.fillRect(0,0,c.width,c.height); x.restore(); } });

          function compact(v){
            var a = Math.abs(v);
            if (a>=1e9) return (v/1e9).toLocaleString('fr-FR',{maximumFractionDigits:2})+' Md';
            if (a>=1e6) return (v/1e6).toLocaleString('fr-FR',{maximumFractionDigits:2})+' M';
            if (a>=1e3) return (v/1e3).toLocaleString('fr-FR',{maximumFractionDigits:1})+' k';
            return Number(v).toLocaleString('fr-FR');
          }
          function full(v){ return Number(v).toLocaleString('fr-FR',{maximumFractionDigits:0})+' Gdes'; }

          function grad(chart, color, horiz){
            var a = chart.chartArea; if (!a) return color;
            var g = horiz ? chart.ctx.createLinearGradient(a.left,0,a.right,0)
                          : chart.ctx.createLinearGradient(0,a.bottom,0,a.top);
            g.addColorStop(0,color+'70'); g.addColorStop(1,color); return g;
          }

          var TIP = { backgroundColor:C.card, titleColor:C.text, bodyColor:C.text, borderColor:C.border,
                      borderWidth:1, padding:10, cornerRadius:8 };

          function horizBar(id, labels, values, color){
            var el = document.getElementById(id); if (!el) return;
            new Chart(el.getContext('2d'), {
              type:'bar',
              data:{ labels:labels, datasets:[{ data:values, borderRadius:7, maxBarThickness:20,
                     backgroundColor:function(c){ return grad(c.chart,color,true); } }] },
              options:{
                responsive:true, maintainAspectRatio:false, indexAxis:'y',
                layout:{ padding:{ top:10, right:60, bottom:4, left:4 } },
                plugins:{
                  legend:{ display:false },
                  tooltip:Object.assign({},TIP,{ callbacks:{ label:function(c){ return ' '+full(c.parsed.x); } } }),
                  datalabels:{ display:function(c){ return c.dataset.data[c.dataIndex] > 0; },
                               anchor:'end', align:'end', color:C.text, clip:false,
                               font:{ weight:'700', size:10.5 }, formatter:function(v){ return compact(v); } }
                },
                scales:{
                  x:{ beginAtZero:true, grid:{ color:C.border }, border:{ display:false },
                      ticks:{ color:C.muted, callback:function(v){ return compact(v); } } },
                  y:{ grid:{ display:false }, ticks:{ color:C.text, font:{ weight:'600', size:10.5 } } }
                }
              }
            });
          }

          function netBar(id, labels, values){
            var el = document.getElementById(id); if (!el) return;
            var colors = values.map(function(v){ return v >= 0 ? C.success : C.error; });
            new Chart(el.getContext('2d'), {
              type:'bar',
              data:{ labels:labels, datasets:[{ data:values, borderRadius:7, maxBarThickness:26,
                     backgroundColor:colors }] },
              options:{
                responsive:true, maintainAspectRatio:false, indexAxis:'y',
                layout:{ padding:{ top:10, right:70, bottom:4, left:4 } },
                plugins:{
                  legend:{ display:false },
                  tooltip:Object.assign({},TIP,{ callbacks:{ label:function(c){
                    var v = c.parsed.x; return ' Net : '+(v>=0?'+':'')+full(v); } } }),
                  datalabels:{ display:true, anchor:function(c){ return c.dataset.data[c.dataIndex] >= 0 ? 'end' : 'start'; },
                               align:function(c){ return c.dataset.data[c.dataIndex] >= 0 ? 'end' : 'start'; },
                               color:C.text, clip:false, font:{ weight:'700', size:10.5 },
                               formatter:function(v){ return (v>=0?'+':'')+compact(v); } }
                },
                scales:{
                  x:{ grid:{ color:C.border }, border:{ display:false },
                      ticks:{ color:C.muted, callback:function(v){ return compact(v); } } },
                  y:{ grid:{ display:false }, ticks:{ color:C.text, font:{ weight:'600', size:10.5 } } }
                }
              }
            });
          }

          horizBar('cCede', D.cedeLabels, D.cedeValues, C.error);
          horizBar('cRecu', D.recuLabels, D.recuValues, C.success);
          netBar('cNet', D.netLabels, D.netValues);

          window.exportChart = function(id){
            var el = document.getElementById(id); if (!el) return;
            var a = document.createElement('a');
            a.download = 'dashboard_reamenagements_'+id+'.png';
            a.href = el.toDataURL('image/png'); a.click();
          };

          // Auto-submit filtres
          document.querySelectorAll('.auto-filter').forEach(function(sel){
            sel.addEventListener('change', function(){ var f=document.getElementById('filtersForm'); if (f) f.submit(); });
          });

          // Recherche live dans le tableau
          var search = document.getElementById('tableSearch');
          if (search) {
            search.addEventListener('input', function(){
              var q = this.value.toLowerCase();
              document.querySelectorAll('#synthTable tbody tr.synth-row').forEach(function(tr){
                var txt = tr.textContent.toLowerCase();
                var code = tr.getAttribute('data-code');
                tr.style.display = (!q || txt.indexOf(q) >= 0) ? '' : 'none';
                var det = document.querySelector('tr.detail-row[data-parent="'+code+'"]');
                if (det && tr.style.display === 'none') det.style.display = 'none';
              });
            });
          }

          // Drill-down : clic sur ligne
          document.querySelectorAll('#synthTable tbody tr.synth-row').forEach(function(tr){
            tr.addEventListener('click', function(){
              var code = this.getAttribute('data-code');
              var det = document.querySelector('tr.detail-row[data-parent="'+code+'"]');
              if (!det) return;
              var open = det.style.display !== 'none';
              det.style.display = open ? 'none' : '';
              this.classList.toggle('open', !open);
            });
          });

          // Tri colonnes
          var sortState = { key:null, dir:1 };
          document.querySelectorAll('#synthTable thead th[data-sort]').forEach(function(th){
            th.addEventListener('click', function(){
              var key = this.getAttribute('data-sort');
              if (sortState.key === key) sortState.dir = -sortState.dir; else { sortState.key = key; sortState.dir = 1; }
              var tbody = document.querySelector('#synthTable tbody');
              var rows = Array.from(tbody.querySelectorAll('tr.synth-row'));
              rows.sort(function(a,b){
                var va, vb;
                if (key === 'libelle') {
                  va = a.querySelector('.min-name').textContent.toLowerCase();
                  vb = b.querySelector('.min-name').textContent.toLowerCase();
                  return va.localeCompare(vb) * sortState.dir;
                }
                var idx = { cede:1, recu:2, net:3, nbTransferts:4, nbIntra:5, nbInter:6, allocations:7, ratio:8 }[key];
                va = parseFloat(a.children[idx].textContent.replace(/[^\\d.-]/g,'')) || 0;
                vb = parseFloat(b.children[idx].textContent.replace(/[^\\d.-]/g,'')) || 0;
                return (va - vb) * sortState.dir;
              });
              rows.forEach(function(r){
                tbody.appendChild(r);
                var det = document.querySelector('tr.detail-row[data-parent="'+r.getAttribute('data-code')+'"]');
                if (det) tbody.appendChild(det);
              });
            });
          });
        })();
        """;
}