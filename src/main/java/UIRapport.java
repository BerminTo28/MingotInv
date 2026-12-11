public class UIRapport {

    public static String rendrePage(String contextPath) {
        return rendrePage(contextPath, ThemeDefined.parDefaut());
    }

    public static String rendrePage(
            String contextPath,
            ThemeDefined theme
    ) {

        if (contextPath == null) contextPath = "";
        if (theme == null) theme = ThemeDefined.parDefaut();

        StringBuilder html = new StringBuilder(20000);

        html.append("""
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Rapport</title>
                    <link rel="preconnect" href="https://fonts.googleapis.com">
                    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
                    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">
                    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.2/css/all.min.css">
                """);

        html.append(UIRapportStyles.generer(theme));

        html.append("""
                </head>
                <body>
                """);

        html.append(UIRapportStructure.generer(contextPath));

        html.append(UIRapportScripts.generer(contextPath));

        html.append("""
                </body>
                </html>
                """);

        return html.toString();
    }
}