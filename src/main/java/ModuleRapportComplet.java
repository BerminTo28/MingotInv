import java.util.List;

public class ModuleRapportComplet {

    /**
     * Assemble l'ensemble des modules pour générer le rapport complet au format HTML.
     * 
     * @ La liste des investissements filtrés à analyser.
     * @return Un String contenant le code HTML complet du rapport.
     */
    public static String buildRapportComplet(List<Investissement> filteredData) {
        StringBuilder html = new StringBuilder();

        // En-tête global du rapport et styles de base
        html.append("<!DOCTYPE html>");
        html.append("<html lang=\"fr\">");
        html.append("<head>");
        html.append("<meta charset=\"UTF-8\">");
        html.append("<title>Rapport d'Investissement Public - Synthèse Globale</title>");
        html.append("<style>");
        html.append("body { font-family: Arial, sans-serif; color: #2D3748; margin: 0; padding: 20px; background-color: #F8FAFC; line-height: 1.4; }");
        html.append(".report-container { max-width: 1000px; margin: 0 auto; background: #FFFFFF; padding: 30px; border-radius: 8px; box-shadow: 0 4px 6px rgba(0,0,0,0.05); }");
        html.append("h1 { color: #264653; text-align: center; font-size: 24px; margin-bottom: 25px; border-bottom: 2px solid #3A6073; padding-bottom: 10px; }");
        html.append(".section-title { font-size: 15px; font-weight: bold; color: #264653; border-left: 4px solid #D32F2F; padding-left: 10px; margin: 30px 0 15px 0; }");
        html.append(".interpretation-box, div[style*='background:#F7FAFC'] { background: #F7FAFC; border-left: 4px solid #3A6073; padding: 12px 18px; margin-bottom: 15px; font-size: 13px; border-radius: 4px; }");
        html.append("table.data-table { width: 100%; border-collapse: collapse; margin-bottom: 15px; font-size: 12px; }");
        html.append("table.data-table th, table.data-table td { border: 1px solid #cbd5e0; }");
        html.append("table.data-table th { background: #3A6073; color: white; padding: 10px; }");
        html.append("table.data-table td { padding: 8px; }");
        html.append(".bar-container { background: #E8ECEF; width: 200px; height: 14px; border-radius: 7px; overflow: hidden; display: inline-block; }");
        html.append(".bar-fill { height: 14px; border-radius: 7px; }");
        html.append("</style>");
        html.append("</head>");
        html.append("<body>");

        html.append("<div class=\"report-container\">");
        html.append("<h1>RAPPORT SYNTHÉTIQUE DES INVESTISSEMENTS PUBLICS</h1>");

        // 1. Indicateurs Clés de Performance (KPI)
        html.append(ModuleRapportKPI.buildKPISection(filteredData));

        // 2. Répartition par Pouvoir de l'État
        html.append(ModuleRapportPouvoir.buildTable(filteredData));

        // 3. Allocation par Secteur Stratégique
        html.append(ModuleRapportSecteur.buildTable(filteredData));

        // 4. Répartition par Chapitre Budgétaire
        html.append(ModuleRapportChapitre.buildTable(filteredData));

        // 5. Analyse Stratégique par Programmes
        html.append(ModuleRapportProgramme.buildTable(filteredData));

        // 6. Consolidations Départementales
        html.append(ModuleRapportDepartement.buildTable(filteredData));

        // 7. Tableaux additionnels par Ministère
        html.append("<div style='margin-top:30px;'>");
        html.append("<div class='section-title'>6. CONSOLIDATION PAR MINISTÈRE / ENTITÉ</div>");
        html.append(ModuleRapportMinistere.buildTable(filteredData));
        html.append("</div>");

        // 8. Évolution Pluriannuelle
        html.append(ModuleRapportEvolution.buildTable(filteredData));

        // 9. Analyse Structurelle de la Nomenclature
        // 9. Analyse Structurelle de la Nomenclature
html.append(ModuleRapportNomenclature.buildTable(filteredData));

        // 10. Tableaux additionnels par Grand Chantier
        html.append("<div style='margin-top:30px;'>");
        html.append("<div class='section-title'>9. SYNTHÈSE PAR GRAND CHANTIER</div>");
        html.append(ModuleRapportChantier.buildTable(filteredData));
        html.append("</div>");

        html.append("</div>"); // Fin du container
        html.append("</body>");
        html.append("</html>");

        return html.toString();
    }
}