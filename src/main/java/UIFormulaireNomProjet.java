import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-formulaire-nom-projet")
public class UIFormulaireNomProjet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String API = "/handler-nom-projet";
    private static final String MODULE = "projets";

    private static final String SESSION_USER = "currentUser";
    private static final String SESSION_ACCES = "currentAcces";
    private static final String SESSION_CSRF = "csrfToken";

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/html;charset=UTF-8");

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");

        HttpSession session = request.getSession(false);

        if (!sessionValide(session)) {
            response.sendRedirect(
                    request.getContextPath() + "/login?error=Session+expiree"
            );
            return;
        }

        Object accesObjet = session.getAttribute(SESSION_ACCES);

        if (!(accesObjet instanceof Acces acces)
                || !acces.isAccesConnexion()
                || !acces.hasCreate(MODULE)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne disposez pas des droits nécessaires."
            );
            return;
        }

        ThemeDefined theme = obtenirTheme(session);

        String csrfToken = (String) session.getAttribute(SESSION_CSRF);

        if (csrfToken == null || csrfToken.isBlank()) {
            csrfToken = UUID.randomUUID().toString();
            session.setAttribute(SESSION_CSRF, csrfToken);
            getServletContext().log(
                    "[UIFormulaireNomProjet] Nouveau jeton CSRF créé "
                    + "pour la session authentifiée."
            );
        }

        getServletContext().log(
                "[UIFormulaireNomProjet] CSRF disponible : "
                + (csrfToken != null && !csrfToken.isBlank())
        );

        if (csrfToken == null || csrfToken.isBlank()) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Jeton de sécurité indisponible."
            );
            return;
        }

        Object utilisateur = session.getAttribute(SESSION_USER);
        String creePar = utilisateur == null ? "" : utilisateur.toString();

        afficherPage(
                request,
                response,
                theme,
                csrfToken,
                creePar
        );
    }

    private boolean sessionValide(HttpSession session) {
        if (session == null) {
            return false;
        }

        Object utilisateur = session.getAttribute(SESSION_USER);
        Object acces = session.getAttribute(SESSION_ACCES);

        return utilisateur != null
                && acces instanceof Acces
                && ((Acces) acces).isAccesConnexion();
    }

    private ThemeDefined obtenirTheme(HttpSession session) {
        Object valeurTheme = session.getAttribute("themeDefined");

        if (valeurTheme instanceof ThemeDefined theme) {
            return theme;
        }

        Object valeurConfig = session.getAttribute("themeConfig");

        if (valeurConfig instanceof ThemeConfig config) {
            return ThemeDefined.fromThemeConfig(config);
        }

        return ThemeDefined.parDefaut();
    }

    /**
     * Types de budget disponibles, strictement issus de Constantes.
     * L'ordre d'insertion est conservé via LinkedHashMap.
     */
    private Map<String, String> typesBudgetDisponibles() {
        Map<String, String> types = new LinkedHashMap<>();

        types.put(Constantes.BUDGET_INITIAL,      libelleBudget(Constantes.BUDGET_INITIAL));
        types.put(Constantes.BUDGET_RECTIFICATIF, libelleBudget(Constantes.BUDGET_RECTIFICATIF));
        types.put(Constantes.BUDGET_RECONDUIT,    libelleBudget(Constantes.BUDGET_RECONDUIT));
        types.put(Constantes.BUDGET_RECTIFICATIF2, libelleBudget(Constantes.BUDGET_RECTIFICATIF2));

        return types;
    }

    private String libelleBudget(String code) {
        if (code == null || code.isBlank()) {
            return "";
        }
        return code.charAt(0)
                + code.substring(1).toLowerCase().replace('_', ' ');
    }

    private void afficherPage(
            HttpServletRequest request,
            HttpServletResponse response,
            ThemeDefined theme,
            String csrfToken,
            String creePar
    ) throws IOException {

        String contextPath = request.getContextPath();

        StringBuilder optionsBudget = new StringBuilder();
        for (Map.Entry<String, String> e : typesBudgetDisponibles().entrySet()) {
            optionsBudget.append("<option value=\"")
                    .append(escapeHtml(e.getKey()))
                    .append("\">")
                    .append(escapeHtml(e.getValue()))
                    .append("</option>\n");
        }

        try (PrintWriter out = response.getWriter()) {

            out.println("""
                    <!DOCTYPE html>
                    <html lang="fr">
                    <head>
                        <meta charset="UTF-8">
                        <meta name="viewport"
                              content="width=device-width, initial-scale=1.0">

                        <meta name="theme-color" content="#111827">

                        <title>Nouveau nom de projet</title>

                        <link rel="preconnect" href="https://fonts.googleapis.com">
                        <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
                        <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap"
                              rel="stylesheet">

                        <style>
                    """);

            out.println(theme.toCss());

            out.println("""
                        :root {
                            --radius-xl: 24px;
                            --radius-lg: 17px;
                            --radius-md: 12px;
                            --transition: 180ms ease;
                        }

                        * {
                            box-sizing: border-box;
                        }

                        html, body {
                            width: 100%;
                            min-height: 100%;
                            margin: 0;
                        }

                        body {
                            min-height: 100vh;
                            min-height: 100dvh;
                            font-family: 'Inter', sans-serif;
                            color: var(--color-text-primary);
                            background:
                                radial-gradient(
                                    circle at 8% 5%,
                                    color-mix(
                                        in srgb,
                                        var(--color-primary) 30%,
                                        transparent
                                    ) 0,
                                    transparent 27%
                                ),
                                var(--color-background);
                            overflow-x: hidden;
                        }

                        button, input, select, textarea {
                            font: inherit;
                        }

                        .page {
                            width: 100%;
                            min-height: 100vh;
                            min-height: 100dvh;
                            padding: clamp(12px, 3vw, 38px);
                            display: flex;
                            align-items: flex-start;
                            justify-content: center;
                        }

                        .workspace {
                            width: 100%;
                            max-width: 1180px;
                            margin: 0 auto;
                            display: grid;
                            grid-template-columns: minmax(280px, 0.85fr)
                                                   minmax(420px, 1.4fr);
                            overflow: visible;
                            border: 1px solid var(--color-border);
                            border-radius: var(--radius-xl);
                            background: var(--color-card-bg);
                            box-shadow: 0 24px 80px var(--color-shadow);
                            animation: appear .45s ease both;
                        }

                        .intro {
                            position: relative;
                            display: flex;
                            flex-direction: column;
                            justify-content: space-between;
                            padding: clamp(28px, 4vw, 54px);
                            overflow: hidden;
                            color: var(--color-text-on-primary);
                            background:
                                linear-gradient(
                                    145deg,
                                    var(--color-primary),
                                    var(--color-primary-hover)
                                );
                        }

                        .intro::before,
                        .intro::after {
                            content: "";
                            position: absolute;
                            border: 1px solid color-mix(
                                in srgb,
                                var(--color-text-on-primary) 14%,
                                transparent
                            );
                            border-radius: 50%;
                            pointer-events: none;
                        }

                        .intro::before {
                            width: 350px;
                            height: 350px;
                            right: -170px;
                            top: 12%;
                        }

                        .intro::after {
                            width: 240px;
                            height: 240px;
                            right: -100px;
                            top: 23%;
                        }

                        .brand {
                            position: relative;
                            z-index: 1;
                            display: flex;
                            align-items: center;
                            gap: 13px;
                        }

                        .brand-icon {
                            width: 48px;
                            height: 48px;
                            display: grid;
                            place-items: center;
                            border-radius: 15px;
                            background: color-mix(
                                in srgb,
                                var(--color-text-on-primary) 17%,
                                transparent
                            );
                            border: 1px solid color-mix(
                                in srgb,
                                var(--color-text-on-primary) 24%,
                                transparent
                            );
                            font-size: 23px;
                        }

                        .brand-name {
                            font-size: 14px;
                            font-weight: 800;
                            letter-spacing: .12em;
                            text-transform: uppercase;
                        }

                        .intro-content {
                            position: relative;
                            z-index: 1;
                            max-width: 420px;
                            margin: 55px 0;
                        }

                        .eyebrow {
                            display: inline-flex;
                            align-items: center;
                            gap: 8px;
                            margin-bottom: 22px;
                            padding: 9px 13px;
                            border: 1px solid color-mix(
                                in srgb,
                                var(--color-text-on-primary) 24%,
                                transparent
                            );
                            border-radius: 30px;
                            background: color-mix(
                                in srgb,
                                var(--color-text-on-primary) 12%,
                                transparent
                            );
                            font-size: 11px;
                            font-weight: 700;
                            letter-spacing: .1em;
                            text-transform: uppercase;
                        }

                        .intro h1 {
                            margin: 0 0 20px;
                            font-size: clamp(30px, 3.5vw, 45px);
                            line-height: 1.13;
                            letter-spacing: -.045em;
                            font-weight: 800;
                        }

                        .intro-description {
                            max-width: 380px;
                            margin: 0;
                            color: color-mix(
                                in srgb,
                                var(--color-text-on-primary) 82%,
                                transparent
                            );
                            font-size: 14px;
                            line-height: 1.9;
                        }

                        .intro-footer {
                            position: relative;
                            z-index: 1;
                            color: color-mix(
                                in srgb,
                                var(--color-text-on-primary) 68%,
                                transparent
                            );
                            font-size: 11px;
                            line-height: 1.8;
                        }

                        .form-side {
                            display: flex;
                            align-items: flex-start;
                            justify-content: center;
                            padding: clamp(24px, 5vw, 68px);
                            background: var(--color-card-bg);
                        }

                        .form-container {
                            width: 100%;
                            max-width: 540px;
                            margin: 0 auto;
                        }

                        .form-heading {
                            margin-bottom: 35px;
                        }

                        .form-heading .small-label {
                            display: block;
                            margin-bottom: 12px;
                            color: var(--color-primary);
                            font-size: 11px;
                            font-weight: 800;
                            letter-spacing: .13em;
                            text-transform: uppercase;
                        }

                        .form-heading h2 {
                            margin: 0 0 10px;
                            font-size: clamp(25px, 3vw, 32px);
                            line-height: 1.2;
                            letter-spacing: -.04em;
                            font-weight: 800;
                        }

                        .form-heading p {
                            margin: 0;
                            color: var(--color-text-secondary);
                            font-size: 13px;
                            line-height: 1.7;
                        }

                        .form-grid {
                            display: grid;
                            grid-template-columns: 1fr 1fr;
                            gap: 21px 17px;
                        }

                        .field {
                            min-width: 0;
                        }

                        .field.full {
                            grid-column: 1 / -1;
                        }

                        .field label {
                            display: block;
                            margin-bottom: 9px;
                            color: var(--color-text-primary);
                            font-size: 12px;
                            font-weight: 700;
                        }

                        .required {
                            color: var(--color-error);
                        }

                        .input-wrap {
                            position: relative;
                        }

                        .input-wrap input,
                        .input-wrap select,
                        .input-wrap textarea {
                            width: 100%;
                            padding: 0 15px;
                            outline: none;
                            border: 1px solid var(--color-input-border);
                            border-radius: var(--radius-md);
                            color: var(--color-input-text);
                            background: var(--color-input-bg);
                            font-size: 13px;
                            transition:
                                border-color var(--transition),
                                box-shadow var(--transition),
                                background var(--transition);
                        }

                        .input-wrap input,
                        .input-wrap select {
                            height: 51px;
                        }

                        .input-wrap textarea {
                            min-height: 92px;
                            padding: 12px 15px;
                            line-height: 1.55;
                            resize: vertical;
                        }

                        .input-wrap input::placeholder,
                        .input-wrap textarea::placeholder {
                            color: var(--color-input-placeholder);
                            opacity: 1;
                        }

                        .input-wrap input:focus,
                        .input-wrap select:focus,
                        .input-wrap textarea:focus {
                            border-color: var(--color-input-border-focus);
                            box-shadow: 0 0 0 4px
                                color-mix(
                                    in srgb,
                                    var(--color-primary) 13%,
                                    transparent
                                );
                        }

                        .input-wrap input:hover,
                        .input-wrap select:hover,
                        .input-wrap textarea:hover {
                            border-color: var(--color-primary);
                        }

                        .input-wrap input[readonly] {
                            background: var(--color-disabled-bg);
                            color: var(--color-text-secondary);
                            border-color: var(--color-disabled-border);
                            cursor: not-allowed;
                            font-weight: 600;
                        }

                        .input-wrap input[readonly]:focus {
                            box-shadow: none;
                            border-color: var(--color-disabled-border);
                        }

                        .input-wrap input.numeric {
                            font-family: "Segoe UI", monospace;
                            letter-spacing: .04em;
                            font-variant-numeric: tabular-nums;
                        }

                        .hint {
                            margin: 7px 0 0;
                            color: var(--color-text-secondary);
                            font-size: 10px;
                            line-height: 1.6;
                        }

                        .hint code {
                            font-family: "Segoe UI", monospace;
                            font-size: 10px;
                            color: var(--color-primary);
                        }

                        .form-actions {
                            display: flex;
                            align-items: center;
                            gap: 12px;
                            margin-top: 31px;
                        }

                        .btn {
                            min-height: 51px;
                            display: inline-flex;
                            align-items: center;
                            justify-content: center;
                            gap: 10px;
                            padding: 0 22px;
                            border: 1px solid transparent;
                            border-radius: 13px;
                            cursor: pointer;
                            font-size: 12px;
                            font-weight: 800;
                            transition:
                                transform var(--transition),
                                box-shadow var(--transition),
                                background var(--transition);
                        }

                        .btn-primary {
                            flex: 1;
                            color: var(--color-text-on-primary);
                            background: var(--color-primary);
                            box-shadow: 0 8px 20px var(--color-shadow);
                        }

                        .btn-primary:hover {
                            transform: translateY(-2px);
                            box-shadow: 0 12px 25px var(--color-shadow);
                        }

                        .btn-primary:disabled {
                            opacity: .6;
                            cursor: wait;
                            transform: none;
                        }

                        .btn-secondary {
                            color: var(--color-text-primary);
                            background: var(--color-background);
                            border-color: var(--color-border);
                            text-decoration: none;
                        }

                        .btn-secondary:hover {
                            background: var(--color-background-alt);
                        }

                        .message {
                            display: none;
                            margin-top: 20px;
                            padding: 14px 16px;
                            border: 1px solid var(--color-border);
                            border-radius: 12px;
                            font-size: 12px;
                            line-height: 1.6;
                        }

                        .message.visible {
                            display: block;
                            animation: appear .2s ease;
                        }

                        .message.error {
                            color: var(--color-error);
                            background: var(--color-alert-error-bg);
                            border-color: var(--color-error);
                        }

                        .message.success {
                            color: var(--color-success);
                            background: var(--color-alert-success-bg);
                            border-color: var(--color-success);
                        }

                        .security-note {
                            display: flex;
                            align-items: center;
                            gap: 9px;
                            margin-top: 25px;
                            color: var(--color-text-secondary);
                            font-size: 10px;
                        }

                        .security-icon {
                            font-size: 15px;
                        }

                        @keyframes appear {
                            from {
                                opacity: 0;
                                transform: translateY(9px);
                            }
                            to {
                                opacity: 1;
                                transform: translateY(0);
                            }
                        }

                        @media (min-width: 1500px) {
                            .workspace {
                                max-width: 1320px;
                            }
                        }

                        @media (max-width: 850px) {
                            .workspace {
                                max-width: 650px;
                                grid-template-columns: 1fr;
                            }

                            .intro {
                                padding: 27px 30px;
                            }

                            .intro-content {
                                margin: 35px 0 10px;
                            }

                            .intro h1 {
                                max-width: 500px;
                                font-size: 30px;
                            }

                            .intro-description {
                                max-width: 500px;
                            }

                            .intro-footer {
                                display: none;
                            }

                            .form-side {
                                padding: 35px 30px;
                            }
                        }

                        @media (max-width: 520px) {
                            .page {
                                padding: 0;
                                align-items: stretch;
                            }

                            .workspace {
                                width: 100%;
                                border: 0;
                                border-radius: 0;
                                box-shadow: none;
                            }

                            .intro {
                                padding: 23px 22px;
                            }

                            .brand-icon {
                                width: 41px;
                                height: 41px;
                            }

                            .intro-content {
                                margin: 25px 0 0;
                            }

                            .intro h1 {
                                margin-bottom: 10px;
                                font-size: 27px;
                            }

                            .intro-description {
                                font-size: 12px;
                                line-height: 1.6;
                            }

                            .eyebrow {
                                margin-bottom: 13px;
                                padding: 7px 10px;
                                font-size: 9px;
                            }

                            .form-side {
                                align-items: flex-start;
                                padding: 30px 22px 40px;
                            }

                            .form-heading {
                                margin-bottom: 27px;
                            }

                            .form-grid {
                                grid-template-columns: 1fr;
                                gap: 19px;
                            }

                            .field.full {
                                grid-column: auto;
                            }

                            .form-actions {
                                flex-direction: column-reverse;
                            }

                            .btn {
                                width: 100%;
                            }
                        }

                        @media (prefers-reduced-motion: reduce) {
                            *, *::before, *::after {
                                animation-duration: .01ms !important;
                                transition-duration: .01ms !important;
                            }
                        }
                    </style>
                    </head>

                    <body>
                        <main class="page">

                            <section class="workspace">

                                <aside class="intro">

                                    <div class="brand">
                                        <div class="brand-icon">◆</div>
                                        <div class="brand-name">
                                            Gestion des projets
                                        </div>
                                    </div>

                                    <div class="intro-content">

                                        <div class="eyebrow">
                                            <span>✦</span>
                                            Espace de gestion
                                        </div>

                                        <h1>
                                            Donnez une identité
                                            à votre projet.
                                        </h1>

                                        <p class="intro-description">
                                            Créez et organisez les noms de vos
                                            projets pour assurer une gestion
                                            claire et structurée de vos activités
                                            et de vos investissements.
                                        </p>

                                    </div>

                                    <div class="intro-footer">
                                        Gestion administrative et financière
                                        <br>
                                        Plateforme de gestion des projets
                                    </div>

                                </aside>

                                <section class="form-side">

                                    <div class="form-container">

                                        <header class="form-heading">

                                            <span class="small-label">
                                                Nouveau projet
                                            </span>

                                            <h2>Créer un nom de projet</h2>

                                            <p>
                                                Renseignez les informations
                                                nécessaires pour enregistrer
                                                votre projet.
                                            </p>

                                        </header>

                                        <form id="formNomProjet"
                                              autocomplete="off">

                                            <div class="form-grid">

                                                <div class="field full">

                                                    <label for="projetId">
                                                        Identifiant du projet
                                                        <span class="required">*</span>
                                                    </label>

                                                    <div class="input-wrap">
                                                        <input
                                                            type="text"
                                                            id="projetId"
                                                            name="projet_id"
                                                            class="numeric"
                                                            inputmode="numeric"
                                                            pattern="[0-9]{11}"
                                                            maxlength="11"
                                                            minlength="11"
                                                            placeholder="Ex. : 11120000101"
                                                            required>
                                                    </div>

                                                    <p class="hint">
                                                        Exactement <code>11</code> chiffres.
                                                        1<sup>er</sup> ∈ 1–4, 2<sup>e</sup> ∈ 1–4,
                                                        5<sup>e</sup> ∈ 1–2,
                                                        4 premiers = code ministère valide
                                                        (ex. : <code>1112</code> pour le MEF).
                                                    </p>

                                                </div>

                                                <div class="field full">

                                                    <label for="nomProjet">
                                                        Nom du projet
                                                        <span class="required">*</span>
                                                    </label>

                                                    <div class="input-wrap">
                                                        <input
                                                            type="text"
                                                            id="nomProjet"
                                                            name="nom_projet"
                                                            placeholder="Saisissez le nom du projet"
                                                            maxlength="255"
                                                            required>
                                                    </div>

                                                </div>

                                                <div class="field">

                                                    <label for="anneeFiscale">
                                                        Année fiscale
                                                        <span class="required">*</span>
                                                    </label>

                                                    <div class="input-wrap">
                                                        <input
                                                            type="text"
                                                            id="anneeFiscale"
                                                            name="annee_fiscale"
                                                            placeholder="Ex. : 2026-2027"
                                                            maxlength="20"
                                                            required>
                                                    </div>

                                                </div>

                                                <div class="field">

                                                    <label for="typeBudget">
                                                        Type de budget
                                                        <span class="required">*</span>
                                                    </label>

                                                    <div class="input-wrap">
                                                        <select
                                                            id="typeBudget"
                                                            name="type_budget"
                                                            required>
                                                            <option value="">
                                                                Sélectionner
                                                            </option>
                    """);

            out.print(optionsBudget);

            out.println("""
                                                        </select>
                                                    </div>

                                                </div>

                                                <div class="field full">

                                                    <label for="objectifGeneral">
                                                        Objectif général
                                                    </label>

                                                    <div class="input-wrap">
                                                        <textarea
                                                            id="objectifGeneral"
                                                            name="objectif_general"
                                                            placeholder="Décrivez l'objectif général du projet..."
                                                            maxlength="2000"></textarea>
                                                    </div>

                                                </div>

                                                <div class="field full">

                                                    <label for="objectifSpecifique">
                                                        Objectif spécifique
                                                    </label>

                                                    <div class="input-wrap">
                                                        <textarea
                                                            id="objectifSpecifique"
                                                            name="objectif_specifique"
                                                            placeholder="Décrivez les objectifs spécifiques du projet..."
                                                            maxlength="2000"></textarea>
                                                    </div>

                                                </div>

                                                <div class="field full">

                                                    <label for="creePar">
                                                        Créé par
                                                    </label>

                                                    <div class="input-wrap">
                                                        <input
                                                            type="text"
                                                            id="creePar"
                                                            name="cree_par"
                                                            value="__CREE_PAR__"
                                                            readonly
                                                            aria-readonly="true">
                                                    </div>

                                                    <p class="hint">
                                                        Défini automatiquement à partir
                                                        de l'utilisateur connecté.
                                                    </p>

                                                </div>

                                            </div>

                                            <div id="message"
                                                 class="message"
                                                 role="alert"
                                                 aria-live="polite">
                                            </div>

                                            <div class="form-actions">

                                                <a class="btn btn-secondary"
                                                   href="javascript:history.back()">
                                                    Retour
                                                </a>

                                                <button
                                                    type="submit"
                                                    id="btnEnregistrer"
                                                    class="btn btn-primary">

                                                    <span id="btnTexte">
                                                        Enregistrer le projet
                                                    </span>

                                                    <span aria-hidden="true">
                                                        →
                                                    </span>

                                                </button>

                                            </div>

                                            <div class="security-note">
                                                <span class="security-icon">🔒</span>
                                                <span>
                                                    Connexion sécurisée —
                                                    Vos données sont protégées.
                                                </span>
                                            </div>

                                        </form>

                                    </div>

                                </section>

                            </section>

                        </main>

                        <script>
                    """);

            out.println("const CONTEXT_PATH = " + jsString(contextPath) + ";");
            out.println("const API = CONTEXT_PATH + " + jsString(API) + ";");
            out.println("const CSRF_TOKEN = " + jsString(csrfToken) + ";");
            out.println("const CREE_PAR = " + jsString(creePar) + ";");

            out.println("""
                    const form = document.getElementById('formNomProjet');
                    const button = document.getElementById('btnEnregistrer');
                    const buttonText = document.getElementById('btnTexte');
                    const message = document.getElementById('message');

                    (function initialiserCreePar() {
                        const champ = document.getElementById('creePar');
                        if (champ) {
                            champ.value = CREE_PAR;
                        }
                    })();

                    function afficherMessage(texte, type) {
                        message.textContent = texte;
                        message.className = 'message visible ' + type;
                    }

                    function masquerMessage() {
                        message.textContent = '';
                        message.className = 'message';
                    }

                    function validerProjetIdClient(valeur) {
                        if (!/^\\d{11}$/.test(valeur)) {
                            return "L'identifiant du projet doit contenir exactement 11 chiffres.";
                        }

                        const premier   = parseInt(valeur[0], 10);
                        const second    = parseInt(valeur[1], 10);
                        const cinquieme = parseInt(valeur[4], 10);

                        if (premier < 1 || premier > 4) {
                            return "Le 1er chiffre de l'identifiant doit être entre 1 et 4.";
                        }
                        if (second < 1 || second > 4) {
                            return "Le 2e chiffre de l'identifiant doit être entre 1 et 4.";
                        }
                        if (cinquieme < 1 || cinquieme > 2) {
                            return "Le 5e chiffre de l'identifiant doit être 1 ou 2.";
                        }

                        return null;
                    }

                    form.addEventListener('submit', async function(event) {
                        event.preventDefault();
                        masquerMessage();

                        const projetId = document
                            .getElementById('projetId')
                            .value.trim();

                        const nomProjet = document
                            .getElementById('nomProjet')
                            .value.trim();

                        const anneeFiscale = document
                            .getElementById('anneeFiscale')
                            .value.trim();

                        const typeBudget = document
                            .getElementById('typeBudget')
                            .value;

                        const objectifGeneral = document
                            .getElementById('objectifGeneral')
                            .value.trim();

                        const objectifSpecifique = document
                            .getElementById('objectifSpecifique')
                            .value.trim();

                        if (!projetId || !nomProjet
                                || !anneeFiscale || !typeBudget) {
                            afficherMessage(
                                'Veuillez remplir tous les champs obligatoires.',
                                'error'
                            );
                            return;
                        }

                        const erreurProjetId = validerProjetIdClient(projetId);

                        if (erreurProjetId) {
                            afficherMessage(erreurProjetId, 'error');
                            return;
                        }

                        const donnees = new URLSearchParams();

                        donnees.append('action', 'add');
                        donnees.append('projet_id', projetId);
                        donnees.append('nom_projet', nomProjet);
                        donnees.append('annee_fiscale', anneeFiscale);
                        donnees.append('type_budget', typeBudget);
                        donnees.append('objectif_general', objectifGeneral);
                        donnees.append('objectif_specifique', objectifSpecifique);
                        donnees.append('cree_par', CREE_PAR);
                        donnees.append('csrfToken', CSRF_TOKEN);

                        button.disabled = true;
                        buttonText.textContent = 'Enregistrement...';

                        try {
                            const response = await fetch(API, {
                                method: 'POST',
                                credentials: 'same-origin',
                                headers: {
                                    'Content-Type':
                                        'application/x-www-form-urlencoded;charset=UTF-8',
                                    'Accept': 'application/json'
                                },
                                body: donnees.toString()
                            });

                            const resultat = await response.json();

                            if (!response.ok || !resultat.success) {
                                throw new Error(
                                    resultat.error
                                    || resultat.message
                                    || 'Impossible d\\'enregistrer le projet.'
                                );
                            }

                            afficherMessage(
                                resultat.message
                                || 'Le projet a été enregistré avec succès.',
                                'success'
                            );

                            form.reset();
                            document.getElementById('creePar').value = CREE_PAR;

                            if (resultat.redirect) {
                                setTimeout(() => {
                                    window.location.href =
                                        CONTEXT_PATH + resultat.redirect;
                                }, 1000);
                            }

                        } catch (erreur) {
                            afficherMessage(
                                erreur.message
                                || 'Une erreur est survenue.',
                                'error'
                            );

                        } finally {
                            button.disabled = false;
                            buttonText.textContent = 'Enregistrer le projet';
                        }
                    });
                    </script>

                    </body>
                    </html>
                    """.replace("__CREE_PAR__", escapeHtml(creePar)));
        }
    }

    private static String escapeHtml(String valeur) {
        if (valeur == null) {
            return "";
        }

        return valeur
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String jsString(String valeur) {
        if (valeur == null) {
            return "''";
        }

        StringBuilder resultat = new StringBuilder("'");

        for (int i = 0; i < valeur.length(); i++) {
            char c = valeur.charAt(i);

            switch (c) {
                case '\\' -> resultat.append("\\\\");
                case '\'' -> resultat.append("\\'");
                case '\n' -> resultat.append("\\n");
                case '\r' -> resultat.append("\\r");
                case '<' -> resultat.append("\\x3C");
                case '>' -> resultat.append("\\x3E");
                case '&' -> resultat.append("\\x26");
                default -> resultat.append(c);
            }
        }

        resultat.append("'");
        return resultat.toString();
    }
}