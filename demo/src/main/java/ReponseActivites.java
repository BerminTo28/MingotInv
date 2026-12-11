 
 import java.util.List;
 public class ReponseActivites {

        private boolean succes;
        private String projetId;
        private List<ActiviteMontant> activites;
        private int nombreActivites;
        private String message;

        public boolean isSucces() {
            return succes;
        }

        public void setSucces(boolean succes) {
            this.succes = succes;
        }

        public String getProjetId() {
            return projetId;
        }

        public void setProjetId(String projetId) {
            this.projetId = projetId;
        }

        public List<ActiviteMontant> getActivites() {
            return activites;
        }

        public void setActivites(List<ActiviteMontant> activites) {
            this.activites = activites;
        }

        public int getNombreActivites() {
            return nombreActivites;
        }

        public void setNombreActivites(int nombreActivites) {
            this.nombreActivites = nombreActivites;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }