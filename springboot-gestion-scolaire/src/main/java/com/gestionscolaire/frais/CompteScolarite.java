package com.gestionscolaire.frais;

import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.SituationPaiementDto.EcheanceSituationDto;
import com.gestionscolaire.dto.SituationPaiementDto.PosteDto;
import com.gestionscolaire.dto.SituationPaiementDto.PriseEnChargeDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutRemiseScolarite;
import com.gestionscolaire.model.enums.TypePaiement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import static java.math.BigDecimal.ZERO;

/**
 * Ce qu'un élève doit sur une année, et quand. Rien n'est recopié : tout se déduit du tarif de sa classe, des réductions accordées et des paiements
 * (FRA-01 à 04). Changer un tarif, accorder une réduction ou annuler un reçu met donc aussitôt chaque échéancier à jour.
 */
final class CompteScolarite {

    /** Tarif retenu pour une classe ; grille : null s'il n'y en a pas. */
    record Tarif(GrilleTarifaire grille, List<FraisAnnexe> annexes, List<EcheanceScolarite> tranches) {
        static final Tarif AUCUN = new Tarif(null, List.of(), List.of());
    }

    /** depart : jour où l'élève a quitté l'école ; les échéances suivantes ne sont plus dues. */
    record Elements(UUID eleveId, AnneeScolaire annee, Inscription inscription, Tarif tarif, List<EcheanceEleve> convenues, List<RemiseScolarite> remises,
                    List<PaiementScolarite> paiements, LocalDate depart) {
    }

    private record Ligne(TypePaiement type, String libelle, LocalDate date, BigDecimal montant) {
    }

    private CompteScolarite() {
    }

    static SituationPaiementDto calculer(Elements e, LocalDate jour) {
        List<RemiseScolarite> accordees = e.remises().stream().filter(r -> r.getStatut() == StatutRemiseScolarite.ACCORDEE).toList();
        List<PaiementScolarite> comptes = e.paiements().stream().filter(PaiementScolarite::compte).toList();
        Map<TypePaiement, List<Ligne>> lignes = lignes(e);

        List<PosteDto> postes = new ArrayList<>();
        List<EcheanceSituationDto> echeances = new ArrayList<>();
        for (TypePaiement type : TypePaiement.values()) {
            List<Ligne> brutes = lignes.getOrDefault(type, List.of());
            BigDecimal brut = somme(brutes.stream().map(Ligne::montant));
            BigDecimal reductions = somme(accordees.stream().filter(r -> r.getFrais() == type).map(RemiseScolarite::getMontant)).min(brut);
            BigDecimal du = brut.subtract(reductions);
            BigDecimal paye = somme(comptes.stream().filter(p -> p.getPriseEnCharge() == null).map(p -> p.getImputations().getOrDefault(type, ZERO)));
            if (brut.signum() == 0 && paye.signum() == 0) {
                continue;
            }
            postes.add(new PosteDto(type, brut, reductions, du, paye, du.subtract(paye).max(ZERO)));
            BigDecimal disponible = paye;
            for (Ligne l : ramener(brutes, du)) {
                BigDecimal reste = l.montant().subtract(disponible).max(ZERO);
                disponible = disponible.subtract(l.montant()).max(ZERO);
                echeances.add(new EcheanceSituationDto(type, l.libelle(), l.date(), l.montant(), reste, l.date().isBefore(jour), reste.signum() == 0));
            }
        }
        echeances.sort(Comparator.comparing(EcheanceSituationDto::dateEcheance).thenComparing(EcheanceSituationDto::type));

        BigDecimal du = somme(postes.stream().map(PosteDto::du));
        BigDecimal paye = somme(postes.stream().map(PosteDto::paye));
        List<EcheanceSituationDto> enRetard = echeances.stream().filter(x -> x.depassee() && !x.couverte()).toList();
        Inscription i = e.inscription();
        return new SituationPaiementDto(e.eleveId(), e.annee().getId(), i == null ? null : i.getId(), i == null ? null : i.getStatut(), i == null ? null : i.getClasse().getNom(),
                postes, du, paye, somme(postes.stream().map(PosteDto::reste)),
                du.signum() > 0 ? paye.multiply(BigDecimal.valueOf(100)).divide(du, 0, RoundingMode.DOWN).min(BigDecimal.valueOf(100)).intValue() : 100,
                somme(enRetard.stream().map(EcheanceSituationDto::reste)), !enRetard.isEmpty(),
                enRetard.isEmpty() ? 0 : (int) ChronoUnit.DAYS.between(enRetard.get(0).dateEcheance(), jour),
                e.tarif().grille() == null && e.tarif().tranches().isEmpty(), !e.convenues().isEmpty(), i != null && i.isRappelsPaiementSuspendus(), echeances,
                accordees.stream().filter(r -> r.getType().estPriseEnCharge()).map(r -> {
                    BigDecimal verse = verse(r, comptes);
                    return new PriseEnChargeDto(r.getId(), r.getType(), r.getOrganisme(), r.getFrais(), r.getMontant(), verse, r.getMontant().subtract(verse).max(ZERO));
                }).toList());
    }

