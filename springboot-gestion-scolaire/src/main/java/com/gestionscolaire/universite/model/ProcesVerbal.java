package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** PV signé : il garde les textes et les nombres du jour de la signature (EF-JUR-08). */
@Entity
@Table(name = "univ_pv")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcesVerbal extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "jury_id", nullable = false, updatable = false)
    private UUID juryId;

    @Column(name = "version", nullable = false, updatable = false)
    private int version;

    @Column(name = "numero", nullable = false, updatable = false, length = 30)
    private String numero;

    /** Jury, semestre et règles, en JSON. */
    @Column(name = "entete", nullable = false, updatable = false)
    private String entete;

    /** Décision qui a rouvert la délibération précédente. */
    @Column(name = "motif", updatable = false, length = 500)
    private String motif;

    @Column(name = "signe_le", nullable = false, updatable = false)
    private LocalDateTime signeLe;

    @Column(name = "signe_par_id", updatable = false)
    private UUID signeParId;

    /** Faux dès que la délibération est rouverte. */
    @Column(name = "en_vigueur", nullable = false)
    private boolean enVigueur;

    /** Les étudiants voient leurs résultats à partir de ce moment. */
    @Column(name = "publication_le")
    private LocalDateTime publicationLe;

    @Column(name = "prevenus", nullable = false)
    private boolean prevenus;

    /** Vrai quand les étudiants voient ce PV (EF-JUR-09, RG-EVA-11). */
    public boolean estPublie() {
        return enVigueur && publicationLe != null && !publicationLe.isAfter(LocalDateTime.now());
    }
}
