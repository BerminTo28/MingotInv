
final class UIFormulaireActivitesStyles {

    private UIFormulaireActivitesStyles() {
    }

    static String css() {

        return """
            :root {
                --primary: var(--color-primary, #2563eb);
                --accent: var(--color-accent, #0d9488);
                --danger: var(--color-error, #dc2626);
                --success: var(--color-success, #16a34a);

                --bg: var(--color-background, #f4f6fa);
                --card: var(--color-card-bg, #ffffff);
                --text: var(--color-text-primary, #172033);
                --muted: var(--color-text-secondary, #64748b);
                --border: var(--color-border, #e2e8f0);

                --shadow: var(--color-shadow, rgba(15,23,42,.08));

                --radius: 17px;
                --radius-small: 10px;
            }

            * {
                box-sizing: border-box;
            }

            html,
            body {
                margin: 0;
                width: 100%;
                min-height: 100%;
                font-family: Inter, "Segoe UI", Arial, sans-serif;
                background: var(--bg);
                color: var(--text);
            }

            body {
                min-height: 100vh;
                min-height: 100dvh;
            }

            button,
            textarea,
            input {
                font: inherit;
            }

            button {
                cursor: pointer;
            }

            button:disabled {
                opacity: .5;
                cursor: not-allowed;
            }

            /* PAGE PRINCIPALE */

            .activity-form-page {
                min-height: 100vh;
                min-height: 100dvh;
                width: 100%;
                display: flex;
                align-items: flex-start;
                justify-content: center;
                padding: 20px;
                background:
                    radial-gradient(
                        circle at 10% 5%,
                        color-mix(in srgb, var(--primary) 7%, transparent),
                        transparent 35%
                    ),
                    var(--bg);
            }

            .activity-form-container {
                width: 100%;
                max-width: none;
                margin: 0;
            }

            /* EN-TÊTE */

            .form-header {
                display: flex;
                justify-content: space-between;
                align-items: center;
                gap: 20px;
                margin-bottom: 16px;
            }

            .form-header-content {
                display: flex;
                align-items: center;
                gap: 14px;
            }

            .form-header-icon {
                width: 50px;
                height: 50px;
                display: grid;
                place-items: center;
                flex-shrink: 0;
                border-radius: 14px;
                background: linear-gradient(
                    135deg,
                    var(--primary),
                    var(--accent)
                );
                color: #ffffff;
                font-size: 25px;
                font-weight: 800;
                box-shadow: 0 6px 17px color-mix(
                    in srgb,
                    var(--primary) 22%,
                    transparent
                );
            }

            .form-header-text h1 {
                margin: 0;
                font-size: 23px;
                font-weight: 800;
                letter-spacing: -.6px;
            }

            .form-header-text p {
                margin: 6px 0 0;
                color: var(--muted);
                font-size: 11px;
            }

            .form-header-badge {
                display: inline-flex;
                align-items: center;
                gap: 8px;
                padding: 9px 13px;
                border: 1px solid var(--border);
                border-radius: 30px;
                background: var(--card);
                color: var(--muted);
                font-size: 9px;
                font-weight: 800;
                letter-spacing: .7px;
            }

            .status-dot {
                width: 8px;
                height: 8px;
                border-radius: 50%;
                background: var(--success);
            }

            /* CARTE PRINCIPALE */

            .form-panel {
                width: 100%;
                padding: 22px;
                border: 1px solid var(--border);
                border-radius: var(--radius);
                background: var(--card);
                box-shadow: 0 12px 35px var(--shadow);
            }

            .form-heading {
                display: flex;
                align-items: center;
                gap: 13px;
                padding-bottom: 14px;
                margin-bottom: 16px;
                border-bottom: 1px solid var(--border);
            }

            .form-heading-icon {
                width: 40px;
                height: 40px;
                display: grid;
                place-items: center;
                border-radius: 11px;
                background: color-mix(
                    in srgb,
                    var(--primary) 11%,
                    transparent
                );
                color: var(--primary);
                font-size: 21px;
            }

            .form-heading-title {
                font-size: 16px;
                font-weight: 800;
            }

            .form-heading-subtitle {
                margin-top: 5px;
                color: var(--muted);
                font-size: 11px;
                line-height: 1.5;
            }

            /* IDENTIFICATION DU PROJET */

            .project-information {
                padding: 12px 14px;
                margin-bottom: 16px;
                border: 1px solid color-mix(
                    in srgb,
                    var(--primary) 18%,
                    var(--border)
                );
                border-radius: 12px;
                background: color-mix(
                    in srgb,
                    var(--primary) 5%,
                    var(--card)
                );
            }

            .project-information-label {
                margin-bottom: 6px;
                color: var(--muted);
                font-size: 9px;
                font-weight: 800;
                letter-spacing: .8px;
                text-transform: uppercase;
            }

            .project-information-value {
                color: var(--primary);
                font-size: 15px;
                font-weight: 800;
                letter-spacing: 1px;
            }

            .project-id-field {
                margin-top: 3px;
            }

            .form-field input {
                display: block;
                width: 100%;
                min-height: 40px;
                height: 40px;
                padding: 8px 12px;
                border: 1px solid var(--border);
                border-radius: var(--radius-small);
                outline: none;
                background: var(--card);
                color: var(--text);
                font-size: 13px;
                transition: .2s ease;
            }

            .form-field input:focus {
                border-color: var(--primary);
                box-shadow: 0 0 0 3px color-mix(
                    in srgb,
                    var(--primary) 12%,
                    transparent
                );
            }

            .form-field input::placeholder {
                color: var(--muted);
                opacity: .75;
            }

            /* CHAMPS */

            .form-grid {
                display: grid;
                grid-template-columns: minmax(0, 1fr);
                gap: 20px;
            }

            .form-field label {
                display: block;
                margin-bottom: 6px;
                color: var(--text);
                font-size: 11px;
                font-weight: 800;
                letter-spacing: .4px;
            }

            .required {
                color: var(--danger);
            }

            .form-field textarea {
                display: block;
                width: 100%;
                min-height: 72px;
                height: 72px;
                padding: 10px 12px;
                border: 1px solid var(--border);
                border-radius: var(--radius-small);
                outline: none;
                resize: vertical;
                background: var(--bg);
                color: var(--text);
                font-size: 13px;
                line-height: 1.5;
                transition: .2s ease;
            }

            .form-field textarea:focus {
                border-color: var(--primary);
                background: var(--card);
                box-shadow: 0 0 0 3px color-mix(
                    in srgb,
                    var(--primary) 12%,
                    transparent
                );
            }

            .form-field textarea::placeholder {
                color: var(--muted);
                opacity: .75;
            }

            .form-field small {
                display: block;
                margin-top: 5px;
                color: var(--muted);
                font-size: 10px;
                line-height: 1.5;
            }

            .field-counter {
                display: flex;
                justify-content: flex-end;
                margin-top: 4px;
                color: var(--muted);
                font-size: 10px;
            }

            /* SECTION DES ACTIVITÉS */

            .activities-section {
                margin-top: 16px;
            }

            .activities-section-header {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 15px;
                margin-bottom: 10px;
                padding-bottom: 10px;
                border-bottom: 1px solid var(--border);
            }

            .activities-section-header h3 {
                margin: 0;
                font-size: 15px;
                font-weight: 800;
                letter-spacing: -.2px;
            }

            .activities-section-header p {
                margin: 6px 0 0;
                color: var(--muted);
                font-size: 11px;
                line-height: 1.5;
            }

            .activities-count {
                flex-shrink: 0;
                padding: 8px 12px;
                border: 1px solid color-mix(
                    in srgb,
                    var(--primary) 18%,
                    var(--border)
                );
                border-radius: 30px;
                background: color-mix(
                    in srgb,
                    var(--primary) 7%,
                    var(--card)
                );
                color: var(--primary);
                font-size: 10px;
                font-weight: 800;
                white-space: nowrap;
            }

            /* CARTE INDIVIDUELLE D'ACTIVITÉ */

            #liste-activites {
                display: flex;
                flex-direction: column;
                gap: 10px;
            }

            .activity-item {
                position: relative;
                padding: 12px 14px;
                border: 1px solid var(--border);
                border-radius: 13px;
                background: var(--bg);
                transition:
                    border-color .2s ease,
                    box-shadow .2s ease,
                    transform .2s ease;
                animation: activityAppear .25s ease;
            }

            .activity-item:hover {
                border-color: color-mix(
                    in srgb,
                    var(--primary) 35%,
                    var(--border)
                );
                box-shadow: 0 5px 18px var(--shadow);
            }

            .activity-item-header {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 12px;
                margin-bottom: 8px;
            }

            .activity-number {
                display: inline-flex;
                align-items: center;
                gap: 8px;
                color: var(--primary);
                font-size: 12px;
                font-weight: 800;
            }

            .activity-number::before {
                content: "";
                width: 8px;
                height: 8px;
                border-radius: 50%;
                background: var(--accent);
                box-shadow: 0 0 0 4px color-mix(
                    in srgb,
                    var(--accent) 12%,
                    transparent
                );
            }

            .activity-item .form-field textarea {
                background: var(--card);
            }

            .activity-item .form-field textarea:focus {
                background: var(--card);
            }

            /* BOUTON AJOUTER UNE ACTIVITÉ */

            #btn-ajouter-activite {
                width: 100%;
                min-height: 47px;
                margin-top: 15px;
                border: 1px dashed color-mix(
                    in srgb,
                    var(--primary) 45%,
                    var(--border)
                );
                border-radius: 11px;
                background: color-mix(
                    in srgb,
                    var(--primary) 5%,
                    var(--card)
                );
                color: var(--primary);
                font-size: 11px;
                font-weight: 800;
                transition: .2s ease;
            }

            #btn-ajouter-activite:hover:not(:disabled) {
                border-color: var(--primary);
                background: color-mix(
                    in srgb,
                    var(--primary) 10%,
                    var(--card)
                );
                transform: translateY(-1px);
            }

            /* SUPPRESSION D'UNE ACTIVITÉ */

            .btn-supprimer-activite {
                min-height: 32px;
                padding: 0 11px;
                border: 1px solid color-mix(
                    in srgb,
                    var(--danger) 23%,
                    var(--border)
                );
                border-radius: 8px;
                background: color-mix(
                    in srgb,
                    var(--danger) 5%,
                    var(--card)
                );
                color: var(--danger);
                font-size: 10px;
                font-weight: 700;
                transition: .2s ease;
            }

            .btn-supprimer-activite:hover:not(:disabled) {
                background: color-mix(
                    in srgb,
                    var(--danger) 12%,
                    var(--card)
                );
                border-color: var(--danger);
            }

            /* INFORMATION */

            .form-info {
                display: flex;
                align-items: flex-start;
                gap: 10px;
                margin-top: 22px;
                padding: 14px 15px;
                border: 1px solid color-mix(
                    in srgb,
                    var(--accent) 13%,
                    var(--border)
                );
                border-radius: 10px;
                background: color-mix(
                    in srgb,
                    var(--accent) 7%,
                    var(--card)
                );
                color: var(--muted);
                font-size: 10px;
                line-height: 1.7;
            }

            .form-info-icon {
                flex-shrink: 0;
                color: var(--accent);
                font-size: 16px;
            }

            /* BOUTONS */

            .form-actions {
                display: flex;
                justify-content: flex-end;
                gap: 11px;
                margin-top: 25px;
                padding-top: 20px;
                border-top: 1px solid var(--border);
            }

            .btn {
                min-height: 44px;
                padding: 0 19px;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 9px;
                border: 1px solid transparent;
                border-radius: 10px;
                font-size: 11px;
                font-weight: 800;
                transition: .2s ease;
            }

            .btn:hover:not(:disabled) {
                transform: translateY(-2px);
            }

            .btn-primary {
                color: #ffffff;
                background: var(--primary);
                box-shadow: 0 5px 14px color-mix(
                    in srgb,
                    var(--primary) 23%,
                    transparent
                );
            }

            .btn-primary:hover:not(:disabled) {
                filter: brightness(1.07);
            }

            .btn-secondary {
                color: var(--text);
                background: var(--bg);
                border-color: var(--border);
            }

            .btn-icon {
                font-size: 16px;
            }

            /* NOTIFICATIONS */

            .toast-container {
                position: fixed;
                top: 20px;
                right: 20px;
                z-index: 1000;
                display: flex;
                flex-direction: column;
                gap: 9px;
            }

            .toast {
                min-width: 260px;
                max-width: 390px;
                padding: 14px 17px;
                border: 1px solid var(--border);
                border-left: 4px solid var(--primary);
                border-radius: 10px;
                background: var(--card);
                color: var(--text);
                box-shadow: 0 10px 30px var(--shadow);
                font-size: 11px;
                animation: toastAppear .2s ease;
            }

            .toast.success {
                border-left-color: var(--success);
            }

            .toast.error {
                border-left-color: var(--danger);
            }

            /* CHARGEMENT */

            .loading-overlay {
                position: fixed;
                inset: 0;
                z-index: 2000;
                display: none;
                align-items: center;
                justify-content: center;
                padding: 20px;
                background: color-mix(
                    in srgb,
                    var(--bg) 78%,
                    transparent
                );
                backdrop-filter: blur(5px);
                -webkit-backdrop-filter: blur(5px);
            }

            .loading-overlay.visible {
                display: flex;
            }

            .loading-card {
                width: 100%;
                max-width: 300px;
                padding: 28px;
                border: 1px solid var(--border);
                border-radius: 16px;
                background: var(--card);
                text-align: center;
                box-shadow: 0 15px 45px var(--shadow);
            }

            .loader {
                width: 36px;
                height: 36px;
                margin: 0 auto 15px;
                border: 3px solid var(--border);
                border-top-color: var(--primary);
                border-radius: 50%;
                animation: spin .8s linear infinite;
            }

            .loading-title {
                font-size: 13px;
                font-weight: 800;
            }

            .loading-description {
                margin-top: 6px;
                color: var(--muted);
                font-size: 11px;
            }

            /* ANIMATIONS */

            @keyframes spin {
                to {
                    transform: rotate(360deg);
                }
            }

            @keyframes activityAppear {
                from {
                    opacity: 0;
                    transform: translateY(7px);
                }

                to {
                    opacity: 1;
                    transform: translateY(0);
                }
            }

            @keyframes toastAppear {
                from {
                    opacity: 0;
                    transform: translateX(10px);
                }

                to {
                    opacity: 1;
                    transform: translateX(0);
                }
            }

            /* RESPONSIVE TABLETTE */

            @media (max-width: 800px) {

                .activity-form-container {
                    max-width: none;
                }

                .form-panel {
                    padding: 18px;
                }
            }

            /* RESPONSIVE MOBILE / IPHONE */

            @media (max-width: 650px) {

                .activity-form-page {
                    padding: 18px 11px;
                    align-items: flex-start;
                }

                .activity-form-container {
                    width: 100%;
                }

                .form-header {
                    margin-bottom: 17px;
                }

                .form-header-content {
                    gap: 11px;
                }

                .form-header-badge {
                    display: none;
                }

                .form-header-icon {
                    width: 43px;
                    height: 43px;
                    border-radius: 12px;
                    font-size: 22px;
                }

                .form-header-text h1 {
                    font-size: 18px;
                }

                .form-header-text p {
                    font-size: 10px;
                }

                .form-panel {
                    padding: 21px 15px;
                    border-radius: 14px;
                }

                .form-heading {
                    gap: 10px;
                    margin-bottom: 19px;
                    padding-bottom: 16px;
                }

                .form-heading-icon {
                    width: 36px;
                    height: 36px;
                    flex-shrink: 0;
                }

                .form-heading-title {
                    font-size: 14px;
                }

                .form-heading-subtitle {
                    font-size: 10px;
                }

                .project-information {
                    padding: 14px;
                    margin-bottom: 20px;
                }

                .activities-section {
                    margin-top: 20px;
                }

                .activities-section-header {
                    align-items: flex-start;
                }

                .activities-section-header h3 {
                    font-size: 13px;
                }

                .activities-section-header p {
                    font-size: 10px;
                }

                .activities-count {
                    padding: 7px 9px;
                    font-size: 9px;
                }

                .activity-item {
                    padding: 14px 12px;
                    border-radius: 11px;
                }

                .activity-item-header {
                    margin-bottom: 13px;
                }

                .form-field textarea {
                    min-height: 68px;
                    height: 68px;
                    padding: 12px;
                    font-size: 12px;
                }

                .btn-supprimer-activite {
                    min-height: 30px;
                    padding: 0 9px;
                    font-size: 9px;
                }

                #btn-ajouter-activite {
                    min-height: 45px;
                    font-size: 10px;
                }

                .form-info {
                    font-size: 10px;
                    padding: 12px;
                }

                .form-actions {
                    flex-direction: column-reverse;
                    gap: 9px;
                }

                .form-actions .btn {
                    width: 100%;
                    min-height: 46px;
                }

                .toast-container {
                    top: 12px;
                    right: 10px;
                    left: 10px;
                }

                .toast {
                    width: 100%;
                    min-width: 0;
                    max-width: none;
                }
            }

            /* PETITS ÉCRANS */

            @media (max-width: 380px) {

                .form-panel {
                    padding: 18px 12px;
                }

                .form-header-text h1 {
                    font-size: 16px;
                }

                .activities-section-header {
                    flex-direction: column;
                }

                .activities-count {
                    align-self: flex-start;
                }
            }

            /* ACCESSIBILITÉ */

            @media (prefers-reduced-motion: reduce) {

                *,
                *::before,
                *::after {
                    animation-duration: .01ms !important;
                    transition-duration: .01ms !important;
                    scroll-behavior: auto !important;
                }
            }
            """;
    }
}
