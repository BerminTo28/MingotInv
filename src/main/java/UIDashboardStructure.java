public class UIDashboardStructure {

    private UIDashboardStructure() {
    }

    /**
     * Génère une carte de graphique : titre, sous-titre, canvas
     * et message "aucune donnée" (id du canvas + "Empty").
     */
    private static void chartCard(
            StringBuilder html,
            String classes,
            String accent,
            String icone,
            String titre,
            String sousTitre,
            String canvasId
    ) {
        html.append("<article class=\"chart-card ").append(classes)
            .append("\" data-accent=\"").append(accent).append("\">\n")
            .append("    <div class=\"chart-head\">\n")
            .append("        <h3><i class=\"fas ").append(icone).append("\"></i> ")
            .append(titre).append("</h3>\n")
            .append("        <span class=\"chart-sub\">").append(sousTitre).append("</span>\n")
            .append("    </div>\n")
            .append("    <div class=\"chart-body\">\n")
            .append("        <canvas id=\"").append(canvasId).append("\"></canvas>\n")
            .append("        <div class=\"chart-empty\" id=\"").append(canvasId).append("Empty\" hidden>\n")
            .append("            <i class=\"fas fa-inbox\"></i>\n")
            .append("            <span>Aucune donnée pour cette sélection</span>\n")
            .append("        </div>\n")
            .append("    </div>\n")
            .append("</article>\n");
    }

    public static String generer(String contextPath) {

        if (contextPath == null) {
            contextPath = "";
        }

        StringBuilder html = new StringBuilder(14000);

        html.append("""
        <div class="page">

            <header class="top-bar">

                <div class="top-row">
                    <div class="brand">
                        <div class="brand-icon">
                            <i class="fas fa-chart-line"></i>
                        </div>
                        <span>TABLEAU DE BORD DES INVESTISSEMENTS</span>
                    </div>
                </div>

                <div class="filters">

                    <div class="filter-field">
                        <label for="filtreExercice">
                            <i class="fas fa-calendar-alt"></i> Exercice
                        </label>
                        <select id="filtreExercice" class="filter-select">
                            <option value="">Tous les exercices</option>
                        </select>
                    </div>

                    <div class="filter-field">
                        <label for="filtrePouvoir">
                            <i class="fas fa-landmark"></i> Pouvoir
                        </label>
                        <select id="filtrePouvoir" class="filter-select">
                            <option value="">Tous les pouvoirs</option>
                        </select>
                    </div>

                    <div class="filter-field">
                        <label for="filtreSecteur">
                            <i class="fas fa-layer-group"></i> Secteur
                        </label>
                        <select id="filtreSecteur" class="filter-select">
                            <option value="">Tous les secteurs</option>
                        </select>
                    </div>

                    <div class="filter-field">
                        <label for="filtreEntite">
                            <i class="fas fa-building"></i> Entité
                        </label>
                        <select id="filtreEntite" class="filter-select">
                            <option value="">Toutes les entités</option>
                        </select>
                    </div>

                    <div class="filter-field">
                        <label for="filtreDepartement">
                            <i class="fas fa-map-marker-alt"></i> Département
                        </label>
                        <select id="filtreDepartement" class="filter-select">
                            <option value="">Tous les départements</option>
                        </select>
                    </div>

                    <div class="filter-field">
                        <label for="filtreBailleur">
                            <i class="fas fa-handshake"></i> Bailleur
                        </label>
                        <select id="filtreBailleur" class="filter-select">
                            <option value="">Tous les bailleurs</option>
                        </select>
                    </div>

                    <div class="filter-field">
                        <label for="filtreProjet">
                            <i class="fas fa-project-diagram"></i> Projet
                        </label>
                        <select id="filtreProjet" class="filter-select">
                            <option value="">Tous les projets</option>
                        </select>
                    </div>

                    <!-- Filtrage automatique : pas de bouton "Appliquer" -->

                    <button
                        type="button"
                        id="btnReinitialiserFiltres"
                        class="btn-filter-3d btn-filter-secondary"
                        title="Réinitialiser tous les filtres">
                        <i class="fas fa-undo"></i> Réinitialiser
                    </button>

                </div>

            </header>

            <main class="dashboard" id="dashboardContent">

                <div
                    id="dashboardError"
                    class="alert-error"
                    role="alert"
                    aria-live="polite">
                </div>

                <!-- INDICATEURS KPI -->

                <section class="kpi-row" aria-label="Indicateurs principaux">

                    <article class="kpi-exec">

                        <div class="kpi-exec-label">
                            <i class="fas fa-chart-pie"></i> TAUX D'ALLOCATION
                        </div>

                        <div class="kpi-exec-value" id="kpiTauxAllocation">0 %</div>

                        <div class="kpi-exec-bar">
                            <div class="kpi-exec-bar-fill" id="kpiTauxAllocationBar" style="width:0%"></div>
                        </div>

                        <div class="kpi-exec-hint" id="kpiTauxAllocationHint">
                            En attente des données...
                        </div>

                    </article>

                    <article class="kpi-table-card">

                        <div class="kpi-table-title">
                            <i class="fas fa-chart-bar"></i> SYNTHÈSE GÉNÉRALE DES INVESTISSEMENTS
                        </div>

                        <table class="kpi-table">
                            <tbody>
                                <tr class="row-alloc">
                                    <td class="label"><i class="fas fa-coins"></i> Total des allocations</td>
                                    <td class="value" id="kpiTotalAllocation">0</td>
                                </tr>
                                <tr class="row-cout">
                                    <td class="label"><i class="fas fa-money-bill-wave"></i> Coût total des projets</td>
                                    <td class="value" id="kpiCoutTotal">0</td>
                                </tr>
                                <tr class="row-moy">
                                    <td class="label"><i class="fas fa-calculator"></i> Coût moyen par projet</td>
                                    <td class="value" id="kpiCoutMoyen">0</td>
                                </tr>
                                <tr class="row-proj">
                                    <td class="label"><i class="fas fa-project-diagram"></i> Nombre de projets</td>
                                    <td class="value" id="kpiNombreProjets">0</td>
                                </tr>
                                <tr class="row-per">
                                    <td class="label"><i class="fas fa-list-ol"></i> Nombre d'alinéas</td>
                                    <td class="value" id="kpiNombreAlineas">0</td>
                                </tr>
                            </tbody>
                        </table>

                    </article>

                </section>

                <!-- GRAPHIQUES -->

                <section class="charts-grid" aria-label="Analyses graphiques">
        """);

        // Ligne 1 : évolution (8/12) + pouvoir en anneau (4/12)
        chartCard(html, "span-8", "primaire", "fa-chart-line",
                "ÉVOLUTION BUDGÉTAIRE",
                "Allocations, coût des projets et taux d'allocation par exercice",
                "chartEvolutionBudget");

        chartCard(html, "span-4", "secondaire", "fa-landmark",
                "RÉPARTITION PAR POUVOIR",
                "Part des montants (%)",
                "chartPouvoir");

        // Ligne 2 : secteur, entité, bailleur (barres horizontales triées)
        chartCard(html, "span-4", "tertiaire", "fa-layer-group",
                "RÉPARTITION PAR SECTEUR",
                "Top 10 par montant",
                "chartSecteur");

        chartCard(html, "span-4", "primaire", "fa-building",
                "RÉPARTITION PAR ENTITÉ",
                "Top 10 par montant",
                "chartEntite");

        chartCard(html, "span-4", "secondaire", "fa-handshake",
                "RÉPARTITION PAR BAILLEUR",
                "Top 8 par montant",
                "chartBailleur");

        // Ligne 3 : département (colonnes) + top 10 projets
        chartCard(html, "span-4 wide-tablet", "tertiaire", "fa-map-marked-alt",
                "RÉPARTITION PAR DÉPARTEMENT",
                "Montant par département",
                "chartDepartement");

        chartCard(html, "span-8 wide-tablet", "primaire", "fa-trophy",
                "TOP 10 DES PROJETS",
                "Les 10 projets les plus coûteux",
                "chartTopProjets");

        html.append("""
                </section>

            </main>

        </div>
        """);

        return html.toString();
    }
}