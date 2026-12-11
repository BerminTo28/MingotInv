public final class UIActivitesScripts {

    private UIActivitesScripts() { }

    public static String css(ThemeDefined theme) {
        StringBuilder sb = new StringBuilder(8192);
        sb.append("*{box-sizing:border-box;margin:0;padding:0;}\n");
        sb.append(":root{\n");
        sb.append(buildCssVars(theme));
        sb.append("}\n");

        sb.append("""
            html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}

            .app-container{display:flex;flex-direction:column;height:100vh;height:100dvh;width:100%;padding:10px 16px 8px;gap:8px;}

            /* BOUTONS HARMONISÉS UIPROJET */
            .header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-left:auto;}
            .btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;}
            .btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}
            .btn-primary:hover:not(:disabled){transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);}
            .btn-primary:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--primaire-ombre);}
            .btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}
            .btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire),0 6px 12px var(--shadow);}
            .btn-ghost:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}
            .btn-icon{font-size:14px;line-height:1;}

            /* FILTRES EN HAUT */
            .filters-section{flex-shrink:0;}
            .filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}
            .filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 200px;min-width:140px;}
            .filter-field-wide{flex:1 1 260px;min-width:200px;}
            .filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}
            .filter-field select,.filter-field input{padding:7px 9px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;transition:all .15s ease;box-shadow:inset 0 1px 2px var(--shadow);width:100%;}
            .filter-field select:focus,.filter-field input:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}
            .filter-field select:hover,.filter-field input:hover{border-color:var(--primaire);background:var(--card);}

            /* CARTE TABLEAU PLEIN ÉCRAN */
            .section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}
            .section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0;}
            .section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}
            .section-header h2{font-size:13.5px;font-weight:700;display:flex;align-items:center;gap:8px;}
            .projet-pill{background:color-mix(in srgb, var(--text-on-primary) 16%, transparent);border:1px solid color-mix(in srgb, var(--text-on-primary) 30%, transparent);padding:2px 10px;border-radius:50px;font-size:11.5px;font-weight:600;}
            .results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);padding:3px 10px;border-radius:50px;font-size:11px;font-weight:700;}

            .section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}

            /* TABLEAU */
            .data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}
            .data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 14px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10.5px;letter-spacing:0.6px;white-space:nowrap;box-shadow:0 2px 4px var(--shadow);}
            .data-table thead th.right{text-align:right;}
            .data-table thead th.center{text-align:center;}
            .data-table td{padding:8px 14px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);transition:background .15s ease;}
            .data-table tbody tr{position:relative;transition:transform .15s ease,box-shadow .15s ease;}
            .data-table tbody tr:hover{transform:translateY(-1px);box-shadow:0 3px 8px var(--shadow);z-index:2;}
            .data-table tbody tr:hover td{background:var(--primaire-leger);}
            .data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}
            .data-table .right{text-align:right;}
            .data-table .center{text-align:center;}
            .libelle-cell{max-width:550px;line-height:1.5;overflow-wrap:anywhere;}

            .code-cell{font-family:'Courier New',monospace;font-size:11.5px;background:var(--bg-alt);padding:3px 8px;border-radius:6px;color:var(--text);border:1px solid var(--border);font-weight:700;box-shadow:0 1px 0 var(--border);white-space:nowrap;}
            .badge{padding:3px 10px;border-radius:20px;font-size:11px;font-weight:700;white-space:nowrap;box-shadow:0 1px 0 var(--shadow);}
            .badge-ministere{background:var(--primaire-leger);color:var(--primaire);border:1px solid color-mix(in srgb, var(--primaire) 25%, transparent);}

            /* ACTIONS LIGNES */
            .action-buttons{display:flex;justify-content:flex-end;gap:6px;white-space:nowrap;}
            .action-btn{display:inline-flex;align-items:center;justify-content:center;width:30px;height:30px;border:1px solid var(--border);border-radius:8px;background:var(--bg);color:var(--text);font-size:11.5px;cursor:pointer;transition:all .15s ease;box-shadow:0 1px 0 var(--border);}
            .action-btn:hover{transform:translateY(-1px);}
            .edit-btn:hover{background:var(--primaire-leger);border-color:var(--primaire);color:var(--primaire);}
            .delete-btn:hover{background:var(--error-subtle);border-color:var(--error);color:var(--error);}
            .action-btn:disabled{opacity:.5;cursor:not-allowed;transform:none;}

            /* FOOTER TABLEAU */
            .tableau-footer{flex-shrink:0;padding:8px 16px;border-top:1px solid var(--border);background:var(--bg-alt);display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;}
            .regles-info{font-size:11.5px;color:var(--muted);font-weight:600;}
            .form-actions{display:flex;gap:8px;}

            /* EMPTY STATE */
            .empty-state{text-align:center;padding:50px 20px;color:var(--muted);}
            .empty-icon{font-size:42px;margin-bottom:12px;}
            .empty-state h2{font-size:16px;color:var(--text);margin-bottom:6px;}
            .empty-state p{font-size:13px;max-width:480px;margin:0 auto;}

            /* PAGE FOOTER */
            .page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0;}
            .page-footer strong{color:var(--text);}

            /* TOASTS */
            .toast-container{position:fixed;top:16px;right:16px;z-index:3000;display:flex;flex-direction:column;gap:8px;pointer-events:none;}
            .toast{max-width:360px;padding:10px 14px;border-radius:10px;border-left:4px solid var(--primaire);background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 8px 24px var(--shadow);font-size:12px;font-weight:700;pointer-events:auto;animation:toast-in .2s ease forwards;}
            .toast.success{border-left:4px solid var(--success);}
            .toast.error{border-left:4px solid var(--error);}
            .toast.leaving{animation:toast-out .2s ease forwards;}
            @keyframes toast-in{from{opacity:0;transform:translateX(20px);}to{opacity:1;transform:translateX(0);}}
            @keyframes toast-out{from{opacity:1;transform:translateX(0);}to{opacity:0;transform:translateX(20px);}}

            .activity-row.hidden{display:none;}

            /* RESPONSIVE */
            @media(max-width:1100px){.header-actions{margin-left:0;flex:1 1 100%;}}
            @media(max-width:900px){
              .app-container{height:auto;min-height:100vh;padding:10px;}
              .section{min-height:350px;}
              .filter-field,.filter-field-wide{flex:1 1 45%;}
            }
            @media(max-width:600px){
              .filter-field,.filter-field-wide{flex:1 1 100%;}
              .header-actions .btn{flex:1;justify-content:center;}
            }
            """);

        return sb.toString();
    }

    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = (t != null) ? t.toThemeConfig() : ThemeDefined.parDefaut().toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String textOnP = cfg.get("text-on-primary");

        StringBuilder sb = new StringBuilder(1500);
        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");
        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --primaire-leger:").append(dark ? ThemeConfig.assombrir(primary, 0.70) : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");

        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --error:").append(cfg.get("error")).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");

        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");

        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
        sb.append("  --thead-bg:").append(ThemeConfig.assombrir(primary, 0.30)).append(";\n");
        sb.append("  --thead-text:").append(textOnP).append(";\n");
        sb.append("  --shadow:").append(cfg.get("shadow")).append(";\n");

        return sb.toString();
    }

    public static String js() {
        return """
            (() => {
                'use strict';

                const root = document.querySelector('.activities-page');
                if (!root) return;

                const API  = root.dataset.api;
                const FORM = root.dataset.form;

                const csrfElement = document.getElementById('csrf-token');
                const csrf = csrfElement ? csrfElement.value : '';

                const ministere     = document.getElementById('filtre-ministere');
                const projet        = document.getElementById('filtre-projet');
                const recherche     = document.getElementById('recherche');
                const tableau       = document.getElementById('tableau-activites');
                const aucun         = document.getElementById('aucun-resultat');
                const resultat      = document.getElementById('resultat-filtre');
                const nombreVisible = document.getElementById('nombre-visible');

                if (!tableau || !ministere || !projet || !recherche) return;

                let lignes = Array.from(tableau.querySelectorAll('.activity-row'));
                let formulaireWindow = null;
                let suppressionEnCours = false;
                let actualisationEnCours = false;

                const projetsParMinistere = new Map();

                function reconstruireIndex() {
                    projetsParMinistere.clear();
                    lignes.forEach(ligne => {
                        const code = ligne.dataset.ministere || '';
                        const id   = ligne.dataset.projet || '';
                        if (!projetsParMinistere.has(code)) {
                            projetsParMinistere.set(code, new Set());
                        }
                        projetsParMinistere.get(code).add(id);
                    });
                }

                function toast(message, type = 'success') {
                    const conteneur = document.getElementById('toast-container');
                    if (!conteneur) return;
                    const el = document.createElement('div');
                    el.className = 'toast ' + type;
                    el.textContent = message;
                    conteneur.appendChild(el);
                    setTimeout(() => {
                        el.classList.add('leaving');
                        setTimeout(() => el.remove(), 250);
                    }, 3500);
                }

                let debounceId = null;
                function debounce(fn, delay = 120) {
                    return (...args) => {
                        clearTimeout(debounceId);
                        debounceId = setTimeout(() => fn(...args), delay);
                    };
                }

                function remplirProjets() {
                    const code = ministere.value;
                    const selection = projet.value;
                    projet.replaceChildren();

                    const tous = document.createElement('option');
                    tous.value = '';
                    tous.textContent = 'Tous les projets';
                    projet.appendChild(tous);

                    const projets = code
                        ? Array.from(projetsParMinistere.get(code) || [])
                        : Array.from(new Set(Array.from(projetsParMinistere.values()).flatMap(set => Array.from(set))));

                    projets.sort((a, b) => a.localeCompare(b, 'fr', { numeric: true, sensitivity: 'base' }));

                    projets.forEach(id => {
                        const opt = document.createElement('option');
                        opt.value = id;
                        opt.textContent = id;
                        projet.appendChild(opt);
                    });

                    if (projets.includes(selection)) {
                        projet.value = selection;
                    }
                }

                function filtrer() {
                    const code     = ministere.value;
                    const idProjet = projet.value;
                    const terme    = recherche.value.trim().toLowerCase();

                    let visibles = 0;

                    for (const ligne of lignes) {
                        const d = ligne.dataset;
                        const ok =
                            (!code || d.ministere === code) &&
                            (!idProjet || d.projet === idProjet) &&
                            (
                                !terme ||
                                (d.nom || '').toLowerCase().includes(terme) ||
                                (d.projet || '').toLowerCase().includes(terme) ||
                                (d.ministere || '').toLowerCase().includes(terme)
                            );

                        ligne.classList.toggle('hidden', !ok);
                        if (ok) visibles++;
                    }

                    if (aucun) {
                        aucun.style.display = visibles === 0 ? 'block' : 'none';
                    }

                    if (resultat) {
                        resultat.textContent = code ? 'Ministère : ' + code : 'Toutes les activités';
                        if (idProjet) resultat.textContent += ' · Projet : ' + idProjet;
                    }

                    if (nombreVisible) {
                        nombreVisible.textContent = visibles + ' / ' + lignes.length + ' activité(s)';
                    }
                }

                function reinitialiser() {
                    ministere.value = '';
                    projet.value = '';
                    recherche.value = '';
                    remplirProjets();
                    filtrer();
                }

                function ouvrirFormulaire(params) {
                    const url = FORM + '?' + params.toString();
                    if (formulaireWindow && !formulaireWindow.closed) {
                        formulaireWindow.location.href = url;
                        formulaireWindow.focus();
                        return;
                    }
                    formulaireWindow = window.open(
                        url,
                        'formulaireActivites',
                        'popup=yes,width=1150,height=850,resizable=yes,scrollbars=yes'
                    );
                    if (!formulaireWindow) {
                        formulaireWindow = null;
                        toast('Le navigateur a bloqué la fenêtre du formulaire. Autorisez les pop-ups.', 'error');
                        return;
                    }
                    formulaireWindow.focus();
                }

                const btnAjouter = document.getElementById('btn-ajouter');
                if (btnAjouter) {
                    btnAjouter.addEventListener('click', () => {
                        ouvrirFormulaire(new URLSearchParams({ mode: 'ajouter' }));
                    });
                }

                const btnReset = document.getElementById('btn-reinitialiser');
                if (btnReset) {
                    btnReset.addEventListener('click', reinitialiser);
                }

                ministere.addEventListener('change', () => {
                    projet.value = '';
                    remplirProjets();
                    filtrer();
                });

                projet.addEventListener('change', filtrer);
                recherche.addEventListener('input', debounce(filtrer, 120));

                window.addEventListener('message', event => {
                    if (event.origin !== window.location.origin) return;
                    const data = event.data;
                    if (!data || data.type !== 'ACTIVITE_MODIFIEE') return;
                    if (actualisationEnCours) return;
                    actualisationEnCours = true;

                    if (formulaireWindow && !formulaireWindow.closed) {
                        formulaireWindow.close();
                    }
                    formulaireWindow = null;
                    toast('Activités enregistrées avec succès.', 'success');
                    setTimeout(() => window.location.reload(), 500);
                });

                tableau.addEventListener('click', async event => {
                    const modifier = event.target.closest('.edit-btn');
                    if (modifier) {
                        const params = new URLSearchParams({
                            mode: 'modifier',
                            id: modifier.dataset.id || '',
                            projetId: modifier.dataset.projet || '',
                            nom: modifier.dataset.nom || ''
                        });
                        ouvrirFormulaire(params);
                        return;
                    }

                    const supprimer = event.target.closest('.delete-btn');
                    if (!supprimer || suppressionEnCours) return;

                    const id = supprimer.dataset.id;
                    if (!id) {
                        toast('Identifiant de l’activité absent.', 'error');
                        return;
                    }

                    if (!window.confirm('Voulez-vous vraiment supprimer cette activité ?')) {
                        return;
                    }

                    suppressionEnCours = true;
                    supprimer.disabled = true;

                    try {
                        const response = await fetch(API + '?id=' + encodeURIComponent(id), {
                            method: 'DELETE',
                            credentials: 'same-origin',
                            cache: 'no-store',
                            headers: {
                                'Accept': 'application/json',
                                'X-CSRF-Token': csrf,
                                'X-Requested-With': 'XMLHttpRequest'
                            }
                        });

                        const data = await response.json();
                        if (!response.ok || !data.succes) {
                            throw new Error(data.message || 'Suppression impossible.');
                        }

                        toast(data.message || 'Activité supprimée.', 'success');

                        const tr = supprimer.closest('tr');
                        if (tr) {
                            tr.style.transition = 'opacity .2s ease, transform .2s ease';
                            tr.style.opacity = '0';
                            tr.style.transform = 'translateX(10px)';
                            setTimeout(() => {
                                tr.remove();
                                lignes = Array.from(tableau.querySelectorAll('.activity-row'));
                                reconstruireIndex();
                                remplirProjets();
                                filtrer();
                            }, 220);
                        }
                    } catch (erreur) {
                        toast(erreur.message || 'Erreur de suppression.', 'error');
                        supprimer.disabled = false;
                    } finally {
                        suppressionEnCours = false;
                    }
                });

                reconstruireIndex();
                remplirProjets();
                filtrer();
            })();
            """;
    }
}