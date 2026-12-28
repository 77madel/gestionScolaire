package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.MotifDepart;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.TypeDepart;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** Échanges des sorties, suspensions et réintégrations. */
public final class DepartDtos {

    private DepartDtos() {
    }

    /** motif : pour une sortie ; retourPrevu : pour une suspension. */
    public record DepartSaisieDto(@NotNull UUID eleveId, @NotNull TypeDepart type, MotifDepart motif, @NotNull LocalDate dateEffet,
                                  LocalDate retourPrevu, @NotBlank @Size(max = 500) String decision) {
    }

    public record RetourDto(@NotNull LocalDate date, @NotBlank @Size(max = 500) String decision) {
    }

    public record DepartDto(UUID id, String matricule, String nom, String prenom, TypeDepart type, MotifDepart motif, LocalDate dateEffet,
                            LocalDate retourPrevu, String decision, String saisiPar, LocalDate dateRetour, String retourDecision,
                            String retourPar) {
    }

    /** Étudiant trouvé par son matricule ; dateMin : premier jour possible pour son départ, null s'il n'a aucune inscription. */
    public record EtudiantTrouveDto(UUID eleveId, String matricule, String nom, String prenom, Situation situation, String formation,
                                    Integer niveau, String annee, LocalDate dateMin) {
    }
}
