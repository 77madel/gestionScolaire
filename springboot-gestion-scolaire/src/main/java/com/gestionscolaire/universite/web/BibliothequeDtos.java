package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.Diffusion;
import com.gestionscolaire.universite.model.EtatExemplaire;
import com.gestionscolaire.universite.model.GenreOuvrage;
import com.gestionscolaire.universite.model.ProfilLecteur;
import com.gestionscolaire.universite.model.StatutReservation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Échanges de la bibliothèque (EF-BIB). */
public final class BibliothequeDtos {

    private BibliothequeDtos() {
    }

    public record ReglageBibliothequeDto(@NotNull @Min(0) @Max(50) Integer quotaEtudiant, @NotNull @Min(1) @Max(365) Integer dureeEtudiant,
                                         @NotNull @Min(0) @Max(10) Integer prolongationsEtudiant, @NotNull @Min(0) @Max(50) Integer quotaEnseignant,
                                         @NotNull @Min(1) @Max(365) Integer dureeEnseignant, @NotNull @Min(0) @Max(10) Integer prolongationsEnseignant,
                                         @NotNull @Min(0) @Max(20) Integer reservations, @NotNull @Min(1) @Max(30) Integer miseDeCoteJours,
                                         @NotNull @Min(1) @Max(30) Integer rappelAvantJours, @NotNull @Min(1) @Max(60) Integer relanceJours, boolean retardBloque) {
    }

    // --- Catalogue ---

    /**
     * exemplaires : ceux en service. prochainRetour : quand tout est sorti. telechargeable : pour la personne connectée.
     * soutenu : mémoire soutenu dans DoniSo.
     */
    public record OuvrageDto(UUID id, GenreOuvrage genre, String titre, String auteurs, String sujets, String cote, String editeur, Integer annee, String isbn, String resume,
                             boolean surPlace, String lien, String nomFichier, boolean telechargeable, Diffusion diffusion, boolean soutenu, boolean archive,
                             int exemplaires, int disponibles, LocalDate prochainRetour, int enAttente) {
    }

    public record CatalogueDto(long total, int parPage, List<OuvrageDto> ouvrages) {
    }

    public record OuvrageSaisieDto(@NotNull GenreOuvrage genre, @NotBlank @Size(max = 300) String titre, @NotBlank @Size(max = 300) String auteurs, @Size(max = 500) String sujets,
                                   @NotBlank @Size(max = 50) String cote, @Size(max = 150) String editeur, @Min(1400) @Max(2200) Integer annee, @Size(max = 25) String isbn,
                                   @Size(max = 3000) String resume, boolean surPlace,
                                   @Size(max = 500) @Pattern(regexp = "|https?://\\S+", message = "L'adresse commence par http:// ou https://.") String lien, Diffusion diffusion) {
    }

    /** code : celui de l'étiquette ; absent, DoniSo en donne un à chaque exemplaire. */
    public record AjoutExemplairesDto(@NotNull @Min(1) @Max(50) Integer nombre, @Size(max = 40) String code) {
    }

    public record ExemplaireDto(UUID id, String code, EtatExemplaire etat, PretDto pret, ReservationDto miseDeCote) {
    }

    public record OuvrageDetailDto(OuvrageDto ouvrage, List<ExemplaireDto> exemplaires, List<ReservationDto> reservations) {
    }

    public record MemoireACataloguerDto(UUID id, String theme, String auteur, Integer annee, Diffusion diffusion, LocalDateTime transmisLe) {
    }

    public record CatalogageMemoireDto(@NotBlank @Size(max = 50) String cote, @Size(max = 500) String sujets) {
    }

    public record DiffusionDto(@NotNull Diffusion diffusion, @NotBlank @Size(max = 500) String motif) {
    }

    // --- Prêts ---

    /** compte : sans lui, les rappels n'arrivent pas au lecteur. */
    public record LecteurCourtDto(ProfilLecteur profil, UUID id, String nom, String matricule, boolean compte) {
    }

    /** refusProlongation : pourquoi ce prêt ne se prolonge pas ; absent quand il le peut, ou dans une liste générale. */
    public record PretDto(UUID id, UUID ouvrageId, String titre, String cote, String code, LecteurCourtDto lecteur, LocalDateTime sortiLe, LocalDate echeance, int prolongations,
                          long joursDeRetard, LocalDate rappeleLe, LocalDateTime perduLe, LocalDateTime renduLe, String observation, String refusProlongation) {
    }

    /** rang : place dans l'attente ; absent quand l'exemplaire est mis de côté. */
    public record ReservationDto(UUID id, UUID ouvrageId, String titre, String cote, LecteurCourtDto lecteur, LocalDateTime demandeeLe, StatutReservation statut, Integer rang,
                                 String code, LocalDate jusquAu) {
    }

    /** service : nom du quitus de la bibliothèque dans les règles des diplômes ; absent s'il n'est pas demandé. */
    public record QuitusLecteurDto(String service, LocalDateTime donneLe) {
    }

    /** empechement : pourquoi ce lecteur ne peut rien emprunter. */
    public record LecteurDto(LecteurCourtDto lecteur, String detail, String empechement, int quota, List<PretDto> prets, List<PretDto> rendus, List<ReservationDto> reservations,
                             QuitusLecteurDto quitus) {
    }

    public record PretSaisieDto(@NotBlank @Size(max = 40) String code, @NotNull ProfilLecteur profil, @NotNull UUID lecteurId) {
    }

    public record RetourSaisieDto(@NotBlank @Size(max = 40) String code) {
    }

    /** misDeCotePour : lecteur qui attendait ce livre. */
    public record RetourDto(PretDto pret, ReservationDto misDeCotePour) {
    }

    public record ReglementDto(@NotBlank @Size(max = 500) String observation) {
    }

    public record ReservationSaisieDto(@NotNull UUID ouvrageId) {
    }

    public record ReservationGuichetDto(@NotBlank @Size(max = 30) String matricule) {
    }

    public record SuiviBibliothequeDto(List<PretDto> prets, List<ReservationDto> reservations) {
    }
}
