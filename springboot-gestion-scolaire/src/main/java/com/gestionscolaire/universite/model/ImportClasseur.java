package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Import validé par un agent ; ses lignes gardent sa référence pour être annulées en bloc (PR-08). */
@Entity
@Table(name = "univ_import")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImportClasseur extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 15)
    private TypeImport type;

    @Column(name = "annee_id", nullable = false, updatable = false)
    private UUID anneeId;

    @Column(name = "campagne_id", updatable = false)
    private UUID campagneId;

    @Column(nullable = false, updatable = false, length = 255)
    private String fichier;

    /** Nombre de lignes réellement écrites. */
    @Column(nullable = false)
    private int lignes;

    @Column(name = "importe_par_id", updatable = false)
    private UUID importeParId;

    @Column(name = "importe_le", nullable = false, updatable = false)
    private LocalDateTime importeLe;
}
