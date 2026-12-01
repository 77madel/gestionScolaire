-- La contrainte initiale (V1) n'incluait pas EN_ATTENTE_PASSAGE, pourtant un statut légitime de
-- l'énumération StatutScolarite (décision de passage/redoublement validée par l'administration,
-- mais réinscription pas encore validée). Sans ce correctif, la validation d'une décision de fin
-- d'année échoue en base alors qu'elle est parfaitement valide côté application.
ALTER TABLE eleve DROP CONSTRAINT ck_eleve_statut_scolarite;

ALTER TABLE eleve ADD CONSTRAINT ck_eleve_statut_scolarite CHECK (statut_scolarite IN
    ('ACTIF', 'EN_ATTENTE_DECISION', 'EN_ATTENTE_PASSAGE', 'REDOUBLANT', 'SORTI'));
