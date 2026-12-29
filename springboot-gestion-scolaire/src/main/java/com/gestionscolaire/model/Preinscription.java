package com.gestionscolaire.model;

import jakarta.persistence.*;
import lombok.*;

import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutPreinscription;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Demande déposée en ligne par une famille, à vérifier par le secrétariat (INS-09). */
@Entity
@Table(name = "preinscription")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Preinscription extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    private String numero;
    @Column(name = "code_empreinte")
    private String codeEmpreinte;
    private String nom;
    private String prenom;
    @Column(name = "date_naissance")
    private LocalDate dateNaissance;
    @Column(name = "naissance_approximative")
    private boolean naissanceApproximative;
    @Column(name = "lieu_naissance")
    private String lieuNaissance;
    @Enumerated(EnumType.STRING)
    private Sexe sexe;
    private String nationalite;
    @Column(name = "nom_pere")
    private String nomPere;
    @Column(name = "nom_mere")
    private String nomMere;
    private String adresse;
    private String commune;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "niveau_id")
    private Niveau niveau;
    @Column(name = "etablissement_origine")
    private String etablissementOrigine;
    @Column(name = "tuteur_nom")
    private String tuteurNom;
    @Column(name = "tuteur_prenom")
    private String tuteurPrenom;
    @Column(name = "tuteur_lien")
    private String tuteurLien;
    @Column(name = "tuteur_telephone")
    private String tuteurTelephone;
    @Column(name = "tuteur_whatsapp")
    private String tuteurWhatsapp;
    @Column(name = "tuteur_email")
    private String tuteurEmail;
    @Column(name = "tuteur_langue")
    private String tuteurLangue;
    @Column(name = "accord_photo")
    private boolean accordPhoto;
    @Enumerated(EnumType.STRING)
    private StatutPreinscription statut;
    private String motif;
    @Column(name = "deposee_le")
    private LocalDateTime deposeeLe;
    @Column(name = "traitee_le")
    private LocalDateTime traiteeLe;
    @Column(name = "traitee_par_id")
    private UUID traiteeParId;
    @Column(name = "inscription_id")
    private UUID inscriptionId;
}
