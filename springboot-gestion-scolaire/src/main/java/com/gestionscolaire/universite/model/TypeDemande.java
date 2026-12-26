package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

/** Demande que l'université accepte en ligne, avec son délai et son circuit. */
@Entity
@Table(name = "univ_type_demande")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TypeDemande extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 100)
    private String intitule;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private NatureDemande nature;

    @Column(name = "delai_jours", nullable = false)
    private int delaiJours;

    @Column(nullable = false, length = 60)
    private String circuit;

    /** Document à joindre ; null si rien n'est exigé. */
    @Column(length = 150)
    private String piece;

    @Column(nullable = false)
    private boolean actif;

    public List<ServiceDemande> services() {
        return ServiceDemande.lire(circuit);
    }
}
