package com.gestionscolaire.frais;

import com.gestionscolaire.dto.FraisDtos.LigneCompteDto;
import com.gestionscolaire.dto.SituationPaiementDto;
import com.gestionscolaire.dto.SituationPaiementDto.PriseEnChargeDto;
import com.gestionscolaire.dto.SommeParAnneeDto;
import com.gestionscolaire.dto.SommeParTypeDto;
import com.gestionscolaire.dto.StatistiqueFinanciereDto;
import com.gestionscolaire.dto.StatistiqueFinanciereDto.RecetteAnneeDto;
import com.gestionscolaire.dto.StatistiqueFinanciereDto.RecetteNiveauDto;
import com.gestionscolaire.frais.ComptesScolarite.Compte;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.PaiementScolarite;
import com.gestionscolaire.model.enums.OrigineInscription;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.ClasseurSimple;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/** L'ensemble des comptes, pour la direction et l'économe : impayés, recettes et journal du comptable (FRA-09 à 11). */
@Service
@RequiredArgsConstructor
@Transactional
public class VueFrais {

    private final ComptesScolarite comptes;
    private final PaiementScolariteRepository paiementRepository;
    private final InscriptionRepository inscriptionRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<LigneCompteDto> comptes(UUID anneeId) {
        return comptes.deLAnnee(anneeId).stream().map(c -> {
            SituationPaiementDto s = c.situation();
            var e = c.inscription().getEleve();
            return new LigneCompteDto(e.getId(), e.getNom(), e.getPrenom(), e.getMatricule(), c.inscription().getClasse().getId(), c.inscription().getClasse().getNom(), s.montantDuTotal(),
                    s.montantPayeTotal(), s.resteAPayer(), s.exigible(), s.joursRetard(), s.grilleTarifaireAbsente(), c.inscription().getOrigine() == OrigineInscription.ORIENTE_ETAT,
                    CompteScolarite.somme(s.prisesEnCharge().stream().map(PriseEnChargeDto::reste)), c.parti());
        }).toList();
    }

    /** Les plus anciens d'abord. */
    public byte[] impayes(UUID anneeId, UUID classeId) {
        List<List<?>> lignes = comptes(anneeId).stream().filter(l -> l.reste().signum() > 0 && (classeId == null || classeId.equals(l.classeId())))
                .sorted(Comparator.comparing(LigneCompteDto::joursRetard).reversed())
                .<List<?>>map(l -> List.of(l.nom(), l.prenom(), l.matricule(), l.classe(), l.du(), l.paye(), l.reste(), l.exigible(), l.joursRetard())).toList();
        auteur.tracer("EXPORT_IMPAYES", "AnneeScolaire", anneeId, null, lignes.size() + " élève(s)");
        return ClasseurSimple.generer("Impayés", List.of("Nom", "Prénom", "Matricule", "Classe", "Frais de l'année", "Payé", "Reste à payer", "En retard", "Jours de retard"), lignes);
    }

    @Transactional(readOnly = true)
    public StatistiqueFinanciereDto statistiques(UUID anneeId) {
        AnneeScolaire annee = comptes.annee(anneeId);
        UUID ecole = TenantContext.get();
        List<SommeParTypeDto> parType = paiementRepository.sommerParType(anneeId, ecole).stream().sorted(Comparator.comparing(SommeParTypeDto::type)).toList();
        BigDecimal recette = CompteScolarite.somme(parType.stream().map(SommeParTypeDto::total));
        List<RecetteNiveauDto> niveaux = comptes.deLAnnee(anneeId).stream().collect(Collectors.groupingBy(c -> c.inscription().getClasse().getNiveau().getId())).values().stream()
                .sorted(Comparator.comparing(liste -> niveau(liste).getOrdre(), Comparator.nullsLast(Comparator.naturalOrder())))
                .map(liste -> {
                    BigDecimal du = CompteScolarite.somme(liste.stream().map(c -> c.situation().montantDuTotal().add(CompteScolarite.somme(c.situation().prisesEnCharge().stream().map(PriseEnChargeDto::montant)))));
                    BigDecimal reste = CompteScolarite.somme(liste.stream().map(c -> c.situation().resteAPayer().add(CompteScolarite.somme(c.situation().prisesEnCharge().stream().map(PriseEnChargeDto::reste)))));
                    BigDecimal paye = CompteScolarite.somme(liste.stream().map(c -> c.situation().montantPayeTotal().add(CompteScolarite.somme(c.situation().prisesEnCharge().stream().map(PriseEnChargeDto::paye)))));
                    return new RecetteNiveauDto(niveau(liste).getLibelle(), du, paye, reste);
                }).toList();
        BigDecimal du = CompteScolarite.somme(niveaux.stream().map(RecetteNiveauDto::totalDu));
        BigDecimal reste = CompteScolarite.somme(niveaux.stream().map(RecetteNiveauDto::resteAPercevoir));
        Map<UUID, BigDecimal> parAnnee = paiementRepository.sommerParAnnee(ecole).stream().collect(Collectors.toMap(SommeParAnneeDto::anneeScolaireId, SommeParAnneeDto::total));
        return new StatistiqueFinanciereDto(anneeId, annee.getLibelle(), parType, recette, du, reste,
                du.signum() > 0 ? du.subtract(reste).multiply(BigDecimal.valueOf(100)).divide(du, 0, RoundingMode.HALF_UP).intValue() : 0, niveaux,
                anneeRepository.findByEtablissementId(ecole).stream().sorted(Comparator.comparing(AnneeScolaire::getDateDebut))
                        .map(a -> new RecetteAnneeDto(a.getLibelle(), parAnnee.getOrDefault(a.getId(), BigDecimal.ZERO))).toList());
    }

