package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * Filière/série (ex. Scientifique, Littéraire) permettant de distinguer, au sein
 * d'un même niveau, des classes avec des matières/volumes horaires différents - cf. CLS-04.
 */
@Entity
@Table(name = "filiere")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Filiere extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, length = 60)
    private String libelle;

    @Column(length = 10)
    private String code;
}
