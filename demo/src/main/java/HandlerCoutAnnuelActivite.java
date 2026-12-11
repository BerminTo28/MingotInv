import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/api/cout-annuel-activite")
public class HandlerCoutAnnuelActivite extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(HandlerCoutAnnuelActivite.class.getName());

    private static final String MODULE     = "coutannuelactivite";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private final CoutAnnuelActiviteData data = new CoutAnnuelActiviteData();

    // ============================================================
    // GET  → liste ou recherche
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        preparerReponse(response);

        try {
            Acces acces = exigerAcces(request, response);
            if (acces == null) return;

            if (!acces.hasRead(MODULE)) {
                erreur(response, 403, "Droit de lecture requis.");
                return;
            }

            String projetId = trimOrNull(request.getParameter("projetId"));
            String exercice = trimOrNull(request.getParameter("exercice"));
            String activite = trimOrNull(request.getParameter("activite"));
            String idParam  = trimOrNull(request.getParameter("id"));

            // --- GET par id ---
            if (idParam != null) {
                long id = parseId(idParam);
                if (id <= 0) {
                    erreur(response, 400, "Identifiant invalide.");
                    return;
                }
                CoutActiviteAnnuel c = data.rechercherParId(id);
                if (c == null) {
                    erreur(response, 404, "Coût annuel introuvable.");
                    return;
                }
                succes(response, "OK", coutToJson(c));
                return;
            }

            // --- GET par triplet ---
            if (projetId != null && exercice != null && activite != null) {
                CoutActiviteAnnuel c =
                        data.trouverParTriplet(exercice, projetId, activite);
                if (c == null) {
                    erreur(response, 404, "Aucun coût annuel pour ce triplet.");
                    return;
                }
                succes(response, "OK", coutToJson(c));
                return;
            }

            // --- GET liste filtrée ---
            List<CoutActiviteAnnuel> liste;
            if (projetId != null && exercice != null) {
                liste = data.listerParProjetEtExercice(projetId, exercice);
            } else if (projetId != null && activite != null) {
                liste = data.listerParProjetEtActivite(projetId, activite);
            } else if (projetId != null) {
                liste = data.listerParProjet(projetId);
            } else {
                erreur(response, 400,
                        "Paramètre requis : projetId (et éventuellement "
                        + "exercice / activite / id).");
                return;
            }

            StringBuilder sb = new StringBuilder(256);
            sb.append("{\"succes\":true,\"message\":\"OK\",\"data\":[");
            for (int i = 0; i < liste.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(coutToJson(liste.get(i)));
            }
            sb.append("]}");
            ecrire(response, sb.toString());

        } catch (IllegalStateException e) {
            LOGGER.log(Level.WARNING, "GET refusé : " + e.getMessage(), e);
            erreur(response, 409, e.getMessage());
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "GET invalide : " + e.getMessage(), e);
            erreur(response, 400, e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "GET erreur inattendue", e);
            erreur(response, 500, "Erreur interne.");
        }
    }

    private CoutActiviteAnnuel lireCoutDepuisBody(String body)
            throws IOException {
        if (body == null || body.isBlank()) return null;

        String exercice = jsonGetString(body, "exercice");
        if (exercice == null) exercice = jsonGetString(body, "anneeFiscale");

        String projetId = jsonGetString(body, "projetId");
        String activite = jsonGetString(body, "activite");

        Long montant = jsonGetLong(body, "coutAnnuelActivite");
        if (montant == null) montant = jsonGetLong(body, "montant");

        if (exercice == null || projetId == null
                || activite == null || montant == null) {
            return null;
        }

        CoutActiviteAnnuel c = new CoutActiviteAnnuel();
        c.setExerciceBudgetaire(exercice);
        c.setProjetId(projetId);
        c.setActivite(activite);
        c.setCoutAnnuelActivite(montant);
        return c;
    }

    /** Extrait le n-ième objet du tableau JSON correspondant à la clé. */
    private String extraireObjetTableau(String body, String cle, int index) {
        String needle = "\"" + cle + "\"";
        int k = body.indexOf(needle);
        if (k < 0) return null;
        int open = body.indexOf('[', k + needle.length());
        if (open < 0) return null;

        int depth = 0;
        int objStart = -1;
        int objIndex = 0;

        for (int i = open + 1; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '{') {
                if (depth == 0) objStart = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    if (objIndex == index) {
                        return body.substring(objStart, i + 1);
                    }
                    objIndex++;
                }
            } else if (c == ']' && depth == 0) {
                break;
            }
        }
        return null;
    }
      @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        preparerReponse(response);

        try {
            Acces acces = exigerAcces(request, response);
            if (acces == null) return;

            if (!verifierCsrf(request, response)) return;

            // Lire le corps une seule fois
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = request.getReader()) {
                char[] buf = new char[1024];
                int n;
                while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
            }
            String body = sb.toString().trim();

            // Mode batch si le corps contient "lignes"
            if (body.contains("\"lignes\"")) {
                handlePostBatch(request, response, acces, body);
                return;
            }

            // Mode mono (comportement d'origine)
            if (!acces.hasCreate(MODULE)) {
                erreur(response, 403, "Droit de création requis.");
                return;
            }

            CoutActiviteAnnuel c = lireCoutDepuisBody(body);
            if (c == null) {
                erreur(response, 400, "Corps JSON invalide.");
                return;
            }

            long id = data.ajouter(c);
            if (id <= 0) {
                erreur(response, 500, "Échec de l'enregistrement.");
                return;
            }
            c = data.rechercherParId(id);
            succes(response, "Coût annuel enregistré.", coutToJson(c));

        } catch (IllegalStateException e) {
            LOGGER.log(Level.WARNING, "POST refusé : " + e.getMessage(), e);
            erreur(response, 409, e.getMessage());
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "POST invalide : " + e.getMessage(), e);
            erreur(response, 400, e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "POST erreur inattendue", e);
            erreur(response, 500, "Erreur interne.");
        }
    }

    private void handlePostBatch(HttpServletRequest request,
                                 HttpServletResponse response,
                                 Acces acces,
                                 String body) throws IOException {

        if (!acces.hasCreate(MODULE) && !acces.hasModify(MODULE)) {
            erreur(response, 403,
                    "Droit de création ou de modification requis.");
            return;
        }

        String exercice = jsonGetString(body, "exercice");
        if (exercice == null) exercice = jsonGetString(body, "anneeFiscale");
        String projetId = jsonGetString(body, "projetId");

        if (exercice == null || projetId == null) {
            erreur(response, 400,
                    "Paramètres requis : exercice, projetId, lignes[].");
            return;
        }

        List<CoutActiviteAnnuel> lignes = new ArrayList<>();
        int idx = 0;
        while (true) {
            String bloc = extraireObjetTableau(body, "lignes", idx);
            if (bloc == null) break;

            String activite = jsonGetString(bloc, "activite");
            Long montant = jsonGetLong(bloc, "coutAnnuelActivite");
            if (montant == null) montant = jsonGetLong(bloc, "montant");

            if (activite != null && montant != null) {
                CoutActiviteAnnuel c = new CoutActiviteAnnuel();
                c.setExerciceBudgetaire(exercice.trim());
                c.setProjetId(projetId.trim());
                c.setActivite(activite.trim());
                c.setCoutAnnuelActivite(montant);
                lignes.add(c);
            }
            idx++;
        }

        if (lignes.isEmpty()) {
            erreur(response, 400,
                    "Aucune ligne de coût annuel à enregistrer.");
            return;
        }

        int nb = data.enregistrerLot(exercice.trim(), projetId.trim(), lignes);
        if (nb < 0) {
            erreur(response, 500, "Échec de l'enregistrement du lot.");
            return;
        }

        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"succes\":true,\"message\":\"")
          .append(escJson(nb + " ligne(s) enregistrée(s)."))
          .append("\",\"data\":{\"lignes\":").append(nb).append("}}");
        ecrire(response, sb.toString());
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        preparerReponse(response);

        try {
            Acces acces = exigerAcces(request, response);
            if (acces == null) return;

            if (!verifierCsrf(request, response)) return;

            if (!acces.hasModify(MODULE)) {
                erreur(response, 403, "Droit de modification requis.");
                return;
            }

            String idParam = trimOrNull(request.getParameter("id"));
            long id = parseId(idParam);
            if (id <= 0) {
                erreur(response, 400, "Identifiant invalide.");
                return;
            }

            CoutActiviteAnnuel c = lireCoutDepuisBody(request);
            if (c == null) {
                erreur(response, 400, "Corps JSON invalide.");
                return;
            }

            boolean ok = data.modifier(id, c);
            if (!ok) {
                erreur(response, 404, "Coût annuel introuvable ou non modifié.");
                return;
            }
            CoutActiviteAnnuel maj = data.rechercherParId(id);
            succes(response, "Coût annuel mis à jour.", coutToJson(maj));

        } catch (IllegalStateException e) {
            LOGGER.log(Level.WARNING, "PUT refusé : " + e.getMessage(), e);
            erreur(response, 409, e.getMessage());
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "PUT invalide : " + e.getMessage(), e);
            erreur(response, 400, e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "PUT erreur inattendue", e);
            erreur(response, 500, "Erreur interne.");
        }
    }

    // ============================================================
    // DELETE → suppression
    // ============================================================
    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        preparerReponse(response);

        try {
            Acces acces = exigerAcces(request, response);
            if (acces == null) return;

            if (!verifierCsrf(request, response)) return;

            if (!acces.hasDelete(MODULE)) {
                erreur(response, 403, "Droit de suppression requis.");
                return;
            }

            String idParam = trimOrNull(request.getParameter("id"));
            long id = parseId(idParam);
            if (id <= 0) {
                erreur(response, 400, "Identifiant invalide.");
                return;
            }

            boolean ok = data.supprimer(id);
            if (!ok) {
                erreur(response, 404, "Coût annuel introuvable.");
                return;
            }
            succes(response, "Coût annuel supprimé.", "null");

        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "DELETE invalide : " + e.getMessage(), e);
            erreur(response, 400, e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "DELETE erreur inattendue", e);
            erreur(response, 500, "Erreur interne.");
        }
    }

    // ============================================================
    // ACCÈS / CSRF
    // ============================================================
    private Acces exigerAcces(HttpServletRequest request,
                              HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null) {
            erreur(response, 401, "Session expirée.");
            return null;
        }
        User user = (User) session.getAttribute(SESS_USER);
        Acces acces = (Acces) session.getAttribute(SESS_ACCES);
        if (user == null || acces == null || !acces.isAccesConnexion()) {
            erreur(response, 401, "Non authentifié.");
            return null;
        }
        return acces;
    }

    private boolean verifierCsrf(HttpServletRequest request,
                                 HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        String attendu = session == null
                ? null : (String) session.getAttribute(SESS_CSRF);
        String fourni = request.getHeader("X-CSRF-Token");
        if (attendu == null || attendu.isBlank()
                || fourni == null || !attendu.equals(fourni)) {
            erreur(response, 403, "Jeton CSRF invalide.");
            return false;
        }
        return true;
    }

    // ============================================================
    // LECTURE DU CORPS JSON
    // ============================================================
    private CoutActiviteAnnuel lireCoutDepuisBody(HttpServletRequest request)
            throws IOException {

        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = request.getReader()) {
            char[] buf = new char[1024];
            int n;
            while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        }
        String body = sb.toString().trim();
        if (body.isEmpty()) return null;

        String exercice = jsonGetString(body, "exercice");
        if (exercice == null) exercice = jsonGetString(body, "anneeFiscale");

        String projetId = jsonGetString(body, "projetId");
        String activite = jsonGetString(body, "activite");

        Long montant = jsonGetLong(body, "coutAnnuelActivite");
        if (montant == null) montant = jsonGetLong(body, "montant");

        if (exercice == null || projetId == null || activite == null || montant == null) {
            return null;
        }

        CoutActiviteAnnuel c = new CoutActiviteAnnuel();
        c.setExerciceBudgetaire(exercice);
        c.setProjetId(projetId);
        c.setActivite(activite);
        c.setCoutAnnuelActivite(montant);
        return c;
    }

    // ============================================================
    // SÉRIALISATION / UTILITAIRES JSON
    // ============================================================
    private String coutToJson(CoutActiviteAnnuel c) {
        if (c == null) return "null";
        StringBuilder sb = new StringBuilder(160);
        sb.append('{')
          .append("\"exercice\":\"").append(escJson(c.getExerciceBudgetaire())).append("\",")
          .append("\"projetId\":\"").append(escJson(c.getProjetId())).append("\",")
          .append("\"activite\":\"").append(escJson(c.getActivite())).append("\",")
          .append("\"coutAnnuelActivite\":").append(c.getCoutAnnuelActivite())
          .append('}');
        return sb.toString();
    }

    private void preparerReponse(HttpServletResponse response) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setDateHeader("Expires", 0);
    }

    private void succes(HttpServletResponse response, String message, String dataJson)
            throws IOException {
        ecrire(response,
                "{\"succes\":true,\"message\":\"" + escJson(message)
                + "\",\"data\":" + dataJson + "}");
    }

    private void erreur(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        ecrire(response,
                "{\"succes\":false,\"message\":\"" + escJson(message)
                + "\",\"data\":null}");
    }

    private void ecrire(HttpServletResponse response, String json)
            throws IOException {
        try (PrintWriter out = response.getWriter()) {
            out.write(json);
            out.flush();
        }
    }

    private long parseId(String s) {
        if (s == null || s.isBlank()) return -1;
        try { return Long.parseLong(s.trim()); }
        catch (NumberFormatException e) { return -1; }
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String escJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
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
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    // ============================================================
    // MINI-PARSER JSON (champs plats uniquement, suffit ici)
    // ============================================================
    private String jsonGetString(String json, String key) {
        String needle = "\"" + key + "\"";
        int k = json.indexOf(needle);
        if (k < 0) return null;
        int colon = json.indexOf(':', k + needle.length());
        if (colon < 0) return null;
        int i = colon + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (i >= json.length() || json.charAt(i) != '"') return null;
        i++;
        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i++);
            if (c == '\\' && i < json.length()) {
                char n = json.charAt(i++);
                switch (n) {
                    case '"'  -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case 'n'  -> sb.append('\n');
                    case 'r'  -> sb.append('\r');
                    case 't'  -> sb.append('\t');
                    case '/'  -> sb.append('/');
                    default   -> sb.append(n);
                }
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
            }
        }
        return null;
    }

    private Long jsonGetLong(String json, String key) {
        String needle = "\"" + key + "\"";
        int k = json.indexOf(needle);
        if (k < 0) return null;
        int colon = json.indexOf(':', k + needle.length());
        if (colon < 0) return null;
        int i = colon + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        int start = i;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '-' || c == '+' || Character.isDigit(c)) i++;
            else break;
        }
        if (i == start) return null;
        try { return Long.parseLong(json.substring(start, i)); }
        catch (NumberFormatException e) { return null; }
    }
}