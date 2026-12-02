-- Rôle plateforme SUPER_ADMIN (au-dessus des établissements) - seul habilité à déclencher,
-- lister et télécharger les sauvegardes de la base partagée (cf. docs/MULTI_ETABLISSEMENT.md).
-- Rattaché au premier établissement existant pour satisfaire la contrainte NOT NULL/FK sur
-- etablissement_id (posée en V32) : ce rattachement n'a pas de sens métier, UtilisateurServiceImpl
-- empêche ce compte d'apparaître dans la gestion des utilisateurs d'un établissement.

ALTER TABLE utilisateur DROP CONSTRAINT ck_utilisateur_role;
ALTER TABLE utilisateur ADD CONSTRAINT ck_utilisateur_role CHECK (role IN
    ('ADMINISTRATEUR', 'SECRETARIAT', 'RESPONSABLE_PEDAGOGIQUE', 'ENSEIGNANT', 'PARENT', 'ELEVE', 'SUPER_ADMIN'));

INSERT INTO utilisateur (id, nom, prenom, login, mot_de_passe_hash, role, statut_actif, date_creation, etablissement_id)
SELECT 'ffffffff-ffff-ffff-ffff-ffffffffffff', 'Super', 'Admin', 'super.admin',
       '$2b$10$QByaXiYKMFODmuYRgEP4x.jL.DsDKuG1ov7kWvzOQBnPh6wh4rWhC', 'SUPER_ADMIN', TRUE, now(), id
FROM etablissement
ORDER BY id
LIMIT 1;
