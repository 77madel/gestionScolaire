package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Combien d'étudiants ont donné cette note à cette question. */
@Entity
@Table(name = "univ_enquete_compte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompteEnquete extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "enquete_id", nullable = false, updatable = false)
    private UUID enqueteId;

    @Column(name = "ec_code", nullable = false, updatable = false, length = 20)
    private String ecCode;

    @Column(name = "enseignant_id", nullable = false, updatable = false)
    private UUID enseignantId;

    /** Rang dans le questionnaire, à partir de 0. */
    @Column(nullable = false, updatable = false)
    private int question;

    @Column(nullable = false, updatable = false)
    private int note;

    @Column(nullable = false)
    private int nombre;
}
