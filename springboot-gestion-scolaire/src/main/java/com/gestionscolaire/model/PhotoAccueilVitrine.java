package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/** Une des photos qui défilent dans le bandeau d'accueil du site vitrine. */
@Entity
@Table(name = "photo_accueil_vitrine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PhotoAccueilVitrine extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String chemin;

    @Column(nullable = false)
    private Integer ordre;
}
