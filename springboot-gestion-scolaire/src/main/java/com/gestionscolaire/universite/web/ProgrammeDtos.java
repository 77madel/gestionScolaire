package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.NatureEquivalence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Programmes détaillés des EC (EF-MAQ-09) et équivalences (EF-ADM-10). */
public final class ProgrammeDtos {

    private ProgrammeDtos() {
    }

    // --- Programme détaillé ---

    /** poidsControleContinu et poidsExamen : ceux qui servent au calcul des notes, en %. */
    public record SyllabusDto(UUID ecId, String code, String intitule, String formation, String ue, int semestre, int credits, BigDecimal coefficient,
                              int heuresCm, int heuresTd, int heuresTp, int heuresTpe, int poidsControleContinu, int poidsExamen,
                              String objectifs, String plan, String evaluation, String bibliographie,
                              LocalDateTime modifieLe, String modifiePar, boolean modifiable) {
    }

    /** Tout vide : le programme est retiré. */
    public record SyllabusSaisieDto(@Size(max = 5000) String objectifs, @Size(max = 10000) String plan,
                                    @Size(max = 5000) String evaluation, @Size(max = 5000) String bibliographie) {
    }

    // --- Équivalences ---

    public record UeReconnueDto(UUID id, String code, String intitule, int semestre, int credits, BigDecimal moyenne) {
    }

    /** credits : somme des crédits des UE reconnues. */
    public record EquivalenceDto(UUID id, NatureEquivalence nature, String origine, String reference, LocalDate decideeLe, String commentaire, String nomFichier,
                                 LocalDateTime saisieLe, String saisiePar, int credits, List<UeReconnueDto> ues) {
    }

    public record UePossibleDto(UUID ueId, String code, String intitule, int semestre, int credits) {
    }

    /** decision et creditsAnnonces : ce qu'a prévu la commission d'admission. possibles : UE qui peuvent encore être reconnues. */
    public record EquivalencesDto(String decision, Integer creditsAnnonces, int credits, List<EquivalenceDto> equivalences, List<UePossibleDto> possibles) {
    }

    public record UeSaisieDto(@NotNull UUID ueId, @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal moyenne) {
    }

    public record EquivalenceSaisieDto(@NotNull UUID inscriptionId, @NotBlank @Size(max = 200) String origine, @NotBlank @Size(max = 200) String reference,
                                       @NotNull @PastOrPresent LocalDate decideeLe, @Size(max = 500) String commentaire,
                                       @NotEmpty @Size(max = 120) List<@NotNull @Valid UeSaisieDto> ues) {
    }
}
