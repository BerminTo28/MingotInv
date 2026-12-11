final class UIFormulaireActivitesComposants {

    private UIFormulaireActivitesComposants() {
    }

    static void ajouterFormulaire(
            StringBuilder sb,
            String projetId,
            String mode,
            String activiteId,
            String nom,
            String csrfToken,
            String creePar) {

        boolean modification = "modifier".equals(mode);

        String titre = modification
                ? "Modifier l'activité"
                : "Enregistrer les activités du projet";

        String description = modification
                ? "Modifiez les informations de cette activité."
                : "Ajoutez toutes les activités à réaliser pour ce projet.";

        String bouton = modification
                ? "Enregistrer les modifications"
                : "Enregistrer les activités";

        // Résolution optionnelle du ministère à partir des 4 premiers chiffres du projetId
        String codeMin = (projetId != null && projetId.length() >= 4) ? projetId.substring(0, 4) : "";
        String libelleMinistere = Constantes.getLibelleFromCode(codeMin);
        if (libelleMinistere == null) {
            libelleMinistere = "Ministère rattaché (Code: " + codeMin + ")";
        }

        sb.append("""
            <div class="activity-form-container">

                <header class="form-header">
                    <div class="form-header-content">
                        <div class="form-header-icon">◈</div>
                        <div class="form-header-text">
                            <h1>Gestion des activités</h1>
                            <p>Saisie des activités du projet</p>
                        </div>
                    </div>
                    <div class="form-header-badge">
                        <span class="status-dot"></span>
                        FORMULAIRE
                    </div>
                </header>

                <section class="form-panel">

                    <div class="form-heading">
                        <div class="form-heading-icon">✎</div>
                        <div>
                            <div class="form-heading-title">
            """);

        sb.append(escapeHtml(titre));

        sb.append("""
                            </div>
                            <div class="form-heading-subtitle">
            """);

        sb.append(escapeHtml(description));

        sb.append("""
                            </div>
                        </div>
                    </div>

                    <div id="form-error"
                         class="form-error"
                         role="alert"
                         aria-live="assertive"
                         hidden></div>

                    <form id="form-activite" autocomplete="off">

                        <input type="hidden"
                               id="activite-id"
                               name="id"
                               value=\"""");
        sb.append(escapeHtml(activiteId));
        sb.append("""
                        \">

                        <input type="hidden"
                               id="csrf-token"
                               value=\"""");
        sb.append(escapeHtml(csrfToken));
        sb.append("""
                        \">

                        <input type="hidden"
                               id="projet-id"
                               name="projetId"
                               value=\"""");
        sb.append(escapeHtml(projetId));
        sb.append("""
                        \">

                        <div class="project-information" style="display: flex; justify-content: space-between; align-items: center; gap: 15px; flex-wrap: wrap;">
                            <div>
                                <div class="project-information-label">
                                    PROJET CONCERNÉ & MINISTÈRE
                                </div>
                                <div class="project-information-value" style="margin-top: 4px;">
            """);

        sb.append("[").append(escapeHtml(projetId)).append("] ");
        sb.append("<span style=\"font-weight: 500; font-size: 13px; display: block; margin-top: 3px; color: var(--text);\">")
          .append(escapeHtml(libelleMinistere))
          .append("</span>");

        sb.append("""
                                </div>
                                <div class="project-information-hint" style="margin-top: 6px;">
                                    Toutes les activités créées seront rattachées à ce projet.
                                </div>
                            </div>
                            <div>
                                <a href="ui-formulaire-activites" class="btn btn-secondary" style="font-size: 10px; min-height: 34px; padding: 0 12px;">
                                    🔄 Changer de projet
                                </a>
                            </div>
                        </div>
            """);

        if (modification) {

            sb.append("""
                        <div class="form-grid">
                            <div class="form-field">
                                <label for="activite-nom">
                                    DESCRIPTION DE L'ACTIVITÉ
                                    <span class="required">*</span>
                                </label>
                                <textarea
                                    id="activite-nom"
                                    name="nom"
                                    maxlength="250"
                                    rows="3"
                                    placeholder="Décrivez précisément l'activité à réaliser..."
                                    required>
            """);

            sb.append(escapeHtml(nom));

            sb.append("""
                                </textarea>
                                <small>
                                    Présentez clairement l'activité à réaliser
                                    dans le cadre du projet.
                                </small>
                                <div class="field-counter">
                                    <span id="compteur-caracteres">0 / 250</span>
                                </div>
                            </div>
                        </div>
            """);

        } else {

            sb.append("""
                        <div class="activities-section">

                            <div class="activities-section-header">
                                <div>
                                    <h3>Liste des activités</h3>
                                    <p>
                                        Ajoutez toutes les activités prévues
                                        pour ce projet.
                                    </p>
                                </div>
                                <div class="activities-count">
                                    <span id="nombre-activites">1</span>
                                    activité(s)
                                </div>
                            </div>

                            <div id="liste-activites">

                                <div class="activity-item" data-index="0">
                                    <div class="activity-item-header">
                                        <span class="activity-number">Activité 1</span>
                                    </div>
                                    <div class="form-field">
                                        <label>
                                            DESCRIPTION DE L'ACTIVITÉ
                                            <span class="required">*</span>
                                        </label>
                                        <textarea
                                            class="activite-nom"
                                            maxlength="250"
                                            rows="3"
                                            placeholder="Décrivez précisément l'activité à réaliser..."
                                            required></textarea>
                                        <div class="field-counter">
                                            <span class="compteur-caracteres">0 / 250</span>
                                        </div>
                                    </div>
                                </div>

                            </div>

                            <button
                                type="button"
                                class="btn btn-secondary"
                                id="btn-ajouter-activite">
                                <span class="btn-icon">＋</span>
                                Ajouter une autre activité
                            </button>

                        </div>

                        <div class="form-info">
                            <span class="form-info-icon">ⓘ</span>
                            <span>
                                Les activités seront enregistrées sans montant.
                                Vous pourrez attribuer un montant à chacune
                                ultérieurement dans le module de gestion des montants.
                            </span>
                        </div>
            """);
        }

        sb.append("""
                        <div class="form-actions">
                            <button
                                type="button"
                                class="btn btn-secondary"
                                id="btn-annuler">
                                Annuler
                            </button>
                            <button
                                type="submit"
                                class="btn btn-primary"
                                id="btn-enregistrer">
                                <span class="btn-icon">✓</span>
            """);

        sb.append(escapeHtml(bouton));

        sb.append("""
                            </button>
                        </div>

                    </form>

                </section>

            </div>
            """);
    }

    static void ajouterNotifications(StringBuilder sb) {
        sb.append("""
            <div id="toast-container"
                 class="toast-container"
                 aria-live="polite"
                 aria-atomic="true">
            </div>

            <div id="loading-overlay" class="loading-overlay">
                <div class="loading-card">
                    <div class="loader"></div>
                    <div class="loading-title">Enregistrement en cours</div>
                    <div class="loading-description">Veuillez patienter...</div>
                </div>
            </div>
            """);
    }

    private static String escapeHtml(String value) {
        if (value == null) return "";
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}