public class UIRapportStructure {

    public static String generer(String contextPath) {

        if (contextPath == null) contextPath = "";

        return """
        <div class="page">

            <header class="top-bar">
                <div class="brand">
                    <div class="brand-icon">
                        <i class="fas fa-file-alt"></i>
                    </div>
                    <span>ÉDITEUR DE RAPPORT</span>
                </div>

                <div class="actions">
                    <button type="button"
                            id="btnAjouterParagraphe"
                            class="btn-3d btn-primary">
                        <i class="fas fa-plus"></i>
                        Ajouter un paragraphe
                    </button>

                    <button type="button"
                            id="btnExporter"
                            class="btn-3d btn-secondary">
                        <i class="fas fa-download"></i>
                        Exporter
                    </button>
                </div>
            </header>

            <main class="rapport-body">

                <div id="rapportError"
                     class="alert-error"
                     role="alert"></div>

                <section class="rapport-meta">
                    <input type="text"
                           id="rapportTitre"
                           class="input-titre"
                           placeholder="Titre du rapport">
                </section>

                <section id="listeParagraphes"
                         class="liste-paragraphes">
                </section>

                <p id="messageVide"
                   class="message-vide">
                    Aucun paragraphe. Cliquez sur
                    « Ajouter un paragraphe » pour commencer.
                </p>

            </main>

        </div>
        """;
    }
}