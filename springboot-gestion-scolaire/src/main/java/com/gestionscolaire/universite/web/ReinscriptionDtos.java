package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.LienGarant;
import com.gestionscolaire.universite.model.StatutInscription;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Objets échangés pour la réinscription en ligne. Montants en francs CFA. */
public final class ReinscriptionDtos {

    private ReinscriptionDtos() {
    }

    // --- Scolarité ---

    public record EtudiantDto(@NotNull UUID eleveId, @NotNull UUID formationId) {
    }

    /** passage : année suivante ; sinon redoublement. */
    public record AutorisationDto(@NotNull UUID anneeId, boolean passage, @NotBlank @Size(max = 500) String decision,
                                  @NotNull LocalDate limite, @NotEmpty @Size(max = 2000) @Valid List<EtudiantDto> etudiants) {
    }

    public record SelectionDto(@NotEmpty @Size(max = 2000) List<@NotNull UUID> ids) {
    }

    /** Étudiant de l'année précédente ; reinscriptionId et la suite sont null tant que rien n'est décidé. */
    public record AttenduDto(UUID eleveId, String matricule, String nom, String prenom, UUID formationId, String formationIntitule,
                             int dernierNiveau, String derniereAnnee, boolean derniereAnneeDuCycle, UUID reinscriptionId,
                             Integer niveau, String decision, LocalDate limite, boolean codeRemis, boolean confirmee,
                             UUID inscriptionId, StatutInscription statutInscription) {
    }

    // --- Étudiant ---

    public record CoordonneesDto(@NotBlank @Size(max = 30) String telephone, @Email @Size(max = 150) String email,
                                 @Size(max = 255) String adresse, @Size(max = 150) String garantNom, LienGarant garantLien,
                                 @Size(max = 30) String garantTelephone) {
    }

    /** statut et verse : null et 0 tant que l'étudiant n'a pas confirmé. */
    public record DossierReinscriptionDto(String universite, String matricule, String nom, String prenom, String annee,
                                          String formation, int niveau, boolean passage, LocalDate limite, boolean ouverte,
                                          CoordonneesDto coordonnees, StatutInscription statut, long montant, long minimum,
                                          long verse) {
    }
}
