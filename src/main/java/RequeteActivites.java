
   import java.util.List;
   public  class RequeteActivites {

        private String projetId;
        private List<ActiviteMontant> activites;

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
    }
