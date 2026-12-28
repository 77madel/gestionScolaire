package com.gestionscolaire.universite.model;

import com.gestionscolaire.model.EntiteEtablissement;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Commentaire libre, sans auteur. */
@Entity
@Table(name = "univ_enquete_commentaire")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommentaireEnquete extends EntiteEtablissement {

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

    @Column(nullable = false, updatable = false, length = 1000)
    private String texte;
}
