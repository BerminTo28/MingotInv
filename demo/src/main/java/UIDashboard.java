public class UIDashboard {

    public static String rendrePage(String contextPath) {
        return rendrePage(contextPath, ThemeDefined.parDefaut());
    }

    public static String rendrePage(
            String contextPath,
            ThemeDefined theme
    ) {

        if (contextPath == null) {
            contextPath = "";
        }

        if (theme == null) {
            theme = ThemeDefined.parDefaut();
        }

        StringBuilder html = new StringBuilder(60000);
        html.append("""
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <meta name="theme-color" content="#05020D">
                    <title>Tableau de bord</title>

                    <link rel="preconnect" href="https://fonts.googleapis.com">
                    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>

                    <!-- Police alignée sur le CSS (Plus Jakarta Sans) -->
                    <link href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap"
                          rel="stylesheet">

                    <link rel="stylesheet"
                          href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.2/css/all.min.css">

                    <script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.1/dist/chart.umd.min.js"></script>

                    <script src="https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2.2.0"></script>
                """);
        html.append(UIDashboardStyles.generer(theme));
        html.append("""
                </head>
                <body>
                """);
        html.append(UIDashboardStructure.generer(contextPath));
        html.append("""
                <script>
                    if (window.Chart && window.ChartDataLabels) {
                        Chart.register(ChartDataLabels);
                    }
                </script>
                """);
        // Moteur des graphiques (doit être chargé avant UIDashboardScripts)
        html.append(UIDashboardCharts.generer());
        html.append(UIDashboardScripts.generer(contextPath));
        html.append("""
                </body>
                </html>
                """);
        return html.toString();
    }
}