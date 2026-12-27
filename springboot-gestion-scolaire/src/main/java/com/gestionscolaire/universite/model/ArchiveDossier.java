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

/** Dossier archivé : identité et résultats officiels restent, le reste est effacé (EF-DOS-10). */
@Entity
@Table(name = "univ_archive_dossier")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ArchiveDossier extends EntiteEtablissement {

    @Id
    @Column(name = "eleve_id", nullable = false, updatable = false)
    private UUID eleveId;

    @Column(name = "archive_le", nullable = false)
    private LocalDateTime archiveLe;

    @Column(name = "archive_par_id")
    private UUID archiveParId;
}
