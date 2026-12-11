import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Messagerie {

    private Long id;
    private String nom;
    private String prenom;
    private String email;
    private boolean isPublic;
    private List<String> messages;
    private List<String> destinataires;
    private LocalDate dateEnvoi;
    private LocalDate dateReception;
    private boolean isLu;
    private String objet;
    private String corps;
    private String expediteur;
    private LocalDateTime dateCreation;
    private LocalDateTime dateMiseAJour;

    public Messagerie() {
        this.messages = new ArrayList<>();
        this.destinataires = new ArrayList<>();
        this.dateCreation = LocalDateTime.now();
        this.dateMiseAJour = LocalDateTime.now();
        this.isLu = false;
        this.isPublic = false;
    }

    public Messagerie(String nom, String prenom, String email) {
        this();
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public boolean isPublic() {
        return isPublic;
    }

    public void setPublic(boolean isPublic) {
        this.isPublic = isPublic;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public List<String> getMessages() {
        return Collections.unmodifiableList(messages);
    }

    public void setMessages(List<String> messages) {
        this.messages = messages == null ? new ArrayList<>() : new ArrayList<>(messages);
        this.dateMiseAJour = LocalDateTime.now();
    }

    public void ajouterMessage(String message) {
        if (message != null && !message.isBlank()) {
            this.messages.add(message.trim());
            this.dateMiseAJour = LocalDateTime.now();
        }
    }

    public boolean supprimerMessage(String message) {
        boolean removed = this.messages.remove(message);
        if (removed) this.dateMiseAJour = LocalDateTime.now();
        return removed;
    }

    public List<String> getDestinataires() {
        return Collections.unmodifiableList(destinataires);
    }

    public void setDestinataires(List<String> destinataires) {
        this.destinataires = destinataires == null ? new ArrayList<>() : new ArrayList<>(destinataires);
        this.dateMiseAJour = LocalDateTime.now();
    }

    public void ajouterDestinataire(String destinataire) {
        if (destinataire != null && !destinataire.isBlank()
                && !this.destinataires.contains(destinataire.trim())) {
            this.destinataires.add(destinataire.trim());
            this.dateMiseAJour = LocalDateTime.now();
        }
    }

    public boolean supprimerDestinataire(String destinataire) {
        boolean removed = this.destinataires.remove(destinataire);
        if (removed) this.dateMiseAJour = LocalDateTime.now();
        return removed;
    }

    public LocalDate getDateEnvoi() {
        return dateEnvoi;
    }

    public void setDateEnvoi(LocalDate dateEnvoi) {
        this.dateEnvoi = dateEnvoi;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public LocalDate getDateReception() {
        return dateReception;
    }

    public void setDateReception(LocalDate dateReception) {
        this.dateReception = dateReception;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public boolean isLu() {
        return isLu;
    }

    public void setLu(boolean lu) {
        this.isLu = lu;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public void marquerCommeLu() {
        this.isLu = true;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public void marquerCommeNonLu() {
        this.isLu = false;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public String getObjet() {
        return objet;
    }

    public void setObjet(String objet) {
        this.objet = objet;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public String getCorps() {
        return corps;
    }

    public void setCorps(String corps) {
        this.corps = corps;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public String getExpediteur() {
        return expediteur;
    }

    public void setExpediteur(String expediteur) {
        this.expediteur = expediteur;
        this.dateMiseAJour = LocalDateTime.now();
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    public LocalDateTime getDateMiseAJour() {
        return dateMiseAJour;
    }

    public void setDateMiseAJour(LocalDateTime dateMiseAJour) {
        this.dateMiseAJour = dateMiseAJour;
    }

    public boolean estEnRetard() {
        return !isLu && dateReception != null && LocalDate.now().isAfter(dateReception);
    }

    public boolean contientMotCle(String motCle) {
        if (motCle == null || motCle.isBlank()) return false;
        String mc = motCle.toLowerCase();
        if (objet != null && objet.toLowerCase().contains(mc)) return true;
        if (corps != null && corps.toLowerCase().contains(mc)) return true;
        for (String m : messages) {
            if (m != null && m.toLowerCase().contains(mc)) return true;
        }
        return false;
    }

    public int getNombreMessages() {
        return messages.size();
    }

    public int getNombreDestinataires() {
        return destinataires.size();
    }

    @Override
    public String toString() {
        return "Messagerie{" +
                "id=" + id +
                ", expediteur='" + expediteur + '\'' +
                ", objet='" + objet + '\'' +
                ", destinataires=" + destinataires.size() +
                ", dateEnvoi=" + dateEnvoi +
                ", isLu=" + isLu +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Messagerie)) return false;
        Messagerie other = (Messagerie) o;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : System.identityHashCode(this);
    }
}