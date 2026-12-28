package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Membre du jury, en plus du président. */
@Entity
@Table(name = "univ_jury_membre")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JuryMembre extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "jury_id", nullable = false, updatable = false)
    private UUID juryId;

    @Column(name = "utilisateur_id", nullable = false, updatable = false)
    private UUID utilisateurId;
}
