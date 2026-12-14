import java.io.PrintWriter;
import java.util.List;
import java.util.Map;

final class UIFormulaireInvestissementScript {

    private UIFormulaireInvestissementScript() {
    }

    private static final String TEMPLATE = """
        (function(){
        "use strict";

        var ajaxUrl = %%AJAX_URL%%;
        var projetValide = %%PROJET_VALIDE%%;
        var dernierIdValide = %%ID_INITIAL%%;

        var debounceTimer = null;
        var verificationSequence = 0;

        var toutesLesActivites = %%ACTIVITES%%;
        var bailleursDisponibles = %%BAILLEURS%%;
        var coutsAnnuels = %%COUTS_ANNUELS%%;
        var ALINEA_DEFAUT = %%ALINEA%%;

        // ========================================================
        // FORMATAGE DES MONTANTS
        // ========================================================

        function formaterMontant(v) {
          if (v === "" || v == null) return "";
          var n = parseFloat(
            String(v).replace(/[,\\s\\u00a0]/g, "").trim()
          );
          if (isNaN(n)) return "";
          return n.toLocaleString("en-US", {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
          });
        }

        function nettoyerMontant(s) {
          if (s == null || s === "") return "0";
          return String(s)
            .replace(/[,\\s\\u00a0]/g, "")
            .trim() || "0";
        }

        function nombreMontant(s) {
          var n = parseFloat(nettoyerMontant(s));
          return isNaN(n) ? 0 : n;
        }

        function setVal(id, val) {
          var el = document.getElementById(id);
          if (el) el.value = val;
        }

        // ========================================================
        // COÛT ANNUEL D'UNE ACTIVITÉ (avec fallback sur plafond)
        // ========================================================

        function coutAnnuelActivite(act) {
          if (!act || !act.nom) return 0;
          var nom = String(act.nom).trim();
          if (nom === "") return 0;
          var key = nom.toLowerCase();
          if (coutsAnnuels &&
              Object.prototype.hasOwnProperty.call(coutsAnnuels, key)) {
            var v = Number(coutsAnnuels[key]);
            return isNaN(v) ? 0 : v;
          }
          // Fallback : plafond de l'activité
          var m = Number(act.montant);
          return isNaN(m) ? 0 : m;
        }

        // ========================================================
        // REMPLISSAGE AUTOMATIQUE DES CHAMPS DU PROJET
        // ========================================================

        function autoRemplirChampsProjet(projetId) {
          var id = projetId || "";
          setVal("pouvoirInput", id.substring(0, 1));
          setVal("secteurInput", id.length >= 2 ? id.substring(1, 2) : "");
          setVal("entiteInput", id.length >= 4 ? id.substring(0, 4) : "");
          setVal("chapitreInput", id.length >= 5 ? id.substring(0, 5) : "");
          setVal("sectionInput", id.length >= 7 ? id.substring(0, 7) : "");
          setVal("programmeInput", id.length >= 9 ? id.substring(0, 9) : "");
        }

        // ========================================================
        // ACTIVITÉS
        // ========================================================

        function remplirOptionsActivites(sel, prev) {
          if (!sel) return;

          var cible = (prev == null) ? "" : String(prev).trim();

          sel.innerHTML = "";

          var o0 = document.createElement("option");
          o0.value = "";
          o0.textContent = toutesLesActivites.length > 0
            ? "-- Sélectionner une activité --"
            : "-- Aucune activité liée à ce projet --";
          sel.appendChild(o0);

          var trouve = false;

          toutesLesActivites.forEach(function(act) {
            if (!act || !act.nom) return;
            var nom = String(act.nom).trim();
            if (nom === "") return;

            // Coût ANNUEL (avec fallback plafond)
            var coutAnnuel = coutAnnuelActivite(act);

            var o = document.createElement("option");
            o.value = nom;
            o.textContent = nom + " (" +
              formaterMontant(coutAnnuel) + " HTG)";
            o.setAttribute("data-cout", coutAnnuel);

            if (!trouve && cible !== "" &&
                nom.toLowerCase() === cible.toLowerCase()) {
              o.selected = true;
              trouve = true;
            }
            sel.appendChild(o);
          });

          if (trouve) {
            sel.value = cible;
          } else {
            sel.value = "";
          }
        }

        function rafraichirSelectsActivite() {
          document.querySelectorAll(
            "#bailleursContainer .activite-select"
          ).forEach(function(sel) {
            var ancienneValeur = sel.value;
            remplirOptionsActivites(sel, ancienneValeur);
            majCoutLigne(sel.closest(".bailleur-row"));
          });
          controlerSommeActivites();
          signalerDoublonsBailleurs();
        }

        function peuplerListeActivites(data) {
          toutesLesActivites =
            (data && Array.isArray(data.activites)) ? data.activites : [];
          if (data && data.coutsAnnuels &&
              typeof data.coutsAnnuels === "object") {
            coutsAnnuels = data.coutsAnnuels;
          }
          rafraichirSelectsActivite();
        }

        function reinitialiserListesStrictes(message) {
          toutesLesActivites = [];
          coutsAnnuels = {};

          document.querySelectorAll(
            "#bailleursContainer .activite-select"
          ).forEach(function(sel) {
            sel.innerHTML = "";
            var option = document.createElement("option");
            option.value = "";
            option.textContent = message;
            sel.appendChild(option);
            sel.value = "";
          });

          document.querySelectorAll(
            "#bailleursContainer .activite-cout"
          ).forEach(function(c) { c.value = ""; });

          document.querySelectorAll(
            "#bailleursContainer .activite-solde"
          ).forEach(function(s) {
            s.value = "";
            s.classList.remove("solde-negatif");
            s.classList.remove("solde-positif");
          });

          controlerSommeActivites();
        }

        // ========================================================
        // COÛT DE L'ACTIVITÉ (lecture seule par ligne)
        // ========================================================

        function majCoutLigne(row) {
          if (!row) return;
          var selA = row.querySelector(".activite-select");
          var champCout = row.querySelector(".activite-cout");
          if (!selA || !champCout) return;

          if (!selA.value) {
            champCout.value = "";
            return;
          }

          var opt = selA.options[selA.selectedIndex];
          if (!opt) { champCout.value = ""; return; }

          var brut = opt.getAttribute("data-cout");
          if (brut === null || brut === "") { champCout.value = ""; return; }

          var n = parseFloat(brut);
          champCout.value = isNaN(n) ? "" : formaterMontant(n);
        }

        // ========================================================
        // AFFICHAGE DU STATUT PROJET
        // ========================================================

        function setStatus(pi, st, lib, type, message) {
          if (pi) {
            pi.classList.remove("input-valid");
            pi.classList.remove("input-invalid");
            if (type === "ok") pi.classList.add("input-valid");
            if (type === "err") pi.classList.add("input-invalid");
          }
          if (st) {
            st.className = type === "ok" ? "status-ok"
                          : (type === "err" ? "status-err" : "status-neutral");
            st.textContent = message;
          }
          if (type === "err" && lib) lib.value = "";
        }

        // ========================================================
        // VÉRIFICATION STRICTE DU PROJET ID
        // ========================================================

        function verifierProjetIdStrict(rawId) {
          var pi = document.getElementById("projetIdInput");
          var st = document.getElementById("projetIdStatus");
          var lib = document.getElementById("libelleProjetInput");
          if (!pi) return;

          var id = (rawId || "").trim();
          var sequence = ++verificationSequence;

          autoRemplirChampsProjet(id);

          if (!/^[0-9]{11}$/.test(id)) {
            projetValide = false;
            dernierIdValide = "";

            if (id.length === 0) {
              pi.setCustomValidity("Projet ID requis.");
              setStatus(pi, st, lib, "neutral",
                "Saisir un Projet ID de 11 chiffres.");
            } else {
              pi.setCustomValidity(
                "Le Projet ID doit contenir exactement 11 chiffres.");
              setStatus(pi, st, lib, "err",
                "✖ Le Projet ID doit contenir exactement 11 chiffres.");
            }

            reinitialiserListesStrictes(
              "-- Saisir d'abord un Projet ID valide --"
            );
            return;
          }

          pi.setCustomValidity("");
          setStatus(pi, st, lib, "neutral",
            "Vérification du projet...");

          var url = ajaxUrl + encodeURIComponent(id);

          fetch(url, {
            method: "GET",
            credentials: "same-origin",
            headers: {
              "Accept": "application/json",
              "X-Requested-With": "XMLHttpRequest"
            }
          })
          .then(function(response) {
            if (response.status === 401) {
              throw new Error("SESSION_EXPIREE");
            }
            if (response.status === 403) {
              throw new Error("ACCES_REFUSE");
            }
            if (response.status === 404) {
              throw new Error("NOT_FOUND");
            }

            var ct = response.headers.get("Content-Type") || "";
            if (ct.indexOf("application/json") === -1) {
              throw new Error("NOT_JSON:" + response.status);
            }

            if (!response.ok) {
              throw new Error("HTTP_" + response.status);
            }

            return response.json();
          })
          .then(function(data) {
            if (sequence !== verificationSequence) return;
            if ((pi.value || "").trim() !== id) return;

            if (!data || data.success !== true) {
              projetValide = false;
              dernierIdValide = "";
              var msg = (data && data.error) ? data.error
                        : "Projet introuvable ou invalide.";
              pi.setCustomValidity(msg);
              setStatus(pi, st, lib, "err", "✖ " + msg);
              reinitialiserListesStrictes(
                "-- Aucune activité pour ce projet --");
              return;
            }

            if (lib) {
              lib.value = (data.nomProjet && data.nomProjet.length)
                ? data.nomProjet : "";
            }

            var activites =
              Array.isArray(data.activites) ? data.activites : [];

            var projetAvecActivites =
              data.exists === true && activites.length > 0;

            if (projetAvecActivites) {
              projetValide = true;
              dernierIdValide = id;
              pi.setCustomValidity("");
              setStatus(pi, st, lib, "ok",
                "✔ Projet valide : activités enregistrées.");

              var cp = document.getElementById("coutAnnuelInput");
              if (cp && typeof data.coutAnnuel === "number") {
                cp.value = formaterMontant(data.coutAnnuel);
              }

              peuplerListeActivites(data);

            } else {
              projetValide = false;
              dernierIdValide = "";
              pi.setCustomValidity(
                "Ce projet ne possède aucune activité enregistrée.");
              setStatus(pi, st, lib, "err",
                "✖ Projet invalide : aucune activité enregistrée.");
              reinitialiserListesStrictes(
                "-- Aucune activité pour ce projet --");
            }
          })
          .catch(function(error) {
            if (sequence !== verificationSequence) return;
            if ((pi.value || "").trim() !== id) return;

            projetValide = false;
            dernierIdValide = "";
            if (lib) lib.value = "";

            var code = (error && error.message) ? error.message : "";
            var message;

            if (code === "SESSION_EXPIREE") {
              message = "Session expirée. Reconnectez-vous.";
              pi.setCustomValidity(message);
              setStatus(pi, st, lib, "err", "✖ " + message);
              setTimeout(function() {
                var ctx = (ajaxUrl.indexOf("/ui-form-investissement") > -1)
                  ? ajaxUrl.substring(0, ajaxUrl.indexOf("/ui-form-investissement"))
                  : "";
                window.location.href = ctx + "/login?error=" +
                  encodeURIComponent("Session expirée");
              }, 800);
            } else if (code === "ACCES_REFUSE") {
              message = "Accès refusé à ce projet.";
              pi.setCustomValidity(message);
              setStatus(pi, st, lib, "err", "✖ " + message);
            } else if (code === "NOT_FOUND") {
              message = "Projet introuvable.";
              pi.setCustomValidity(message);
              setStatus(pi, st, lib, "err", "✖ " + message);
              reinitialiserListesStrictes(
                "-- Aucune activité pour ce projet --");
            } else if (code.indexOf("NOT_JSON") === 0) {
              message = "Réponse invalide du serveur. Session peut-être expirée.";
              pi.setCustomValidity(message);
              setStatus(pi, st, lib, "err", "✖ " + message);
              console.error("Réponse non JSON — URL:", url,
                "code:", code);
            } else {
              message = "Impossible de vérifier le Projet ID.";
              pi.setCustomValidity(message);
              setStatus(pi, st, lib, "err", "✖ " + message);
              console.error("Erreur AJAX Projet ID — URL:", url,
                "erreur:", error);
            }

            reinitialiserListesStrictes("-- Erreur de vérification --");
          });
        }

        // ========================================================
        // BAILLEURS
        // ========================================================

        function creerOptionBailleur(sigle, selected) {
          var o = document.createElement("option");
          o.value = sigle;
          var nom = bailleursDisponibles[sigle] || sigle;
          o.textContent = (nom === sigle) ? sigle : (sigle + " — " + nom);
          if (selected) o.selected = true;
          return o;
        }

        // ========================================================
        // CRÉATION D'UNE LIGNE (bailleur × activité)
        // ========================================================

        function creerLigneBailleur() {
          var row = document.createElement("div");
          row.className = "bailleur-row";

          var num = document.createElement("input");
          num.type = "number";
          num.className = "alinea-num";
          num.name = "alineaNum_0";
          num.min = "100"; num.max = "999";
          num.value = ALINEA_DEFAUT;
          num.required = true;
          num.step = "1";
          num.addEventListener("input", function() {
            var valeur = num.value.trim();
            var nombre = Number(valeur);

            if (valeur === "" || !Number.isInteger(nombre)
                    || nombre < 100 || nombre > 999) {
              num.setCustomValidity(
                "L'alinéa doit être un nombre entier compris entre 100 et 999."
              );
            } else {
              num.setCustomValidity("");
            }
          });
          num.setAttribute("data-label", "Alinéa");
          row.appendChild(num);

          var selAct = document.createElement("select");
          selAct.className = "activite-select";
          selAct.name = "activite_0";
          selAct.required = true;
          selAct.setAttribute("data-label", "Activité");
          remplirOptionsActivites(selAct, "");
          row.appendChild(selAct);

          var cout = document.createElement("input");
          cout.type = "text";
          cout.className = "activite-cout";
          cout.readOnly = true;
          cout.tabIndex = -1;
          cout.placeholder = "0.00";
          cout.setAttribute("data-label", "Coût annuel de l'activité");
          cout.setAttribute("aria-label", "Coût annuel de l'activité (lecture seule)");
          row.appendChild(cout);

          var selB = document.createElement("select");
          selB.className = "bailleur-select";
          selB.name = "bailleur_0";
          selB.required = true;
          selB.setAttribute("data-label", "Bailleur");
          var o0 = document.createElement("option");
          o0.value = "";
          o0.textContent = "-- Sélectionner un bailleur --";
          selB.appendChild(o0);
          Object.keys(bailleursDisponibles).forEach(function(sig) {
            selB.appendChild(creerOptionBailleur(sig, false));
          });
          row.appendChild(selB);

          var inp = document.createElement("input");
          inp.type = "text";
          inp.className = "bailleur-montant";
          inp.name = "montant_0";
          inp.placeholder = "0.00";
          inp.autocomplete = "off";
          inp.inputMode = "decimal";
          inp.setAttribute("data-label", "Montant alloué");
          inp.setAttribute("aria-label", "Montant alloué");
          row.appendChild(inp);

          var solde = document.createElement("input");
          solde.type = "text";
          solde.className = "activite-solde";
          solde.value = "0.00";
          solde.readOnly = true;
          solde.tabIndex = -1;
          solde.setAttribute("data-label", "Solde");
          solde.setAttribute("aria-label", "Solde restant de l'activité");
          row.appendChild(solde);

          var btn = document.createElement("button");
          btn.type = "button";
          btn.className = "btn btn-remove";
          btn.title = "Supprimer cette ligne";
          btn.setAttribute("aria-label", "Supprimer cette ligne");
          btn.textContent = "✖";
          row.appendChild(btn);

          return row;
        }

        // ========================================================
        // NOMMAGE DES CHAMPS
        // ========================================================

        function majNomsChampsLignes() {
          document.querySelectorAll(
            "#bailleursContainer .bailleur-row"
          ).forEach(function(row, idx) {
            var n = row.querySelector(".alinea-num");
            var a = row.querySelector(".activite-select");
            var b = row.querySelector(".bailleur-select");
            var m = row.querySelector(".bailleur-montant");
            if (n) n.name = "alineaNum_" + idx;
            if (a) a.name = "activite_" + idx;
            if (b) b.name = "bailleur_" + idx;
            if (m) m.name = "montant_" + idx;
          });
        }

        // ========================================================
        // TOTAL DES ALLOCATIONS
        // ========================================================

        function calculerTotalAllocations() {
          var total = 0;
          document.querySelectorAll(
            "#bailleursContainer .bailleur-montant"
          ).forEach(function(inp) {
            var v = nombreMontant(inp.value);
            if (v > 0) total += v;
          });
          var champ = document.getElementById("ttAllocationsInput");
          if (champ) champ.value = formaterMontant(total);
          return total;
        }

        // ========================================================
        // CONTRÔLE DES SOMMES PAR ACTIVITÉ (≤ coût annuel)
        // ========================================================

        function controlerSommeActivites() {
          var parActivite = Object.create(null);
          var couts = Object.create(null);
          var coutConnu = Object.create(null);

          var lignes = document.querySelectorAll(
            "#bailleursContainer .bailleur-row"
          );

          lignes.forEach(function(row) {
            majCoutLigne(row);

            var selA = row.querySelector(".activite-select");
            var inp = row.querySelector(".bailleur-montant");
            if (!selA || !selA.value) return;

            var opt = selA.options[selA.selectedIndex];
            if (!opt) return;

            var coutBrut = opt.getAttribute("data-cout");
            if (coutBrut !== null && coutBrut !== "") {
              var cout = parseFloat(coutBrut);
              if (!isNaN(cout)) {
                couts[selA.value] = cout;
                coutConnu[selA.value] = true;
              }
            }

            var montant = inp ? nombreMontant(inp.value) : 0;
            if (montant < 0) montant = 0;

            parActivite[selA.value] =
              (parActivite[selA.value] || 0) + montant;
          });

          var ok = true;
          Object.keys(parActivite).forEach(function(nom) {
            var somme = parActivite[nom];
            var cout = couts[nom] || 0;
            if (coutConnu[nom] && somme > cout + 0.001) {
              ok = false;
            }
          });

          lignes.forEach(function(row) {
            var selA = row.querySelector(".activite-select");
            var champSolde = row.querySelector(".activite-solde");
            if (!selA || !champSolde) return;

            var nom = selA.value;
            if (!nom || !coutConnu[nom]) {
              champSolde.value = "";
              champSolde.classList.remove("solde-negatif");
              champSolde.classList.remove("solde-positif");
              return;
            }

            var cout = couts[nom];
            var somme = parActivite[nom] || 0;
            var solde = cout - somme;

            champSolde.value = formaterMontant(solde);
            champSolde.classList.toggle("solde-negatif", solde < -0.001);
            champSolde.classList.toggle("solde-positif", solde >= -0.001);
          });

          var zone = document.getElementById("controleActivites");
          if (zone) {
            zone.innerHTML = "";
            Object.keys(parActivite).forEach(function(nom) {
              var somme = parActivite[nom];
              var ligne = document.createElement("div");

              if (!coutConnu[nom]) {
                ligne.className = "ligne-alerte";
                ligne.textContent = "⚠ " + nom +
                  " : coût annuel indisponible.";
              } else {
                var cout = couts[nom];
                var solde = cout - somme;
                if (solde < -0.001) {
                  ligne.className = "ligne-alerte";
                  ligne.textContent = "⚠ " + nom +
                    " : total alloué " + formaterMontant(somme) +
                    " > coût annuel " + formaterMontant(cout) +
                    " HTG.";
                } else {
                  ligne.className = "ligne-ok";
                  ligne.textContent = "✔ " + nom +
                    " : alloué " + formaterMontant(somme) +
                    " | coût annuel " + formaterMontant(cout) +
                    " | solde " + formaterMontant(solde) + " HTG.";
                }
              }
              zone.appendChild(ligne);
            });
          }

          return ok;
        }

        // ========================================================
        // DÉTECTION DES DOUBLONS
        // ========================================================

        function signalerDoublonsBailleurs() {
          var vus = Object.create(null);
          var premiereErreur = null;

          document.querySelectorAll(
            "#bailleursContainer .bailleur-row"
          ).forEach(function(row) {
            var n = row.querySelector(".alinea-num");
            var a = row.querySelector(".activite-select");
            var b = row.querySelector(".bailleur-select");
            if (!n || !a || !b) return;

            if (!a.value || !b.value) {
              b.setCustomValidity("");
              return;
            }

            var cle = n.value + "|" + a.value + "|" + b.value;
            if (vus[cle]) {
              b.setCustomValidity(
                "Cette combinaison alinéa/activité/bailleur existe déjà."
              );
              if (!premiereErreur) premiereErreur = b;
            } else {
              b.setCustomValidity("");
              vus[cle] = true;
            }
          });

          return premiereErreur;
        }

        // ========================================================
        // INITIALISATION
        // ========================================================

        document.addEventListener("DOMContentLoaded", function() {

          var container = document.getElementById("bailleursContainer");
          var btnAdd = document.getElementById("btnAjouterBailleur");

          function recalculer() {
            controlerSommeActivites();
            calculerTotalAllocations();
          }

          function attacherListenersRow(row) {
            if (!row) return;
            majCoutLigne(row);

            var num = row.querySelector(".alinea-num");
            var selA = row.querySelector(".activite-select");
            var selB = row.querySelector(".bailleur-select");
            var inp = row.querySelector(".bailleur-montant");
            var rm = row.querySelector(".btn-remove");

            if (num) num.addEventListener("input", signalerDoublonsBailleurs);

            if (selA) {
              selA.addEventListener("change", function() {
                majCoutLigne(row);
                recalculer();
                signalerDoublonsBailleurs();
              });
            }

            if (selB) {
              selB.addEventListener("change", signalerDoublonsBailleurs);
            }

            if (inp) {
              inp.addEventListener("input", recalculer);
              inp.addEventListener("blur", function(e) {
                var v = nombreMontant(e.target.value);
                e.target.value = v > 0 ? formaterMontant(v) : "";
                recalculer();
              });
            }

            if (rm) {
              rm.addEventListener("click", function() {
                var total = document.querySelectorAll(
                  "#bailleursContainer .bailleur-row"
                ).length;

                if (total <= 1) {
                  if (num) num.value = ALINEA_DEFAUT;
                  if (selA) selA.value = "";
                  if (selB) selB.value = "";
                  if (inp) inp.value = "";
                  majCoutLigne(row);
                } else {
                  row.remove();
                }

                majNomsChampsLignes();
                recalculer();
                signalerDoublonsBailleurs();
              });
            }
          }

          if (container) {
            container.querySelectorAll(".bailleur-row").forEach(function(row) {
              var inp = row.querySelector(".bailleur-montant");
              if (inp) {
                var v = nombreMontant(inp.value);
                inp.value = v > 0 ? formaterMontant(v) : "";
              }
              majCoutLigne(row);
              attacherListenersRow(row);
            });

            majNomsChampsLignes();
            recalculer();
            signalerDoublonsBailleurs();
          }

          if (btnAdd && container) {
            btnAdd.addEventListener("click", function() {
              var row = creerLigneBailleur();
              container.appendChild(row);
              attacherListenersRow(row);
              majNomsChampsLignes();
              recalculer();
              row.scrollIntoView({ behavior: "smooth", block: "nearest" });
              var s = row.querySelector(".alinea-num");
              if (s) s.focus({ preventScroll: true });
            });
          }

          // ======================================================
          // ÉCOUTE DU PROJET ID
          // ======================================================

          var pi = document.getElementById("projetIdInput");
          if (pi) {
            if (pi.value) {
              autoRemplirChampsProjet(pi.value);
              verifierProjetIdStrict(pi.value);
            }

            pi.addEventListener("input", function(e) {
              projetValide = false;
              dernierIdValide = "";
              verificationSequence++;
              pi.classList.remove("input-valid");
              pi.classList.remove("input-invalid");
              pi.setCustomValidity("");
              autoRemplirChampsProjet(e.target.value);

              clearTimeout(debounceTimer);
              debounceTimer = setTimeout(function() {
                verifierProjetIdStrict(e.target.value);
              }, 500);
            });

            pi.addEventListener("blur", function(e) {
              clearTimeout(debounceTimer);
              verifierProjetIdStrict(e.target.value);
            });
          }

          // ======================================================
          // VALIDATION AVANT SOUMISSION
          // ======================================================

          var f = document.getElementById("projetForm");
          var btn = document.getElementById("submitBtn");
          if (!f || !btn || !pi) return;

          var spinner = btn.querySelector(".btn-spinner");
          var btnText = btn.querySelector(".btn-text");

          f.addEventListener("submit", function(e) {
            var currentId = (pi.value || "").trim();

            if (
              !/^[0-9]{11}$/.test(currentId) ||
              !projetValide ||
              currentId !== dernierIdValide
            ) {
              e.preventDefault();
              verifierProjetIdStrict(currentId);
              pi.focus();
              return;
            }

            majNomsChampsLignes();

            var dup = signalerDoublonsBailleurs();
            if (dup) {
              e.preventDefault();
              f.reportValidity();
              dup.focus();
              return;
            }

            if (!controlerSommeActivites()) {
              e.preventDefault();
              alert("Au moins une activité dépasse son coût annuel de référence.");
              return;
            }

            if (calculerTotalAllocations() <= 0) {
              e.preventDefault();
              alert("Veuillez renseigner au moins un montant supérieur à zéro.");
              return;
            }

            if (!f.checkValidity()) {
              e.preventDefault();
              f.reportValidity();
              return;
            }

            btn.disabled = true;
            if (spinner) spinner.style.display = "inline-block";
            if (btnText) btnText.textContent = "Traitement...";
          });
        });

        })();
        """;

