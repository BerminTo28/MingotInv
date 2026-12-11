
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.sql.DataSource;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

public class ExcelImporter {

    private static final Logger LOGGER =
            Logger.getLogger(ExcelImporter.class.getName());

    private static final int BATCH_SIZE = 500;
    private static final int MAX_ROWS = 100_000;

    private static final String[] KNOWN_HEADERS = {
        "exerciceFiscal",
        "grandChantier",
        "activite",
        "departement",
        "projetId",
        "libelle",
        "chapitre",
        "section",
        "programme",
        "pouvoir",
        "secteur",
        "entite",
        "ttAllocations",
        "alineaId",
        "dureeProjet",
        "bailleur",
        "montantBailleur",
        "importedBy"
    };

    // ============================================================
    // STRUCTURE D'UNE LIGNE IMPORTÉE
    // ============================================================

    private static class ImportRow {

        final Investissement investissement;
        final String bailleur;
        final long montantBailleur;

        ImportRow(
                Investissement investissement,
                String bailleur,
                long montantBailleur) {

            this.investissement = investissement;
            this.bailleur = bailleur;
            this.montantBailleur = montantBailleur;
        }
    }

    // ============================================================
    // STRUCTURE D'AGRÉGATION DES BAILLEURS
    // ============================================================

    private static class BailleurImport {

        final String projetId;
        final String exerciceFiscal;
        final String bailleurSigle;

        long montant;

        BailleurImport(
                String projetId,
                String exerciceFiscal,
                String bailleurSigle,
                long montant) {

            this.projetId = projetId;
            this.exerciceFiscal = exerciceFiscal;
            this.bailleurSigle = bailleurSigle;
            this.montant = montant;
        }
    }

    // ============================================================
    // POINT D'ENTRÉE
    // ============================================================

    public static int importer(InputStream in, String extension) {

        if (in == null) return 0;

        String ext = extension == null
                ? ""
                : extension.toLowerCase(Locale.ROOT);

        try {

            List<ImportRow> lignes;

            switch (ext) {

                case ".csv":
                    lignes = parseCsv(in);
                    break;

                case ".xls":
                case ".xlsx":
                    lignes = parseExcel(in);
                    break;

                default:
                    LOGGER.warning("Extension non supportée : " + ext);
                    return 0;
            }

            if (lignes.isEmpty()) {
                LOGGER.info("Aucune ligne exploitable.");
                return 0;
            }

            return insertBatch(lignes);

        } catch (IOException e) {

            LOGGER.log(Level.SEVERE,
                    "Erreur de lecture du fichier", e);

        } catch (RuntimeException e) {

            LOGGER.log(Level.SEVERE,
                    "Erreur inattendue lors de l'import", e);
        }

        return 0;
    }

    // ============================================================
    // PARSING CSV
    // ============================================================

