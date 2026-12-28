package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Nationalité tenue par la scolarité ; à défaut, celle de la candidature fait foi. */
@Entity
@Table(name = "univ_etat_civil")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EtatCivil extends EntiteEtablissement {

    @Id
    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(nullable = false, length = 60)
    private String nationalite;
}
