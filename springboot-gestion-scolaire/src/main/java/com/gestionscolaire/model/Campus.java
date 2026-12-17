package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Un site/campus de l'établissement, affiché sur le site vitrine public.
 */
@Entity
@Table(name = "campus_vitrine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Campus extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String nom;

    @Column(length = 255)
    private String adresse;

    @Column(length = 20)
    private String telephone;

    @Column(name = "lien_google_maps", length = 500)
    private String lienGoogleMaps;

    @Column(nullable = false)
    private Integer ordre;
}
