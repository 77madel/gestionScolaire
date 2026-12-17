package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Témoignage (ancien élève, parent...) affiché sur le site vitrine public.
 */
@Entity
@Table(name = "temoignage_vitrine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TemoignageVitrine extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String nom;

    @Column(length = 100)
    private String promotion;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String citation;

    /** Chemin de stockage relatif (cf. StorageService), null = pas de photo. */
    @Column(length = 255)
    private String photo;

    @Column(nullable = false)
    private Integer ordre;
}
