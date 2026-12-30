package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.StatutDemandeDonnees;
import com.gestionscolaire.model.enums.TypeDemandeDonnees;
import com.gestionscolaire.model.enums.TypeDonneeConservee;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Protection des données dans une école : demandes des familles, durées, incidents, information. */
public final class DonneesEcoleDtos {

    private DonneesEcoleDtos() {
    }

    /** dossier : la famille peut télécharger les données. */
    public record DemandeDonneesDto(UUID id, UUID eleveId, String eleve, String demandeur, boolean papier, TypeDemandeDonnees type, String message, LocalDateTime recueLe, StatutDemandeDonnees statut,
                                    String reponse, LocalDateTime traiteeLe, String traiteePar, boolean dossier) {
    }

    /** message obligatoire, sauf pour voir les données. */
    public record DemandeDonneesSaisieDto(@NotNull TypeDemandeDonnees type, @Size(max = 1000) String message) {
    }

    public record DemandePapierDto(@NotNull UUID eleveId, @NotBlank @Size(max = 150) String demandeur, @NotNull TypeDemandeDonnees type, @Size(max = 1000) String message) {
    }

    public record ReponseDonneesDto(@NotNull Boolean accepte, @NotBlank @Size(max = 1000) String reponse) {
    }

    public record IncidentDonneesDto(UUID id, @NotNull @PastOrPresent LocalDate detecteLe, @NotBlank @Size(max = 2000) String description, @Size(max = 500) String concernes, @Size(max = 2000) String mesures,
                                     @PastOrPresent LocalDate autoriteLe, @PastOrPresent LocalDate famillesLe, @PastOrPresent LocalDate closLe, String enregistrePar) {
    }

    /** mois vide : gardé sans limite. aEffacer : ce que la durée en place effacera la nuit prochaine. */
    public record DureeDto(TypeDonneeConservee type, Integer mois, int moisProposes, long aEffacer) {
    }

    public record DureeSaisieDto(@Min(3) @Max(120) Integer mois) {
    }

    public record InfoDonneesDto(@Size(max = 150) String responsable, @Size(max = 150) String contact, @Size(max = 100) String recepisse, @Size(max = 2000) String complement) {
    }

    /** Page lue par les familles, sans compte. durees : en mois, seulement ce qui s'efface. */
    public record PageDonneesDto(String ecole, String responsable, String contact, String recepisse, String complement, Map<TypeDonneeConservee, Integer> durees) {
    }

    public record DemandesDonneesDto(List<DemandeDonneesDto> attente, List<DemandeDonneesDto> traitees) {
    }
}
