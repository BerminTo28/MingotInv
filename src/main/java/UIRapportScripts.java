public class UIRapportScripts {

    public static String generer(String contextPath) {

        String base = contextPath == null ? "" : contextPath.trim();
        base = base.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\r", "")
                   .replace("\n", "")
                   .replace("</", "<\\/");

        return """
<script>
"use strict";

window.UIRapport = (() => {

    const BASE = "__BASE__";
    const CLE_THEME = "uiRapportTheme";

    const state = {
        titre: "",
        paragraphes: []
    };

    let compteurId = 0;

    // ============================================================
    // Utilitaires
    // ============================================================
    function nouvelId(prefixe) {
        compteurId++;
        return prefixe + "-" + Date.now() + "-" + compteurId;
    }

    function element(id) {
        return document.getElementById(id);
    }

    function afficherErreur(message) {
        const zone = element("rapportError");
        if (!zone) return;
        zone.textContent = message || "";
        zone.style.display = message ? "block" : "none";
    }

    // ============================================================
    // THÈME DYNAMIQUE
    // ============================================================
    // couleurs : { primary: "#16a34a", accent: "#f59e0b", error: "#dc2626", ... }
    // Les clés correspondent aux noms de ThemeConfig (sans le préfixe --color-).
    // Les variantes (foncé, ombres, focus) se recalculent via color-mix() en CSS.
    function appliquerTheme(couleurs, persister) {
        if (!couleurs || typeof couleurs !== "object") return;

        const racine = document.documentElement;
        Object.keys(couleurs).forEach(nom => {
            const valeur = couleurs[nom];
            if (typeof valeur === "string" && valeur.trim() !== "") {
                racine.style.setProperty("--color-" + nom, valeur.trim());
            }
        });

        if (persister !== false) {
            try {
                localStorage.setItem(CLE_THEME, JSON.stringify(couleurs));
            } catch (e) { /* stockage indisponible : on ignore */ }
        }
    }

    function reinitialiserTheme() {
        const racine = document.documentElement;
        Array.from(racine.style)
            .filter(p => p.startsWith("--color-"))
            .forEach(p => racine.style.removeProperty(p));

        try { localStorage.removeItem(CLE_THEME); } catch (e) { }
    }

    function definirMode(sombre) {
        document.documentElement.style.colorScheme = sombre ? "dark" : "light";
    }

    function chargerThemeSauvegarde() {
        try {
            const brut = localStorage.getItem(CLE_THEME);
            if (brut) appliquerTheme(JSON.parse(brut), false);
        } catch (e) { /* JSON invalide : on ignore */ }
    }

    // Synchronisation entre onglets
    window.addEventListener("storage", e => {
        if (e.key !== CLE_THEME) return;
        if (e.newValue) {
            try { appliquerTheme(JSON.parse(e.newValue), false); } catch (err) { }
        } else {
            reinitialiserTheme();
        }
    });

    // ============================================================
    // PARAGRAPHES / MOTS
    // ============================================================
    function creerParagraphe(titre) {
        const p = {
            id: nouvelId("p"),
            titre: titre || "Nouveau paragraphe",
            mots: []
        };
        state.paragraphes.push(p);
        return p;
    }

    function supprimerParagraphe(id) {
        state.paragraphes = state.paragraphes.filter(p => p.id !== id);
    }

    function creerMot(texte) {
        return {
            id: nouvelId("m"),
            texte: texte || "",
            gras: false,
            italique: false,
            souligne: false
        };
    }

    // ============================================================
    // RENDU
    // ============================================================
    function rendre() {
        const zone = element("listeParagraphes");
        if (!zone) return;

        zone.innerHTML = "";

        const vide = element("messageVide");
        if (vide) {
            vide.style.display = state.paragraphes.length ? "none" : "block";
        }

        state.paragraphes.forEach((p, index) => {
            zone.appendChild(rendreParagraphe(p, index));
        });
    }

    function rendreParagraphe(p, index) {

        const card = document.createElement("div");
        card.className = "paragraphe-card";
        card.dataset.id = p.id;

        const header = document.createElement("div");
        header.className = "paragraphe-header";

        const badge = document.createElement("span");
        badge.className = "paragraphe-index";
        badge.textContent = "§ " + (index + 1);

        const input = document.createElement("input");
        input.type = "text";
        input.className = "input-titre-paragraphe";
        input.value = p.titre;
        input.placeholder = "Titre du paragraphe";
        input.addEventListener("input", () => {
            p.titre = input.value;
        });

        const btnSuppr = document.createElement("button");
        btnSuppr.type = "button";
        btnSuppr.className = "btn-icon danger";
        btnSuppr.title = "Supprimer le paragraphe";
        btnSuppr.innerHTML = '<i class="fas fa-trash"></i>';
        btnSuppr.addEventListener("click", () => {
            if (!confirm("Supprimer ce paragraphe ?")) return;
            supprimerParagraphe(p.id);
            rendre();
        });

        header.appendChild(badge);
        header.appendChild(input);
        header.appendChild(btnSuppr);

        const motsZone = document.createElement("div");
        motsZone.className = "mots-zone";

        p.mots.forEach(m => {
            motsZone.appendChild(rendreMot(p, m));
        });

        const ajoutMot = document.createElement("button");
        ajoutMot.type = "button";
        ajoutMot.className = "btn-ajouter-mot";
        ajoutMot.innerHTML = '<i class="fas fa-plus"></i> Ajouter un mot';
        ajoutMot.addEventListener("click", () => {
            const mot = creerMot("");
            p.mots.push(mot);
            rendre();
            setTimeout(() => {
                const cible = document.querySelector(
                    '[data-mot-id="' + mot.id + '"] .mot-texte'
                );
                if (cible) cible.focus();
            }, 0);
        });

        motsZone.appendChild(ajoutMot);

        card.appendChild(header);
        card.appendChild(motsZone);

        return card;
    }

    function creerBoutonMot(titre, icone, classeExtra, action) {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "mot-btn" + (classeExtra ? " " + classeExtra : "");
        btn.title = titre;
        btn.innerHTML = '<i class="fas ' + icone + '"></i>';
        btn.addEventListener("click", action);
        return btn;
    }

    function rendreMot(p, m) {

        const chip = document.createElement("span");
        chip.className = "mot-chip";
        chip.dataset.motId = m.id;
        if (m.gras) chip.classList.add("gras");
        if (m.italique) chip.classList.add("italique");
        if (m.souligne) chip.classList.add("souligne");

        const texte = document.createElement("span");
        texte.className = "mot-texte";
        texte.contentEditable = "true";
        texte.textContent = m.texte || "…";
        texte.addEventListener("focus", () => {
            if (!m.texte) texte.textContent = "";
        });
        texte.addEventListener("input", () => {
            m.texte = texte.textContent;
        });
        texte.addEventListener("blur", () => {
            if (!m.texte) texte.textContent = "…";
        });
        texte.addEventListener("keydown", e => {
            if (e.key === "Enter") {
                e.preventDefault();
                texte.blur();
            }
        });

        const actions = document.createElement("span");
        actions.className = "mot-actions";

        actions.appendChild(creerBoutonMot("Gras", "fa-bold", "", () => {
            m.gras = !m.gras;
            rendre();
        }));
        actions.appendChild(creerBoutonMot("Italique", "fa-italic", "", () => {
            m.italique = !m.italique;
            rendre();
        }));
        actions.appendChild(creerBoutonMot("Souligné", "fa-underline", "", () => {
            m.souligne = !m.souligne;
            rendre();
        }));
        actions.appendChild(creerBoutonMot("Supprimer ce mot", "fa-times", "danger", () => {
            p.mots = p.mots.filter(x => x.id !== m.id);
            rendre();
        }));

        chip.appendChild(texte);
        chip.appendChild(actions);

        return chip;
    }

    function ajouterParagraphe() {
        creerParagraphe("Nouveau paragraphe");
        rendre();
        const cards = document.querySelectorAll(".paragraphe-card");
        if (cards.length) {
            cards[cards.length - 1].scrollIntoView({
                behavior: "smooth",
                block: "center"
            });
        }
    }

    // ============================================================
    // EXPORT
    // ============================================================
    function construireTexte() {
        let txt = "";
        txt += "RAPPORT\\n";
        txt += "=======\\n\\n";
        txt += (state.titre || "(sans titre)") + "\\n\\n";

        state.paragraphes.forEach((p, index) => {
            txt += "§ " + (index + 1) + " — " + p.titre + "\\n";
            txt += "----------------------------------------\\n";

            const mots = p.mots.map(m => {
                let t = m.texte || "";
                if (m.gras) t = "**" + t + "**";
                if (m.italique) t = "_" + t + "_";
                if (m.souligne) t = "__" + t + "__";
                return t;
            }).join(" ");

            txt += mots + "\\n\\n";
        });

        return txt;
    }

    function exporter() {
        try {
            afficherErreur("");
            const texte = construireTexte();
            const blob = new Blob([texte], {
                type: "text/plain;charset=utf-8"
            });
            const url = URL.createObjectURL(blob);
            const a = document.createElement("a");
            a.href = url;
            a.download = "rapport.txt";
            document.body.appendChild(a);
            a.click();
            document.body.removeChild(a);
            URL.revokeObjectURL(url);
        } catch (err) {
            afficherErreur("Erreur export : " + err.message);
        }
    }

    // ============================================================
    // INITIALISATION
    // ============================================================
    function initialiser() {

        chargerThemeSauvegarde();

        const titreInput = element("rapportTitre");
        if (titreInput) {
            titreInput.addEventListener("input", () => {
                state.titre = titreInput.value;
            });
        }

        const btnAjout = element("btnAjouterParagraphe");
        if (btnAjout) {
            btnAjout.addEventListener("click", ajouterParagraphe);
        }

        const btnExport = element("btnExporter");
        if (btnExport) {
            btnExport.addEventListener("click", exporter);
        }

        rendre();
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", initialiser);
    } else {
        initialiser();
    }

    return {
        base: BASE,
        getState: () => state,
        ajouterParagraphe,
        exporter,
        rendre,
        appliquerTheme,
        reinitialiserTheme,
        definirMode
    };

})();
</script>
""".replace("__BASE__", base);
    }
}