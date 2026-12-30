-- « Fonctionnaire » ne tenait pas dans la colonne : l'enregistrement d'un enseignant fonctionnaire échouait.
ALTER TABLE enseignant ALTER COLUMN type_personnel TYPE VARCHAR(20);
