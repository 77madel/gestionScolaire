package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/** Point fort affiché dans la section "Pourquoi nous choisir ?" du site vitrine. */
@Entity
@Table(name = "atout_vitrine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AtoutVitrine extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String titre;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private Integer ordre;
}
