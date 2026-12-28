package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** État universitaire d'une année ; libellé et dates restent dans AnneeScolaire. */
@Entity
@Table(name = "univ_annee")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnneeUniversitaire extends EntiteEtablissement {

    @Id
    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EtatAnnee etat;
}
