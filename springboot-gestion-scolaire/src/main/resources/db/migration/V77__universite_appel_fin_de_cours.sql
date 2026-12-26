-- L'appel se ferme à la fin du cours. Une université peut laisser un délai à ses enseignants ; ensuite, seul le personnel corrige, avec un motif (EF-PRE-04).
ALTER TABLE univ_reglage_presence DROP CONSTRAINT ck_univ_reglage_presence_delai;
UPDATE univ_reglage_presence SET delai_heures = 0;
ALTER TABLE univ_reglage_presence ADD CONSTRAINT ck_univ_reglage_presence_delai CHECK (delai_heures BETWEEN 0 AND 720);
