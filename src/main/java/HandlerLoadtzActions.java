import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;


class HandlerLoadtzActions {

    private static final Logger LOGGER = Logger.getLogger(HandlerLoadtzActions.class.getName());

    /** ✅ Nom exact de la table assignations (confirmé par MigrationManager) */
    private static final String TABLE_ASSIGNATIONS = "loadtz_assignations";
    /** ✅ Nom exact de la table fiop_montants */
    private static final String TABLE_FIOP         = "fiop_montants";
    /** ✅ Nom exact de la table loadtz */
    private static final String TABLE_LOADTZ       = "loadtz";

    private final LoadtzData      dao;
    private final AssignationData assignationDao;
    private final UserData        userDao;

    HandlerLoadtzActions(LoadtzData dao,
                         AssignationData assignationDao,
                         UserData userDao) {
        this.dao = dao;
        this.assignationDao = assignationDao;
        this.userDao = userDao;
    }

    // ============================================================
    //  /list  (UI)
    // ============================================================
    void handleList(HttpServletRequest request, HttpServletResponse response,
                    String userEmail, ThemeDefined theme)
            throws SQLException, IOException {

        String exercice                = HandlerLoadtz.trimOrNull(request.getParameter("exercice"));
        String typeBudget              = HandlerLoadtz.trimOrNull(request.getParameter("typeBudget"));
        String entite                  = HandlerLoadtz.trimOrNull(request.getParameter("entite"));
        String reference               = HandlerLoadtz.trimOrNull(request.getParameter("reference"));
        String referenceMef            = HandlerLoadtz.trimOrNull(request.getParameter("referenceMef"));
        String referenceCorrespondance = HandlerLoadtz.trimOrNull(request.getParameter("referenceCorrespondance"));
        String projetId                = HandlerLoadtz.trimOrNull(request.getParameter("projetId"));
        String mois                    = HandlerLoadtz.trimOrNull(request.getParameter("mois"));

        List<Loadtz> fichiers = dao.findWithFilters(
                null, null, projetId, entite, exercice,
                reference, typeBudget, referenceMef,
                referenceCorrespondance, mois);

        Map<String, String> filtresActuels = new LinkedHashMap<>();
        filtresActuels.put("exercice",                exercice);
        filtresActuels.put("typeBudget",              typeBudget);
        filtresActuels.put("entite",                  entite);
        filtresActuels.put("reference",               reference);
        filtresActuels.put("referenceMef",            referenceMef);
        filtresActuels.put("referenceCorrespondance", referenceCorrespondance);
        filtresActuels.put("projetId",                projetId);
        filtresActuels.put("mois",                    mois);

        String csrf = HandlerLoadtz.getOrCreateCsrfToken(request.getSession(false));
        String html = UILoadtz.generateListe(
                fichiers, userEmail, csrf, request.getContextPath(), filtresActuels, theme);

        HandlerLoadtz.sendHtml(response, html);
    }

    // ============================================================
    //  /new  (UI)
    // ============================================================
    void handleNew(HttpServletRequest request, HttpServletResponse response,
                   ThemeDefined theme)
            throws IOException {

        String csrf = HandlerLoadtz.getOrCreateCsrfToken(request.getSession(false));
        String html = UIFormulaireLoadtz.generateFormulaire(
                null, csrf, request.getContextPath(), false, theme);
        HandlerLoadtz.sendHtml(response, html);
    }

    // ============================================================
    //  /view/{id}  (UI)
    // ============================================================
    void handleView(HttpServletRequest request, HttpServletResponse response,
                    Long id, String userEmail, Acces acces, ThemeDefined theme)
            throws SQLException, IOException {

        Loadtz l = dao.findById(id);
        if (l == null) { response.sendError(404, "Transfert introuvable"); return; }

        List<AssignationLoadtz> assignations = assignationDao.findByLoadtz(id);

        boolean peutAssigner         = acces.hasCreate(HandlerLoadtz.MODULE_ASSIGN);
        boolean peutVoirAssignations = acces.hasRead(HandlerLoadtz.MODULE_ASSIGN);

        List<User> destinataires = peutAssigner
                ? userDao.findAllOrdered()
                : Collections.emptyList();

        String csrf = HandlerLoadtz.getOrCreateCsrfToken(request.getSession(false));

        String html = UILoadtz.generateDetailAvecAssignations(
                l, assignations, destinataires, userEmail, csrf,
                request.getContextPath(), peutAssigner, peutVoirAssignations, theme);

        HandlerLoadtz.sendHtml(response, html);
    }

