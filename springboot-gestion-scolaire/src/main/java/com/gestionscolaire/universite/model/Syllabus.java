package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Programme détaillé d'un EC (EF-MAQ-09). */
@Entity
@Table(name = "univ_syllabus")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class Syllabus extends EntiteEtablissement {

    @Id
    @Column(name = "ec_id", updatable = false, nullable = false)
    private UUID ecId;

    @Column(columnDefinition = "TEXT")
    private String objectifs;

    @Column(columnDefinition = "TEXT")
    private String plan;

    @Column(columnDefinition = "TEXT")
    private String evaluation;

    @Column(columnDefinition = "TEXT")
    private String bibliographie;

    @Column(name = "modifie_le", nullable = false)
    private LocalDateTime modifieLe;

    @Column(name = "modifie_par_id")
    private UUID modifieParId;

    public boolean vide() {
        return objectifs == null && plan == null && evaluation == null && bibliographie == null;
    }
}
