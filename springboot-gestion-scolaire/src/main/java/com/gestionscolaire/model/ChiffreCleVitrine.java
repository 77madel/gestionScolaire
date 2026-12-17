package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Compteur clé affiché sur la page d'accueil du site vitrine (ex. "1200+ élèves").
 */
@Entity
@Table(name = "chiffre_cle_vitrine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChiffreCleVitrine extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String libelle;

    @Column(nullable = false)
    private Integer valeur;

    /** Ex. "+" ou "%", affiché juste après la valeur animée. */
    @Column(length = 10)
    private String suffixe;

    @Column(length = 50)
    private String icone;

    @Column(nullable = false)
    private Integer ordre;
}
