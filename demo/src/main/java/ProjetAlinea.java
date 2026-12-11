  public  class ProjetAlinea {
        private int id;
        private String projetId;
        private String exerciceFiscal;
        private String alinea;  
        private String raisonProjet;
        private String activite;
        private long montantAlloue;
        private long montantEngage;
        private long montantAutorise;
        private long montantDecaisse;
        private String bailleurId;
        private String typeBailleur;

        public ProjetAlinea() {}

        public ProjetAlinea(String projetId, String exerciceFiscal, String alinea) {
            this.projetId = projetId;
            this.exerciceFiscal = exerciceFiscal;
            this.alinea = alinea;
        }

        public int getId() { return id; }
        public void setId(int id) { this.id = id; }

        public String getProjetId() { return projetId; }
        public void setProjetId(String projetId) { this.projetId = projetId; }

        public String getExerciceFiscal() { return exerciceFiscal; }
        public void setExerciceFiscal(String exerciceFiscal) { this.exerciceFiscal = exerciceFiscal; }

        public String getAlinea() { return alinea; }
        public void setAlinea(String alinea) { this.alinea = alinea; }

        public String getActivite() { return activite; }
        public void setActivite(String activite) { this.activite = activite; }

        public long getMontantAlloue() { return montantAlloue; }
        public void setMontantAlloue(long m) { this.montantAlloue = Math.max(0, m); }

        public long getMontantEngage() { return montantEngage; }
        public void setMontantEngage(long m) { this.montantEngage = Math.max(0, m); }

        public long getMontantAutorise() { return montantAutorise; }
        public void setMontantAutorise(long m) { this.montantAutorise = Math.max(0, m); }

        public long getMontantDecaisse() { return montantDecaisse; }
        public void setMontantDecaisse(long m) { this.montantDecaisse = Math.max(0, m); }

        public String getRaisonProjet() { return raisonProjet; }
        public void setRaisonProjet(String raisonProjet) { this.raisonProjet = raisonProjet; }

        public String getBailleurId() { return bailleurId; }
        public void setBailleurId(String bailleurId) { this.bailleurId = bailleurId; }

        public String getTypeBailleur() { return typeBailleur; }
        public void setTypeBailleur(String typeBailleur) { this.typeBailleur = typeBailleur; }
    }