    private static Niveau niveau(List<Compte> comptes) {
        return comptes.get(0).inscription().getClasse().getNiveau();
    }

    // --- Journal du comptable ---

    private static final List<String> COLONNES = List.of("Date", "Reçu", "Opération", "Élève", "Matricule", "Classe", "Frais", "Payé par", "Moyen", "Référence", "Encaissé par", "Montant");

    /** Une ligne par mouvement et par frais ; un reçu annulé ou rendu fait une ligne négative à sa date, sans toucher à la première. */
    public byte[] ecritures(LocalDate debut, LocalDate fin, boolean csv) {
        CaisseJourneeService.verifierPeriode(debut, fin);
        List<PaiementScolarite> paiements = paiementRepository.ecritures(TenantContext.get(), debut, fin, debut.atStartOfDay(), fin.atTime(LocalTime.MAX));
        Map<UUID, String> classes = inscriptionRepository.findByEleveIdIn(paiements.stream().map(p -> p.getEleve().getId()).distinct().toList()).stream()
                .collect(Collectors.toMap(i -> cle(i.getEleve().getId(), i.getAnneeScolaire().getId()), i -> i.getClasse().getNom(), (a, b) -> a));
        record Mouvement(LocalDate date, PaiementScolarite paiement, String operation, int signe) {
        }
        List<Mouvement> mouvements = new ArrayList<>();
        for (PaiementScolarite p : paiements) {
            mouvements.add(new Mouvement(p.getDatePaiement(), p, "Encaissement", 1));
            if (p.estAnnule()) {
                mouvements.add(new Mouvement(p.getAnnuleLe().toLocalDate(), p, "Annulation", -1));
            } else if (p.estRendu()) {
                mouvements.add(new Mouvement(jour(p.getRemboursementLe()), p, "Remboursement", -1));
            }
        }
        List<List<?>> lignes = mouvements.stream().filter(m -> !m.date().isBefore(debut) && !m.date().isAfter(fin)).sorted(Comparator.comparing(Mouvement::date)).<List<?>>flatMap(m -> {
            PaiementScolarite p = m.paiement();
            return PresentationFrais.parts(p).stream().map(part -> List.of(m.date().format(Francs.DATE), vide(p.getNumeroRecu()), m.operation(), PresentationFrais.nom(p.getEleve()),
                    vide(p.getEleve().getMatricule()), classes.getOrDefault(cle(p.getEleve().getId(), p.getAnneeScolaire().getId()), ""), part.type().libelle(),
                    p.getPriseEnCharge() == null ? "Famille" : p.getPriseEnCharge().getOrganisme(), p.getMode() == null ? "" : p.getMode().libelle(), vide(p.getReference()),
                    vide(PresentationFrais.nom(p.getEncaissePar())), part.montant().multiply(BigDecimal.valueOf(m.signe())).stripTrailingZeros()));
        }).toList();
        auteur.tracer("EXPORT_ECRITURES", "Etablissement", TenantContext.get(), null, "du " + debut.format(Francs.DATE) + " au " + fin.format(Francs.DATE) + ", " + lignes.size() + " ligne(s)");
        return csv ? csv(lignes) : ClasseurSimple.generer("Écritures", COLONNES, lignes);
    }

    /** Point-virgule et marque UTF-8 : Excel en français l'ouvre tel quel. */
    private static byte[] csv(List<List<?>> lignes) {
        StringBuilder texte = new StringBuilder("\uFEFF").append(String.join(";", COLONNES)).append("\r\n");
        lignes.forEach(l -> texte.append(l.stream().map(VueFrais::cellule).collect(Collectors.joining(";"))).append("\r\n"));
        return texte.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String cellule(Object valeur) {
        if (valeur instanceof BigDecimal n) {
            return n.toPlainString().replace('.', ',');
        }
        String texte = valeur.toString();
        // Un tableur exécuterait un texte qui commence comme une formule.
        return "\"" + (texte.matches("^[=+\\-@\t\r].*") ? "'" : "") + texte.replace("\"", "\"\"") + "\"";
    }

    private static UUID cle(UUID eleve, UUID annee) {
        return new UUID(eleve.getMostSignificantBits() ^ annee.getLeastSignificantBits(), eleve.getLeastSignificantBits() ^ annee.getMostSignificantBits());
    }

    private static LocalDate jour(LocalDateTime moment) {
        return moment.toLocalDate();
    }

    private static String vide(String texte) {
        return texte == null ? "" : texte;
    }
}
