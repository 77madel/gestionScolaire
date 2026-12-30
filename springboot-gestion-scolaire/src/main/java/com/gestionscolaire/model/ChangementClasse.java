package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Passage d'un élève d'une classe à une autre en cours d'année (CLS-03). */
@Entity
@Table(name = "changement_classe")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChangementClasse extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inscription_id", nullable = false)
    private Inscription inscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ancienne_classe_id", nullable = false)
    private Classe ancienneClasse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "nouvelle_classe_id", nullable = false)
    private Classe nouvelleClasse;

    @Column(name = "date_effet", nullable = false)
    private LocalDate dateEffet;

    private String motif;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decide_par_id")
    private Utilisateur decidePar;

    @Column(name = "enregistre_le", nullable = false)
    private LocalDateTime enregistreLe;
}
