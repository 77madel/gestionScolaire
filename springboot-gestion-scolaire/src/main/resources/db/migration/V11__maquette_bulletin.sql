-- ----------------------------------------------------------------------------
-- Maquette PDF personnalisée du bulletin : l'établissement peut charger son
-- propre fichier déjà mis en page, et configurer où chaque donnée (élève,
-- moyenne, tableau des matières...) doit s'écrire par-dessus (coordonnées en
-- points PDF). Si aucune maquette n'est chargée, la mise en page générique
-- existante (BulletinPdfGenerator.generer) continue d'être utilisée.
-- ----------------------------------------------------------------------------
ALTER TABLE etablissement
    ADD COLUMN bulletin_maquette_pdf       VARCHAR(255) NULL,
    ADD COLUMN bulletin_maquette_positions TEXT NULL;
