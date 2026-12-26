package com.gestionscolaire.universite.web;

import com.gestionscolaire.universite.model.AlignementZone;
import com.gestionscolaire.universite.model.EtatDocument;
import com.gestionscolaire.universite.model.MoyenneSur;
import com.gestionscolaire.universite.model.PoliceZone;
import com.gestionscolaire.universite.model.TypeDocument;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Attestations, diplômes, suppléments et registre. */
public final class DiplomeDtos {

    private DiplomeDtos() {
    }

    // --- Règles et modèles ---

    public record MentionDto(@NotBlank @Size(max = 40) String nom, @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal seuil) {
    }

    public record ReglageDiplomeDto(boolean soldeExige, @NotNull @Size(max = 10) List<@NotBlank @Size(max = 80) String> quitus, @NotNull MoyenneSur moyenneSur,
                                    @NotNull @Size(max = 10) List<@Valid @NotNull MentionDto> mentions) {
    }

    /** valideLe absent : texte proposé par DoniSo, que la direction n'a pas encore validé. */
    public record ModeleDto(@NotNull TypeDocument type, @Size(max = 500) String entete, @NotBlank @Size(max = 100) String titre, @NotBlank @Size(max = 3000) String corps,
                            @NotBlank @Size(max = 120) String signataire, @NotBlank @Size(max = 120) String fonction, @Size(max = 120) String secondSignataire,
                            @Size(max = 120) String secondeFonction, boolean paysage, @Valid MaquetteDto maquette,
                            UUID signatureId, UUID secondeSignatureId, String validePar, LocalDateTime valideLe) {
    }

    public record SignatureDto(UUID id) {
    }

    /** Maquette importée. Tailles en millimètres. */
    public record FondDto(UUID id, String nom, BigDecimal largeur, BigDecimal hauteur) {
    }

    /**
     * Textes placés sur une maquette importée ; ils remplacent alors l'en-tête, le titre et le texte du modèle. imprimerFond : faux si les feuilles sont déjà imprimées. fond :
     * rempli par DoniSo.
     */
    public record MaquetteDto(@NotNull UUID fondId, boolean imprimerFond, @NotEmpty @Size(max = 40) List<@NotNull @Valid ZoneDto> zones, FondDto fond) {
    }

    /** Un texte, le QR code ou une signature (1 ou 2 : rang du signataire, 0 sinon), dessinée dans un cadre dont la hauteur vaut 0,4 fois la largeur. x, y et largeur : en millimètres depuis le coin haut gauche. taille : en points. uneLigne : réduire au lieu d'aller à la ligne. */
    public record ZoneDto(boolean qr, @Min(0) @Max(2) int signature, @Size(max = 1000) String texte, @DecimalMin("0") @DecimalMax("500") double x, @DecimalMin("0") @DecimalMax("500") double y,
                          @DecimalMin("5") @DecimalMax("500") double largeur, @DecimalMin("5") @DecimalMax("120") double taille, @NotNull PoliceZone police, boolean gras, boolean italique,
                          @NotNull @Pattern(regexp = "#[0-9a-fA-F]{6}") String couleur, @NotNull AlignementZone alignement, boolean uneLigne) {

        public static final double HAUTEUR_SIGNATURE = 0.4;

        public boolean avecTexte() {
            return !qr && signature == 0;
        }
    }

    /** mots : ce que les modèles peuvent contenir entre accolades. motsMaquette : ce qui s'y ajoute sur une maquette importée. */
    public record ParametresDto(ReglageDiplomeDto reglage, List<ModeleDto> modeles, List<String> mots, List<String> motsMaquette) {
    }

    public record CompetencesDto(@Size(max = 3000) String competences) {
    }

    // --- Dossiers ---

    public record UeDiplomeDto(String code, String intitule, int credits, BigDecimal moyenne) {
    }

