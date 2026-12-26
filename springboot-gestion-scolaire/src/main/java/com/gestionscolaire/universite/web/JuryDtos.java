package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.DecisionJury;
import com.gestionscolaire.universite.model.StatutJury;
import com.gestionscolaire.universite.web.EvaluationDtos.ReglesEvaluationDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatDto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Jurys, procès-verbaux et relevés de notes. */
public final class JuryDtos {

    private JuryDtos() {
    }

    // --- Constitution ---

    public record CompteDto(UUID id, String nom, String role) {
    }

    public record JurySaisieDto(@NotNull UUID anneeId, @NotNull UUID formationId, @NotNull @Min(1) @Max(12) Integer semestre, @NotNull @Min(1) @Max(2) Integer session,
                                @NotNull UUID presidentId, @NotEmpty @Size(max = 30) List<@NotNull UUID> membreIds) {
    }

    /** motif : décision qui a rouvert le PV précédent. enVigueur : faux pour un PV remplacé. */
    public record PvResumeDto(UUID id, String numero, int version, LocalDateTime signeLe, String signePar, String motif, boolean enVigueur,
                              LocalDateTime publicationLe, boolean publie) {
    }

    /** id absent : le jury n'est pas constitué. manques : ce qui empêche d'ouvrir (EF-JUR-02). siege, preside : la personne connectée. */
    public record JuryDto(UUID id, UUID anneeId, UUID formationId, String annee, String formation, int semestre, int session, StatutJury statut,
                          UUID presidentId, String president, List<UUID> membreIds, List<String> membres, boolean siege, boolean preside, String motifReouverture,
                          List<String> manques, List<PvResumeDto> pvs) {
    }

    public record JurysDto(List<JuryDto> jurys, List<CompteDto> comptes) {
    }

    // --- Délibération ---

    public record PointsDto(UUID ueId, String ue, BigDecimal points, String motif, String accordePar) {
    }

    /**
     * seuil : moyenne qu'il faut à une UE pour être acquise. proposee : absente si des notes manquent. decision : absente tant que le jury n'a rien décidé. manquants : crédits qui manquent
     * dans la formation, avec les semestres déjà jugés.
     */
    public record EtudiantJuryDto(UUID inscriptionId, String matricule, String nom, String prenom, int niveau, ResultatDto resultat, BigDecimal seuil, List<PointsDto> points,
                                  int manquants, int detteMax, DecisionJury proposee, List<DecisionJury> possibles, DecisionJury decision, String motif) {
    }

    /** regles : celles de la formation, point de départ d'une simulation. */
    public record DeliberationDto(JuryDto jury, ReglesEvaluationDto regles, List<EtudiantJuryDto> etudiants) {
    }

    /** points à 0 : on les retire. */
    public record PointsSaisieDto(@NotNull UUID inscriptionId, @NotNull UUID ueId, @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal points,
                                  @Size(max = 500) String motif) {
    }

    public record DecisionSaisieDto(@NotNull UUID inscriptionId, @NotNull DecisionJury decision, @Size(max = 500) String motif) {
    }

    /** Un étudiant dont le résultat changerait. */
    public record EffetDto(UUID inscriptionId, String nom, BigDecimal moyenneAvant, BigDecimal moyenneApres, int creditsAvant, int creditsApres, DecisionJury avant, DecisionJury apres) {
    }

    public record SimulationDto(int etudiants, List<EffetDto> effets) {
    }

    public record MotifDto(@NotBlank @Size(max = 500) String motif) {
    }

    /** le absent : tout de suite. */
    public record PublicationDto(LocalDateTime le) {
    }

    // --- Procès-verbal : gardé en JSON, ne retirer aucun champ ---

    public record EntetePvDto(String universite, String formation, String annee, int semestre, int session, LocalDateTime ouvertLe, String president, List<String> membres,
                              List<String> regles) {
    }

    public record LignePvDto(UUID inscriptionId, String matricule, String nom, String prenom, ResultatDto resultat, List<PointsDto> points, int manquants,
                             DecisionJury proposee, DecisionJury decision, String motif) {
    }

    public record PvDto(PvResumeDto pv, EntetePvDto entete, List<LignePvDto> lignes) {
    }

    public record MonResultatDto(String annee, String formation, int semestre, int session, ResultatDto resultat, DecisionJury decision) {
    }

    // --- Relevés ---

    /** annee : relevé des deux semestres de l'année d'études, au lieu du seul semestre du PV. inscriptionIds vide : tout le PV. */
    public record RelevesSaisieDto(@NotNull UUID pvId, boolean annee, @NotNull @Size(max = 500) List<@NotNull UUID> inscriptionIds) {
    }

    /** semestre absent : relevé de l'année. valide : faux si le PV a été remplacé depuis. */
    public record VerificationDto(boolean valide, String universite, String numero, String nom, String prenom, String formation, String annee, Integer semestre, LocalDateTime emisLe) {
    }
}
