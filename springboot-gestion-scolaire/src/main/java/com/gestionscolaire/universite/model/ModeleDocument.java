package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Texte d'un type de document, validé par la direction (EF-DIP-02). */
@Entity
@Table(name = "univ_modele_document")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModeleDocument extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 12)
    private TypeDocument type;

    /** Ministère, devise... au-dessus du titre. */
    @Column(name = "entete", length = 500)
    private String entete;

    @Column(name = "titre", nullable = false, length = 100)
    private String titre;

    /** Lignes centrées, avec des mots entre accolades que DoniSo remplace. */
    @Column(name = "corps", nullable = false, length = 3000)
    private String corps;

    @Column(name = "signataire", nullable = false, length = 120)
    private String signataire;

    @Column(name = "fonction", nullable = false, length = 120)
    private String fonction;

    @Column(name = "second_signataire", length = 120)
    private String secondSignataire;

    @Column(name = "seconde_fonction", length = 120)
    private String secondeFonction;

    @Column(name = "paysage", nullable = false)
    private boolean paysage;

    /** Maquette importée ; absente si DoniSo met le document en page. */
    @Column(name = "fond_id")
    private UUID fondId;

    /** Place des textes sur la maquette, en JSON. */
    @Column(name = "maquette")
    private String maquette;

    /** Signature importée ; absente si le document se signe à la main. */
    @Column(name = "signature_id")
    private UUID signatureId;

    @Column(name = "seconde_signature_id")
    private UUID secondeSignatureId;

    @Column(name = "valide_par_id")
    private UUID valideParId;

    @Column(name = "valide_le", nullable = false)
    private LocalDateTime valideLe;
}
