-- Espace université : import de classeurs (EF-INS-08, EF-ADM-08, PR-08) et candidature en ligne (EF-ADM-02).

-- Un lot par import validé : il peut être annulé en bloc tant que rien n'en dépend.
CREATE TABLE univ_import (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    etablissement_id UUID         NOT NULL,
    type             VARCHAR(15)  NOT NULL,
    annee_id         UUID         NOT NULL,
    campagne_id      UUID,
    fichier          VARCHAR(255) NOT NULL,
    lignes           INTEGER      NOT NULL,
    importe_par_id   UUID,
    importe_le       TIMESTAMP    NOT NULL,
    CONSTRAINT pk_univ_import PRIMARY KEY (id),
    CONSTRAINT ck_univ_import_type CHECK (type IN ('CANDIDATS', 'INSCRIPTIONS')),
    CONSTRAINT ck_univ_import_campagne CHECK ((type = 'CANDIDATS') = (campagne_id IS NOT NULL)),
    CONSTRAINT fk_univ_import_etablissement FOREIGN KEY (etablissement_id) REFERENCES etablissement (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_import_annee FOREIGN KEY (annee_id) REFERENCES annee_scolaire (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_import_campagne FOREIGN KEY (campagne_id) REFERENCES univ_campagne (id) ON DELETE CASCADE,
    CONSTRAINT fk_univ_import_par FOREIGN KEY (importe_par_id) REFERENCES utilisateur (id) ON DELETE SET NULL
);
CREATE INDEX idx_univ_import_annee ON univ_import (annee_id);

-- Fermé par défaut : une campagne n'apparaît au public que si l'université le décide.
ALTER TABLE univ_campagne ADD COLUMN en_ligne BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE univ_candidature
    ADD COLUMN import_id       UUID,
    -- Dossier ouvert par le candidat lui-même ; il y revient avec son numéro et un code, dont seule l'empreinte est gardée.
    ADD COLUMN en_ligne        BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN code_empreinte  VARCHAR(64),
    ADD COLUMN creee_le        TIMESTAMP,
    ADD CONSTRAINT ck_univ_candidature_en_ligne CHECK (NOT en_ligne OR code_empreinte IS NOT NULL),
    ADD CONSTRAINT fk_univ_candidature_import FOREIGN KEY (import_id) REFERENCES univ_import (id) ON DELETE SET NULL;
CREATE INDEX idx_univ_candidature_import ON univ_candidature (import_id);

ALTER TABLE univ_inscription
    ADD COLUMN import_id    UUID,
    -- L'import a aussi créé le dossier de l'étudiant : annuler l'import le retire.
    ADD COLUMN eleve_cree   BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT fk_univ_inscription_import FOREIGN KEY (import_id) REFERENCES univ_import (id) ON DELETE SET NULL;
CREATE INDEX idx_univ_inscription_import ON univ_inscription (import_id);
