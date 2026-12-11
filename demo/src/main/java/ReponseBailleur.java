  import java.util.List;
  public class ReponseBailleur {

        private boolean succes;
        private String message;

        private Integer nombre;
        private Integer nombreLocaux;
        private Integer nombreExternes;

        private List<Bailleurs> bailleurs;
        private Bailleurs bailleur;

        public void setSucces(boolean succes) {
            this.succes = succes;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public void setNombre(int nombre) {
            this.nombre = nombre;
        }

        public void setNombreLocaux(int nombreLocaux) {
            this.nombreLocaux = nombreLocaux;
        }

        public void setNombreExternes(int nombreExternes) {
            this.nombreExternes = nombreExternes;
        }

        public void setBailleurs(List<Bailleurs> bailleurs) {
            this.bailleurs = bailleurs;
        }

        public void setBailleur(Bailleurs bailleur) {
            this.bailleur = bailleur;
        }

        public boolean isSucces() {
            return succes;
        }

        public String getMessage() {
            return message;
        }

        public Integer getNombre() {
            return nombre;
        }

        public Integer getNombreLocaux() {
            return nombreLocaux;
        }

        public Integer getNombreExternes() {
            return nombreExternes;
        }

        public List<Bailleurs> getBailleurs() {
            return bailleurs;
        }

        public Bailleurs getBailleur() {
            return bailleur;
        }
    }