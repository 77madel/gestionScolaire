package com.gestionscolaire.universite.service;

import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Caisse;
import com.gestionscolaire.universite.model.FormatStatistique;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ModeVersement;
import com.gestionscolaire.universite.model.Remise;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutRemise;
import com.gestionscolaire.universite.model.TypeOperation;
import com.gestionscolaire.universite.model.TypeRemise;
import com.gestionscolaire.universite.model.Versement;
import com.gestionscolaire.universite.repository.CaisseRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.RemiseRepository;
import com.gestionscolaire.universite.repository.VersementRepository;
import com.gestionscolaire.universite.service.StatistiqueService.Annees;
import com.gestionscolaire.universite.service.StatistiquesEtudiants.Resultat;
import com.gestionscolaire.universite.web.FinanceDtos.CompteDto;
import com.gestionscolaire.universite.web.FinanceDtos.LigneSituationDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.ChiffreDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.LigneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.TableauDto;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.gestionscolaire.universite.service.Tableaux.ligne;
import static com.gestionscolaire.universite.service.Tableaux.montant;
import static com.gestionscolaire.universite.service.Tableaux.nombre;
import static com.gestionscolaire.universite.service.Tableaux.part;
import static com.gestionscolaire.universite.service.Tableaux.taux;
import static com.gestionscolaire.universite.service.Tableaux.texte;
import static com.gestionscolaire.universite.service.Tableaux.valeurs;

/** Recettes, impayés et remises, rapprochés des caisses (EF-PIL-04). */
@Component
@RequiredArgsConstructor
class StatistiquesFinances {

