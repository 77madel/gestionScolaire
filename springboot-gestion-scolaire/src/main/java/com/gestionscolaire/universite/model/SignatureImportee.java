package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Signature scannée d'un signataire. Elle ne change jamais ; une nouvelle version est une autre signature. */
@Entity
@Table(name = "univ_signature")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SignatureImportee extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    /** Nom du signataire : cette signature ne sert à personne d'autre. */
    @Column(name = "titulaire", nullable = false, updatable = false, length = 120)
    private String titulaire;

    /** PNG à fond transparent, recadré. */
    @Column(name = "image", nullable = false, updatable = false)
    private byte[] image;

    @Column(name = "depose_par_id", updatable = false)
    private UUID deposeParId;

    @Column(name = "depose_le", nullable = false, updatable = false)
    private LocalDateTime deposeLe;
}
