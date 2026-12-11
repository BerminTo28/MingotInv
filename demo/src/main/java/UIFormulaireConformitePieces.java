import java.util.ArrayList;
import java.util.List;

public class UIFormulaireConformitePieces {

    public static String genererSectionPieces(GuideConformite g, boolean modeModification) {
        StringBuilder sb = new StringBuilder();

        sb.append("<div class=\"form-section-title\">Contrôle des pièces justificatives</div>");
        sb.append("<table class=\"pieces-table\">");
        sb.append("<thead>");
        sb.append("<tr>");
        sb.append("<th style=\"width:60px;\">Fourni</th>");
        sb.append("<th>Pièce justificative requise</th>");
        sb.append("<th colspan=\"3\">Conformité</th>");
        sb.append("</tr>");
        sb.append("<tr>");
        sb.append("<th></th><th></th>");
        sb.append("<th style=\"width:50px;\">C</th>");
        sb.append("<th style=\"width:50px;\">NC</th>");
        sb.append("<th style=\"width:50px;\">S.O.</th>");
        sb.append("</tr>");
        sb.append("</thead><tbody>");

        // Sur factures
        sb.append("<tr><td colspan=\"5\" class=\"sous-section\">Sur factures</td></tr>");
        List<PieceJustificative> piecesFacture = modeModification
                ? NullSafe.list(g.getPiecesByType("FACTURE"))
                : creerPiecesParDefaut("FACTURE");
        for (PieceJustificative p : piecesFacture) {
            if (p == null) continue;
            sb.append(lignePiece(p));
        }

        // Sur marchés
        sb.append("<tr><td colspan=\"5\" class=\"sous-section\">Sur marchés</td></tr>");
        List<PieceJustificative> piecesMarche = modeModification
                ? NullSafe.list(g.getPiecesByType("MARCHE"))
                : creerPiecesParDefaut("MARCHE");
        for (PieceJustificative p : piecesMarche) {
            if (p == null) continue;
            sb.append(lignePiece(p));
        }

        sb.append("</tbody></table>");

        return sb.toString();
    }

    private static String lignePiece(PieceJustificative p) {
        if (p == null) return "";
        String code = NullSafe.str(p.getCode());
        String libelle = NullSafe.str(p.getLibelle());
        return "<tr>" +
               "<td class=\"center\"><input type=\"checkbox\" name=\"fourni_" + UIFormulaireConformite.echapper(code) + "\" " +
               (Boolean.TRUE.equals(p.isFourni()) ? "checked" : "") + "></td>" +
               "<td>" + UIFormulaireConformite.echapper(libelle) + "</td>" +
               "<td class=\"center\"><input type=\"checkbox\" name=\"conforme_" + UIFormulaireConformite.echapper(code) + "\" " +
               (Boolean.TRUE.equals(p.isConforme()) ? "checked" : "") + "></td>" +
               "<td class=\"center\"><input type=\"checkbox\" name=\"nonConforme_" + UIFormulaireConformite.echapper(code) + "\" " +
               (Boolean.TRUE.equals(p.isNonConforme()) ? "checked" : "") + "></td>" +
               "<td class=\"center\"><input type=\"checkbox\" name=\"sansObjet_" + UIFormulaireConformite.echapper(code) + "\" " +
               (Boolean.TRUE.equals(p.isSansObjet()) ? "checked" : "") + "></td>" +
               "</tr>";
    }

    private static List<PieceJustificative> creerPiecesParDefaut(String type) {
        List<PieceJustificative> list = new ArrayList<>();
        if (type == null) return list;
        if (PiecesJustificatives.TOUTES_LES_PIECES == null) return list;

        for (PiecesJustificatives.Piece p : PiecesJustificatives.TOUTES_LES_PIECES) {
            if (p == null) continue;
            if (type.equals(p.type())) {
                PieceJustificative piece = new PieceJustificative(p.code(), p.libelle(), p.type());
                piece.setConforme(p.parDefaut());
                list.add(piece);
            }
        }
        return list;
    }
}