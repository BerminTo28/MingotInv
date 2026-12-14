public class User {
    private int id;
    private String nom;
    private String prenom;
    private String email;
    private String poste;
    private String secteur;
    private String role;
    private String motDePasse;
    private String login;
    // --- Constructeurs ---

    public User() {
    }

    public User(int id,String nom, String prenom, String email, String poste, String secteur, String role, String motDePasse) {
        this.id=id;
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.poste = poste;
        this.secteur = secteur;
        this.role = role;
        this.motDePasse = motDePasse;
    }
    public boolean canAccessRapports() {
    if (this.email == null || this.email.isBlank()) {
        return false;
    }
    try (AccesData accesData = new AccesData()) {
        Acces acces = accesData.read(this.email);
        if (acces == null || !acces.isAccesConnexion()) {
            return false;
        }
        return acces.hasRead("rapports");
    } catch (Exception e) {
        // à adapter selon votre logger
        return false;
    }
}
public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }
    public int getId(){
        return id;
    }

    public void setId(int id){
        this.id=id;
    }

    // --- Getters et Setters ---

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPoste() {
        return poste;
    }

    public void setPoste(String poste) {
        this.poste = poste;
    }

    public String getSecteur() {
        return secteur;
    }

    public void setSecteur(String secteur) {
        this.secteur = secteur;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getMotDePasse() {
        return motDePasse;
    }

    public void setMotDePasse(String motDePasse) {
        this.motDePasse = motDePasse;
    }
}