package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import com.gestionscolaire.model.enums.Sexe;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Dossier d'un candidat ; seuls le nom et le prénom sont exigés tant qu'il est en brouillon. */
@Entity
@Table(name = "univ_candidature")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Candidature extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "campagne_id", nullable = false, updatable = false)
    private UUID campagneId;

    @Column(nullable = false, updatable = false, length = 20)
    private String numero;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private StatutCandidature statut;

    /** Le candidat est déjà étudiant, ou l'est devenu à son inscription. */
    @Column(name = "eleve_id")
    private UUID eleveId;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(name = "date_naissance")
    private LocalDate dateNaissance;

    @Column(name = "lieu_naissance", length = 100)
    private String lieuNaissance;

    @Enumerated(EnumType.STRING)
    @Column(length = 5)
    private Sexe sexe;

    @Column(length = 60)
    private String nationalite;

    @Column(length = 20)
    private String telephone;

    @Column(length = 150)
    private String email;

    @Column(length = 255)
    private String adresse;

    @Column(name = "garant_nom", length = 150)
    private String garantNom;

    @Enumerated(EnumType.STRING)
    @Column(name = "garant_lien", length = 20)
    private LienGarant garantLien;

    @Column(name = "garant_telephone", length = 20)
    private String garantTelephone;

    @Column(length = 80)
    private String diplome;

    @Column(name = "diplome_numero", length = 60)
    private String diplomeNumero;

    @Column(name = "diplome_serie", length = 80)
    private String diplomeSerie;

    @Column(name = "diplome_annee")
    private Integer diplomeAnnee;

    @Column(name = "diplome_mention", length = 40)
    private String diplomeMention;

    @Column(name = "diplome_moyenne")
    private BigDecimal diplomeMoyenne;

    @Column(name = "motif_decision", length = 500)
    private String motifDecision;

    /** Décision d'équivalence, exigée pour une entrée au-delà de la première année (PR-07). */
    @Column(length = 500)
    private String equivalence;

    @Column(name = "credits_reconnus")
    private Integer creditsReconnus;

    @Column(name = "creee_par_id", updatable = false)
    private UUID creeeParId;

    @Column(name = "decidee_par_id")
    private UUID decideeParId;

    @Column(name = "decidee_le")
    private LocalDateTime decideeLe;

    @Column(name = "notifiee_le")
    private LocalDateTime notifieeLe;

    /** Import qui a créé ce brouillon, null pour une saisie. */
    @Column(name = "import_id", updatable = false)
    private UUID importId;

    /** Dossier ouvert par le candidat lui-même. */
    @Column(name = "en_ligne", nullable = false, updatable = false)
    private boolean enLigne;

    /** Empreinte du code d'accès du candidat ; le code lui-même n'est jamais gardé. */
    @Column(name = "code_empreinte", length = 64)
    private String codeEmpreinte;

    @Column(name = "creee_le", updatable = false)
    private LocalDateTime creeeLe;
}
