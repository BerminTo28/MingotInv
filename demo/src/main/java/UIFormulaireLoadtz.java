import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UIFormulaireLoadtz {

    private UIFormulaireLoadtz() {}

    public static String generateFormulaire(Loadtz l,
                                            String csrfToken,
                                            String contextPath,
                                            boolean canDelete) {
        return generateFormulaire(l, csrfToken, contextPath, canDelete, ThemeDefined.parDefaut());
    }

    public static String generateFormulaire(Loadtz l,
                                            String csrfToken,
                                            String contextPath,
                                            boolean canDelete,
                                            ThemeDefined theme) {

        if (theme == null) theme = ThemeDefined.parDefaut();
        boolean edit = (l != null && l.getId() != null);
        Loadtz lo = (l != null) ? l : new Loadtz();

        if (contextPath == null) contextPath = "";
        InvestissementData invData = new InvestissementData();
        List<String> exercices = invData.findDistinctExercices();

        String entiteCourante = edit ? lo.getEntite() : null;
        String codeEntite = (entiteCourante != null)
                ? Constantes.resolveMinistereCode(entiteCourante) : null;

        List<FicheRetourFormContext.ProjetPipOption> projets;
        Map<String, String> projetExerciceMap;

        if (codeEntite != null) {
            projets           = invData.findDistinctProjetsByEntite(codeEntite);
            projetExerciceMap = invData.findAllProjetsWithExerciceByEntite(codeEntite);
        } else {
            projets           = List.of();
            projetExerciceMap = Map.of();
        }

        Map<String, Double> montantsInitiauxMap  = new LinkedHashMap<>();
        Map<String, Double> montantsRectifiesMap = new LinkedHashMap<>();

        if (edit && lo.getId() != null) {
            try {
                LoadtzData loadtzData = new LoadtzData();
                List<LoadtzData.FiopMontant> fiopMontants = loadtzData.findFiopMontants(lo.getId());
                for (LoadtzData.FiopMontant f : fiopMontants) {
                    montantsInitiauxMap.put(f.projetId, f.montantInitial);
                    montantsRectifiesMap.put(f.projetId, f.montantRectifie);
                }
            } catch (Exception ignored) { }
        }

        StringBuilder sb = new StringBuilder(16384);
        sb.append("<!DOCTYPE html><html lang='fr'><head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<meta name='robots' content='noindex, nofollow'>");
        sb.append("<meta http-equiv='X-Content-Type-Options' content='nosniff'>");
        sb.append("<meta http-equiv='Referrer-Policy' content='no-referrer'>");
        sb.append("<title>").append(edit ? "Modifier" : "Nouveau").append(" transfert</title>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>");
        sb.append("<style>").append(UIFormulaireLoadtzStyles.getStyles(theme)).append("</style>");

        // ============ SCRIPT : MAPS PROJETS (initiales) ============
        sb.append("<script>");

        sb.append("window.PROJETS_MAP = {");
        boolean firstP = true;
        for (FicheRetourFormContext.ProjetPipOption p : projets) {
            if (!firstP) sb.append(",");
            sb.append("'").append(UIFormulaireLoadtzChamps.escJs(p.getProjetId())).append("':'")
              .append(UIFormulaireLoadtzChamps.escJs(NullSafe.str(p.getLibelle()))).append("'");
            firstP = false;
        }
        sb.append("};");

        sb.append("window.PROJET_EXERCICE_MAP = {");
        boolean firstE = true;
        for (Map.Entry<String, String> e : projetExerciceMap.entrySet()) {
            if (!firstE) sb.append(",");
            sb.append("'").append(UIFormulaireLoadtzChamps.escJs(e.getKey())).append("':'")
              .append(UIFormulaireLoadtzChamps.escJs(NullSafe.str(e.getValue()))).append("'");
            firstE = false;
        }
        sb.append("};");

        sb.append("window.MONTANTS_INITIAUX = {");
        boolean firstMi = true;
        for (Map.Entry<String, Double> e : montantsInitiauxMap.entrySet()) {
            if (!firstMi) sb.append(",");
            sb.append("'").append(UIFormulaireLoadtzChamps.escJs(e.getKey())).append("':").append(e.getValue());
            firstMi = false;
        }
        sb.append("};");

        sb.append("window.MONTANTS_RECTIFIES = {");
        boolean firstMr = true;
        for (Map.Entry<String, Double> e : montantsRectifiesMap.entrySet()) {
            if (!firstMr) sb.append(",");
            sb.append("'").append(UIFormulaireLoadtzChamps.escJs(e.getKey())).append("':").append(e.getValue());
            firstMr = false;
        }
        sb.append("};");

        sb.append("</script>");
        sb.append("</head><body>");
        sb.append("<div class='app-container'>");

        // ============ HEADER ============
        sb.append("<header class='page-header'>");
        sb.append("<div class='header-left'>");
        sb.append("<h1>")
          .append(edit ? "✏️ Modifier le fichier" : "➕ Nouveau Fichier/Mingot")
          .append("</h1>");
        sb.append("<p class='subtitle'>")
          .append(edit ? "Mise à jour des métadonnées" : "Envoyer un nouveau fichier")
          .append("</p>");
        sb.append("</div>");
        sb.append("<div class='header-actions'>");
        sb.append("<a href='").append(UIFormulaireLoadtzChamps.esc(contextPath)).append("/admin/loadtz/list' ")
          .append("class='btn-3d btn-3d-ghost'>← Annuler</a>");
        sb.append("</div>");
        sb.append("</header>");

        // ============ FORMULAIRE ============
        sb.append("<form method='post' action='")
          .append(UIFormulaireLoadtzChamps.esc(contextPath)).append("/admin/loadtz/")
          .append(edit ? "update" : "save")
          .append("' enctype='multipart/form-data' class='form-card' accept-charset='UTF-8'>");

        sb.append("<input type='hidden' name='csrfToken' value='")
          .append(UIFormulaireLoadtzChamps.esc(NullSafe.str(csrfToken))).append("'>");

        if (edit) {
            sb.append("<input type='hidden' name='id' value='")
              .append(UIFormulaireLoadtzChamps.esc(String.valueOf(lo.getId()))).append("'>");
        }

        // -------- Section 1 : Identification --------
        sb.append("<fieldset class='form-fieldset'>");
        sb.append("<legend><span class='legend-icon'>1</span> Identification du Fichier</legend>");
        sb.append("<div class='form-grid'>");

        UIFormulaireLoadtzChamps.champTexte(sb, "reference", "Référence DGB",
                edit ? lo.getReference() : "", true, "DGB/DASIP/2025/0123");

        UIFormulaireLoadtzChamps.champTexte(sb, "referenceMef", "Référence MEF",
                edit ? lo.getReferenceMef() : "", false, "MEF/2025/0456");

        UIFormulaireLoadtzChamps.champTexte(sb, "referenceCorrespondance", "Référence Correspondance",
                edit ? lo.getReferenceCorrespondance() : "", false, "CORR/2025/0789");

        UIFormulaireLoadtzChamps.selectTypeBudget(sb, edit ? lo.getTypeBudget() : null);
        UIFormulaireLoadtzChamps.selectEntite(sb, edit ? lo.getEntite() : null);
        UIFormulaireLoadtzChamps.selectAnneeFiscale(sb, exercices, edit ? lo.getAnneeFiscale() : null);
        UIFormulaireLoadtzChamps.selectTypeFichier(sb, edit ? lo.getTypeFichier() : null);

        sb.append("</div>");
        sb.append("</fieldset>");

        // -------- Section 2 : Objet & Projets PIP --------
        sb.append("<fieldset class='form-fieldset'>");
        sb.append("<legend><span class='legend-icon'>2</span> Objet & Projets PIP</legend>");
        sb.append("<div class='form-grid'>");

        UIFormulaireLoadtzChamps.champTexte(sb, "objet", "Objet",
                edit ? lo.getObjet() : "", true, "Transmission facture n°45");

        UIFormulaireLoadtzChamps.tableProjetsPip(sb, projets, edit ? lo.getProjetId() : null);

        sb.append("</div>");
        sb.append("</fieldset>");

        // -------- Section 3 : Nature + Type de FIOP --------
        sb.append("<fieldset class='form-fieldset'>");
        sb.append("<legend><span class='legend-icon'>3</span> Nature du Fichier</legend>");
        sb.append("<div class='form-grid'>");

        UIFormulaireLoadtzChamps.selectSens(sb, edit ? lo.getSens() : "ENVOI");
        if (edit) UIFormulaireLoadtzChamps.selectStatut(sb, lo.getStatut());
        UIFormulaireLoadtzChamps.selectTypeFiop(sb, edit ? lo.getTypeFiop() : null);

        sb.append("</div>");
        sb.append("</fieldset>");

        // -------- Section 3b : FIOP projets --------
        sb.append("<fieldset class='form-fieldset' id='fiopProjetsFieldset' style='display:none;'>");
        sb.append("<legend><span class='legend-icon'>3b</span> Montants FIOP par projet</legend>");
        sb.append("<div id='fiopProjetsContainer'>");
        sb.append("<div class='loading'>Sélectionnez au moins un projet PIP et un type de FIOP…</div>");
        sb.append("</div>");
        sb.append("</fieldset>");

        // -------- Section 4 : Fichier --------
        sb.append("<fieldset class='form-fieldset'>");
        sb.append("<legend><span class='legend-icon'>4</span> Fichier</legend>");

        if (edit) {
            sb.append("<div class='file-info-edit'>");
            sb.append("<div class='file-row'><span class='file-label'>Nom :</span>")
              .append("<span class='file-value'>")
              .append(UIFormulaireLoadtzChamps.esc(NullSafe.str(lo.getNomFichier()))).append("</span></div>");
            sb.append("<div class='file-row'><span class='file-label'>Taille :</span>")
              .append("<span class='file-value'>")
              .append(lo.getTailleFormatee()).append("</span></div>");
            sb.append("<div class='file-row'><span class='file-label'>Type :</span>")
              .append("<span class='file-value'>")
              .append(UIFormulaireLoadtzChamps.esc(NullSafe.str(lo.getMimeType()))).append("</span></div>");
            if (lo.getCheminFichier() != null) {
                sb.append("<a href='").append(UIFormulaireLoadtzChamps.esc(contextPath))
                  .append("/admin/loadtz/download/")
                  .append(UIFormulaireLoadtzChamps.esc(String.valueOf(lo.getId())))
                  .append("' class='btn-3d btn-3d-ghost'>⬇️ Télécharger le fichier actuel</a>");
            }
            sb.append("<p class='hint'>Le fichier ne peut pas être remplacé après création.</p>");
            sb.append("</div>");
        } else {
            sb.append("<div class='file-drop-zone' id='dropZone'>");
            sb.append("<input type='file' name='fichier' id='fileInput' required class='file-input'>");
            sb.append("<label for='fileInput' class='file-label-drop'>");
            sb.append("<div class='file-icon'>📎</div>");
            sb.append("<div class='file-text'>Cliquez pour choisir un fichier</div>");
            sb.append("<div class='file-hint'>ou glissez-déposez — Max 100 Mo</div>");
            sb.append("</label>");
            sb.append("<div class='file-selected' id='fileSelected'></div>");
            sb.append("<div class='file-extensions'>")
              .append("Documents, Images, Audio, Vidéo, Archives, Code…")
              .append("</div>");
            sb.append("</div>");
        }
        sb.append("</fieldset>");

        // -------- Section 5 : Commentaire --------
        sb.append("<fieldset class='form-fieldset'>");
        sb.append("<legend><span class='legend-icon'>5</span> Commentaire</legend>");
        sb.append("<textarea name='commentaire' rows='3' class='textarea-full' ")
          .append("placeholder='Note ou précision éventuelle…'>")
          .append(edit && lo.getCommentaire() != null
                  ? UIFormulaireLoadtzChamps.esc(lo.getCommentaire()) : "")
          .append("</textarea>");
        sb.append("</fieldset>");

        // -------- Actions --------
        sb.append("<div class='form-actions'>");
        sb.append("<a href='").append(UIFormulaireLoadtzChamps.esc(contextPath))
          .append("/admin/loadtz/list' class='btn-3d btn-3d-ghost'>↺ Annuler</a>");

        if (edit && canDelete) {
            sb.append("<button type='button' class='btn-3d btn-3d-danger' ")
              .append("onclick=\"supprimerTransfert()\">🗑️ Supprimer</button>");
        }

        sb.append("<button type='submit' class='btn-3d btn-3d-primary'>")
          .append(edit ? "💾 Enregistrer" : "📤 Envoyer")
          .append("</button>");
        sb.append("</div>");

        sb.append("</form>");
        sb.append("</div>");
        sb.append("<script>");
        sb.append("const CTX = '").append(UIFormulaireLoadtzChamps.escJs(contextPath)).append("';\n");
        sb.append("const CSRF_TOKEN = '").append(UIFormulaireLoadtzChamps.escJs(csrfToken)).append("';\n");
        sb.append("const LOADTZ_ID = '")
          .append(UIFormulaireLoadtzChamps.escJs(edit ? String.valueOf(lo.getId()) : ""))
          .append("';\n");
        sb.append("const TYPEFIOP_CURRENT = '")
          .append(UIFormulaireLoadtzChamps.escJs(edit ? NullSafe.str(lo.getTypeFiop()) : ""))
          .append("';\n");
        sb.append("const ENTITE_CURRENT = '")
          .append(UIFormulaireLoadtzChamps.escJs(edit ? NullSafe.str(lo.getEntite()) : ""))
          .append("';\n");
        sb.append("const PROJET_CURRENT = '")
          .append(UIFormulaireLoadtzChamps.escJs(edit ? NullSafe.str(lo.getProjetId()) : ""))
          .append("';\n");

        sb.append(SCRIPT_JS);
        sb.append("</script>");

        sb.append("</body></html>");
        return sb.toString();
    }

    private static final String SCRIPT_JS = """
            const fi = document.getElementById('fileInput');
            if (fi) {
                fi.addEventListener('change', function() {
                    const box = document.getElementById('fileSelected');
                    if (this.files.length > 0) {
                        const f = this.files[0];
                        const size = (f.size / 1024).toFixed(1);
                        box.textContent = '✔ ' + f.name + ' (' + size + ' Ko)';
                        box.style.display = 'block';
                    } else {
                        box.style.display = 'none';
                    }
                });
            }

            document.addEventListener('DOMContentLoaded', () => {
                const selEntiteEl = document.getElementById('entite');
                if (selEntiteEl) {
                    selEntiteEl.addEventListener('change', () => {
                        rechargerProjetsPip();
                        const fieldset = document.getElementById('fiopProjetsFieldset');
                        const container = document.getElementById('fiopProjetsContainer');
                        if (fieldset) fieldset.style.display = 'none';
                        if (container) container.innerHTML = '';
                    });
                }

                const selFiopEl = document.getElementById('typeFiop');
                if (selFiopEl) {
                    selFiopEl.addEventListener('mousedown', (e) => {
                        const coches = document.querySelectorAll('.pip-checkbox:checked');
                        if (coches.length === 0) {
                            e.preventDefault();
                            alert('Veuillez d\\'abord cocher au moins un projet PIP.');
                        }
                    });
                    selFiopEl.addEventListener('focus', () => {
                        const coches = document.querySelectorAll('.pip-checkbox:checked');
                        if (coches.length === 0) selFiopEl.blur();
                    }, true);
                }

                if (ENTITE_CURRENT && ENTITE_CURRENT !== '') rechargerProjetsPip();

                if (TYPEFIOP_CURRENT && TYPEFIOP_CURRENT !== '') {
                    const selFiop = document.getElementById('typeFiop');
                    if (selFiop) selFiop.value = TYPEFIOP_CURRENT;
                    setTimeout(() => {
                        if (document.querySelectorAll('.pip-checkbox:checked').length > 0) {
                            chargerProjetsFiop(TYPEFIOP_CURRENT);
                        }
                    }, 600);
                }
            });

            function rechargerProjetsPip() {
                const selEntite = document.getElementById('entite');
                const tbody = document.getElementById('pipTbody');
                if (!selEntite || !tbody) return;
                const entite = selEntite.value;

                if (!entite) {
                    tbody.innerHTML = '<tr><td colspan="4" class="pip-empty">Veuillez d\\'abord sélectionner une entité.</td></tr>';
                    window.PROJETS_MAP = {};
                    window.PROJET_EXERCICE_MAP = {};
                    pipMettreAJourCompteur();
                    return;
                }

                const url = CTX + '/admin/loadtz/api/projets-pip?entite=' + encodeURIComponent(entite);
                tbody.innerHTML = '<tr><td colspan="4" class="loading">Chargement…</td></tr>';

                fetch(url, { credentials: 'same-origin' })
                    .then(r => r.json())
                    .then(data => {
                        if (!data.ok) {
                            tbody.innerHTML = '<tr><td colspan="4" class="alert-error">' + escHtml(data.error || 'Erreur') + '</td></tr>';
                            return;
                        }
                        window.PROJETS_MAP = {};
                        window.PROJET_EXERCICE_MAP = {};
                        let html = '';
                        (data.projets || []).forEach(p => {
                            window.PROJETS_MAP[p.projetId] = p.libelle || '';
                            const isChecked = (p.projetId === PROJET_CURRENT);
                            html += '<tr class="pip-row' + (isChecked ? ' pip-row-active' : '') + '">';
                            html += '<td><input type="checkbox" class="pip-checkbox" value="' + escHtml(p.projetId) + '" '
                                  + (isChecked ? 'checked ' : '') + 'onchange="pipOnCheckboxChange(this)"></td>';
                            html += '<td><span class="code-cell">' + escHtml(p.projetId) + '</span></td>';
                            html += '<td>' + escHtml(p.libelle || '') + '</td>';
                            html += '</tr>';
                        });
                        if (html === '') html = '<tr><td colspan="4" class="pip-empty">Aucun projet pour cette entité.</td></tr>';
                        tbody.innerHTML = html;
                        pipMettreAJourCompteur();
                        pipSynchroniserHidden();
                    })
                    .catch(err => {
                        tbody.innerHTML = '<tr><td colspan="4" class="alert-error">Erreur réseau</td></tr>';
                    });
            }

            function pipToutCocher(checked) {
                document.querySelectorAll('.pip-checkbox').forEach(cb => {
                    cb.checked = checked;
                    const tr = cb.closest('tr');
                    if (tr) tr.classList.toggle('pip-row-active', checked);
                });
                const master = document.getElementById('pipCheckAll');
                if (master) master.checked = checked;
                pipMettreAJourCompteur();
                pipSynchroniserHidden();
                declencherRechargementFiop();
            }

            function pipOnCheckboxChange(cb) {
                const tr = cb.closest('tr');
                if (tr) tr.classList.toggle('pip-row-active', cb.checked);
                const tous = document.querySelectorAll('.pip-checkbox');
                const coches = document.querySelectorAll('.pip-checkbox:checked');
                const master = document.getElementById('pipCheckAll');
                if (master) {
                    master.checked = (tous.length > 0 && tous.length === coches.length);
                    master.indeterminate = (coches.length > 0 && coches.length < tous.length);
                }
                pipMettreAJourCompteur();
                pipSynchroniserHidden();
                declencherRechargementFiop();
            }

            function pipMettreAJourCompteur() {
                const el = document.getElementById('pipCount');
                if (!el) return;
                const nb = document.querySelectorAll('.pip-checkbox:checked').length;
                el.textContent = nb + ' projet' + (nb > 1 ? 's' : '') + ' sélectionné' + (nb > 1 ? 's' : '');
            }

            function pipSynchroniserHidden() {
                const form = document.querySelector('form.form-card');
                if (!form) return;
                const coches = Array.from(document.querySelectorAll('.pip-checkbox:checked')).map(cb => cb.value);
                const projetIdEl = document.getElementById('projetId');
                if (projetIdEl) projetIdEl.value = coches.length > 0 ? coches[0] : '';
                const libelleEl = document.getElementById('libelleProjet');
                if (libelleEl) libelleEl.value = coches.length > 0 ? (window.PROJETS_MAP[coches[0]] || '') : '';
                form.querySelectorAll('input[name="projetsPipInclus"]').forEach(el => el.remove());
                coches.forEach(pid => {
                    const h = document.createElement('input');
                    h.type = 'hidden'; h.name = 'projetsPipInclus'; h.value = pid;
                    form.appendChild(h);
                });
            }

            function declencherRechargementFiop() {
                const selFiop = document.getElementById('typeFiop');
                if (selFiop && selFiop.value) chargerProjetsFiop(selFiop.value);
            }

            function onFiopChange(sel) {
                const typeFiop = sel.value;
                if (!typeFiop) {
                    const fieldset = document.getElementById('fiopProjetsFieldset');
                    const container = document.getElementById('fiopProjetsContainer');
                    if (fieldset) fieldset.style.display = 'none';
                    if (container) container.innerHTML = '';
                    return;
                }
                chargerProjetsFiop(typeFiop);
            }

            function chargerProjetsFiop(typeFiop) {
                const fieldset = document.getElementById('fiopProjetsFieldset');
                const container = document.getElementById('fiopProjetsContainer');
                if (!fieldset || !container) return;
                const selEntite = document.getElementById('entite');
                const entite = selEntite ? selEntite.value : '';
                if (!entite) {
                    fieldset.style.display = 'block';
                    container.innerHTML = '<div class="alert-error">Veuillez d\\'abord sélectionner une Entité.</div>';
                    return;
                }
                const coches = Array.from(document.querySelectorAll('.pip-checkbox:checked')).map(cb => cb.value);
                if (coches.length === 0) {
                    fieldset.style.display = 'block';
                    container.innerHTML = '<div class="alert-error">Veuillez cocher au moins <b>un projet PIP</b>.</div>';
                    return;
                }
                fieldset.style.display = 'block';
                container.innerHTML = '<div class="loading">Chargement des projets…</div>';
                const url = CTX + '/admin/loadtz/api/projets-fiop'
                          + '?typeFiop=' + encodeURIComponent(typeFiop)
                          + '&entite='   + encodeURIComponent(entite)
                          + '&projetIds=' + encodeURIComponent(coches.join(','));
                fetch(url, { credentials: 'same-origin' })
                    .then(r => r.json())
                    .then(data => {
                        if (!data.ok) {
                            container.innerHTML = '<div class="alert-error"><b>Erreur serveur :</b><br>' + escHtml(data.error || 'inconnue') + '</div>';
                            return;
                        }
                        if (!data.projets || data.projets.length === 0) {
                            container.innerHTML = '<div class="empty">Aucun projet correspondant.</div>';
                            return;
                        }
                        renderFiopProjets(data.projets, typeFiop);
                    })
                    .catch(err => {
                        container.innerHTML = '<div class="alert-error"><b>Erreur de chargement</b><br>' + escHtml(err.message) + '</div>';
                    });
            }

            function renderFiopProjets(projets, typeFiop) {
                const container = document.getElementById('fiopProjetsContainer');
                if (!container) return;
                const montantsInitiaux  = window.MONTANTS_INITIAUX  || {};
                const montantsRectifies = window.MONTANTS_RECTIFIES || {};
                let html = '<div class="fiop-hint">Saisissez les montants pour les <b>' + projets.length
                         + '</b> projet(s) sélectionné(s) :</div>';
                html += '<table class="fiop-table"><thead><tr>';
                html += '<th>Projet ID</th><th>Libellé</th><th>Année fiscale</th>';
                html += '<th>Montant Initial (HTG)</th><th>Montant Rectifié (HTG)</th>';
                html += '</tr></thead><tbody>';
                projets.forEach(p => {
                    const pid   = escHtml(p.projetId || '');
                    const lib   = escHtml(p.libelle || '—');
                    const annee = escHtml(p.anneeFiscale || '—');
                    const initVal = (montantsInitiaux[p.projetId] !== undefined) ? montantsInitiaux[p.projetId] : 0;
                    const rectVal = (montantsRectifies[p.projetId] !== undefined) ? montantsRectifies[p.projetId] : 0;
                    const initStr = Number(initVal).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
                    const rectStr = Number(rectVal).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
                    html += '<tr>';
                    html += '<td><span class="code-cell">' + pid + '</span></td>';
                    html += '<td>' + lib + '</td>';
                    html += '<td>' + annee + '</td>';
                    html += '<td><input type="text" class="input-montant-fiop" name="montantInitial[' + pid + ']" value="' + initStr + '" onblur="formaterMontant(this);"></td>';
                    html += '<td><input type="text" class="input-montant-fiop" name="montantRectifie[' + pid + ']" value="' + rectStr + '" onblur="formaterMontant(this);"></td>';
                    html += '</tr>';
                });
                html += '</tbody></table>';
                container.innerHTML = html;
            }

            function formaterMontant(el) {
                if (!el) return;
                let v = parseFloat(String(el.value).replace(/[\\s\\u00A0,]/g, '')) || 0;
                if (v < 0) v = 0;
                el.value = v.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
            }

            function escHtml(t) {
                if (t === null || t === undefined) return '';
                return String(t).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
            }

            function supprimerTransfert() {
                if (!LOADTZ_ID) return;
                if (!confirm('Supprimer définitivement ce transfert et son fichier ?')) return;
                const params = new URLSearchParams();
                params.append('csrfToken', CSRF_TOKEN);
                fetch(CTX + '/admin/loadtz/delete/' + encodeURIComponent(LOADTZ_ID), {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params.toString()
                })
                .then(r => {
                    if (r.status === 204) {
                        window.location.href = CTX + '/admin/loadtz/list?success=' + encodeURIComponent('Transfert supprimé');
                    } else if (r.status === 403) {
                        alert('Jeton CSRF ou session invalide. Rechargez la page.');
                    } else if (r.status === 404) {
                        alert('Transfert introuvable.');
                    } else {
                        alert('Erreur lors de la suppression.');
                    }
                })
                .catch(() => alert('Erreur réseau'));
            }
            """;
}