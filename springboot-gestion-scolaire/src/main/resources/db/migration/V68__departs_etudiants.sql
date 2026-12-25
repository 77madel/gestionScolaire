-- Espace université : sorties, suspensions et réintégrations (EF-DOS-05, EF-DOS-06, PR-09, PR-10).
-- Chaque départ garde son retour : l'historique d'un étudiant reste lisible.

CREATE TABLE univ_depart (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    eleve_id         UUID         NOT NULL,
    type             VARCHAR(10)  NOT NULL,
    motif            VARCHAR(10),
    date_effet       DATE         NOT NULL,
    retour_prevu     DATE,
    decision         VARCHAR(500) NOT NULL,
    saisi_par_id     UUID,
    saisi_le         TIMESTAMP    NOT NULL,
    -- Le compte de l'étudiant a été fermé par ce départ : seul le retour le rouvre.
    compte_ferme     BOOLEAN      NOT NULL DEFAULT FALSE,
    date_retour      DATE,
    retour_decision  VARCHAR(500),
    retour_par_id    UUID,
    CONSTRAINT pk_univ_depart PRIMARY KEY (id),
    CONSTRAINT ck_univ_depart_type CHECK (type = 'SORTIE' AND motif IS NOT NULL AND retour_prevu IS NULL
        OR type = 'SUSPENSION' AND motif IS NULL AND retour_prevu > date_effet),
    CONSTRAINT ck_univ_depart_motif CHECK (motif IN ('ABANDON', 'TRANSFERT', 'EXCLUSION', 'DECES')),
    CONSTRAINT ck_univ_depart_retour CHECK (date_retour >= date_effet),
    CONSTRAINT fk_univ_depart_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_depart_eleve FOREIGN KEY (eleve_id) REFERENCES eleve (id),
    CONSTRAINT fk_univ_depart_saisi_par FOREIGN KEY (saisi_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL,
    CONSTRAINT fk_univ_depart_retour_par FOREIGN KEY (retour_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);

-- Un seul départ en cours par étudiant.
CREATE UNIQUE INDEX uq_univ_depart_en_cours ON univ_depart (eleve_id) WHERE date_retour IS NULL;
CREATE INDEX idx_univ_depart_etablissement ON univ_depart (etablissement_id);

-- Une sortie annule la carte : après une réintégration, il en faut une nouvelle.
ALTER TABLE univ_carte DROP CONSTRAINT ck_univ_carte_etat;
ALTER TABLE univ_carte ADD CONSTRAINT ck_univ_carte_etat CHECK (etat IN ('ACTIVE', 'PERDUE', 'REMPLACEE', 'ANNULEE'));
