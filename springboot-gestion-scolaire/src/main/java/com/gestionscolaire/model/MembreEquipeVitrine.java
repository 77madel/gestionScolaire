package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Membre de l'équipe de direction présenté sur le site vitrine public.
 */
@Entity
@Table(name = "membre_equipe_vitrine")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MembreEquipeVitrine extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 150)
    private String nom;

    @Column(nullable = false, length = 150)
    private String fonction;

    /** Chemin de stockage relatif (cf. StorageService), null = pas de photo. */
    @Column(length = 255)
    private String photo;

    @Column(nullable = false)
    private Integer ordre;
}
