package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Heure, salles et anonymat d'une épreuve (EF-EVA-02 et 04) ; ses salles, surveillants et places sont à part. */
@Entity
@Table(name = "univ_examen")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganisationExamen extends EntiteEtablissement {

    @Id
    @Column(name = "evaluation_id", nullable = false, updatable = false)
    private UUID evaluationId;

    @Column(name = "debut", nullable = false)
    private LocalDateTime debut;

    @Column(name = "fin", nullable = false)
    private LocalDateTime fin;

    /** Le correcteur ne voit que des numéros de copie. */
    @Column(name = "anonyme", nullable = false)
    private boolean anonyme;

    /** Levée de l'anonymat, au verrouillage des notes. */
    @Column(name = "leve_le")
    private LocalDateTime leveLe;

    /** Envoi des convocations. */
    @Column(name = "publie_le")
    private LocalDateTime publieLe;

    /** Vrai tant que les noms doivent rester cachés au correcteur. */
    public boolean cacheLesNoms() {
        return anonyme && leveLe == null;
    }
}