    /**
     * reconnuId : semestre acquis ailleurs. source : procès-verbaux ou document qui le prouvent. reconnaissable : aucun échec ici, on peut le reconnaître. blocage : absent si le
     * semestre est acquis.
     */
    public record SemestreDiplomeDto(int semestre, int credits, int requis, BigDecimal moyenne, String source, UUID reconnuId, boolean reconnaissable, String blocage, List<UeDiplomeDto> ues) {
    }

    public record QuitusDto(String service, LocalDateTime donneLe, String par) {
    }

    public record DocumentCourtDto(UUID id, TypeDocument type, String numero) {
    }

    /** bloquants : ce qui empêche d'éditer (EF-DIP-06). documents : ceux qui sont valables. */
    public record CandidatDto(UUID inscriptionId, String matricule, String nom, String prenom, int credits, int requis, BigDecimal moyenne, String mention,
                              List<SemestreDiplomeDto> semestres, List<QuitusDto> quitus, List<String> bloquants, List<DocumentCourtDto> documents) {
    }

    /** modeles : types que la direction a validés. */
    public record CandidatsDto(List<CandidatDto> candidats, List<TypeDocument> modeles, String competences) {
    }

    public record QuitusSaisieDto(@NotEmpty @Size(max = 500) List<@NotNull UUID> inscriptionIds, @NotBlank String service, boolean donne) {
    }

    public record ReconnaissanceDto(@NotEmpty @Size(max = 500) List<@NotNull UUID> inscriptionIds, @NotEmpty @Size(max = 12) List<@NotNull Integer> semestres,
                                    @NotBlank @Size(max = 200) String reference, @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2) BigDecimal moyenne) {
    }

    // --- Documents ---

    public record EditionDto(@NotNull TypeDocument type, @NotEmpty @Size(max = 500) List<@NotNull UUID> inscriptionIds) {
    }

    public record ImpressionDto(@NotEmpty @Size(max = 500) List<@NotNull UUID> documentIds) {
    }

    public record RemiseDto(@NotNull LocalDate le, @NotBlank @Size(max = 150) String a) {
    }

    /** remplace : numéro du document dont celui-ci est le duplicata. motif : pourquoi il ne vaut plus. */
    public record DocumentDto(UUID id, TypeDocument type, String numero, EtatDocument etat, String matricule, String nom, String prenom, String diplome, String formation, String annee,
                              String mention, List<String> signataires, LocalDateTime emisLe, String emisPar, String remplace, LocalDate remisLe, String remisA, String remisPar,
                              String motif, LocalDateTime annuleLe, String annulePar) {
    }

    public record RegistreDto(List<Integer> annees, List<DocumentDto> documents) {
    }

    public record MonDocumentDto(TypeDocument type, String numero, String diplome, String annee, LocalDateTime emisLe, LocalDate remisLe) {
    }

    /** Réponse à un tiers : ni note, ni mention, ni date de naissance. */
    public record DocumentPublicDto(TypeDocument type, EtatDocument etat, String universite, String numero, String nom, String prenom, String diplome, String formation, String annee,
                                    LocalDateTime emisLe) {
    }

    // --- Contenu imprimé : gardé en JSON, ne retirer aucun champ ---

    /** signatureId : absent si le document se signe à la main. */
    public record SignataireDto(String nom, String fonction, UUID signatureId) {
    }

    public record ParcoursDto(String annee, int niveau) {
    }

    /** corps : lignes du modèle, déjà remplies. duplicataDe : numéro du premier document. maquette et valeurs : absents si DoniSo a mis le document en page. */
    public record ContenuDocument(String universite, String entete, String titre, List<String> corps, boolean paysage, List<SignataireDto> signataires, String matricule, String nom,
                                  String prenom, LocalDate dateNaissance, String lieuNaissance, String diplome, String formation, String annee, LocalDate obtenuLe, BigDecimal moyenne,
                                  String mention, int credits, List<SemestreDiplomeDto> semestres, List<ParcoursDto> parcours, String competences, String duplicataDe,
                                  MaquetteDto maquette, Map<String, String> valeurs) {
    }
}
