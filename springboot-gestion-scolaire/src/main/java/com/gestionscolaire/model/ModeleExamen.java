package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.TypeSessionExamen;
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

import java.util.UUID;

/** Pièces demandées pour un examen, et forme de la liste à envoyer (EXA-02, EXA-03). */
@Entity
@Table(name = "modele_examen")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModeleExamen extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TypeSessionExamen type;

    @Column(nullable = false, length = 200)
    private String titre;

    /** Types de pièces, séparés par des virgules. */
    @Column(nullable = false, length = 300)
    @Builder.Default
    private String pieces =  "";

    @Column(nullable = false)
    @Builder.Default
    private boolean photo =  true;

    @Column(nullable = false)
    private boolean parents;

    @Column(name = "matricule_officiel", nullable = false)
    private boolean matriculeOfficiel;

    /** Colonnes de la liste, en JSON : [{champ, titre, texte}]. */
    @Column(nullable = false)
    private String colonnes;
}