    // ============================================================
    //  /edit/{id}  (UI)
    // ============================================================
    void handleEdit(HttpServletRequest request, HttpServletResponse response,
                    Long id, boolean canDelete, ThemeDefined theme)
            throws SQLException, IOException {

        Loadtz l = dao.findById(id);
        if (l == null) { response.sendError(404, "Transfert introuvable"); return; }

        String csrf = HandlerLoadtz.getOrCreateCsrfToken(request.getSession(false));
        String html = UIFormulaireLoadtz.generateFormulaire(
                l, csrf, request.getContextPath(), canDelete, theme);
        HandlerLoadtz.sendHtml(response, html);
    }

    // ============================================================
    //  /mes-assignations  (UI)
    // ============================================================
    void handleMesAssignations(HttpServletRequest request, HttpServletResponse response,
                               String userEmail, ThemeDefined theme)
            throws SQLException, IOException {

        String entite     = HandlerLoadtz.trimOrNull(request.getParameter("entite"));
        String dateAssign = HandlerLoadtz.trimOrNull(request.getParameter("dateAssignation"));
        String statut     = HandlerLoadtz.trimOrNull(request.getParameter("statut"));
        String priorite   = HandlerLoadtz.trimOrNull(request.getParameter("priorite"));
        String emetteur   = HandlerLoadtz.trimOrNull(request.getParameter("emetteur"));

        List<AssignationLoadtz> assignations = assignationDao.findWithFilters(
                userEmail, entite, dateAssign, statut, priorite, emetteur);

        List<String> entitesDispos = new InvestissementData().findDistinctEntites();
        List<String> emetteursDispos = assignationDao.findDistinctEmetteurs(userEmail);

        Map<String, String> filtres = new LinkedHashMap<>();
        filtres.put("entite",          entite);
        filtres.put("dateAssignation", dateAssign);
        filtres.put("statut",          statut);
        filtres.put("priorite",        priorite);
        filtres.put("emetteur",        emetteur);

        String csrf = HandlerLoadtz.getOrCreateCsrfToken(request.getSession(false));
        String html = UIAssignations.generateMesAssignations(
                assignations, userEmail, csrf, request.getContextPath(),
                filtres, entitesDispos, emetteursDispos, theme);

        HandlerLoadtz.sendHtml(response, html);
    }

    // ============================================================
    //  /download/{id}
    // ============================================================
    void handleDownload(HttpServletResponse response, Long id)
            throws SQLException, IOException {

        Loadtz l = dao.findById(id);
        if (l == null || l.getCheminFichier() == null) {
            response.sendError(404, "Fichier introuvable");
            return;
        }

        File file = new File(l.getCheminFichier());

        File canonicalUploadDir = new File(HandlerLoadtz.UPLOAD_DIR).getCanonicalFile();
        File canonicalFile      = file.getCanonicalFile();
        if (!canonicalFile.toPath().startsWith(canonicalUploadDir.toPath())) {
            LOGGER.warning(() -> "⚠️ Tentative de lecture hors répertoire : "
                    + l.getCheminFichier());
            response.sendError(403, "Accès interdit");
            return;
        }

        if (!file.exists() || !file.isFile()) {
            response.sendError(404, "Fichier physique introuvable");
            return;
        }

        String mime = l.getMimeType() != null ? l.getMimeType() : "application/octet-stream";
        response.setContentType(mime);
        response.setContentLengthLong(file.length());
        response.setHeader("Cache-Control", "no-store, private");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Disposition",
                HandlerLoadtz.buildContentDisposition(l.getNomFichier()));

