package com.gestionscolaire.universite.model;

import java.util.UUID;

/** Ce qu'un enseignant met dans un cours, pour les étudiants d'une séance, d'un groupe, ou pour tous. */
public interface ContenuCours {

    UUID getId();

    UUID getEtablissementId();

    UUID getAnneeId();

    String getEcCode();

    UUID getGroupeId();

    UUID getSeanceId();

    UUID getAuteurId();
}
