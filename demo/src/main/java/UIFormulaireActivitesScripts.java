
final class UIFormulaireActivitesScripts {

    private UIFormulaireActivitesScripts() {
    }

    static String js() {
        return """
            (() => {
                'use strict';

                const root = document.querySelector('.activity-form-page');

                if (!root) {
                    console.error('[UIFormulaireActivites] Racine introuvable.');
                    return;
                }

                const API = root.dataset.api || '';
                const MODE = root.dataset.mode || 'ajouter';
                const PROJET = root.dataset.projetId || '';
                const REQ_ID = root.dataset.requestId || '-';

                // URL de retour configurable depuis le HTML.
                const URL_RETOUR =
                    root.dataset.returnUrl || '/dashboard/ui-activites';

                const MODIFICATION = MODE === 'modifier';

                const log = {
                    info: (...a) => console.info(
                        '[' + REQ_ID + '] [UIFormulaireActivites]', ...a
                    ),
                    warn: (...a) => console.warn(
                        '[' + REQ_ID + '] [UIFormulaireActivites]', ...a
                    ),
                    error: (...a) => console.error(
                        '[' + REQ_ID + '] [UIFormulaireActivites]', ...a
                    )
                };

                const elements = {
                    formulaire: document.getElementById('form-activite'),
                    projet: document.getElementById('projet-id'),
                    id: document.getElementById('activite-id'),
                    nom: document.getElementById('activite-nom'),
                    csrf: document.getElementById('csrf-token'),
                    erreur: document.getElementById('form-error'),

                    liste: document.getElementById('liste-activites'),
                    ajouter: document.getElementById('btn-ajouter-activite'),
                    nombre: document.getElementById('nombre-activites'),

                    enregistrer: document.getElementById('btn-enregistrer'),
                    annuler: document.getElementById('btn-annuler'),

                    compteur: document.getElementById('compteur-caracteres'),
                    overlay: document.getElementById('loading-overlay'),
                    toasts: document.getElementById('toast-container')
                };

                const requis = [
                    'formulaire',
                    'projet',
                    'id',
                    'csrf',
                    'enregistrer',
                    'annuler',
                    'overlay',
                    'toasts',
                    'erreur'
                ];

                if (MODIFICATION) {
                    requis.push('nom', 'compteur');
                } else {
                    requis.push('liste', 'ajouter', 'nombre');
                }

                for (const nom of requis) {
                    if (!elements[nom]) {
                        console.error(
                            '[UIFormulaireActivites] Élément manquant :',
                            nom
                        );
                        return;
                    }
                }

                if (!API) {
                    console.error(
                        '[UIFormulaireActivites] URL API non configurée.'
                    );
                    return;
                }

                log.info('Initialisation.', {
                    mode: MODE,
                    projet: PROJET,
                    api: API,
                    retour: URL_RETOUR
                });

                let numeroActivite = 1;
                let soumissionEnCours = false;
                let fermetureEnCours = false;

                // ==================================================
                // MESSAGES
                // ==================================================

                function afficherToast(
                    message,
                    type = 'success',
                    duree = 5000
                ) {
                    const toast = document.createElement('div');

                    toast.className = 'toast ' + type;
                    toast.textContent = String(message || '');

                    elements.toasts.appendChild(toast);

                    log.info('Toast[' + type + ']', message);

                    window.setTimeout(() => toast.remove(), duree);
                }

                function afficherErreurInline(message) {
                    elements.erreur.textContent = String(message || '');
                    elements.erreur.hidden = !message;
                    elements.erreur.classList.toggle(
                        'visible',
                        !!message
                    );
                }

                function masquerErreurInline() {
                    elements.erreur.textContent = '';
                    elements.erreur.hidden = true;
                    elements.erreur.classList.remove('visible');
                }

                function afficherChargement(actif) {
                    elements.overlay.classList.toggle('visible', !!actif);

                    elements.enregistrer.disabled = !!actif;
                    elements.annuler.disabled = !!actif;

                    if (elements.ajouter) {
                        elements.ajouter.disabled = !!actif;
                    }

                    if (elements.projet) {
                        elements.projet.disabled = !!actif;
                    }
                }

                // ==================================================
                // FERMETURE ET RETOUR À L'INTERFACE
                // ==================================================

                function fermerFormulaire(projetId = '') {

                    if (fermetureEnCours) {
                        return;
                    }

                    fermetureEnCours = true;

                    const idProjet = projetId || PROJET;

                    log.info('Préparation du retour.', {
                        projetId: idProjet,
                        opener: !!window.opener,
                        iframe: window.parent !== window,
                        historique: window.history.length
                    });

                    const message = {
                        type: 'ACTIVITE_MODIFIEE',
                        projetId: idProjet
                    };

                    // 1. Formulaire ouvert dans une fenêtre secondaire.
                    if (window.opener && !window.opener.closed) {

                        try {
                            window.opener.postMessage(
                                message,
                                window.location.origin
                            );

                            log.info(
                                'Notification envoyée à la fenêtre principale.'
                            );

                        } catch (e) {
                            log.warn(
                                'Notification parent impossible.',
                                e
                            );
                        }

                        window.close();

                        window.setTimeout(() => {

                            if (!window.closed) {
                                fermetureEnCours = false;

                                log.warn(
                                    'Le navigateur a empêché la fermeture.'
                                );

                                afficherToast(
                                    'Enregistrement réussi. Vous pouvez fermer cette fenêtre.',
                                    'success',
                                    7000
                                );
                            }

                        }, 400);

                        return;
                    }

                    // 2. Formulaire intégré dans un iframe.
                    if (window.parent !== window) {

                        try {
                            window.parent.postMessage(
                                message,
                                window.location.origin
                            );

                            log.info(
                                'Notification envoyée à l’interface principale.'
                            );

                        } catch (e) {
                            log.error(
                                'Impossible de notifier le parent.',
                                e
                            );
                        }

                        // Le parent décide de fermer ou de remplacer l'iframe.
                        return;
                    }

                    // 3. Formulaire ouvert directement dans le même onglet.
                    // On privilégie une URL explicite pour éviter un historique
                    // vide ou un retour vers une page incorrecte.
                    if (URL_RETOUR) {

                        log.info(
                            'Redirection vers l’interface :',
                            URL_RETOUR
                        );

                        window.location.replace(URL_RETOUR);
                        return;
                    }

                    // 4. Solution de secours.
                    if (window.history.length > 1) {
                        window.history.back();
                        return;
                    }

                    log.warn('Aucune destination de retour disponible.');
                    fermetureEnCours = false;
                }

                // ==================================================
                // COMPTEURS
                // ==================================================

                function mettreAJourCompteurModification() {

                    if (!elements.nom || !elements.compteur) {
                        return;
                    }

                    elements.compteur.textContent =
                        elements.nom.value.length + ' / 250';
                }

                function mettreAJourCompteurActivite(textarea) {

                    const item = textarea.closest('.activity-item');

                    if (!item) {
                        return;
                    }

                    const compteur =
                        item.querySelector('.compteur-caracteres');

                    if (compteur) {
                        compteur.textContent =
                            textarea.value.length + ' / 250';
                    }
                }

                function mettreAJourNumerotation() {

                    const activites = Array.from(
                        elements.liste.querySelectorAll('.activity-item')
                    );

                    activites.forEach((item, index) => {

                        item.dataset.index = index;

                        const numero =
                            item.querySelector('.activity-number');

                        if (numero) {
                            numero.textContent =
                                'Activité ' + (index + 1);
                        }

                        const suppression =
                            item.querySelector('.btn-supprimer-activite');

                        if (suppression) {
                            suppression.disabled =
                                activites.length === 1;
                        }
                    });

                    elements.nombre.textContent = activites.length;
                }

                // ==================================================
                // CRÉATION D'UNE ACTIVITÉ
                // ==================================================

                function creerActivite() {

                    const item = document.createElement('div');
                    item.className = 'activity-item';
                    item.dataset.index = numeroActivite++;

                    const entete = document.createElement('div');
                    entete.className = 'activity-item-header';

                    const numero = document.createElement('span');
                    numero.className = 'activity-number';
                    numero.textContent = 'Nouvelle activité';

                    const supprimer = document.createElement('button');
                    supprimer.type = 'button';
                    supprimer.className =
                        'btn btn-secondary btn-supprimer-activite';

                    supprimer.textContent = 'Supprimer';

                    supprimer.setAttribute(
                        'aria-label',
                        'Supprimer cette activité'
                    );

                    entete.appendChild(numero);
                    entete.appendChild(supprimer);

                    const champ = document.createElement('div');
                    champ.className = 'form-field';

                    const label = document.createElement('label');
                    label.textContent =
                        "DESCRIPTION DE L'ACTIVITÉ ";

                    const obligatoire = document.createElement('span');
                    obligatoire.className = 'required';
                    obligatoire.textContent = '*';

                    label.appendChild(obligatoire);

                    const textarea = document.createElement('textarea');
                    textarea.className = 'activite-nom';
                    textarea.maxLength = 250;
                    textarea.rows = 4;
                    textarea.placeholder =
                        "Décrivez précisément l'activité à réaliser...";
                    textarea.required = true;

                    const compteurContainer =
                        document.createElement('div');

                    compteurContainer.className = 'field-counter';

                    const compteur = document.createElement('span');
                    compteur.className = 'compteur-caracteres';
                    compteur.textContent = '0 / 250';

                    compteurContainer.appendChild(compteur);

                    champ.appendChild(label);
                    champ.appendChild(textarea);
                    champ.appendChild(compteurContainer);

                    item.appendChild(entete);
                    item.appendChild(champ);

                    return item;
                }

                function ajouterActivite() {

                    const item = creerActivite();

                    elements.liste.appendChild(item);

                    mettreAJourNumerotation();

                    item.querySelector('.activite-nom').focus();
                }

                function supprimerActivite(bouton) {

                    const item = bouton.closest('.activity-item');

                    if (!item) {
                        return;
                    }

                    const activites =
                        elements.liste.querySelectorAll('.activity-item');

                    if (activites.length <= 1) {
                        afficherToast(
                            'Le projet doit comporter au moins une activité.',
                            'warning'
                        );
                        return;
                    }

                    item.remove();

                    mettreAJourNumerotation();
                }

                // ==================================================
                // VALIDATION IDENTIFIANT PROJET
                // ==================================================

             function validerProjetIdClient(valeur) {

    // Vérification exacte : 11 caractères numériques.
    if (valeur.length !== 11
            || !Array.from(valeur).every(
                    caractere => caractere >= '0' && caractere <= '9'
            )) {

        return "L'identifiant du projet doit contenir exactement 11 chiffres.";
    }

    const premier = Number(valeur[0]);
    const second = Number(valeur[1]);
    const cinquieme = Number(valeur[4]);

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

           function validerProjetId() {

    const projetId = String(elements.projet.value || '').trim();

    log.info('Vérification identifiant projet :', {
        valeur: projetId,
        longueur: projetId.length
    });

    if (!projetId) {
        elements.projet.focus();
        throw new Error("Veuillez sélectionner un projet.");
    }
    const erreur = validerProjetIdClient(projetId);
    if (erreur) {
        elements.projet.focus();
        throw new Error(erreur);}
    return projetId;
}

                function collecterActivites() {

                    const champs = Array.from(
                        elements.liste.querySelectorAll('.activite-nom')
                    );

                    if (champs.length === 0) {
                        throw new Error('Ajoutez au moins une activité.');
                    }

                    const activites = [];

                    for (let index = 0; index < champs.length; index++) {

                        const nom = champs[index].value.trim();

                        if (!nom) {
                            champs[index].focus();

                            throw new Error(
                                "Veuillez renseigner la description de l'activité "
                                + (index + 1) + '.'
                            );
                        }

                        if (nom.length > 250) {
                            champs[index].focus();

                            throw new Error(
                                "La description de l'activité "
                                + (index + 1)
                                + ' dépasse 250 caractères.'
                            );
                        }

                        activites.push({
                            nom: nom
                        });
                    }

                    return activites;
                }

                // ==================================================
                // REQUÊTE HTTP
                // ==================================================

                async function envoyerRequete(methode, donnees) {

                    log.info('Envoi ' + methode, donnees);

                    const response = await fetch(API, {
                        method: methode,
                        credentials: 'same-origin',
                        cache: 'no-store',

                        headers: {
                            'Accept': 'application/json',
                            'Content-Type': 'application/json',
                            'X-CSRF-Token': elements.csrf.value,
                            'X-Requested-With': 'XMLHttpRequest'
                        },

                        body: JSON.stringify(donnees)
                    });

                    let resultat;

                    try {
                        resultat = await response.json();

                    } catch (e) {

                        log.error('Réponse JSON invalide.', e);

                        throw new Error(
                            'Réponse invalide du serveur (HTTP '
                            + response.status + ').'
                        );
                    }

                    if (!response.ok || !resultat.succes) {

                        const messageServeur =
                            resultat && resultat.message
                                ? resultat.message
                                : null;

                        log.warn(
                            'Échec HTTP ' + response.status,
                            resultat
                        );

                        let message;

                        switch (response.status) {

                            case 400:
                                message = messageServeur
                                    || 'Requête invalide. Vérifiez les informations saisies.';
                                break;

                            case 401:
                                message = 'Session expirée. Reconnectez-vous.';
                                break;

                            case 403:
                                message = messageServeur
                                    || 'Jeton de sécurité invalide. Rechargez la page.';
                                break;

                            case 404:
                                message = messageServeur
                                    || 'Projet ou activité introuvable.';
                                break;

                            case 409:
                                message = messageServeur
                                    || 'Conflit : cet enregistrement existe déjà.';
                                break;

                            case 500:
                                message = messageServeur
                                    || 'Erreur serveur. Réessayez plus tard.';
                                break;

                            default:
                                message = messageServeur
                                    || 'Erreur inattendue (HTTP '
                                    + response.status + ').';
                        }

                        const erreur = new Error(message);
                        erreur.statut = response.status;

                        throw erreur;
                    }

                    log.info('Réponse OK.', resultat);

                    return resultat;
                }

                // ==================================================
                // ENREGISTREMENT : AJOUT
                // ==================================================

                async function enregistrerAjout() {

                    const projetId = validerProjetId();
                    const activites = collecterActivites();

                    const donnees = {
                        projetId: projetId,
                        activites: activites
                    };

                    log.info('Enregistrement groupé.', {
                        projetId: projetId,
                        nombreActivites: activites.length
                    });

                    const resultat =
                        await envoyerRequete('POST', donnees);

                    return {
                        resultat: resultat,
                        projetId: projetId,
                        nombre: activites.length
                    };
                }

                // ==================================================
                // ENREGISTREMENT : MODIFICATION
                // ==================================================

                async function enregistrerModification() {

                    const projetId = validerProjetId();

                    const id = elements.id.value.trim();
                    const nom = elements.nom.value.trim();

                    if (!id
                            || !Number.isSafeInteger(Number(id))
                            || Number(id) <= 0) {

                        throw new Error(
                            "Identifiant de l'activité invalide."
                        );
                    }

                    if (!nom) {
                        elements.nom.focus();

                        throw new Error(
                            "Veuillez saisir la description de l'activité."
                        );
                    }

                    if (nom.length > 250) {
                        elements.nom.focus();

                        throw new Error(
                            'La description ne doit pas dépasser 250 caractères.'
                        );
                    }

                    // HandlerActivites.doPut() attend id, nom et montant
                    // facultatif. Il ne traite pas projetId dans son DTO.
                    const donnees = {
                        id: Number(id),
                        nom: nom
                    };

                    log.info('Modification.', donnees);

                    const resultat =
                        await envoyerRequete('PUT', donnees);

                    return {
                        resultat: resultat,
                        projetId: resultat.projetId || projetId,
                        nombre: 1
                    };
                }

                // ==================================================
                // SOUMISSION DU FORMULAIRE
                // ==================================================

                async function enregistrer(event) {

                    event.preventDefault();

                    if (soumissionEnCours) {
                        return;
                    }

                    soumissionEnCours = true;

                    masquerErreurInline();
                    afficherChargement(true);

                    try {

                        const retour = MODIFICATION
                            ? await enregistrerModification()
                            : await enregistrerAjout();

                        const message =
                            retour.resultat.message
                            || (
                                MODIFICATION
                                    ? 'Activité modifiée avec succès.'
                                    : retour.nombre
                                        + ' activité(s) enregistrée(s) avec succès.'
                            );

                        afficherToast(message, 'success', 2500);

                        log.info(
                            'Enregistrement confirmé. Retour dans 1 seconde.'
                        );

                        window.setTimeout(() => {
                            fermerFormulaire(retour.projetId);
                        }, 1000);

                    } catch (erreur) {

                        log.error(
                            'Erreur enregistrement.',
                            erreur
                        );

                        afficherErreurInline(
                            erreur.message || 'Une erreur est survenue.'
                        );

                        afficherToast(
                            erreur.message || 'Une erreur est survenue.',
                            'error',
                            7000
                        );

                        afficherChargement(false);

                        soumissionEnCours = false;
                    }
                }

                // ==================================================
                // ÉVÉNEMENTS
                // ==================================================

                elements.formulaire.addEventListener(
                    'submit',
                    enregistrer
                );

                elements.annuler.addEventListener('click', () => {
                    fermerFormulaire();
                });

                if (MODIFICATION) {

                    elements.nom.addEventListener(
                        'input',
                        mettreAJourCompteurModification
                    );

                    elements.nom.addEventListener(
                        'keydown',
                        event => {

                            if (event.ctrlKey && event.key === 'Enter') {
                                event.preventDefault();
                                elements.formulaire.requestSubmit();
                            }
                        }
                    );

                    mettreAJourCompteurModification();

                    elements.nom.focus();

                } else {

                    elements.ajouter.addEventListener(
                        'click',
                        ajouterActivite
                    );

                    elements.liste.addEventListener(
                        'click',
                        event => {

                            const bouton = event.target.closest(
                                '.btn-supprimer-activite'
                            );

                            if (bouton) {
                                supprimerActivite(bouton);
                            }
                        }
                    );

                    elements.liste.addEventListener(
                        'input',
                        event => {

                            if (event.target.classList.contains(
                                    'activite-nom'
                            )) {
                                mettreAJourCompteurActivite(event.target);
                            }
                        }
                    );

                    elements.liste.addEventListener(
                        'keydown',
                        event => {

                            if (event.ctrlKey && event.key === 'Enter') {
                                event.preventDefault();
                                elements.formulaire.requestSubmit();
                            }
                        }
                    );

                    mettreAJourNumerotation();

                    const premiere =
                        elements.liste.querySelector('.activite-nom');

                    if (premiere) {
                        premiere.focus();
                    }
                }

                log.info('Interface prête.');

            })();
            """;
    }
}
