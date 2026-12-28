package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.TypeImport;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Objets échangés pour l'import de classeurs. */
public final class ImportDto {

    private ImportDto() {
    }

    /** numero : ligne dans Excel ; motif : raison du rejet, null si la ligne est acceptée. */
    public record LigneDto(int numero, String libelle, String motif) {
    }

    /** importId : null pour un simple contrôle, ou si aucune ligne n'a été écrite. */
    public record RapportDto(UUID importId, int acceptees, int rejetees, List<LigneDto> lignes) {
    }

    public record LotDto(UUID id, TypeImport type, String fichier, int lignes, String importePar, LocalDateTime importeLe) {
    }
}
