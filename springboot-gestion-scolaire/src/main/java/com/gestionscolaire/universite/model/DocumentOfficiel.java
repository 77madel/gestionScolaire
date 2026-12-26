package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Ligne du registre : attestation, diplôme ou supplément délivré (EF-DIP-05). */
@Entity
@Table(name = "univ_document_officiel")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentOfficiel extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 12)
    private TypeDocument type;

    @Column(name = "numero", nullable = false, updatable = false, length = 30)
    private String numero;

    /** Tiré au hasard : c'est lui que porte le QR code. */
    @Column(name = "code", nullable = false, updatable = false, length = 14)
    private String code;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "formation_id", nullable = false, updatable = false)
    private UUID formationId;

    /** Tout ce qui est imprimé, en JSON. */
    @Column(name = "contenu", nullable = false, updatable = false)
    private String contenu;

    /** Maquette sur laquelle il est imprimé. */
    @Column(name = "fond_id", updatable = false)
    private UUID fondId;

    /** Signature importée ; absente si le document se signe à la main. */
    @Column(name = "signature_id", updatable = false)
    private UUID signatureId;

    @Column(name = "seconde_signature_id", updatable = false)
    private UUID secondeSignatureId;

    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 10)
    private EtatDocument etat;

    @Column(name = "emis_le", nullable = false, updatable = false)
    private LocalDateTime emisLe;

    @Column(name = "emis_par_id", updatable = false)
    private UUID emisParId;

    /** Document dont celui-ci est le duplicata. */
    @Column(name = "remplace_id", updatable = false)
    private UUID remplaceId;

    /** Pourquoi il a été remplacé ou annulé. */
    @Column(name = "motif", length = 500)
    private String motif;

    @Column(name = "annule_le")
    private LocalDateTime annuleLe;

    @Column(name = "annule_par_id")
    private UUID annuleParId;

    @Column(name = "remis_le")
    private LocalDate remisLe;

    @Column(name = "remis_a", length = 150)
    private String remisA;

    @Column(name = "remis_par_id")
    private UUID remisParId;
}