    private static final DateTimeFormatter MOIS = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH);

    private final RelanceService relanceService;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final VersementRepository versementRepository;
    private final RemiseRepository remiseRepository;
    private final CaisseRepository caisseRepository;
    private final PerimetreCompte perimetre;

    Resultat finances(Annees annees) {
        List<LigneSituationDto> lignes = relanceService.lignes(annees.annee().id());
        CompteDto total = RelanceService.total(lignes.stream().map(LigneSituationDto::compte).toList());
        CompteDto passe = annees.precedente() == null ? null : RelanceService.total(relanceService.lignes(annees.precedente().id()).stream().map(LigneSituationDto::compte).toList());
        List<ChiffreDto> chiffres = List.of(
                chiffre("Attendu", total.du(), passe == null ? null : passe.du(), "Frais des inscriptions non annulées, moins les bourses et les remises."),
                chiffre("Versé", total.verse(), passe == null ? null : passe.verse(), "Ce que les étudiants ont versé pour cette année, annulations déduites."),
                chiffre("Reste à payer", total.reste(), passe == null ? null : passe.reste(), "Ce que les étudiants doivent encore, échéances à venir comprises."),
                chiffre("En retard", total.retard(), passe == null ? null : passe.retard(), "Part du reste à payer dont l'échéance est passée."),
                new ChiffreDto("Taux de recouvrement", FormatStatistique.TAUX, part(total.du() - total.reste(), total.du()), passe == null ? null : part(passe.du() - passe.reste(), passe.du()),
                        "Part de l'attendu déjà payée. Un trop-perçu ne compte pas."));
        List<TableauDto> tableaux = new ArrayList<>(List.of(parFormation(lignes, total), remises(annees.annee().id()), parMois(annees.annee().id()), parMoyen(annees.annee().id())));
        // Une caisse mêle l'argent de toutes les facultés.
        if (!perimetre.limite()) {
            tableaux.add(rapprochement(annees.annee().id(), total));
        }
        return new Resultat(chiffres, tableaux);
    }

    private static ChiffreDto chiffre(String titre, long valeur, Long passe, String definition) {
        return new ChiffreDto(titre, FormatStatistique.MONTANT, valeur, passe, definition);
    }

    private static TableauDto parFormation(List<LigneSituationDto> lignes, CompteDto total) {
        Map<String, List<CompteDto>> comptes = lignes.stream().collect(Collectors.groupingBy(LigneSituationDto::formation, TreeMap::new, Collectors.mapping(LigneSituationDto::compte, Collectors.toList())));
        List<LigneDto> rangs = comptes.entrySet().stream().map(x -> new LigneDto(compte(x.getKey(), RelanceService.total(x.getValue())), null)).toList();
        return new TableauDto("Situation par formation", null, List.of(texte("Formation"), montant("Frais"), montant("Bourses et remises"), montant("Attendu"), montant("Versé"), montant("Reste à payer"),
                montant("En retard"), taux("Recouvrement")), rangs, compte("Total", total), 7, false);
    }

    private static List<Object> compte(String nom, CompteDto c) {
        return valeurs(nom, c.frais(), c.remises(), c.du(), c.verse(), c.reste(), c.retard(), part(c.du() - c.reste(), c.du()));
    }

    private TableauDto remises(UUID anneeId) {
        Set<UUID> annulees = inscriptionRepository.findByAnneeIdAndStatut(anneeId, StatutInscription.ANNULEE).stream().map(InscriptionUniversitaire::getId).collect(Collectors.toSet());
        Map<TypeRemise, List<Remise>> parType = perimetre.courant().parInscription(remiseRepository.parAnnee(anneeId), Remise::getInscriptionId).stream().filter(r -> r.getStatut() == StatutRemise.VALIDEE && !annulees.contains(r.getInscriptionId()))
                .collect(Collectors.groupingBy(Remise::getType, TreeMap::new, Collectors.toList()));
        List<Remise> toutes = parType.values().stream().flatMap(List::stream).toList();
        return new TableauDto("Bourses et remises accordées", "Seules les décisions validées comptent.", List.of(texte("Type"), nombre("Nombre"), montant("Montant")),
                parType.entrySet().stream().map(x -> ligne(DocumentFinance.remise(x.getKey()), x.getValue().size(), somme(x.getValue()))).toList(), valeurs("Total", toutes.size(), somme(toutes)), null, false);
    }

    private static long somme(List<Remise> remises) {
        return remises.stream().mapToLong(Remise::getMontant).sum();
    }

    // --- Recettes ---

    private List<Versement> operations(UUID anneeId) {
        return versementRepository.findByInscriptionIdIn(perimetre.courant().inscriptions(inscriptionRepository.findByAnneeIdOrderByDateInscriptionDesc(anneeId)).stream().map(InscriptionUniversitaire::getId).toList());
    }

    /** Un report d'avance déplace de l'argent déjà reçu : ce n'est pas une recette. */
    private static boolean recette(Versement v) {
        return v.getType() == TypeOperation.VERSEMENT || v.getType() == TypeOperation.ANNULATION;
    }

    private static long total(Collection<Versement> operations, Predicate<Versement> choix) {
        return operations.stream().filter(choix).mapToLong(Versement::getMontantSigne).sum();
    }

    private TableauDto parMois(UUID anneeId) {
        Map<YearMonth, List<Versement>> mois = operations(anneeId).stream().filter(StatistiquesFinances::recette)
                .collect(Collectors.groupingBy(v -> YearMonth.from(v.getDateVersement()), TreeMap::new, Collectors.toList()));
        return new TableauDto("Recettes par mois", "Mois de l'enregistrement, annulations déduites.", List.of(texte("Mois"), nombre("Opérations"), montant("Reçu")),
                mois.entrySet().stream().map(x -> ligne(x.getKey().format(MOIS), x.getValue().size(), total(x.getValue(), v -> true))).toList(),
                valeurs("Total", mois.values().stream().mapToInt(List::size).sum(), mois.values().stream().mapToLong(m -> total(m, v -> true)).sum()), 2, false);
    }

    private TableauDto parMoyen(UUID anneeId) {
        Map<ModeVersement, List<Versement>> moyens = operations(anneeId).stream().filter(StatistiquesFinances::recette)
                .collect(Collectors.groupingBy(Versement::getMode, TreeMap::new, Collectors.toList()));
        List<Versement> toutes = moyens.values().stream().flatMap(List::stream).toList();
        return new TableauDto("Recettes par moyen de paiement", null, List.of(texte("Moyen"), montant("Entré dans une caisse"), montant("Hors caisse"), montant("Total")),
                moyens.entrySet().stream().map(x -> new LigneDto(moyen(DocumentFinance.mode(x.getKey()), x.getValue()), null)).toList(), moyen("Total", toutes), null, false);
    }

    private static List<Object> moyen(String nom, List<Versement> operations) {
        return valeurs(nom, total(operations, v -> v.getCaisseId() != null), total(operations, v -> v.getCaisseId() == null), total(operations, v -> true));
    }

    /** Part des caisses et du reste, jusqu'au total versé affiché sur les comptes : la dernière ligne doit être à zéro. */
    private TableauDto rapprochement(UUID anneeId, CompteDto total) {
        List<Versement> operations = operations(anneeId);
        Set<UUID> annulees = inscriptionRepository.findByAnneeIdAndStatut(anneeId, StatutInscription.ANNULEE).stream().map(InscriptionUniversitaire::getId).collect(Collectors.toSet());
        long caisses = total(operations, v -> recette(v) && v.getCaisseId() != null);
        long ailleurs = total(operations, v -> recette(v) && v.getCaisseId() == null);
        long avances = total(operations, v -> !recette(v));
        long perdues = total(operations, v -> annulees.contains(v.getInscriptionId()));
        long attendu = caisses + ailleurs + avances - perdues;
        Set<UUID> concernees = operations.stream().map(Versement::getCaisseId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<Caisse> fermees = caisseRepository.findAllById(concernees).stream()
                .filter(c -> Objects.equals(c.getEtablissementId(), TenantContext.get()) && c.getCompte() != null && c.getAttendu() != null).toList();
        long ecarts = fermees.stream().mapToLong(c -> c.getCompte() - c.getAttendu()).sum();
        LocalDate jour = LocalDate.now();
        return new TableauDto("Rapprochement avec les caisses", "Au " + jour.format(ControlePlanning.DATE) + ". Une caisse peut aussi contenir de l'argent d'une autre année.",
                List.of(texte("Ligne"), montant("Montant")), List.of(
                ligne("Entré dans les caisses", caisses),
                ligne("Reçu hors caisse", ailleurs),
                ligne("Avances reportées depuis ou vers une autre inscription", avances),
                ligne("Versé sur des inscriptions annulées, à retirer", -perdues),
                ligne("Total calculé", attendu),
                ligne("Total versé sur les comptes des étudiants", total.verse()),
                ligne("Différence entre les deux totaux", attendu - total.verse()),
                ligne("Écarts constatés à la fermeture de " + fermees.size() + " caisse(s)", ecarts)), null, null, false);
    }
}
