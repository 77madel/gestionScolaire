package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Partenaire de l'établissement affiché sur le site vitrine public.
 */
@Entity
@Table(name = "partenaire_vitrine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartenaireVitrine extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String nom;

    /** Chemin de stockage relatif (cf. StorageService), null = pas de logo. */
    @Column(length = 255)
    private String logo;

    @Column(name = "lien_site_web", length = 500)
    private String lienSiteWeb;

    @Column(nullable = false)
    private Integer ordre;
}