    // ============================================================
    // INJECTION DU SCRIPT DANS LA PAGE
    // ============================================================
    static void ecrire(
            PrintWriter out,
            String ctx,
            boolean projetExisteInitial,
            String projetIdInitial,
            Map<String, String> bailleursDisponibles,
            List<ActiviteMontant> activites,
            Map<String, Long> coutsAnnuelsParActivite) {

        if (out == null) {
            throw new IllegalArgumentException(
                "Le PrintWriter ne peut pas être null."
            );
        }

        String contextPath = ctx == null ? "" : ctx;

        String script = TEMPLATE
            .replace("%%AJAX_URL%%",
                toJsString(contextPath
                    + "/ui-form-investissement"
                    + "?ajax=projet&projetId="))
            .replace("%%PROJET_VALIDE%%",
                String.valueOf(projetExisteInitial))
            .replace("%%ID_INITIAL%%",
                toJsString(projetExisteInitial ? projetIdInitial : ""))
            .replace("%%ACTIVITES%%",
                activitesToJs(activites))
            .replace("%%BAILLEURS%%",
                mapToJsObject(bailleursDisponibles))
            .replace("%%COUTS_ANNUELS%%",
                coutsAnnuelsToJs(coutsAnnuelsParActivite))
            .replace("%%ALINEA%%",
                String.valueOf(UIFormulaireInvestissementVue.ALINEA_DEFAUT));

        out.println("<script>");
        out.println(script);
        out.println("</script>");
    }

