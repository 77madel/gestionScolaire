package com.gestionscolaire.universite.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.List;
import java.util.UUID;

/** Règles des frais et des paiements, fixées par la direction. */
@Entity
@Table(name = "univ_reglage_finance")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReglageFinance {

    @Id
    @Column(name = "etablissement_id", nullable = false, updatable = false)
    private UUID etablissementId;

    /** Un statut d'étudiant par ligne : chacun peut avoir ses frais. */
    @Column(nullable = false, length = 1000)
    @Builder.Default
    private String statuts = Tarif.NORMAL;

    /** Les espèces ne sont reçues que dans une caisse ouverte. */
    @Column(name = "caisse_exigee", nullable = false)
    @Builder.Default
    private boolean caisseExigee = true;

    @Column(name = "relance_auto", nullable = false)
    private boolean relanceAuto;

    /** Jours laissés après l'échéance avant la première relance. */
    @Column(name = "relance_delai", nullable = false)
    @Builder.Default
    private int relanceDelai = 3;

    /** Jours entre deux relances. */
    @Column(name = "relance_frequence", nullable = false)
    @Builder.Default
    private int relanceFrequence = 15;

    @Column(name = "relance_objet", nullable = false, length = 150)
    @Builder.Default
    private String relanceObjet = "Frais de scolarité à régler";

    @Column(name = "relance_texte", nullable = false, length = 2000)
    @Builder.Default
    private String relanceTexte = """
            Bonjour {prenom} {nom},

            Il reste {retard} FCFA à régler depuis le {echeance} pour {formation}, année {annee}.
            Si vous avez déjà payé, présentez votre reçu à la scolarité.

            {universite}""";

    /** Codes du plan SYSCOHADA proposés au départ ; chaque université met les siens. */
    @Column(nullable = false, length = 10)
    @Builder.Default
    private String journal = "ENC";

    @Column(name = "compte_etudiants", nullable = false, length = 20)
    @Builder.Default
    private String compteEtudiants = "411";

    @Column(name = "compte_especes", nullable = false, length = 20)
    @Builder.Default
    private String compteEspeces = "571";

    @Column(name = "compte_mobile_money", nullable = false, length = 20)
    @Builder.Default
    private String compteMobileMoney = "552";

    @Column(name = "compte_virement", nullable = false, length = 20)
    @Builder.Default
    private String compteVirement = "521";

    @Column(name = "compte_cheque", nullable = false, length = 20)
    @Builder.Default
    private String compteCheque = "513";

    public List<String> listeStatuts() {
        return statuts.lines().toList();
    }

    public String compte(ModeVersement mode) {
        return switch (mode) {
            case ESPECES -> compteEspeces;
            case MOBILE_MONEY -> compteMobileMoney;
            case VIREMENT -> compteVirement;
            case CHEQUE -> compteCheque;
            case AVANCE -> throw new IllegalArgumentException("Un report d'avance n'est pas un encaissement.");
        };
    }
}
