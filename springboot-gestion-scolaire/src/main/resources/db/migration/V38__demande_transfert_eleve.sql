CREATE TABLE demande_transfert_eleve (
    id                              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    eleve_origine_id                UUID NOT NULL,
    etablissement_origine_id        UUID NOT NULL,
    etablissement_destination_id    UUID NOT NULL,
    nom                             VARCHAR(100) NOT NULL,
    prenom                          VARCHAR(100) NOT NULL,
    date_naissance                  DATE NOT NULL,
    lieu_naissance                  VARCHAR(100),
    sexe                            VARCHAR(5) NOT NULL,
    motif                           TEXT,
    statut                          VARCHAR(20) NOT NULL,
    propose_par_utilisateur_id      UUID NOT NULL,
    date_proposition                TIMESTAMP NOT NULL,
    traite_par_utilisateur_id       UUID,
    date_traitement                 TIMESTAMP,
    commentaire_reponse             TEXT,
    CONSTRAINT ck_demande_transfert_statut CHECK (statut IN ('EN_ATTENTE', 'ACCEPTEE', 'REFUSEE')),
    CONSTRAINT ck_demande_transfert_sexe CHECK (sexe IN ('M', 'F')),
    CONSTRAINT fk_demande_transfert_eleve_origine FOREIGN KEY (eleve_origine_id)
        REFERENCES eleve (id) ON DELETE RESTRICT,
    CONSTRAINT fk_demande_transfert_etablissement_origine FOREIGN KEY (etablissement_origine_id)
        REFERENCES etablissement (id) ON DELETE RESTRICT,
    CONSTRAINT fk_demande_transfert_etablissement_destination FOREIGN KEY (etablissement_destination_id)
        REFERENCES etablissement (id) ON DELETE RESTRICT,
    CONSTRAINT fk_demande_transfert_proposant FOREIGN KEY (propose_par_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE RESTRICT,
    CONSTRAINT fk_demande_transfert_traitant FOREIGN KEY (traite_par_utilisateur_id)
        REFERENCES utilisateur (id) ON DELETE SET NULL
);

CREATE INDEX idx_demande_transfert_destination ON demande_transfert_eleve (etablissement_destination_id, statut);
CREATE INDEX idx_demande_transfert_origine ON demande_transfert_eleve (etablissement_origine_id);
