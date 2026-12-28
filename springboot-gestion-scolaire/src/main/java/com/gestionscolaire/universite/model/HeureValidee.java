package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Contrôle d'une séance faite : validée, puis approuvée par une autre personne (EF-ENS-06). */
@Entity
@Table(name = "univ_heure_validee")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HeureValidee extends EntiteEtablissement {

    @Id
    @Column(name = "seance_id", nullable = false, updatable = false)
    private UUID seanceId;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    @Column(name = "validee_le", nullable = false)
    private LocalDateTime valideeLe;

    @Column(name = "validee_par_id")
    private UUID valideeParId;

    @Column(name = "approuvee_le")
    private LocalDateTime approuveeLe;

    @Column(name = "approuvee_par_id")
    private UUID approuveeParId;
}
