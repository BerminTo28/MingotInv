import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;

public class HandlerRapport extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerRapport.class.getName());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        String path = req.getPathInfo();
        if ("/export".equals(path)) {
            exporter(req, resp);
            return;
        }
        if (path == null || "/".equals(path)) {
            resp.setContentType("application/json;charset=UTF-8");
            resp.getWriter().write("{\"titre\":\"Mon rapport\",\"paragraphes\":[]}");
            return;
        }
        resp.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        methodeNonAutorisee(resp);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        methodeNonAutorisee(resp);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        methodeNonAutorisee(resp);
    }

    private void methodeNonAutorisee(HttpServletResponse resp) throws IOException {
        resp.setHeader("Allow", "GET");
        resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
    }

    private void exporter(HttpServletRequest req, HttpServletResponse resp)
            throws IOException {
        HttpSession session = req.getSession(false);
        User utilisateur = session == null
                ? null : (User) session.getAttribute("currentUser");
        if (utilisateur == null || utilisateur.getEmail() == null
                || utilisateur.getEmail().isBlank()) {
            resp.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        String exercice = req.getParameter("exercice");
        String rapportIdParam = req.getParameter("rapportId");
        if ((rapportIdParam == null || rapportIdParam.isBlank())
                && (exercice == null || exercice.isBlank())) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST,
                    "Identifiant du rapport ou exercice fiscal manquant.");
            return;
        }

        try (Connection connection = DatabaseConnection.getInstance().getConnection();
             AccesData accesData = new AccesData(connection)) {
            Acces acces = accesData.read(utilisateur.getEmail().trim());
            if (acces == null || !acces.isAccesConnexion() || acces.getModules() == null
                    || !AccesPermissions.has(
                            acces.getModules().getModuleRapportDasipAccess(), "read")) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            RapportDasipData dao = new RapportDasipData(connection);
            dao.initialiserTablesSiAbsentes();
            RapportDasip rapport;
            if (rapportIdParam != null && !rapportIdParam.isBlank()) {
                long rapportId;
                try {
                    rapportId = Long.parseLong(rapportIdParam.trim());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("L'identifiant du rapport est invalide.", e);
                }
                if (rapportId <= 0) {
                    throw new IllegalArgumentException("L'identifiant du rapport est invalide.");
                }
                rapport = dao.chargerParId(rapportId);
                if (rapport == null) {
                    resp.sendError(HttpServletResponse.SC_NOT_FOUND,
                            "Le rapport sélectionné est introuvable.");
                    return;
                }
                if (exercice != null && !exercice.isBlank()
                        && !exercice.trim().equals(rapport.getExercice())) {
                    throw new IllegalArgumentException(
                            "L'exercice ne correspond pas au rapport sélectionné.");
                }
            } else {
                rapport = dao.chargerOuInitialiser(exercice.trim());
            }
            byte[] contenu = creerDocumentWord(rapport);

            String nomFichier = "Rapport_DASIP_"
                    + rapport.getExercice().replaceAll("[^A-Za-z0-9_-]", "_")
                    + (rapport.getId() == null ? "" : "_" + rapport.getId()) + ".docx";
            resp.setContentType(
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            resp.setHeader("Content-Disposition",
                    "attachment; filename=\"" + nomFichier + "\"");
            resp.setContentLength(contenu.length);
            resp.getOutputStream().write(contenu);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de l'export du rapport DASIP.", e);
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de charger le rapport.");
        } catch (IllegalArgumentException e) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        }
    }

    private byte[] creerDocumentWord(RapportDasip rapport) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
                ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            ajouterTitre(document, rapport.getDirection());
            ajouterTitre(document, "Exercice fiscal " + rapport.getExercice());

            for (SectionRapport section : rapport.getSections()) {
                ajouterTitre(document, section.getTitre());
                for (ParagrapheEditable paragraphe : section.getParagraphes()) {
                    if (paragraphe.getSousTitre() != null
                            && !paragraphe.getSousTitre().isBlank()) {
                        ajouterTitre(document, paragraphe.getSousTitre());
                    }
                    String texte = paragraphe.getPhrases().stream()
                            .map(PhraseEditable::rendreTexte)
                            .collect(java.util.stream.Collectors.joining(" "));
                    if (!texte.isBlank()) {
                        XWPFParagraph corps = document.createParagraph();
                        corps.setAlignment(ParagraphAlignment.BOTH);
                        corps.createRun().setText(texte);
                    }
                }
            }
            document.write(sortie);
            return sortie.toByteArray();
        }
    }

    private void ajouterTitre(XWPFDocument document, String texte) {
        XWPFParagraph titre = document.createParagraph();
        titre.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun run = titre.createRun();
        run.setBold(true);
        run.setText(texte == null ? "" : texte);
    }
}