    // ============================================================
    // CONVERSION DES ACTIVITÉS EN JAVASCRIPT
    // ============================================================
    private static String activitesToJs(List<ActiviteMontant> activites) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        if (activites != null) {
            for (ActiviteMontant a : activites) {
                if (a == null) continue;
                String nom = UIFormulaireInvestissementVue
                        .safe(a.getNom()).trim();
                if (nom.isEmpty()) continue;
                if (!first) sb.append(',');
                sb.append("{\"nom\":")
                  .append(toJsString(nom))
                  .append(",\"montant\":")
                  .append(a.getMontant())
                  .append('}');
                first = false;
            }
        }
        return sb.append(']').toString();
    }

    // ============================================================
    // CONVERSION DES COÛTS ANNUELS EN JAVASCRIPT
    // ============================================================
    private static String coutsAnnuelsToJs(Map<String, Long> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        if (map != null) {
            for (Map.Entry<String, Long> e : map.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                if (!first) sb.append(',');
                sb.append(toJsString(e.getKey()))
                  .append(':')
                  .append(e.getValue());
                first = false;
            }
        }
        return sb.append('}').toString();
    }

    static String toJsString(String s) {
        if (s == null) return "\"\"";
        return "\"" + escJson(s) + "\"";
    }

    static String mapToJsObject(Map<String, String> map) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        if (map != null) {
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (e.getKey() == null) continue;
                if (!first) sb.append(',');
                sb.append(toJsString(e.getKey()))
                  .append(':')
                  .append(toJsString(e.getValue()));
                first = false;
            }
        }
        return sb.append('}').toString();
    }

    static String escJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '/'  -> sb.append("\\/");
                case '<'  -> sb.append("\\u003c");
                case '>'  -> sb.append("\\u003e");
                case '&'  -> sb.append("\\u0026");
                case '\u2028' -> sb.append("\\u2028");
                case '\u2029' -> sb.append("\\u2029");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}