-- L'etablissement d'origine n'avait aucun moyen d'annuler une demande de transfert envoyee par
-- erreur ou devenue sans objet, tant qu'elle reste EN_ATTENTE - ajoute le statut ANNULEE...
ALTER TABLE demande_transfert_eleve DROP CONSTRAINT ck_demande_transfert_statut;
ALTER TABLE demande_transfert_eleve ADD CONSTRAINT ck_demande_transfert_statut
    CHECK (statut IN ('EN_ATTENTE', 'ACCEPTEE', 'REFUSEE', 'ANNULEE'));
