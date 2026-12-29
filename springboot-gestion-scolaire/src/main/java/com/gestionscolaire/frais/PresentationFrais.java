package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.*;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.ModePaiement;
import com.gestionscolaire.model.enums.StatutCaisse;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/** Ce que les écrans reçoivent. À appeler pendant la transaction. */
final class PresentationFrais {

    private PresentationFrais() {
    }

    static String nom(Utilisateur u) {
        return u == null ? null : u.getPrenom() + " " + u.getNom();
    }

    static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }

    static List<PartDto> parts(PaiementScolarite p) {
        return p.getImputations().entrySet().stream().sorted(Comparator.comparing(java.util.Map.Entry::getKey)).map(x -> new PartDto(x.getKey(), x.getValue())).toList();
    }

    /** « Frais d'inscription et scolarité » */
    static String objet(PaiementScolarite p) {
        return String.join(" + ", parts(p).stream().map(x -> x.type().libelle()).toList());
    }

    static RecuDto recu(PaiementScolarite p) {
        return new RecuDto(p.getId(), p.getEleve().getId(), nom(p.getEleve()), p.getAnneeScolaire().getId(), parts(p), p.getMontant(), p.getMode(), p.getReference(), p.getDatePaiement(),
                p.getStatut(), p.getNumeroRecu(), nom(p.getEncaissePar()), p.getPriseEnCharge() == null ? null : p.getPriseEnCharge().getOrganisme(), p.getAnnulationMotif(),
                nom(p.getAnnulationDemandeePar()), p.getAnnulationDemandeeLe(), p.getAnnuleLe(), p.getRemboursement(), p.getRemboursementMotif(), p.getRemboursementLe());
    }

    static RemiseDto remise(RemiseScolarite r, BigDecimal paye) {
        return new RemiseDto(r.getId(), r.getInscription().getEleve().getId(), nom(r.getInscription().getEleve()), r.getInscription().getClasse().getNom(), r.getType(), r.getFrais(),
                r.getMontant(), paye, r.getOrganisme(), r.getMotif(), r.getStatut(), nom(r.getDemandePar()), r.getDemandeLe(), nom(r.getDecidePar()), r.getDecideLe(), r.getReponse());
    }

    /** Espèces de cette caisse ; ce qui est annulé, ou rendu en espèces, avant le contrôle en est sorti. */
    static BigDecimal especes(List<PaiementScolarite> recus) {
        return CompteScolarite.somme(recus.stream().filter(p -> p.getMode() == ModePaiement.ESPECES && !p.estAnnule() && !(p.estRendu() && p.getRemboursementMode() == ModePaiement.ESPECES)).map(PaiementScolarite::getMontant));
    }

    static CaisseDto caisse(CaisseJournee c, List<PaiementScolarite> recus) {
        BigDecimal attendu = c.getStatut() == StatutCaisse.OUVERTE ? especes(recus) : c.getAttendu();
        return new CaisseDto(c.getId(), c.getCaissier().getId(), nom(c.getCaissier()), c.getJour(), c.getStatut(), recus.size(), attendu, c.getCompte(),
                c.getStatut() == StatutCaisse.OUVERTE ? null : c.getCompte().subtract(attendu), c.getJustification(), c.getCompteeLe(), nom(c.getValideePar()), c.getValideeLe(), c.getMotifRenvoi());
    }
}
