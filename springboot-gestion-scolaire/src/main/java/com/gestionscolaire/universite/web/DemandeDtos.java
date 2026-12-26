package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.NatureDemande;
import com.gestionscolaire.universite.model.ServiceDemande;
import com.gestionscolaire.universite.model.StatutDemande;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Demandes et réclamations des étudiants. */
public final class DemandeDtos {

    private DemandeDtos() {
    }

    // --- Réglages ---

    /** id absent : nouveau type. La nature d'un type existant ne change plus. utilise : des demandes le portent, il se désactive sans se supprimer. */
    public record TypeDemandeDto(UUID id, @NotBlank @Size(max = 100) String intitule, @NotNull NatureDemande nature, @NotNull @Min(1) @Max(180) Integer delaiJours,
                                 @NotEmpty @Size(max = 4) List<@NotNull ServiceDemande> circuit, @Size(max = 150) String piece, boolean actif, boolean utilise) {
    }

    public record ReglageDemandeDto(@NotNull @Min(1) @Max(365) Integer contestationJours, @NotNull @Min(1) @Max(90) Integer remonteeJours,
                                    @NotNull @Size(max = 30) List<@Valid @NotNull TypeDemandeDto> types) {
    }

    // --- Suivi ---

    /** L'avis (favorable, commentaire, par) reste interne : l'étudiant voit seulement où en est sa demande. */
    public record EtapeDto(ServiceDemande service, boolean faite, boolean enCours, Boolean favorable, String commentaire, String par, LocalDateTime le) {
    }

    /** aTraiter : la personne connectée peut répondre. aDecider : sa réponse clôt la demande, sinon c'est un avis. anneeId, ecId : cours contesté. */
    public record DemandeDto(UUID id, String numero, String type, NatureDemande nature, String matricule, String etudiant, String formation, StatutDemande statut,
                             String message, String cible, String nomFichier, LocalDateTime deposeeLe, LocalDate echeance, boolean enRetard, boolean remontee,
                             List<EtapeDto> etapes, String reponse, String nomReponse, String closePar, LocalDateTime closeLe, boolean aTraiter, boolean aDecider,
                             UUID anneeId, UUID ecId) {
    }

    public record AvisSaisieDto(@NotNull Boolean favorable, @Size(max = 1000) String commentaire) {
    }

    // --- Étudiant ---

    public record NoteContestableDto(UUID ecId, String intitule, BigDecimal moyenne, boolean contestee) {
    }

    /** limite : dernier jour pour contester ; ouverte : faux une fois ce jour passé (EF-REC-02). */
    public record ResultatContestableDto(UUID pvId, String annee, int semestre, int session, LocalDate limite, boolean ouverte, List<NoteContestableDto> notes) {
    }

    public record FormationCibleDto(UUID id, String intitule) {
    }

    public record MesDemandesDto(List<TypeDemandeDto> types, List<ResultatContestableDto> resultats, List<FormationCibleDto> formations, List<DemandeDto> demandes) {
    }

    /** Selon la nature : pvId et ecId, formationId, ou etablissementAccueil. */
    public record DemandeSaisieDto(@NotNull UUID typeId, @NotBlank @Size(max = 2000) String message, UUID pvId, UUID ecId, UUID formationId,
                                   @Size(max = 150) String etablissementAccueil) {
    }
}
