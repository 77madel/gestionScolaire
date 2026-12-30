package com.gestionscolaire.dto;

import com.gestionscolaire.model.enums.EtatRemise;
import com.gestionscolaire.model.enums.StatutBulletin;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Bulletins des écoles, de la vérification des notes à leur remise. */
public final class BulletinsDtos {

    private BulletinsDtos() {
    }

    /** Où en est une classe. retenus : vide pour qui ne doit pas voir la situation des familles (règle 27). */
    public record AvancementDto(UUID classeId, String classe, int eleves, int notesAttendues, int notesSaisies, int brouillons, int controles, int publies, Integer retenus) {
    }

    /** bloquante : il faut un motif pour publier quand même (règle 12). */
    public record AnomalieDto(String type, UUID matiereId, String matiere, String texte, boolean bloquante) {
    }

    public record BulletinResumeDto(UUID id, UUID eleveId, String matricule, String eleve, BigDecimal moyenne, Integer rang, boolean exAequo, String mention, boolean mentionChoisie, String appreciation,
                                    BigDecimal conduite, BigDecimal heuresAbsence, Integer retards, BigDecimal moyenneAnnuelle, StatutBulletin statut, int version, LocalDateTime publieLe,
                                    int matieresSansNote, EtatRemise remise, BigDecimal montantDu) {
    }

    /** sansBulletin : élèves de la classe pour qui rien n'est encore calculé. conseil : la personne peut écrire l'avis du conseil. */
    public record MatiereChoixDto(UUID id, String libelle) {
    }

    /** conseil : la personne écrit pour le conseil de classe. matieres : celles dont elle écrit les appréciations. */
    public record ClasseBulletinsDto(String classe, String periode, List<MatiereChoixDto> matieres, int bareme, int sansBulletin, BigDecimal moyenneClasse, BigDecimal moyenneMax, BigDecimal moyenneMin, boolean conseil, List<AnomalieDto> anomalies,
                                     List<BulletinResumeDto> bulletins) {
    }

    /** Un bulletin dans la vie scolaire d'un élève. */
    public record HistoriqueBulletinDto(UUID periodeId, String periode, String annee, String classe, int bareme, BulletinResumeDto bulletin) {
    }

    public record LigneBulletinDto(UUID id, UUID matiereId, String matiere, String enseignant, BigDecimal noteClasse, BigDecimal noteComposition, BigDecimal moyenne, BigDecimal coefficient, BigDecimal total,
                                   Integer rang, String appreciation) {
    }

    /** Appréciations d'une matière pour toute une classe. */
    public record AppreciationDto(UUID ligneId, UUID eleveId, String eleve, BigDecimal moyenne, String texte, boolean modifiable) {
    }

    public record AppreciationSaisieDto(@NotNull UUID ligneId, @Size(max = 255) String texte) {
    }

    public record AppreciationsSaisieDto(@NotEmpty @Size(max = 300) List<@NotNull @Valid AppreciationSaisieDto> appreciations) {
    }

    /** mention vide : celle des seuils de l'école ; « AUCUNE » : pas de mention. */
    public record ConseilDto(@Size(max = 600) String appreciation, @Size(max = 60) String mention) {
    }

    /** eleves vide : toute la classe. motif : demandé si des matières n'ont pas de note. */
    public record PublicationDto(@NotNull UUID classeId, @NotNull UUID periodeId, @Size(max = 300) List<UUID> eleves, @Size(max = 255) String motif) {
    }

    public record PublicationFaiteDto(int publies, int retenus, int sansResponsable) {
    }

    public record CalculNiveauDto(UUID classeId, String classe, int calcules, String erreur) {
    }

    public record ReglagesBulletinDto(boolean zeroAbsenceNonJustifiee, @NotNull @DecimalMin("0.5") @DecimalMax("20") BigDecimal ecartInhabituel, boolean relancesEnseignants,
                                      @DecimalMin("0") @DecimalMax("20") BigDecimal seuilTableauHonneur, boolean afficherRangMatiere, boolean retenueImpayes, @Min(1) @Max(90) int lienJours) {
    }

    // --- Remise aux familles ---

    /** Ce que la famille voit. disponible faux : le bulletin attend. montantDu : seulement pour qui paie les frais (règle 24). */
    public record BulletinFamilleDto(UUID id, String periode, String annee, boolean disponible, int bareme, BigDecimal moyenne, BigDecimal moyenneAnnuelle, Integer rang, String mention, int version, LocalDateTime publieLe,
                                     BigDecimal montantDu, LocalDateTime confirmeLe) {
    }

    /** suivi : EN_ATTENTE, ENVOYE, RECU, OUVERT, CONFIRME, ECHEC, ESSAI, RETENU, SANS_ADRESSE ou PAPIER. */
    public record EnvoiBulletinDto(UUID bulletinId, String eleve, UUID tuteurId, String responsable, String telephone, String canal, String suivi, String erreur, LocalDateTime le) {
    }

    public record RemisePapierDto(@NotEmpty @Size(max = 300) List<@NotNull UUID> bulletins) {
    }

    public record RetenuDto(UUID bulletinId, UUID eleveId, String eleve, String classe, String periode, BigDecimal montantDu, LocalDateTime publieLe, String responsable, String telephone) {
    }

    public record LiberationDto(@NotBlank @Size(max = 255) String motif) {
    }

    /** Résultat d'une action sur plusieurs bulletins. */
    public record NombreDto(int nombre) {
    }

    /** Page ouverte par le lien reçu : rien sur l'élève tant que le code n'est pas donné. */
    public record LienBulletinDto(String ecole, String numeroMasque, boolean codeEnvoye) {
    }

    public record CodeDto(@NotBlank @Pattern(regexp = "\\d{6}", message = "Le code a six chiffres.") String code) {
    }

    /** acces : à présenter pour télécharger ou confirmer, pendant quelques minutes. */
    public record BulletinOuvertDto(String acces, String eleve, String periode, LocalDate publieLe, boolean confirme) {
    }
}
