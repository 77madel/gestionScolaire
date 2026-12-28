package com.gestionscolaire.universite.web;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.universite.model.ChampIdentite;
import com.gestionscolaire.universite.model.LienGarant;
import com.gestionscolaire.universite.model.MotifDepart;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutFusion;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeDepart;
import com.gestionscolaire.universite.model.TypeDocument;
import com.gestionscolaire.universite.model.TypeSanction;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Échanges du dossier de l'étudiant (EF-DOS-01, 02, 07 à 10). */
public final class DossierDtos {

    private DossierDtos() {
    }

    // --- Dossier ---

    /** formation, niveau, annee : ceux de la dernière inscription, ou null. */
    public record DossierResumeDto(UUID id, String matricule, String nom, String prenom, LocalDate dateNaissance, Situation situation, boolean archive, String formation, Integer niveau, String annee) {
    }

    public record PageDossiersDto(List<DossierResumeDto> dossiers, long total, int pages) {
    }

    public record IdentiteDto(String nom, String prenom, LocalDate dateNaissance, String lieuNaissance, Sexe sexe, String nationalite, String adresse, String telephone, String email) {
    }

    /** active : l'étudiant a choisi son mot de passe. */
    public record CompteDossierDto(String login, String email, boolean ouvert, boolean active) {
    }

    public record GarantDossierDto(String nom, LienGarant lien, String telephone, String email, boolean compte) {
    }

    /** Diplôme qui a donné accès à l'université. */
    public record ParcoursDto(String candidature, String diplome, String numero, String serie, Integer annee, String mention) {
    }

    public record InscriptionDossierDto(UUID id, String annee, String formation, int niveau, StatutInscription statut, LocalDate date) {
    }

    public record DepartDossierDto(TypeDepart type, MotifDepart motif, LocalDate dateEffet, LocalDate retourPrevu, LocalDate dateRetour, String decision) {
    }

    /** departs : null sans le droit de les voir. anciensMatricules : ceux des dossiers réunis à celui-ci. */
    public record DossierDto(UUID id, String matricule, Situation situation, LocalDateTime archiveLe, boolean photo, IdentiteDto identite, CompteDossierDto compte, List<GarantDossierDto> garants,
                             List<ParcoursDto> parcours, List<InscriptionDossierDto> inscriptions, List<DepartDossierDto> departs, List<String> anciensMatricules, boolean pieceIdentite) {
    }

    public record DocumentDossierDto(TypeDocument type, String numero, String diplome, String annee, LocalDateTime emisLe, LocalDate remisLe) {
    }

    // --- Identité ---

    /** pieceId : pièce du dossier qui prouve le changement. */
    public record IdentiteSaisieDto(@NotBlank @Size(max = 100) String nom, @NotBlank @Size(max = 100) String prenom, @NotNull @Past LocalDate dateNaissance, @Size(max = 100) String lieuNaissance,
                                    @NotNull Sexe sexe, @NotBlank @Size(max = 300) String motif, UUID pieceId) {
    }

    public record ContactsSaisieDto(@Size(max = 60) String nationalite, @Size(max = 255) String adresse, @Size(max = 30) String telephone, @Email @Size(max = 150) String email) {
    }

    public record CompteSaisieDto(@NotBlank @Email @Size(max = 150) String email) {
    }

    /** pieceId : null si la pièce a été retirée, piece garde son nom. */
    public record ModificationDto(LocalDateTime le, ChampIdentite champ, String ancienne, String nouvelle, String motif, UUID pieceId, String piece, String auteur) {
    }

    // --- Pièces ---

    public enum EtatValidite {
        SANS_FIN, VALABLE, BIENTOT, EXPIREE, REMPLACEE
    }

    /** candidature : pièce déposée à l'admission, qui ne se change plus ici. */
    public record PieceDossierDto(UUID id, String libelle, String nomFichier, LocalDate valableJusquAu, EtatValidite etat, LocalDateTime deposeeLe, String deposeePar, boolean candidature) {
    }

    public record PieceARenouvelerDto(UUID id, UUID eleveId, String matricule, String etudiant, String telephone, String libelle, LocalDate valableJusquAu, EtatValidite etat, LocalDateTime rappeleeLe) {
    }

    /** jusquAu : null si la pièce n'expire pas. */
    public record ValiditeDto(LocalDate jusquAu) {
    }

    // --- Sanctions ---

    public record SanctionSaisieDto(@NotNull UUID eleveId, @NotNull TypeSanction type, @Size(max = 100) String precision, @NotBlank @Size(max = 100) String instance, @NotNull @PastOrPresent LocalDate decideeLe,
                                    @NotBlank @Size(max = 1000) String faits, @NotBlank @Size(max = 1000) String decision, LocalDate debut, LocalDate fin) {
    }

    public record SanctionDto(UUID id, UUID eleveId, String matricule, String etudiant, TypeSanction type, String precision, String instance, LocalDate decideeLe, String faits, String decision, LocalDate debut,
                              LocalDate fin, String nomFichier, LocalDateTime saisieLe, String saisiePar, LocalDateTime annuleeLe, String annuleePar, String annulationMotif) {
    }

    public record MotifDto(@NotBlank @Size(max = 500) String motif) {
    }

    // --- Doublons ---

    public record DossierCompareDto(UUID id, String matricule, String nom, String prenom, LocalDate dateNaissance, String telephone, List<String> inscriptions, long verse, boolean compte) {
    }

    /** raisons : ce que les deux dossiers ont en commun. */
    public record RessemblanceDto(DossierCompareDto premier, DossierCompareDto second, List<String> raisons) {
    }

    /** garde et doublon : null quand le dossier n'est plus lisible, les matricules restent. */
    public record FusionDto(UUID id, StatutFusion statut, String gardeMatricule, String doubleMatricule, String doubleNom, DossierCompareDto garde, DossierCompareDto doublon, String motif, LocalDateTime proposeeLe,
                            String proposeePar, LocalDateTime decideeLe, String decideePar, String decisionMotif) {
    }

    public record DoublonsDto(List<RessemblanceDto> ressemblances, List<FusionDto> fusions) {
    }

    public record FusionSaisieDto(@NotBlank @Size(max = 20) String gardeMatricule, @NotBlank @Size(max = 20) String doubleMatricule, @NotBlank @Size(max = 500) String motif) {
    }

    // --- Archivage ---

    public record DossierEchuDto(UUID eleveId, String matricule, String nom, String prenom, Situation situation, LocalDate derniereActivite) {
    }

    public record DossierArchiveDto(UUID eleveId, String matricule, String nom, String prenom, LocalDateTime archiveLe, String archivePar) {
    }

    public record ArchivesDto(int conservationAnnees, List<DossierEchuDto> echus, List<DossierArchiveDto> archives) {
    }

    public record ArchivageDto(@NotEmpty @Size(max = 500) List<@NotNull UUID> eleveIds) {
    }

    public record ReglageDossierDto(boolean pieceIdentite, @Min(1) @Max(180) int alerteJours, @Min(1) @Max(50) int conservationAnnees,
                                    @Size(max = 150) String responsableDonnees, @Size(max = 150) String contactDonnees,
                                    @Size(max = 80) String recepisseApdp, @Size(max = 2000) String complementDonnees) {
    }

    public record ConfidentialiteDto(String universite, String responsable, String contact, String recepisse, int conservationAnnees, String complement) {
    }
}
