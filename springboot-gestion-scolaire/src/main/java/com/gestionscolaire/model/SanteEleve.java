package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Informations d'urgence et besoins liés à un handicap : les textes sont chiffrés (INS-14). */
@Entity
@Table(name = "sante_eleve")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SanteEleve extends EntiteEtablissement {

    @Id
    @Column(name = "eleve_id", updatable = false, nullable = false)
    private UUID eleveId;

    @Column(name = "informations_urgence")
    private String informationsUrgence;

    @Column(name = "besoins_particuliers")
    private String besoinsParticuliers;

    @Column(name = "contact_urgence")
    private String contactUrgence;

    @Column(name = "modifie_le", nullable = false)
    private LocalDateTime modifieLe;
}
