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

/** Changement d'une donnée d'identité ou de contact (EF-DOS-02). */
@Entity
@Table(name = "univ_modification_identite")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModificationIdentite extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private ChampIdentite champ;

    @Column(updatable = false)
    private String ancienne;

    @Column(updatable = false)
    private String nouvelle;

    @Column(updatable = false, length = 300)
    private String motif;

    @Column(name = "piece_id", updatable = false)
    private UUID pieceId;

    /** Reste lisible après la suppression de la pièce. */
    @Column(name = "piece_libelle", updatable = false, length = 100)
    private String pieceLibelle;

    @Column(name = "auteur_id", updatable = false)
    private UUID auteurId;

    @Column(name = "modifie_le", nullable = false, updatable = false)
    private LocalDateTime modifieLe;
}
