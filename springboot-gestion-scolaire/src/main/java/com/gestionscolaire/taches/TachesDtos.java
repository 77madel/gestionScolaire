package com.gestionscolaire.taches;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

final class TachesDtos {

    private TachesDtos() {
    }

    /** reussie et derniereLe vides : pas encore passée. */
    record TacheDto(TacheAuto code, String groupe, String libelle, String description, String quand, String lien, boolean active, LocalDateTime arreteeLe, String arreteePar,
                    LocalDateTime derniereLe, Boolean reussie, String erreur, List<EchecDto> echecs) {
    }

    /** Un jour où la tâche a échoué au moins une fois. */
    record EchecDto(LocalDate jour, int nombre, boolean repriseReussie, String erreur) {
    }

    record ActivationDto(@NotNull Boolean active) {
    }
}
