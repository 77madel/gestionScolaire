package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Appel fait pour une séance ; ses lignes sont dans Presence. */
@Entity
@Table(name = "univ_appel")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Appel extends EntiteEtablissement {

    @Id
    @Column(name = "seance_id", nullable = false, updatable = false)
    private UUID seanceId;

    /** Augmente à chaque enregistrement : un appel resté hors connexion n'efface pas une correction plus récente. */
    @Column(nullable = false)
    private int version;

    /** Dernier enregistrement. */
    @Column(name = "fait_le", nullable = false)
    private LocalDateTime faitLe;

    @Column(name = "fait_par_id")
    private UUID faitParId;
}
