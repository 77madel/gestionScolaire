package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.ResultatExamen;

import java.util.UUID;

/** Élève inscrit dans une classe d'examen, avec son résultat s'il est saisi (null sinon). */
public record CandidatExamenDto(UUID eleveId, String matricule, String nom, String prenom, String classe,
                                ResultatExamen resultat) {
}
