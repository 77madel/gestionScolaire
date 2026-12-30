package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Ce que l'école dit aux familles sur leurs données (DCP-02). */
@Entity
@Table(name = "reglage_donnees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageDonnees {

    @Id
    @Column(name = "etablissement_id", updatable = false, nullable = false)
    private UUID etablissementId;

    @Column(length = 150)
    private String responsable;

    @Column(length = 150)
    private String contact;

    @Column(length = 100)
    private String recepisse;

    @Column(length = 2000)
    private String complement;
}