        try (InputStream in = Files.newInputStream(file.toPath());
             OutputStream out = response.getOutputStream()) {
            in.transferTo(out);
        }
    }

    // ============================================================
    //  /save  (redirect uniquement)
    // ============================================================
    void handleSave(HttpServletRequest request, HttpServletResponse response,
                    String userEmail)
            throws IOException, ServletException, SQLException {

        Loadtz l = new Loadtz();
        l.setCode("TRF-" + System.currentTimeMillis());

        l.setReference(HandlerLoadtz.trimOrNull(request.getParameter("reference")));
        l.setReferenceMef(HandlerLoadtz.trimOrNull(request.getParameter("referenceMef")));
        l.setReferenceCorrespondance(HandlerLoadtz.trimOrNull(request.getParameter("referenceCorrespondance")));
        l.setEntite(HandlerLoadtz.trimOrNull(request.getParameter("entite")));
        l.setAnneeFiscale(HandlerLoadtz.trimOrNull(request.getParameter("anneeFiscale")));
        l.setTypeBudget(HandlerLoadtz.trimOrNull(request.getParameter("typeBudget")));
        l.setTypeFiop(HandlerLoadtz.trimOrNull(request.getParameter("typeFiop")));

        l.setObjet(HandlerLoadtz.trimOrNull(request.getParameter("objet")));
        l.setProjetId(HandlerLoadtz.trimOrNull(request.getParameter("projetId")));
        l.setLibelleProjet(HandlerLoadtz.trimOrNull(request.getParameter("libelleProjet")));

        l.setTypeFichier(HandlerLoadtz.trimOrNull(request.getParameter("typeFichier")));
        String sensParam = HandlerLoadtz.trimOrNull(request.getParameter("sens"));
        l.setSens(sensParam != null ? sensParam : "ENVOI");

        l.setStatut("EN_ATTENTE");
        l.setCommentaire(HandlerLoadtz.trimOrNull(request.getParameter("commentaire")));
        l.setMailUser(userEmail);
        l.setSource("LOCAL");

        if ("RECEPTION".equalsIgnoreCase(l.getSens())) {
            l.setDateReception(new Date());
        } else {
            l.setDateEnvoi(new Date());
        }

        String[] projetsInclus = request.getParameterValues("projetsPipInclus");
        int nbProjets = (projetsInclus != null) ? projetsInclus.length : 0;
        LOGGER.info(() -> "📦 [SAVE] " + nbProjets + " projet(s) coché(s) "
                + "| projetId principal=" + l.getProjetId());

        Part filePart;
        try {
            filePart = request.getPart("fichier");
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Erreur lecture fichier", e);
            HandlerLoadtz.redirectFormError(request, response, null,
                    "Impossible de lire le fichier envoyé.");
            return;
        }

        if (filePart == null || filePart.getSize() == 0) {
            HandlerLoadtz.redirectFormError(request, response, null, "Aucun fichier fourni.");
            return;
        }

        if (filePart.getSize() > HandlerLoadtz.MAX_FILE_SIZE) {
            HandlerLoadtz.redirectFormError(request, response, null,
                    "Fichier trop volumineux (max "
                    + (HandlerLoadtz.MAX_FILE_SIZE / (1024 * 1024)) + " Mo).");
            return;
        }

        String originalName = HandlerLoadtz.extractFileName(filePart);
        final String extension = HandlerLoadtz.extractExtension(originalName);

        if (extension.isEmpty() || !HandlerLoadtz.ALLOWED_EXTENSIONS.contains(extension)) {
            LOGGER.warning(() -> "Extension refusée : '" + extension
                    + "' (user=" + userEmail + ", fichier=" + originalName + ")");
            String msg = "Type de fichier non autorisé (" + extension + "). "
                    + "Extensions acceptées : " + HandlerLoadtz.getAllowedExtensionsSummary();
            HandlerLoadtz.redirectFormError(request, response, null, msg);
            return;
        }

        String storedName = UUID.randomUUID() + extension;
        Path targetPath = Paths.get(HandlerLoadtz.UPLOAD_DIR, storedName);

        Path uploadDirPath = Paths.get(HandlerLoadtz.UPLOAD_DIR).toAbsolutePath().normalize();
        if (!targetPath.toAbsolutePath().normalize().startsWith(uploadDirPath)) {
            HandlerLoadtz.redirectFormError(request, response, null, "Chemin invalide.");
            return;
        }

        try (InputStream in = filePart.getInputStream()) {
            Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Erreur copie fichier", e);
            HandlerLoadtz.redirectFormError(request, response, null,
                    "Impossible d'enregistrer le fichier sur le serveur.");
            return;
        }

        l.setNomFichier(originalName);
        l.setCheminFichier(targetPath.toString());
        l.setTailleFichier(filePart.getSize());
        l.setMimeType(filePart.getContentType());
        l.setTypeFile(targetPath.toFile());

        Long id = dao.insert(l);
        if (id != null) {
            sauvegarderMontantsFiop(request, id, l.getTypeFiop());
            Flash.success(request, "Transfert enregistré avec succès.");
            response.sendRedirect(request.getContextPath()
                    + "/admin/loadtz/view/" + id);
        } else {
            Files.deleteIfExists(targetPath);
            HandlerLoadtz.redirectFormError(request, response, null,
                    "Erreur d'enregistrement du transfert.");
        }
    }

    // ============================================================
    //  /update  (redirect uniquement)
    // ============================================================
    void handleUpdate(HttpServletRequest request, HttpServletResponse response)
            throws SQLException, IOException {

        Long id = HandlerLoadtz.parseLong(request.getParameter("id"));
        if (id == null) {
            HandlerLoadtz.redirectListError(request, response, "ID manquant.");
            return;
        }

        Loadtz l = dao.findById(id);
        if (l == null) {
            HandlerLoadtz.redirectListError(request, response, "Transfert introuvable.");
            return;
        }

        l.setReference(HandlerLoadtz.trimOrNull(request.getParameter("reference")));
        l.setReferenceMef(HandlerLoadtz.trimOrNull(request.getParameter("referenceMef")));
        l.setReferenceCorrespondance(HandlerLoadtz.trimOrNull(request.getParameter("referenceCorrespondance")));
        l.setEntite(HandlerLoadtz.trimOrNull(request.getParameter("entite")));
        l.setAnneeFiscale(HandlerLoadtz.trimOrNull(request.getParameter("anneeFiscale")));
        l.setTypeBudget(HandlerLoadtz.trimOrNull(request.getParameter("typeBudget")));
        l.setTypeFiop(HandlerLoadtz.trimOrNull(request.getParameter("typeFiop")));

        l.setObjet(HandlerLoadtz.trimOrNull(request.getParameter("objet")));
        l.setProjetId(HandlerLoadtz.trimOrNull(request.getParameter("projetId")));
        l.setLibelleProjet(HandlerLoadtz.trimOrNull(request.getParameter("libelleProjet")));

        l.setTypeFichier(HandlerLoadtz.trimOrNull(request.getParameter("typeFichier")));
        String sensParam = HandlerLoadtz.trimOrNull(request.getParameter("sens"));
        if (sensParam != null) l.setSens(sensParam);

        String statutParam = HandlerLoadtz.trimOrNull(request.getParameter("statut"));
        if (statutParam != null) l.setStatut(statutParam);

        l.setCommentaire(HandlerLoadtz.trimOrNull(request.getParameter("commentaire")));

        String[] projetsInclus = request.getParameterValues("projetsPipInclus");
        int nbProjets = (projetsInclus != null) ? projetsInclus.length : 0;
        LOGGER.info(() -> "📦 [UPDATE] " + nbProjets + " projet(s) coché(s) "
                + "| loadtz_id=" + id);

        boolean ok = dao.update(l);
        if (ok) {
            sauvegarderMontantsFiop(request, id, l.getTypeFiop());
            Flash.success(request, "Transfert mis à jour avec succès.");
            response.sendRedirect(request.getContextPath()
                    + "/admin/loadtz/view/" + id);
        } else {
            HandlerLoadtz.redirectFormError(request, response, id,
                    "Erreur lors de la mise à jour.");
        }
    }

    // ============================================================
    //  /delete/{id}  — ✅ CORRIGÉ
    // ============================================================
    void handleDelete(HttpServletResponse response, Long id)
            throws SQLException, IOException {

        // 0. Récupérer le transfert avant de le supprimer
        Loadtz l = dao.findById(id);

        // ✅ Idempotent : si déjà supprimé, on renvoie 204 (le JS retire la ligne)
        if (l == null) {
            LOGGER.info(() -> "🗑️ handleDelete : loadtz id=" + id + " déjà absent → 204");
            response.setStatus(204);
            return;
        }

        String cheminFichier = l.getCheminFichier();

        Connection conn = null;
        try {
            conn = DatabaseConnection.getInstance().getDataSource().getConnection();
            conn.setAutoCommit(false);

            // 1. ✅ BON nom de table : loadtz_assignations
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM " + TABLE_ASSIGNATIONS + " WHERE loadtz_id = ?")) {
                ps.setLong(1, id);
                int n = ps.executeUpdate();
                if (n > 0) {
                    LOGGER.info(() -> "🗑️ " + n
                            + " assignation(s) supprimée(s) pour loadtz_id=" + id);
                }
            }

            // 2. Montants FIOP (CASCADE existe déjà, mais ceinture + bretelles)
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM " + TABLE_FIOP + " WHERE loadtz_id = ?")) {
                ps.setLong(1, id);
                int n = ps.executeUpdate();
                if (n > 0) {
                    LOGGER.info(() -> "🗑️ " + n
                            + " montant(s) FIOP supprimé(s) pour loadtz_id=" + id);
                }
            }

            // 3. Le transfert lui-même
            boolean deleted;
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM " + TABLE_LOADTZ + " WHERE id = ?")) {
                ps.setLong(1, id);
                deleted = ps.executeUpdate() > 0;
            }

            if (!deleted) {
                conn.rollback();
                LOGGER.warning(() -> "⚠️ DELETE loadtz id=" + id
                        + " : aucune ligne affectée → 500");
                response.sendError(500, "Échec de la suppression du transfert.");
                return;
            }

            conn.commit();
            LOGGER.info(() -> "✅ Transfert supprimé en base : loadtz_id=" + id);

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur SQL lors de la suppression loadtz_id=" + id, e);
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ignored) { }
            }
            response.sendError(500, "Erreur lors de la suppression.");
            return;
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException ignored) { }
            }
        }

      // 4. Suppression physique sécurisée du fichier
