package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.ProfilEtablissement;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Paramètres généraux de l'établissement (table à une seule ligne en pratique).
 */
@Entity
@Table(name = "etablissement")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Etablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String nom;

    /**
     * Profil choisi à la création (cycles que l'établissement peut ouvrir). Non modifiable dès
     * qu'une inscription existe - cf. EtablissementService.changerProfil.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProfilEtablissement profil;

    @Column(length = 255)
    private String logo;

    @Column(length = 255)
    private String adresse;

    @Column(length = 20)
    private String telephone;

    @Column(length = 150)
    private String email;

    @Column(length = 255)
    private String cachet;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "annee_scolaire_active_id")
    private AnneeScolaire anneeScolaireActive;

    // --- Paramétrage visuel de la carte élève (propre à l'établissement) ---

    @Column(name = "carte_couleur_primaire", nullable = false, length = 7)
    @Builder.Default
    private String carteCouleurPrimaire = "#0B2545";

    @Column(name = "carte_couleur_secondaire", nullable = false, length = 7)
    @Builder.Default
    private String carteCouleurSecondaire = "#C9A227";

    @Column(name = "carte_titre", nullable = false, length = 80)
    @Builder.Default
    private String carteTitre = "Carte officielle d'identité scolaire";

    @Column(name = "carte_pied_de_page", nullable = false, length = 120)
    @Builder.Default
    private String cartePiedDePage = "ASSIDUITÉ • RESPECT • DISCIPLINE • EXCELLENCE";

    @Column(name = "carte_afficher_photo", nullable = false)
    @Builder.Default
    private boolean carteAfficherPhoto = true;

    @Column(name = "carte_afficher_qr_code", nullable = false)
    @Builder.Default
    private boolean carteAfficherQrCode = true;

    /** Moyenne générale minimale (/20) pour proposer un passage en fin d'année - cf. INS-09. */
    @Column(name = "seuil_passage", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal seuilPassage = new BigDecimal("10.00");

    /** De ce seuil (/20) jusqu'au seuil de passage, le cas est laissé au conseil. */
    @Column(name = "seuil_examen_conseil", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal seuilExamenConseil = new BigDecimal("9.00");

    // --- Paramétrage du calcul des bulletins (propre à l'établissement) ---

    @Column(name = "bulletin_decimales_moyenne", nullable = false)
    @Builder.Default
    private Integer bulletinDecimalesMoyenne = 2;

    @Column(name = "bulletin_afficher_rang", nullable = false)
    @Builder.Default
    private boolean bulletinAfficherRang = true;

    @Column(name = "bulletin_afficher_assiduite", nullable = false)
    @Builder.Default
    private boolean bulletinAfficherAssiduite = true;

    /** Moyenne générale à partir de laquelle la mention "Félicitations" est attribuée automatiquement (null = désactivé). */
    @Column(name = "bulletin_seuil_felicitations", precision = 4, scale = 2)
    private BigDecimal bulletinSeuilFelicitations;

    /** Moyenne générale à partir de laquelle la mention "Encouragements" est attribuée automatiquement (null = désactivé). */
    @Column(name = "bulletin_seuil_encouragements", precision = 4, scale = 2)
    private BigDecimal bulletinSeuilEncouragements;

    /** Moyenne générale en-dessous de laquelle la mention "Avertissement" est attribuée automatiquement (null = désactivé). */
    @Column(name = "bulletin_seuil_avertissement", precision = 4, scale = 2)
    private BigDecimal bulletinSeuilAvertissement;

    // --- Paramétrage du poids des devoirs/examens et de la note de conduite ---

    /** Poids de la note de classe (moyenne des devoirs) au 2nd cycle et au lycée. */
    @Column(name = "bulletin_coef_devoir", nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal bulletinCoefDevoir = new BigDecimal("1.0");

    /** Poids de la composition (ou de l'examen) au 2nd cycle et au lycée. */
    @Column(name = "bulletin_coef_examen", nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal bulletinCoefExamen = new BigDecimal("2.0");

    /** Les mêmes poids au 1er cycle du fondamental, où seules les compositions comptent par défaut. */
    @Column(name = "bulletin_coef_classe_cycle1", nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal bulletinCoefClasseCycle1 = BigDecimal.ZERO;

    @Column(name = "bulletin_coef_composition_cycle1", nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal bulletinCoefCompositionCycle1 = BigDecimal.ONE;

    /** Poids de la note de conduite dans la moyenne générale du bulletin (0 = ne compte pas). */
    @Column(name = "bulletin_coef_conduite", nullable = false, precision = 3, scale = 1)
    @Builder.Default
    private BigDecimal bulletinCoefConduite = new BigDecimal("1.0");

    /** Note de conduite de départ (/20) avant pénalités. */
    @Column(name = "bulletin_conduite_note_base", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal bulletinConduiteNoteBase = new BigDecimal("18.00");

    /** Pénalité retirée à la note de conduite par absence non justifiée ou incident disciplinaire sur la période. */
    @Column(name = "bulletin_conduite_penalite", nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal bulletinConduitePenalite = new BigDecimal("2.00");

    // --- Seuils d'alerte d'assiduité (propres à l'établissement) - cf. ABS-05 ---

    /** Nombre d'absences non justifiées sur une période à partir duquel une alerte est levée pour un élève. */
    @Column(name = "seuil_alerte_absences_non_justifiees", nullable = false)
    @Builder.Default
    private Integer seuilAlerteAbsencesNonJustifiees = 3;

    /** Nombre de retards non justifiés sur une période à partir duquel une alerte est levée pour un élève. */
    @Column(name = "seuil_alerte_retards_non_justifies", nullable = false)
    @Builder.Default
    private Integer seuilAlerteRetardsNonJustifies = 3;

    /** Minutes sans activité avant déconnexion automatique de l'interface (étape 7, plan profils). */
    @Column(name = "delai_inactivite_minutes", nullable = false)
    @Builder.Default
    private Integer delaiInactiviteMinutes = DELAI_INACTIVITE_DEFAUT_MINUTES;

    public static final int DELAI_INACTIVITE_DEFAUT_MINUTES = 15;

    /**
     * Deux périodes d'une même année scolaire peuvent-elles se chevaucher ? Refusé par défaut ;
     * réglable par l'établissement depuis l'écran Périodes (cf. V60).
     */
    @Column(name = "periodes_chevauchement_autorise", nullable = false)
    @Builder.Default
    private boolean periodesChevauchementAutorise = false;

    /**
     * Modèle de lettre d'avertissement pour absences répétées (null = modèle générique par défaut).
     * Placeholders disponibles : {eleve}, {classe}, {absencesNonJustifiees}, {retardsNonJustifies},
     * {debut}, {fin} - cf. ABS-08.
     */
    @Column(name = "lettre_avertissement_modele", columnDefinition = "TEXT")
    private String lettreAvertissementModele;

    // --- Maquette PDF personnalisée du bulletin ---

    /** Chemin de stockage du PDF de maquette chargé par l'établissement (null = mise en page générique). */
    @Column(name = "bulletin_maquette_pdf", length = 255)
    private String bulletinMaquettePdf;

    /** Positions (JSON) de chaque champ à écrire par-dessus la maquette - cf. MaquetteBulletinConfig. */
    @Column(name = "bulletin_maquette_positions", columnDefinition = "TEXT")
    private String bulletinMaquettePositions;

    // --- Contenu du site vitrine public (propre à l'établissement) - cf. plan "site vitrine
    // éditable", modifiable par ADMINISTRATEUR et SECRETARIAT via un endpoint dédié
    // (EtablissementController.mettreAJourVitrine), distinct du PUT général ci-dessus réservé
    // ADMIN/SUPER_ADMIN. Les listes (campus, équipe, témoignages, partenaires, chiffres clés)
    // sont des entités séparées - cf. VitrineController.

    @Column(name = "vitrine_slogan", length = 200)
    private String vitrineSlogan;

    @Column(name = "vitrine_horaires", length = 150)
    private String vitrineHoraires;

    @Column(name = "vitrine_facebook", length = 255)
    private String vitrineFacebook;

    @Column(name = "vitrine_linkedin", length = 255)
    private String vitrineLinkedin;

    @Column(name = "vitrine_x", length = 255)
    private String vitrineX;

    @Column(name = "vitrine_instagram", length = 255)
    private String vitrineInstagram;

    @Column(name = "vitrine_whatsapp", length = 50)
    private String vitrineWhatsapp;

    /** Permet de désactiver la vitrine publique sans supprimer son contenu. */
    @Column(name = "vitrine_active", nullable = false)
    @Builder.Default
    private boolean vitrineActive = true;

    // --- Apparence du site vitrine (cf. V44__site_vitrine_design.sql) ---

    @Column(name = "vitrine_hero_titre", length = 150)
    private String vitrineHeroTitre;

    /** Petite ligne en couleur d'accent au-dessus du titre d'accueil. */
    @Column(name = "vitrine_hero_accroche", length = 200)
    private String vitrineHeroAccroche;

    /** Texte de présentation (section "Pourquoi nous choisir" et pied de page). */
    @Column(name = "vitrine_a_propos", columnDefinition = "TEXT")
    private String vitrineAPropos;

    @Column(name = "vitrine_couleur_primaire", length = 7)
    private String vitrineCouleurPrimaire;

    @Column(name = "vitrine_couleur_accent", length = 7)
    private String vitrineCouleurAccent;

    // Chemins relatifs dans le stockage - cf. VitrineServiceImpl.uploaderImage.
    @Column(name = "vitrine_image_hero", length = 255)
    private String vitrineImageHero;

    @Column(name = "vitrine_image_a_propos_1", length = 255)
    private String vitrineImageAPropos1;

    @Column(name = "vitrine_image_a_propos_2", length = 255)
    private String vitrineImageAPropos2;

    @Column(name = "vitrine_image_cta", length = 255)
    private String vitrineImageCta;

    /** Désactivé = tous les comptes de cet établissement sont bloqués à la connexion - cf. CustomUserDetailsService. */
    @Column(name = "statut_actif", nullable = false)
    @Builder.Default
    private boolean statutActif = true;

    @Column(name = "date_creation", nullable = false)
    @Builder.Default
    private java.time.LocalDateTime dateCreation = java.time.LocalDateTime.now();
}