    static BigDecimal verse(RemiseScolarite priseEnCharge, Collection<PaiementScolarite> paiements) {
        return somme(paiements.stream().filter(p -> p.compte() && p.getPriseEnCharge() != null && p.getPriseEnCharge().getId().equals(priseEnCharge.getId())).map(PaiementScolarite::getMontant));
    }

    /** Partage une somme entre ce qui est dû, le plus ancien d'abord. */
    static Map<TypePaiement, BigDecimal> repartir(SituationPaiementDto situation, BigDecimal montant) {
        if (montant.compareTo(situation.resteAPayer()) > 0) {
            throw new RegleGestionException(situation.resteAPayer().signum() == 0 ? "Cet élève ne doit plus rien pour cette année."
                    : "Le montant saisi (" + Francs.ecrire(montant) + ") dépasse le reste à payer : " + Francs.ecrire(situation.resteAPayer()) + ".");
        }
        Map<TypePaiement, BigDecimal> parts = new EnumMap<>(TypePaiement.class);
        BigDecimal disponible = montant;
        for (EcheanceSituationDto x : situation.echeances()) {
            BigDecimal part = x.reste().min(disponible);
            if (part.signum() > 0) {
                parts.merge(x.type(), part, BigDecimal::add);
                disponible = disponible.subtract(part);
            }
        }
        return parts;
    }

    // --- Échéancier avant réductions ---

    private static Map<TypePaiement, List<Ligne>> lignes(Elements e) {
        LocalDate inscrit = e.inscription() != null ? e.inscription().getDateInscription() : e.annee().getDateDebut();
        List<Ligne> toutes = new ArrayList<>();
        GrilleTarifaire grille = e.tarif().grille();
        if (grille != null && grille.getMontantFraisInscription().signum() > 0) {
            toutes.add(new Ligne(TypePaiement.FRAIS_INSCRIPTION, TypePaiement.FRAIS_INSCRIPTION.libelle(), inscrit, grille.getMontantFraisInscription()));
        }
        e.tarif().annexes().forEach(a -> toutes.add(new Ligne(a.getType(), a.getLibelle(), a.getDateEcheance() == null || a.getDateEcheance().isBefore(inscrit) ? inscrit : a.getDateEcheance(), a.getMontant())));
        toutes.addAll(scolarite(e));
        return toutes.stream().filter(l -> e.depart() == null || !l.date().isAfter(e.depart())).sorted(Comparator.comparing(Ligne::date))
                .collect(Collectors.groupingBy(Ligne::type, () -> new EnumMap<>(TypePaiement.class), Collectors.toList()));
    }

    private static List<Ligne> scolarite(Elements e) {
        TypePaiement type = TypePaiement.TRANCHE_SCOLARITE;
        List<Ligne> modele = !e.convenues().isEmpty() ? e.convenues().stream().map(c -> new Ligne(type, c.getLibelle(), c.getDateEcheance(), c.getMontant())).toList()
                : e.tarif().tranches().stream().map(t -> new Ligne(type, t.getLibelle(), t.getDateEcheance(), t.getMontant())).toList();
        BigDecimal decoupe = somme(modele.stream().map(Ligne::montant));
        BigDecimal annuel = e.tarif().grille() != null ? e.tarif().grille().getMontantScolariteAnnuelle() : somme(e.tarif().tranches().stream().map(EcheanceScolarite::getMontant));
        if (annuel.signum() == 0) {
            return List.of();
        }
        if (e.convenues().isEmpty() && decoupe.compareTo(annuel) < 0) {
            // Tranches absentes ou incomplètes : le reste est dû en fin d'année.
            List<Ligne> completees = new ArrayList<>(modele);
            completees.add(new Ligne(type, modele.isEmpty() ? type.libelle() : "Reste de la scolarité", e.annee().getDateFin(), annuel.subtract(decoupe)));
            return completees;
        }
        return ramener(modele, annuel);
    }

    /** Garde les dates et les proportions, pour un autre total ; au franc près, sans jamais perdre un franc. */
    private static List<Ligne> ramener(List<Ligne> lignes, BigDecimal total) {
        BigDecimal actuel = somme(lignes.stream().map(Ligne::montant));
        if (actuel.compareTo(total) == 0) {
            return lignes;
        }
        List<Ligne> resultat = new ArrayList<>();
        BigDecimal cumul = ZERO;
        BigDecimal ecrit = ZERO;
        for (int i = 0; i < lignes.size(); i++) {
            Ligne l = lignes.get(i);
            cumul = cumul.add(l.montant());
            BigDecimal jusquIci = i == lignes.size() - 1 ? total : total.multiply(cumul).divide(actuel, 0, RoundingMode.HALF_UP);
            BigDecimal part = jusquIci.subtract(ecrit);
            ecrit = jusquIci;
            if (part.signum() > 0) {
                resultat.add(new Ligne(l.type(), l.libelle(), l.date(), part));
            }
        }
        return resultat;
    }

    static BigDecimal somme(java.util.stream.Stream<BigDecimal> montants) {
        return montants.reduce(ZERO, BigDecimal::add);
    }
}