if (cheminFichier != null && !cheminFichier.isBlank()) {
    try {
        Path uploadDir = Paths.get(HandlerLoadtz.UPLOAD_DIR)
                .toRealPath();

        Path fichier = Paths.get(cheminFichier)
                .toAbsolutePath()
                .normalize();

        if (Files.exists(fichier)) {
            Path fichierReel = fichier.toRealPath();

            if (!fichierReel.startsWith(uploadDir)) {
                LOGGER.warning("⛔ Suppression refusée : fichier hors répertoire "
                        + fichierReel);
            } else {
                Files.deleteIfExists(fichierReel);
                LOGGER.info("🗑️ Fichier supprimé : " + fichierReel);
            }
        }
    } catch (IOException e) {
        LOGGER.log(Level.WARNING,
                "Impossible de supprimer le fichier physique : "
                + cheminFichier, e);
    }
}

        // ✅ Succès : 204 No Content (le JS retire la ligne du DOM)
        response.setStatus(204);
    }


    // ============================================================
    //  FIOP : sauvegarde / suppression
    // ============================================================
    private void sauvegarderMontantsFiop(HttpServletRequest request,
                                         Long loadtzId, String typeFiop) {
        if (loadtzId == null || typeFiop == null || typeFiop.isBlank()) return;

        String[] projetsInclus = request.getParameterValues("projetsPipInclus");
        Set<String> inclusSet = new LinkedHashSet<>();
        if (projetsInclus != null) {
            for (String p : projetsInclus) {
                if (p != null && !p.isBlank()) inclusSet.add(p.trim());
            }
        }

        LOGGER.info(() -> "📦 [FIOP] Projets cochés : " + inclusSet);

        Map<String, Double> montantsInitiaux  = new LinkedHashMap<>();
        Map<String, Double> montantsRectifies = new LinkedHashMap<>();

        Enumeration<String> paramNames = request.getParameterNames();
        while (paramNames.hasMoreElements()) {
            String name = paramNames.nextElement();

            if (name.startsWith("montantInitial[")) {
                String projetId = HandlerLoadtz.extractProjetId(name, "montantInitial[");
                if (projetId != null
                        && (inclusSet.isEmpty() || inclusSet.contains(projetId))) {
                    montantsInitiaux.put(projetId,
                            HandlerLoadtz.parseDoubleValue(request.getParameter(name)));
                }
            }
            if (name.startsWith("montantRectifie[")) {
                String projetId = HandlerLoadtz.extractProjetId(name, "montantRectifie[");
                if (projetId != null
                        && (inclusSet.isEmpty() || inclusSet.contains(projetId))) {
                    montantsRectifies.put(projetId,
                            HandlerLoadtz.parseDoubleValue(request.getParameter(name)));
                }
            }
        }

        if (montantsInitiaux.isEmpty() && montantsRectifies.isEmpty()) {
            LOGGER.info("ℹ️ [FIOP] Aucun montant à sauvegarder");
            return;
        }

        if (!inclusSet.isEmpty()) {
            supprimerMontantsFiopNonInclus(loadtzId, inclusSet);
        }

        String sql = """
            INSERT INTO fiop_montants
                (loadtz_id, type_fiop, projet_id, montant_initial, montant_rectifie)
            VALUES (?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                montant_initial  = VALUES(montant_initial),
                montant_rectifie = VALUES(montant_rectifie)
            """;

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            Set<String> projetIds = new LinkedHashSet<>();
            projetIds.addAll(montantsInitiaux.keySet());
            projetIds.addAll(montantsRectifies.keySet());

            for (String projetId : projetIds) {
                double mi = montantsInitiaux.getOrDefault(projetId, 0.0);
                double mr = montantsRectifies.getOrDefault(projetId, 0.0);
                ps.setLong(1, loadtzId);
                ps.setString(2, typeFiop);
                ps.setString(3, projetId);
                ps.setDouble(4, mi);
                ps.setDouble(5, mr);
                ps.addBatch();
            }

            ps.executeBatch();
            LOGGER.info("✅ Montants FIOP sauvegardés pour loadtz_id=" + loadtzId
                    + " (" + projetIds.size() + " projets)");

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur sauvegarderMontantsFiop", e);
        }
    }

    private void supprimerMontantsFiopNonInclus(Long loadtzId, Set<String> inclusSet) {
        if (loadtzId == null || inclusSet == null || inclusSet.isEmpty()) return;

        String placeholders = String.join(",",
                Collections.nCopies(inclusSet.size(), "?"));

        String sql = "DELETE FROM " + TABLE_FIOP + " "
                   + "WHERE loadtz_id = ? "
                   + "  AND projet_id NOT IN (" + placeholders + ")";

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int idx = 1;
            ps.setLong(idx++, loadtzId);
            for (String pid : inclusSet) ps.setString(idx++, pid);

            int supprimes = ps.executeUpdate();
            if (supprimes > 0) {
                LOGGER.info("🗑️ " + supprimes + " montants FIOP supprimés "
                        + "(projets décochés) pour loadtz_id=" + loadtzId);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Erreur suppression montants FIOP non inclus", e);
        }
    }

   
}