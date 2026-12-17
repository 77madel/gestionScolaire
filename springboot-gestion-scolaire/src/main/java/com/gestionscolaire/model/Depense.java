package com.gestionscolaire.model;

import com.gestionscolaire.model.enums.CategorieDepense;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Une dépense de l'établissement (salaire, facture, fourniture, entretien...) - cf. signalement
 * "pas de partie dédiée aux dépenses, seulement les paiements reçus des élèves".
 */
@Entity
@Table(name = "depense")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Depense extends EntiteEtablissement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "annee_scolaire_id", nullable = false)
    private AnneeScolaire anneeScolaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategorieDepense categorie;

    @Column(nullable = false, length = 200)
    private String libelle;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal montant;

    @Column(name = "date_depense", nullable = false)
    private LocalDate dateDepense;

    /** Fournisseur ou bénéficiaire du paiement (ex. nom de l'employé, nom du fournisseur). */
    @Column(length = 150)
    private String beneficiaire;

    @Column(name = "chemin_justificatif", length = 255)
    private String cheminJustificatif;

    @Column(name = "nom_fichier_justificatif", length = 255)
    private String nomFichierJustificatif;
}
