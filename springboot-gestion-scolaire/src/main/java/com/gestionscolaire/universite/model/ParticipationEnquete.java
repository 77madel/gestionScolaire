package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Un étudiant a donné son avis sur ce cours ; rien ne dit lequel ni quand. */
@Entity
@Table(name = "univ_enquete_participation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParticipationEnquete extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "enquete_id", nullable = false, updatable = false)
    private UUID enqueteId;

    @Column(name = "ec_code", nullable = false, updatable = false, length = 20)
    private String ecCode;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Column(name = "inscription_id", nullable = false, updatable = false)
    private UUID inscriptionId;
}
