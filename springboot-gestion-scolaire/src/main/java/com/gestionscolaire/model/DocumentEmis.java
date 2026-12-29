package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeDocumentScolaire;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Registre des documents délivrés. Le texte imprimé est gardé : une copie reste identique des années plus tard. */
@Entity
@Table(name = "document_emis")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentEmis extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TypeDocumentScolaire type;

    @Column(nullable = false, length = 30)
    private String numero;

    /** Porté par le QR code. */
    @Column(name = "code_verification", nullable = false, length = 40)
    private String codeVerification;

    /** Vide pour une liste de classe. */
    @Column(name = "eleve_id")
    private UUID eleveId;

    @Column(name = "classe_id")
    private UUID classeId;

    @Column(name = "annee_scolaire_id")
    private UUID anneeScolaireId;

    /** Nom de l'élève ou de la classe. */
    @Column(nullable = false, length = 220)
    private String objet;

    /** ContenuDocument, en JSON. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String contenu;

    @Column(nullable = false)
    private int impressions;

    @Column(name = "emis_le", nullable = false)
    private LocalDateTime emisLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "emis_par_id")
    private Utilisateur emisPar;

    @Column(name = "annule_le")
    private LocalDateTime annuleLe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "annule_par_id")
    private Utilisateur annulePar;

    @Column(name = "annule_motif", length = 255)
    private String annuleMotif;
}
