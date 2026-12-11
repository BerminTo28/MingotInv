import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class UIGraphique {

    private UIGraphique() {
    }

    public static void render(PrintWriter out,
                              ThemeDefined theme,
                              ThemeConfig cfg,
                              String ctx,
                              User currentUser,
                              int nb,
                              boolean vide,
                              String ministere,
                              String exercice,
                              String type,
                              String mesure,
                              Map<String, String> minOptions,
                              Map<String, String> exOptions,
                              Map<String, String> typeOptions,
                              Map<String, String> mesureOptions,
                              Map<String, String> sigles,
                              List<Reamenagement> filtres,
                              Map<String, Integer> entiteParProjet,
                              KpiData kpiData,
                              List<String> trendLabels,
                              List<String> minKeys,
                              List<Integer> alKeys,
                              List<Integer> artKeys,
                              List<String> projKeys,
                              Map<String, String> jRoot) {

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + cfg.getMode().name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Dashboard des réaménagements</title>");
        if (!vide) {
            out.println("<script src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.0/dist/chart.umd.min.js\"></script>");
            out.println("<script src=\"https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2.2.0/dist/chartjs-plugin-datalabels.min.js\"></script>");
        }
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        out.println("<style>");
        out.println(":root{");
        out.print(GraphiqueOthers.buildCssVars(theme));
        out.println("}");
        out.println(CSS);
        out.println("</style>");
        out.println("</head>");
        out.println("<body>");
        out.println("<div class=\"app-container\">");

        // ----- Filtres 3D -----
        out.println("<section class=\"filters-section\">");
        out.println("<form method=\"GET\" id=\"filtersForm\" action=\"" + GraphiqueOthers.esc(ctx) + "/graphique\" class=\"filters-row\">");
        printSelect(out, "ministere", "Ministère / Entité", minOptions, ministere, "wide");
        printSelect(out, "exercice", "Exercice fiscal", exOptions, exercice, "");
        printSelect(out, "type", "Type de transfert", typeOptions, type, "");
        printSelect(out, "mesure", "Mesure", mesureOptions, mesure, "");
        out.println("<div class=\"filter-buttons\">");
        out.println("<a href=\"" + GraphiqueOthers.esc(ctx) + "/graphique\" class=\"btn-filter btn-filter-secondary\">Réinitialiser</a>");
        out.println("</div>");
        out.println("<div class=\"header-actions\">");
        out.println("<span class=\"info-badge\">🔁 " + nb + " réaménagement(s)</span>");
        out.println("<a href=\"" + GraphiqueOthers.esc(ctx) + "/dashboard-reamenagements\" "
                + "class=\"btn-filter btn-filter-primary\" "
                + "title=\"Vue consolidée par ministère\">"
                + "🏛️ Dashboard ministères</a>");
        out.println("</div>");
        out.println("</form>");
        out.println("</section>");

        // ----- Bandeau de contexte -----
        out.println("<div class=\"hero\">");
        out.println("<div><h1>📊 Dashboard des réaménagements</h1>");
        out.println("<p>Transferts budgétaires INTRA / INTER par ministère, exercice et alinéa</p></div>");
        out.println("<div class=\"chips\">");
        out.println("<span class=\"chip\">🏛️ " + GraphiqueOthers.esc(ministere.isEmpty() ? "Tous les ministères"
                : GraphiqueOthers.libelleMin(sigles, ministere)) + "</span>");
        out.println("<span class=\"chip\">📅 " + GraphiqueOthers.esc(exercice.isEmpty() ? "Tous les exercices" : exercice) + "</span>");
        out.println("<span class=\"chip\">🔀 " + GraphiqueOthers.esc(GraphiqueOthers.TYPE_TOUS.equals(type) ? "INTRA + INTER" : type) + "</span>");
        out.println("<span class=\"chip\">📐 " + GraphiqueOthers.esc(mesure) + "</span>");
        out.println("</div></div>");

        if (vide) {
            out.println("<div class=\"card\"><div class=\"empty-state\">");
            out.println("<div class=\"empty-icon\">📭</div>");
            out.println("<h2>Aucun réaménagement trouvé</h2>");
            out.println("<p>Aucun réaménagement ne correspond aux filtres sélectionnés.</p>");
            out.println("</div></div>");
        } else {
            // ----- KPI -----
            out.println("<div class=\"kpi-grid\">");
            kpi(out, "k1", "🔁", "Réaménagements", GraphiqueOthers.fmtInt(nb),
                    "INTRA " + GraphiqueOthers.countType(filtres, "INTRA")
                    + " · INTER " + GraphiqueOthers.countType(filtres, "INTER"), null);
            kpi(out, "k2", "💰", "Montant transféré", GraphiqueOthers.fmtCompact(kpiData.total) + " Gdes",
                    "INTRA " + GraphiqueOthers.fmtCompact(kpiData.totalIntra) + " · INTER "
                    + GraphiqueOthers.fmtCompact(kpiData.totalInter),
                    GraphiqueOthers.fmtInt(kpiData.total) + " Gdes");
            kpi(out, "k3", "📏", "Montant moyen", GraphiqueOthers.fmtCompact(kpiData.moyenne) + " Gdes",
                    "par réaménagement", GraphiqueOthers.fmtInt(kpiData.moyenne) + " Gdes");
            kpi(out, "k4", "🏛️", "Ministères concernés", GraphiqueOthers.fmtInt(kpiData.minsConcernes),
                    "source ou destination", null);
            kpi(out, "k5", "🔀", "Part INTER", String.format(Locale.FRANCE, "%.1f %%", kpiData.partInter),
                    "du montant transféré", null);
            kpi(out, "k6", "🏦", "Allocations actuelles", GraphiqueOthers.fmtCompact(kpiData.allocations) + " Gdes",
                    String.format(Locale.FRANCE, "transféré = %.1f %% (indicatif)", kpiData.ratioAlloc),
                    GraphiqueOthers.fmtInt(kpiData.allocations) + " Gdes");
            out.println("</div>");

            // ----- Graphiques -----
            out.println("<div class=\"dash-grid\">");

            int nTrend = trendLabels.size();
            int wTrend = Math.min(1100, Math.max(380, 150 + nTrend * 110));
            chartCard(out, "span-7", "Évolution par exercice fiscal",
                    mesure + (ministere.isEmpty() ? "" : " · " + GraphiqueOthers.libelleMin(sigles, ministere)),
                    "cTrend", "max-width:" + wTrend + "px;height:330px;", nTrend > 0);

            chartCard(out, "span-5", "Répartition INTRA / INTER", mesure, "cType",
                    "max-width:360px;height:310px;", kpiData.typeTotal > 0);

            chartCard(out, "span-6", "Par ministère / entité : cédé vs reçu", "Top " + GraphiqueServlet.TOP_N + " · " + mesure,
                    "cMin", "height:" + GraphiqueOthers.hHeight(minKeys.size()) + "px;", !minKeys.isEmpty());

            chartCard(out, "span-6", "Par alinéa : débité (source) vs crédité (destination)", "Top " + GraphiqueServlet.TOP_N + " · " + mesure,
                    "cAl", "height:" + GraphiqueOthers.hHeight(alKeys.size()) + "px;", !alKeys.isEmpty());

            chartCard(out, "span-5", "Fonds cédés par article", "Regroupement des alinéas (alinéa ÷ 100)",
                    "cArt", "max-width:460px;height:340px;", !artKeys.isEmpty());

            chartCard(out, "span-7", "Projets sources les plus sollicités", "Top 8 · " + mesure,
                    "cProj", "height:" + GraphiqueOthers.hHeight(projKeys.size()) + "px;", !projKeys.isEmpty());

            out.println("</div>");

            // ----- Derniers réaménagements -----
            out.println("<div class=\"card table-card\">");
            out.println("<div class=\"card-head\"><div><h3>🗂️ Derniers réaménagements</h3>");
            out.println("<p>Les 10 plus récents de la sélection</p></div></div>");
            out.println("<div class=\"table-wrap\"><table class=\"data-table\">");
            out.println("<thead><tr><th>Date</th><th>Exercice</th><th>Type</th><th>Projet source</th>"
                    + "<th>Projet destination</th><th>Ministère</th><th class=\"right\">Montant (Gdes)</th><th>Motif</th></tr></thead><tbody>");
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE);
            int shown = 0;
            for (Reamenagement r : filtres) {
                if (shown++ >= 10) break;
                Object d = r.getDateCreation();
                String date = (d instanceof java.util.Date) ? sdf.format((java.util.Date) d) : (d == null ? "-" : String.valueOf(d));
                Integer es = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdSource());
                Integer ed = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdDestination());
                String ms = GraphiqueOthers.libelleMin(sigles, es == null ? "" : GraphiqueOthers.code4(es));
                String md = GraphiqueOthers.libelleMin(sigles, ed == null ? "" : GraphiqueOthers.code4(ed));
                String t = GraphiqueOthers.typeOf(r);
                out.println("<tr>");
                out.println("<td>" + GraphiqueOthers.esc(date) + "</td>");
                out.println("<td>" + GraphiqueOthers.esc(GraphiqueOthers.safe(r.getExerciceFiscal(), "-")) + "</td>");
                out.println("<td><span class=\"badge " + ("INTER".equals(t) ? "badge-inter" : "badge-intra") + "\">" + GraphiqueOthers.esc(t) + "</span></td>");
                out.println("<td><span class=\"code-cell\">" + GraphiqueOthers.esc(GraphiqueOthers.safe(r.getProjetIdSource(), "-")) + "</span></td>");
                out.println("<td><span class=\"code-cell\">" + GraphiqueOthers.esc(GraphiqueOthers.safe(r.getProjetIdDestination(), "-")) + "</span></td>");
                out.println("<td>" + GraphiqueOthers.esc(ms.equals(md) ? ms : ms + " → " + md) + "</td>");
                out.println("<td class=\"right\">" + GraphiqueOthers.fmtInt(r.getMontantTotalTransfert()) + "</td>");
                out.println("<td class=\"motif\" title=\"" + GraphiqueOthers.esc(GraphiqueOthers.safe(r.getMotif(), "")) + "\">"
                        + GraphiqueOthers.esc(GraphiqueOthers.safe(r.getMotif(), "-")) + "</td>");
                out.println("</tr>");
            }
            out.println("</tbody></table></div>");
            out.println("</div>");
        }

        // ----- Pied de page -----
        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>" + GraphiqueOthers.esc(GraphiqueOthers.safe(currentUser.getNom(), "")) + " "
                + GraphiqueOthers.esc(GraphiqueOthers.safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("<span>Total affiché : <strong>" + nb + "</strong></span>");
        out.println("<span>DASIP - République d'Haïti</span>");
        out.println("</div>");

        out.println("</div>");

        // ----- Scripts -----
        out.println("<script>");
        out.println(JS_FILTERS);
        if (!vide) {
            out.println(JS_CHARTS.replace("@@DATA@@", GraphiqueOthers.jsonObject(jRoot)));
        }
        out.println("</script>");
        out.println("</body>");
        out.println("</html>");
    }

    private static void printSelect(PrintWriter out, String id, String label,
                                    Map<String, String> options, String selected, String extraClass) {
        out.println("<div class=\"filter-field " + extraClass + "\">");
        out.println("<label for=\"" + id + "\">" + GraphiqueOthers.esc(label) + "</label>");
        out.println("<select id=\"" + id + "\" name=\"" + id + "\" class=\"auto-filter\">");
        for (Map.Entry<String, String> o : options.entrySet()) {
            out.println("<option value=\"" + GraphiqueOthers.esc(o.getKey()) + "\""
                    + (o.getKey().equals(selected) ? " selected" : "") + ">" + GraphiqueOthers.esc(o.getValue()) + "</option>");
        }
        out.println("</select></div>");
    }

    private static void kpi(PrintWriter out, String cls, String icon, String label,
                            String value, String sub, String title) {
        out.println("<div class=\"kpi " + cls + "\"" + (title != null ? " title=\"" + GraphiqueOthers.esc(title) + "\"" : "") + ">");
        out.println("<div class=\"kpi-top\"><span class=\"kpi-label\">" + GraphiqueOthers.esc(label) + "</span>"
                + "<span class=\"kpi-icon\">" + icon + "</span></div>");
        out.println("<div class=\"kpi-value\">" + GraphiqueOthers.esc(value) + "</div>");
        out.println("<div class=\"kpi-sub\">" + GraphiqueOthers.esc(sub) + "</div>");
        out.println("</div>");
    }

    private static void chartCard(PrintWriter out, String span, String title, String subtitle,
                                  String canvasId, String wrapStyle, boolean hasData) {
        out.println("<div class=\"card chart-card " + span + "\">");
        out.println("<div class=\"card-head\"><div><h3>" + GraphiqueOthers.esc(title) + "</h3><p>" + GraphiqueOthers.esc(subtitle) + "</p></div>");
        if (hasData) {
            out.println("<button type=\"button\" class=\"icon-btn\" title=\"Exporter en PNG\" "
                    + "onclick=\"exportChart('" + canvasId + "','" + canvasId + "')\">📥</button>");
        }
        out.println("</div>");
        if (hasData) {
            out.println("<div class=\"chart-wrap\" style=\"" + wrapStyle + "\"><canvas id=\"" + canvasId + "\"></canvas></div>");
        } else {
            out.println("<div class=\"mini-empty\">Aucune donnée pour cette sélection.</div>");
        }
        out.println("</div>");
    }

    public static class KpiData {
        public long total;
        public long totalIntra;
        public long totalInter;
        public long moyenne;
        public int  minsConcernes;
        public double partInter;
        public long allocations;
        public double ratioAlloc;
        public double typeTotal;
    }

    // ============================================================
    //  CSS (Adapté pour s'ouvrir au maximum de la largeur de l'écran)
    // ============================================================
    private static final String CSS = """
        *{box-sizing:border-box;margin:0;padding:0;}
        html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;width:100%;overflow-x:hidden;}
        
        /* 💡 Modifié : width: 100% et max-width retiré (ou 100%) pour occuper tout l'espace disponible */
        .app-container{display:flex;flex-direction:column;width:100%;max-width:100%;margin:0;padding:12px 24px 20px;gap:14px;}

        .btn,.btn-filter{font-family:inherit;}
        .header-actions{display:flex;gap:8px;flex-wrap:wrap;align-items:center;margin-left:auto;}
        .info-badge{background:var(--primaire-leger);color:var(--primaire);padding:6px 13px;border-radius:50px;font-size:11px;font-weight:700;border:1px solid var(--border);box-shadow:0 2px 0 var(--border);}

        .filters-section{position:sticky;top:0;z-index:30;padding-top:2px;flex-shrink:0;}
        .filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 12px;background:var(--card);padding:10px 16px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}
        .filter-field{display:flex;flex-direction:column;gap:3px;flex:1 1 220px;min-width:180px;}
        .filter-field.wide{flex:2 1 320px;min-width:260px;}
        .filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}
        .filter-field select{padding:8px 10px;border:1.5px solid var(--border);border-radius:9px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:600;cursor:pointer;transition:transform .15s ease,box-shadow .15s ease,border-color .15s ease,background .15s ease;box-shadow:0 2px 0 var(--border),inset 0 1px 2px var(--shadow);width:100%;}
        .filter-field select:hover{border-color:var(--primaire);background:var(--card);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire),0 6px 12px var(--shadow);}
        .filter-field select:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 2px 0 var(--primaire),0 0 0 3px color-mix(in srgb, var(--primaire) 18%, transparent);}
        .filter-field select:active{transform:translateY(1px);box-shadow:0 0 0 var(--primaire);}
        .filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto;}
        .btn-filter{display:inline-flex;align-items:center;justify-content:center;padding:9px 14px;border-radius:9px;font-size:11.5px;font-weight:800;letter-spacing:0.4px;cursor:pointer;border:none;text-decoration:none;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;text-transform:uppercase;}
        .btn-filter-secondary{background:var(--card);color:var(--primaire);border:1.5px solid var(--primaire);box-shadow:0 2px 0 var(--primaire),0 3px 8px color-mix(in srgb, var(--primaire) 12%, transparent);}
        .btn-filter-secondary:hover{transform:translateY(-1px);background:var(--primaire-leger);box-shadow:0 3px 0 var(--primaire),0 6px 12px color-mix(in srgb, var(--primaire) 20%, transparent);}
        .btn-filter-secondary:active{transform:translateY(1px);box-shadow:0 0 0 var(--primaire);}
        .btn-filter-primary{background:var(--primaire);color:var(--text-on-primary);border:1.5px solid var(--primaire);box-shadow:0 2px 0 var(--primaire-fonce),0 3px 8px color-mix(in srgb, var(--primaire) 22%, transparent);}
        .btn-filter-primary:hover{transform:translateY(-1px);background:var(--primaire-fonce);box-shadow:0 3px 0 var(--primaire-fonce),0 6px 12px color-mix(in srgb, var(--primaire) 30%, transparent);}
        .btn-filter-primary:active{transform:translateY(1px);box-shadow:0 0 0 var(--primaire);}

        .hero{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;background:linear-gradient(135deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);border-radius:14px;padding:14px 20px;box-shadow:0 2px 0 var(--primaire-ombre),0 8px 20px color-mix(in srgb, var(--primaire) 25%, transparent);}
        .hero h1{font-size:16px;font-weight:800;letter-spacing:.2px;}
        .hero p{font-size:11.5px;opacity:.85;margin-top:2px;}
        .chips{display:flex;gap:6px;flex-wrap:wrap;}
        .chip{background:color-mix(in srgb, var(--text-on-primary) 18%, transparent);border:1px solid color-mix(in srgb, var(--text-on-primary) 28%, transparent);padding:4px 11px;border-radius:50px;font-size:11px;font-weight:700;}

        .kpi-grid{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:14px;}
        .kpi{--accent:var(--primaire);position:relative;background:var(--card);border:1px solid var(--border);border-radius:14px;padding:14px 14px 12px 18px;overflow:hidden;box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);transition:transform .18s ease,box-shadow .18s ease;}
        .kpi::before{content:'';position:absolute;left:0;top:0;bottom:0;width:5px;background:var(--accent);}
        .kpi:hover{transform:translateY(-3px);box-shadow:0 3px 0 var(--accent),0 12px 26px var(--shadow);}
        .kpi.k2{--accent:var(--secondaire);} .kpi.k3{--accent:var(--info);} .kpi.k4{--accent:var(--success);}
        .kpi.k5{--accent:var(--warning);} .kpi.k6{--accent:var(--error);}
        .kpi-top{display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;}
        .kpi-label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:.5px;}
        .kpi-icon{width:30px;height:30px;border-radius:9px;display:flex;align-items:center;justify-content:center;background:color-mix(in srgb, var(--accent) 16%, var(--card));font-size:15px;}
        .kpi-value{font-size:21px;font-weight:800;color:var(--text);font-variant-numeric:tabular-nums;line-height:1.1;white-space:nowrap;}
        .kpi-sub{font-size:11px;color:var(--muted);margin-top:5px;}

        .dash-grid{display:grid;grid-template-columns:repeat(12,minmax(0,1fr));gap:14px;}
        .span-5{grid-column:span 5;} .span-6{grid-column:span 6;} .span-7{grid-column:span 7;}

        .card{background:var(--card);border:1px solid var(--border);border-radius:14px;padding:16px 18px 18px;box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);transition:transform .2s ease,box-shadow .2s ease;min-width:0;width:100%;}
        .card:hover{transform:translateY(-2px);box-shadow:0 3px 0 var(--primaire),0 12px 28px var(--shadow);}
        .card-head{display:flex;justify-content:space-between;align-items:flex-start;gap:10px;margin-bottom:12px;}
        .card-head h3{font-size:13.5px;font-weight:800;color:var(--text);}
        .card-head p{font-size:11px;color:var(--muted);margin-top:2px;}
        .chart-wrap{position:relative;width:100%;margin:0 auto;}
        .mini-empty{padding:40px 10px;text-align:center;color:var(--muted);font-size:12.5px;}

        .icon-btn{display:inline-flex;align-items:center;justify-content:center;width:30px;height:30px;border-radius:8px;background:var(--bg);border:1px solid var(--border);cursor:pointer;font-size:13px;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;font-family:inherit;box-shadow:0 2px 0 var(--border);color:var(--text);flex-shrink:0;}
        .icon-btn:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire);}
        .icon-btn:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}

        .table-wrap{overflow:auto;border-radius:10px;border:1px solid var(--border);width:100%;}
        .data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}
        .data-table thead th{position:sticky;top:0;background:var(--thead-bg);color:var(--thead-text);padding:10px 10px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10px;letter-spacing:.3px;}
        .data-table td{padding:10px 10px;border-bottom:1px solid var(--border);background:var(--card);white-space:nowrap;transition:background .15s ease;}
        .data-table tbody tr:hover td{background:var(--primaire-leger);}
        .data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:700;}
        .data-table .motif{max-width:320px;overflow:hidden;text-overflow:ellipsis;}
        .code-cell{font-family:'Courier New',monospace;font-size:11.5px;background:var(--bg-alt);padding:2px 8px;border-radius:6px;border:1px solid var(--border);font-weight:600;}
        .badge{padding:3px 10px;border-radius:20px;font-size:11px;font-weight:700;}
        .badge-intra{background:var(--info-subtle);color:var(--info-active);}
        .badge-inter{background:var(--warning-subtle);color:var(--warning-active);}

        .empty-state{text-align:center;padding:50px 20px;color:var(--muted);}
        .empty-icon{font-size:48px;margin-bottom:16px;}
        .empty-state h2{font-size:18px;color:var(--text);margin-bottom:8px;}
        .empty-state p{font-size:14px;}

        .page-footer{display:flex;justify-content:space-between;align-items:center;padding:8px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;}
        .page-footer strong{color:var(--text);}

        @media(max-width:1350px){.kpi-grid{grid-template-columns:repeat(3,minmax(0,1fr));}}
        @media(max-width:1100px){.span-5,.span-6,.span-7{grid-column:span 12;} .header-actions{margin-left:0;flex:1 1 100%;}}
        @media(max-width:900px){
          .app-container{padding:10px;}
          .filters-section{position:static;}
          .filter-field,.filter-field.wide{flex:1 1 45%;}
          .filter-buttons{flex:1 1 100%;justify-content:flex-end;}
        }
        @media(max-width:600px){
          .kpi-grid{grid-template-columns:repeat(2,minmax(0,1fr));}
          .filter-field,.filter-field.wide{flex:1 1 100%;}
          .btn-filter{width:100%;}
        }
        """;

    // ============================================================
    //  JS
    // ============================================================
    private static final String JS_FILTERS = """
        document.addEventListener('DOMContentLoaded', function() {
          var form = document.getElementById('filtersForm');
          document.querySelectorAll('.auto-filter').forEach(function(sel) {
            sel.addEventListener('change', function() { if (form) form.submit(); });
          });
        });
        """;

    private static final String JS_CHARTS = """
        (function() {
          var D = @@DATA@@;
          var css = getComputedStyle(document.documentElement);
          function cv(n) { return css.getPropertyValue(n).trim(); }
          var C = { text: cv('--text'), muted: cv('--muted'), border: cv('--border'), card: cv('--card'),
                    primary: cv('--primaire'), accent: cv('--secondaire'), error: cv('--error'),
                    success: cv('--success'), onPrimary: cv('--text-on-primary') };
          var PAL = D.palette;

          Chart.register(ChartDataLabels);
          Chart.defaults.font.family = "'Inter','Segoe UI',Arial,sans-serif";
          Chart.defaults.font.size = 11;
          Chart.defaults.color = C.muted;
          Chart.defaults.borderColor = C.border;
          Chart.defaults.plugins.datalabels.display = false;

          Chart.register({ id: 'bgFill', beforeDraw: function(c) {
            var x = c.canvas.getContext('2d'); x.save(); x.globalCompositeOperation = 'destination-over';
            x.fillStyle = C.card; x.fillRect(0, 0, c.width, c.height); x.restore(); } });

          function compact(v) {
            if (D.isCount) return Number(v).toLocaleString('fr-FR');
            var a = Math.abs(v);
            if (a >= 1e9) return (v / 1e9).toLocaleString('fr-FR', { maximumFractionDigits: 2 }) + ' Md';
            if (a >= 1e6) return (v / 1e6).toLocaleString('fr-FR', { maximumFractionDigits: 2 }) + ' M';
            if (a >= 1e3) return (v / 1e3).toLocaleString('fr-FR', { maximumFractionDigits: 1 }) + ' k';
            return Number(v).toLocaleString('fr-FR');
          }
          function full(v) {
            return D.isCount ? Number(v).toLocaleString('fr-FR')
                             : Number(v).toLocaleString('fr-FR', { maximumFractionDigits: 0 }) + ' Gdes';
          }
          function grad(chart, color, horiz) {
            var a = chart.chartArea; if (!a) return color;
            var g = horiz ? chart.ctx.createLinearGradient(a.left, 0, a.right, 0)
                          : chart.ctx.createLinearGradient(0, a.bottom, 0, a.top);
            g.addColorStop(0, color + '80'); g.addColorStop(1, color); return g;
          }
          function gradArea(chart) {
            var a = chart.chartArea; if (!a) return C.primary + '33';
            var g = chart.ctx.createLinearGradient(0, a.top, 0, a.bottom);
            g.addColorStop(0, C.primary + '66'); g.addColorStop(1, C.primary + '05'); return g;
          }
          var TIP = { backgroundColor: C.card, titleColor: C.text, bodyColor: C.text, borderColor: C.border,
                      borderWidth: 1, padding: 12, cornerRadius: 10, boxPadding: 5 };

          function mk(id, cfg) {
            var el = document.getElementById(id);
            if (el) new Chart(el.getContext('2d'), cfg);
          }

          function barOpts(horiz, legend) {
            var valAxis = { beginAtZero: true, grid: { color: C.border }, border: { display: false },
                            ticks: { color: C.muted, callback: function(v) { return compact(v); } } };
            var catAxis = { grid: { display: false }, ticks: { color: C.text, font: { weight: '600' } } };
            return {
              responsive: true, maintainAspectRatio: false, indexAxis: horiz ? 'y' : 'x',
              layout: { padding: { top: 24, right: horiz ? 64 : 12, bottom: 4, left: 4 } },
              plugins: {
                legend: { display: legend, position: 'top', align: 'end',
                          labels: { color: C.text, usePointStyle: true, boxWidth: 8, font: { weight: '600' } } },
                tooltip: Object.assign({}, TIP, { callbacks: { label: function(c) {
                  var v = horiz ? c.parsed.x : c.parsed.y;
                  return ' ' + c.dataset.label + ' : ' + full(v); } } }),
                datalabels: { display: function(c) { return c.dataset.data[c.dataIndex] > 0; },
                              anchor: 'end', align: horiz ? 'end' : 'top', color: C.text, clip: false,
                              font: { weight: '700', size: 10.5 }, formatter: function(v) { return compact(v); } }
              },
              scales: horiz ? { x: valAxis, y: catAxis } : { y: valAxis, x: catAxis }
            };
          }

          function doughnutOpts(centerText, centerSub) {
            return {
              responsive: true, maintainAspectRatio: false, cutout: '62%',
              layout: { padding: 10 },
              plugins: {
                legend: { position: 'bottom', labels: { color: C.text, usePointStyle: true, padding: 14, font: { weight: '600' } } },
                tooltip: Object.assign({}, TIP, { callbacks: { label: function(c) {
                  var t = c.dataset.data.reduce(function(a, b) { return a + b; }, 0);
                  var p = t > 0 ? c.parsed / t * 100 : 0;
                  return ' ' + c.label + ' : ' + full(c.parsed) + ' (' + p.toFixed(1) + '%)'; } } }),
                datalabels: { display: true, color: C.onPrimary, font: { weight: '800', size: 11 },
                  formatter: function(v, ctx) {
                    var t = ctx.chart.data.datasets[0].data.reduce(function(a, b) { return a + b; }, 0);
                    var p = t > 0 ? v / t * 100 : 0;
                    return p >= 4 ? p.toFixed(0) + '%' : ''; } },
                centerText: { text: centerText, sub: centerSub }
              }
            };
          }

          var centerPlugin = { id: 'centerText', afterDraw: function(c, a, o) {
            if (!o || !o.text) return;
            var m = c.getDatasetMeta(0).data[0]; if (!m) return;
            var x = c.ctx; x.save(); x.textAlign = 'center'; x.textBaseline = 'middle';
            x.fillStyle = C.text; x.font = "800 20px Inter, sans-serif"; x.fillText(o.text, m.x, m.y - 6);
            x.fillStyle = C.muted; x.font = "600 11px Inter, sans-serif"; x.fillText(o.sub, m.x, m.y + 14);
            x.restore(); } };

          // 1) Évolution par exercice
          (function() {
            var line = D.trend.labels.length >= 4;
            var ds = { label: D.mesureLabel, data: D.trend.values };
            function isSel(c) { return D.trend.labels[c.dataIndex] === D.trend.selected; }
            if (line) {
              ds.borderColor = C.primary; ds.borderWidth = 3; ds.tension = 0.35; ds.fill = true;
              ds.backgroundColor = function(c) { return gradArea(c.chart); };
              ds.pointRadius = 6; ds.pointHoverRadius = 9; ds.pointBorderWidth = 3;
              ds.pointBackgroundColor = function(c) { return isSel(c) ? C.accent : C.card; };
              ds.pointBorderColor = function(c) { return isSel(c) ? C.accent : C.primary; };
            } else {
              ds.backgroundColor = function(c) { return grad(c.chart, isSel(c) ? C.accent : C.primary, false); };
              ds.borderRadius = 10; ds.borderSkipped = false; ds.maxBarThickness = 64;
            }
            mk('cTrend', { type: line ? 'line' : 'bar', data: { labels: D.trend.labels, datasets: [ds] }, options: barOpts(false, false) });
          })();

          // 2) INTRA / INTER
          mk('cType', { type: 'doughnut', plugins: [centerPlugin],
            data: { labels: D.type.labels, datasets: [{ data: D.type.values, backgroundColor: [C.primary, C.accent],
                    borderColor: C.card, borderWidth: 3, hoverOffset: 10 }] },
            options: doughnutOpts(compact(D.type.total), D.isCount ? 'transferts' : 'Gdes') });

          // 3) Par ministère : cédé vs reçu
          function groupedHoriz(id, block) {
            mk(id, { type: 'bar', data: { labels: block.labels, datasets: [
              { label: 'Cédé (source)', data: block.cede, borderRadius: 7, maxBarThickness: 20,
                backgroundColor: function(c) { return grad(c.chart, C.error, true); } },
              { label: 'Reçu (destination)', data: block.recu, borderRadius: 7, maxBarThickness: 20,
                backgroundColor: function(c) { return grad(c.chart, C.success, true); } }
            ] }, options: barOpts(true, true) });
          }
          groupedHoriz('cMin', D.ministere);

          // 4) Par alinéa : débité vs crédité
          groupedHoriz('cAl', D.alinea);

          // 5) Fonds cédés par article
          mk('cArt', { type: 'doughnut',
            data: { labels: D.article.labels, datasets: [{ data: D.article.values,
                    backgroundColor: D.article.labels.map(function(_, i) { return PAL[i % PAL.length]; }),
                    borderColor: C.card, borderWidth: 3, hoverOffset: 10 }] },
            options: doughnutOpts('', '') });

          // 6) Projets sources
          mk('cProj', { type: 'bar',
            data: { labels: D.projets.labels, datasets: [{ label: D.mesureLabel, data: D.projets.values,
                    borderRadius: 7, maxBarThickness: 22,
                    backgroundColor: function(c) { return grad(c.chart, C.primary, true); } }] },
            options: barOpts(true, false) });

          window.exportChart = function(id, name) {
            var el = document.getElementById(id); if (!el) return;
            var a = document.createElement('a');
            a.download = 'reamenagements_' + name + '.png';
            a.href = el.toDataURL('image/png'); a.click();
          };
        })();
        """;
}