    private static List<ImportRow> parseCsv(InputStream in)
            throws IOException {

        List<ImportRow> lignes = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, StandardCharsets.UTF_8))) {

            String headerLine = reader.readLine();

            if (headerLine == null) return lignes;

            // Suppression éventuelle du BOM UTF-8
            headerLine = headerLine.replace("\uFEFF", "");

            char sep = headerLine.contains(";")
                    && !headerLine.contains(",") ? ';' : ',';

            List<String> headers = splitCsvLine(headerLine, sep);

            Map<String, Integer> headerMap =
                    buildHeaderMap(headers);

            if (!headerMap.containsKey("projetId")
                    || !headerMap.containsKey("alineaId")) {

                LOGGER.warning(
                        "Colonnes obligatoires projetId et alineaId absentes.");

                return lignes;
            }

            String line;
            int lineNumber = 1;

            while ((line = reader.readLine()) != null) {

                lineNumber++;

                if (lineNumber > MAX_ROWS + 1) {
                    LOGGER.warning("Limite maximale de lignes atteinte.");
                    break;
                }

                if (line.isBlank()) continue;

                List<String> cells = splitCsvLine(line, sep);

                ImportRow row = buildImportRow(
                        headerMap,
                        cells,
                        "CSV ligne " + lineNumber
                );

                if (row != null) {
                    lignes.add(row);
                }
            }
        }

        LOGGER.info("CSV parsé : " + lignes.size() + " ligne(s).");

        return lignes;
    }

    private static List<String> splitCsvLine(
            String line,
            char sep) {

        List<String> cells = new ArrayList<>();

        StringBuilder current = new StringBuilder();

        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {

            char c = line.charAt(i);

            if (c == '"') {

                if (inQuotes
                        && i + 1 < line.length()
                        && line.charAt(i + 1) == '"') {

                    current.append('"');
                    i++;

                } else {
                    inQuotes = !inQuotes;
                }

            } else if (c == sep && !inQuotes) {

                cells.add(current.toString().trim());
                current.setLength(0);

            } else {

                current.append(c);
            }
        }

        cells.add(current.toString().trim());

        return cells;
    }

    // ============================================================
    // PARSING EXCEL
    // ============================================================

    private static List<ImportRow> parseExcel(InputStream in)
            throws IOException {

        List<ImportRow> lignes = new ArrayList<>();

        try (Workbook workbook = WorkbookFactory.create(in)) {

            if (workbook.getNumberOfSheets() == 0) {
                return lignes;
            }

            Sheet sheet = workbook.getSheetAt(0);

            if (sheet == null) return lignes;

            DataFormatter fmt = new DataFormatter(Locale.ROOT);

            Row headerRow = sheet.getRow(sheet.getFirstRowNum());

            if (headerRow == null) return lignes;

            List<String> headers = new ArrayList<>();

            for (int c = 0; c < headerRow.getLastCellNum(); c++) {

                headers.add(
                        fmt.formatCellValue(headerRow.getCell(c)).trim()
                );
            }

            Map<String, Integer> headerMap =
                    buildHeaderMap(headers);

            if (!headerMap.containsKey("projetId")
                    || !headerMap.containsKey("alineaId")) {

                LOGGER.warning(
                        "Colonnes projetId et alineaId absentes du fichier Excel.");

                return lignes;
            }

            int count = 0;

            for (int r = sheet.getFirstRowNum() + 1;
                    r <= sheet.getLastRowNum(); r++) {

                if (++count > MAX_ROWS) {
                    LOGGER.warning("Limite maximale de lignes atteinte.");
                    break;
                }

                Row row = sheet.getRow(r);

                if (row == null) continue;

                List<String> cells = new ArrayList<>();

                for (int c = 0; c < headers.size(); c++) {

                    Cell cell = row.getCell(c);

                    cells.add(
                            cell == null
                                    ? ""
                                    : fmt.formatCellValue(cell).trim()
                    );
                }

                ImportRow importRow = buildImportRow(
                        headerMap,
                        cells,
                        "Excel ligne " + (r + 1)
                );

                if (importRow != null) {
                    lignes.add(importRow);
                }
            }
        }

        LOGGER.info("Excel parsé : " + lignes.size() + " ligne(s).");

        return lignes;
    }

    // ============================================================
    // NORMALISATION DES EN-TÊTES
    // ============================================================

    private static Map<String, Integer> buildHeaderMap(
            List<String> headers) {

        Map<String, Integer> map = new HashMap<>();

        if (headers == null) return map;

        java.util.Set<String> canonicalHeaders =
                new java.util.HashSet<>(
                        java.util.Arrays.asList(KNOWN_HEADERS)
                );

        for (int i = 0; i < headers.size(); i++) {

            String h = headers.get(i);

            if (h == null) continue;

            String norm = h.trim()
                    .replace(" ", "")
                    .replace("-", "")
                    .replace("_", "")
                    .toLowerCase(Locale.ROOT);

            if (norm.isEmpty()) continue;

            String canonical = switch (norm) {

                case "projetid", "projet", "idprojet"
                    -> "projetId";

                case "alineaid", "alinea", "idalinea", "article"
                    -> "alineaId";

                case "exercicefiscal", "exercice",
                     "anneefiscale", "anneefiscal"
                    -> "exerciceFiscal";

                case "grandchantier", "chantier"
                    -> "grandChantier";

                case "activite", "activiteprojet"
                    -> "activite";

                case "departement", "dept"
                    -> "departement";

                case "ttallocations", "montantalloue",
                     "alloue", "allocations"
                    -> "ttAllocations";

                case "montantbailleur", "montantdu bailleur",
                     "montantfinancement", "financementbailleur"
                    -> "montantBailleur";

                case "libelle", "libelleprojet", "titreprojet"
                    -> "libelle";

                case "chapitre" -> "chapitre";
                case "section" -> "section";
                case "programme" -> "programme";
                case "pouvoir" -> "pouvoir";
                case "secteur" -> "secteur";
                case "entite", "ministere", "ministereentite"
                    -> "entite";

                case "dureeprojet", "duree"
                    -> "dureeProjet";

                case "bailleur", "bailleurid", "bailleurnom",
                     "siglebailleur"
                    -> "bailleur";

                case "importedby", "importe", "importepar"
                    -> "importedBy";

                default -> null;
            };

            if (canonical != null
                    && canonicalHeaders.contains(canonical)) {

                map.putIfAbsent(canonical, i);
            }
        }

        return map;
    }

    // ============================================================
    // CONSTRUCTION D'UNE LIGNE D'IMPORT
    // ============================================================

    private static ImportRow buildImportRow(
            Map<String, Integer> headerMap,
            List<String> cells,
            String source) {

        String projetId = trimOrNull(
                getCell(headerMap, cells, "projetId")
        );

        String exercice = trimOrNull(
                getCell(headerMap, cells, "exerciceFiscal")
        );

        String alineaStr = getCell(
                headerMap, cells, "alineaId"
        );

        if (projetId == null || exercice == null) {

            LOGGER.warning(source + " ignorée : projet ou exercice absent.");

            return null;
        }

        int alineaId = parseInt(alineaStr, 0);

        if (alineaId <= 0) {

            LOGGER.warning(source + " ignorée : alineaId invalide.");

            return null;
        }

        Investissement inv = new Investissement();

        inv.setProjetId(projetId);
        inv.setExerciceFiscal(exercice);

        inv.setGrandChantier(
                defaultValue(
                        getCell(headerMap, cells, "grandChantier"),
                        "Non défini"
                )
        );

        inv.setActivite(
                defaultValue(
                        getCell(headerMap, cells, "activite"),
                        "Non défini"
                )
        );

        inv.setAlineaId(alineaId);

        inv.setDepartement(
                trimOrNull(getCell(headerMap, cells, "departement"))
        );

        inv.setLibelle(
                trimOrNull(getCell(headerMap, cells, "libelle"))
        );

        inv.setChapitre(
                parseInt(getCell(headerMap, cells, "chapitre"), 0)
        );

        inv.setSection(
                parseInt(getCell(headerMap, cells, "section"), 0)
        );

        inv.setProgramme(
                parseInt(getCell(headerMap, cells, "programme"), 0)
        );

        inv.setPouvoir(
                parseInt(getCell(headerMap, cells, "pouvoir"), 0)
        );

        inv.setSecteur(
                parseInt(getCell(headerMap, cells, "secteur"), 0)
        );

        inv.setEntite(
                parseInt(getCell(headerMap, cells, "entite"), 0)
        );

        inv.setTtAllocations(
                parseLong(
                        getCell(headerMap, cells, "ttAllocations"),
                        0L
                )
        );

        inv.setDureeProjet(
                trimOrNull(getCell(headerMap, cells, "dureeProjet"))
        );

        inv.setImportedBy(
                trimOrNull(getCell(headerMap, cells, "importedBy"))
        );

        // Le bailleur est conservé séparément de l'investissement.
        String bailleur = trimOrNull(
                getCell(headerMap, cells, "bailleur")
        );

        long montantBailleur = parseLong(
                getCell(headerMap, cells, "montantBailleur"),
                0L
        );

        if (bailleur != null && montantBailleur < 0) {

            LOGGER.warning(source + " : montant bailleur négatif.");

            return null;
        }

        if (bailleur != null
                && !headerMap.containsKey("montantBailleur")) {

            LOGGER.warning(
                    source + " : bailleur ignoré, colonne montantBailleur absente."
            );

            bailleur = null;
        }

        if (bailleur != null && montantBailleur == 0) {

            LOGGER.warning(
                    source + " : montant du bailleur égal à zéro."
            );
        }

        return new ImportRow(
                inv,
                bailleur,
                montantBailleur
        );
    }

    // ============================================================
    // INSERTION TRANSACTIONNELLE
    // ============================================================

    private static int insertBatch(List<ImportRow> lignes) {

        if (lignes == null || lignes.isEmpty()) return 0;

        DataSource ds =
                DatabaseConnection.getInstance().getDataSource();

        /*
         * Une seule occurrence par projet + exercice + alinéa.
         */
        Map<String, Investissement> investissements =
                new LinkedHashMap<>();

        /*
         * Un seul cumul par projet + exercice + bailleur.
         */
        Map<String, BailleurImport> bailleurs =
                new LinkedHashMap<>();

        for (ImportRow ligne : lignes) {

            if (ligne == null || ligne.investissement == null) {
                continue;
            }

            Investissement inv = ligne.investissement;

            String projetId = inv.getProjetId().trim();
            String exercice = inv.getExerciceFiscal().trim();

            String cleInvestissement =
                    projetId + "\u001F"
                    + exercice + "\u001F"
                    + inv.getAlineaId();

            // Déduplication des alinéas
            investissements.putIfAbsent(
                    cleInvestissement,
                    inv
            );

            // Agrégation des montants des bailleurs
            if (ligne.bailleur != null
                    && !ligne.bailleur.isBlank()) {

                String bailleur = ligne.bailleur.trim();

                if ("INTERNE".equalsIgnoreCase(bailleur)) {
                    continue;
                }

                String cleBailleur =
                        projetId + "\u001F"
                        + exercice + "\u001F"
                        + bailleur.toUpperCase(Locale.ROOT);

                BailleurImport existant =
                        bailleurs.get(cleBailleur);

                if (existant == null) {

                    bailleurs.put(
                            cleBailleur,
                            new BailleurImport(
                                    projetId,
                                    exercice,
                                    bailleur,
                                    ligne.montantBailleur
                            )
                    );

                } else {

                    existant.montant += ligne.montantBailleur;
                }
            }
        }

        String sqlInvestissements =
                "INSERT INTO investissements ("
                + "exerciceFiscal, grandChantier, activite, "
                + "departement, projetId, libelle, "
                + "chapitre, section, programme, pouvoir, "
                + "secteur, entite, ttAllocations, alineaId, "
                + "dureeProjet, importedBy"
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE "
                + "grandChantier = VALUES(grandChantier), "
                + "activite = VALUES(activite), "
                + "departement = VALUES(departement), "
                + "libelle = VALUES(libelle), "
                + "chapitre = VALUES(chapitre), "
                + "section = VALUES(section), "
                + "programme = VALUES(programme), "
                + "pouvoir = VALUES(pouvoir), "
                + "secteur = VALUES(secteur), "
                + "entite = VALUES(entite), "
                + "ttAllocations = VALUES(ttAllocations), "
                + "dureeProjet = VALUES(dureeProjet), "
                + "importedBy = VALUES(importedBy)";

        String sqlBailleurs =
                "INSERT INTO exercice_bailleurs ("
                + "projet_id, exercice_fiscal, "
                + "bailleur_sigle, montant"
                + ") VALUES (?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE "
                + "montant = VALUES(montant)";

        try (Connection conn = ds.getConnection()) {

            conn.setAutoCommit(false);

            try (
                PreparedStatement psInvestissements =
                        conn.prepareStatement(sqlInvestissements);

                PreparedStatement psBailleurs =
                        conn.prepareStatement(sqlBailleurs)
            ) {

                // -----------------------------------------------
                // 1. INSERTION DES INVESTISSEMENTS
                // -----------------------------------------------

                int count = 0;

                for (Investissement inv : investissements.values()) {

                    fillInvestissement(psInvestissements, inv);

                    psInvestissements.addBatch();

                    count++;

                    if (count % BATCH_SIZE == 0) {

                  executeBatch(psInvestissements);
                    }
                }

                if (count % BATCH_SIZE != 0) {
executeBatch(psInvestissements);
                }
                int countBailleurs = 0;

                for (BailleurImport b : bailleurs.values()) {

                    psBailleurs.setString(1, b.projetId);
                    psBailleurs.setString(2, b.exerciceFiscal);
                    psBailleurs.setString(3, b.bailleurSigle);
                    psBailleurs.setLong(4, b.montant);

                    psBailleurs.addBatch();

                    countBailleurs++;

                    if (countBailleurs % BATCH_SIZE == 0) {
                        executeBatch(psBailleurs);
                    }
                }

                if (countBailleurs % BATCH_SIZE != 0) {
                    executeBatch(psBailleurs);
                }

                // Les deux opérations sont validées ensemble.
                conn.commit();

                LOGGER.info(
                        "Import terminé : "
                        + investissements.size()
                        + " alinéa(s), "
                        + bailleurs.size()
                        + " association(s) projet-bailleur."
                );

                return investissements.size();

            } catch (SQLException e) {

                conn.rollback();

                LOGGER.log(
                        Level.SEVERE,
                        "Échec de l'import. Transaction annulée.",
                        e
                );

                return 0;

            } finally {

                conn.setAutoCommit(true);
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur de connexion ou de transaction.",
                    e
            );

            return 0;
        }
    }

    // ============================================================
    // REMPLISSAGE DE LA REQUÊTE INVESTISSEMENTS
    // ============================================================

    private static void fillInvestissement(
            PreparedStatement ps,
            Investissement inv) throws SQLException {

        ps.setString(1, inv.getExerciceFiscal());
        ps.setString(2, inv.getGrandChantier());
        ps.setString(3, inv.getActivite());
        ps.setString(4, inv.getDepartement());
        ps.setString(5, inv.getProjetId());
        ps.setString(6, inv.getLibelle());

        ps.setInt(7, inv.getChapitre());
        ps.setInt(8, inv.getSection());
        ps.setInt(9, inv.getProgramme());
        ps.setInt(10, inv.getPouvoir());
        ps.setInt(11, inv.getSecteur());
        ps.setInt(12, inv.getEntite());

        ps.setLong(13, inv.getTtAllocations());
        ps.setInt(14, inv.getAlineaId());

        ps.setString(15, inv.getDureeProjet());
        ps.setString(16, inv.getImportedBy());
    }

    // ============================================================
    // EXÉCUTION BATCH
    // ============================================================

    private static int executeBatch(
            PreparedStatement ps) throws SQLException {

        int[] counts = ps.executeBatch();

        int sum = 0;

        for (int c : counts) {

            if (c > 0) {
                sum += c;

            } else if (c == Statement.SUCCESS_NO_INFO) {
                sum++;
            }
        }

        ps.clearBatch();

        return sum;
    }

    // ============================================================
    // HELPERS
    // ============================================================

    private static String getCell(
            Map<String, Integer> headerMap,
            List<String> cells,
            String key) {

        Integer idx = headerMap.get(key);

        if (idx == null || idx < 0 || idx >= cells.size()) {
            return null;
        }

        return cells.get(idx);
    }

    private static String trimOrNull(String s) {

        if (s == null) return null;

        String t = s.trim();

        return t.isEmpty() ? null : t;
    }

    private static String defaultValue(
            String value,
            String fallback) {

        String result = trimOrNull(value);

        return result == null ? fallback : result;
    }

    private static int parseInt(String s, int def) {

        if (s == null || s.isBlank()) return def;

        try {

            String clean = s.trim()
                    .replace(" ", "")
                    .replace("\u00A0", "")
                    .replace(",", "")
                    .replace(".", "");

            return Integer.parseInt(clean);

        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static long parseLong(String s, long def) {

        if (s == null || s.isBlank()) return def;

        try {

            String clean = s.trim()
                    .replace(" ", "")
                    .replace("\u00A0", "")
                    .replace(",", "")
                    .replace(".", "");

            return Long.parseLong(clean);

        } catch (NumberFormatException e) {
            return def;
        }
    }
}
