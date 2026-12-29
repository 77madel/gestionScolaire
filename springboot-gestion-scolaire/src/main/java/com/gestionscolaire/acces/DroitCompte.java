package com.gestionscolaire.acces;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Droit ouvert ou fermé à une seule personne. */
@Entity
@Table(name = "ecole_droit_compte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DroitCompte extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "utilisateur_id", nullable = false)
    private UUID utilisateurId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private DroitEcole droit;

    @Column(nullable = false)
    private boolean ouvert;

    /** Dernier jour compris ; null : sans fin. */
    @Column(name = "jusqu_au")
    private LocalDate jusquAu;

    @Column(nullable = false, length = 300)
    private String motif;

    @Column(name = "accorde_par_id")
    private UUID accordeParId;

    @Column(name = "accorde_le", nullable = false)
    private LocalDateTime accordeLe;

    public boolean enCours() {
        return jusquAu == null || !jusquAu.isBefore(LocalDate.now());
    }
}
