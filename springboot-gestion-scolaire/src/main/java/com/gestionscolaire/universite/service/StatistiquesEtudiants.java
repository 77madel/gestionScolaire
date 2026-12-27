package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AxeEtat;
import com.gestionscolaire.universite.model.Campagne;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.DecisionJury;
import com.gestionscolaire.universite.model.Depart;
import com.gestionscolaire.universite.model.FormatStatistique;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.JuryDecision;
import com.gestionscolaire.universite.model.MotifDepart;
import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutJury;
import com.gestionscolaire.universite.model.TypeInscriptionUniversitaire;
import com.gestionscolaire.universite.repository.CampagneRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.DepartRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.JuryDecisionRepository;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.service.ClassementEtudiants.Inscrit;
import com.gestionscolaire.universite.service.StatistiqueService.Annees;
import com.gestionscolaire.universite.web.StatistiqueDtos.ChiffreDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.LigneDto;
import com.gestionscolaire.universite.web.StatistiqueDtos.TableauDto;
import com.gestionscolaire.universite.web.ScolariteDto.AnneeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.gestionscolaire.universite.service.Tableaux.difference;
import static com.gestionscolaire.universite.service.Tableaux.ecart;
import static com.gestionscolaire.universite.service.Tableaux.ligne;
import static com.gestionscolaire.universite.service.Tableaux.nombre;
import static com.gestionscolaire.universite.service.Tableaux.part;
import static com.gestionscolaire.universite.service.Tableaux.taux;
import static com.gestionscolaire.universite.service.Tableaux.texte;
import static com.gestionscolaire.universite.service.Tableaux.valeurs;

/** Effectifs, admissions, réussite, redoublement et abandon (EF-PIL-01 à 03). */
@Component
@RequiredArgsConstructor
class StatistiquesEtudiants {

    private final ClassementEtudiants classement;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final CampagneRepository campagneRepository;
    private final CandidatureRepository candidatureRepository;
    private final JuryRepository juryRepository;
    private final JuryDecisionRepository decisionRepository;
    private final DepartRepository departRepository;
    private final PerimetreCompte perimetre;

    record Resultat(List<ChiffreDto> chiffres, List<TableauDto> tableaux) {
    }

    /** Une formation et une année d'études, dans l'ordre alphabétique. */
    private record Niveau(String formation, int niveau) implements Comparable<Niveau> {

        private static final Comparator<Niveau> ORDRE = Comparator.comparing(Niveau::formation, String.CASE_INSENSITIVE_ORDER).thenComparing(Niveau::formation).thenComparingInt(Niveau::niveau);

        @Override
        public int compareTo(Niveau autre) {
            return ORDRE.compare(this, autre);
        }
    }

    // --- Effectifs ---

    Resultat effectifs(Annees annees) {
        List<Inscrit> inscrits = classement.inscrits(annees.annee().id());
        List<Inscrit> precedents = annees.precedente() == null ? null : classement.inscrits(annees.precedente().id());
        long femmes = compter(inscrits, i -> i.eleve().getSexe() == Sexe.F);
        long nouveaux = compter(inscrits, StatistiquesEtudiants::nouveau);
        List<ChiffreDto> chiffres = List.of(
                new ChiffreDto("Étudiants inscrits", FormatStatistique.NOMBRE, inscrits.size(), precedents == null ? null : precedents.size(), "Inscriptions validées de l'année."),
                new ChiffreDto("Part des femmes", FormatStatistique.TAUX, part(femmes, inscrits.size()),
                        precedents == null ? null : part(compter(precedents, i -> i.eleve().getSexe() == Sexe.F), precedents.size()), "Femmes inscrites, divisées par tous les inscrits."),
                new ChiffreDto("Nouveaux étudiants", FormatStatistique.NOMBRE, nouveaux, precedents == null ? null : compter(precedents, StatistiquesEtudiants::nouveau),
                        "Inscrits de l'année entrés par une admission."),
                new ChiffreDto("Présents aujourd'hui", FormatStatistique.NOMBRE, compter(inscrits, i -> i.valeur(AxeEtat.SITUATION).equals(ClassementEtudiants.PRESENT)), null,
                        "Inscrits de l'année qui ne sont ni suspendus, ni sortis à ce jour."));

        Map<Niveau, List<Inscrit>> parNiveau = parNiveau(inscrits);
        Map<Niveau, List<Inscrit>> avant = precedents == null ? Map.of() : parNiveau(precedents);
        List<LigneDto> lignes = cles(parNiveau, avant).stream().map(n -> {
            List<Inscrit> siens = parNiveau.getOrDefault(n, List.of());
            Long passe = precedents == null ? null : (long) avant.getOrDefault(n, List.of()).size();
            return ligne(n.formation(), n.niveau(), compter(siens, i -> i.eleve().getSexe() == Sexe.F), compter(siens, i -> i.eleve().getSexe() == Sexe.M), siens.size(), passe,
                    difference(siens.size(), passe));
        }).toList();
        Long totalPasse = precedents == null ? null : (long) precedents.size();
        List<TableauDto> tableaux = new ArrayList<>();
        tableaux.add(new TableauDto("Par formation et année d'études", null,
                List.of(texte("Formation"), nombre("Année d'études"), nombre("Femmes"), nombre("Hommes"), nombre("Total"), nombre("Année précédente"), ecart("Écart")), lignes,
                valeurs("Total", null, femmes, inscrits.size() - femmes, inscrits.size(), totalPasse, difference(inscrits.size(), totalPasse)), 4, false));
        for (AxeEtat axe : List.of(AxeEtat.FACULTE, AxeEtat.SEXE, AxeEtat.NATIONALITE, AxeEtat.AGE, AxeEtat.TYPE_INSCRIPTION)) {
            tableaux.add(repartition(axe, null, inscrits, precedents));
        }
        tableaux.add(repartition(AxeEtat.SITUATION, "Situation à ce jour : elle ne se compare pas à l'année précédente.", inscrits, null));
        return new Resultat(chiffres, tableaux);
    }

    private static TableauDto repartition(AxeEtat axe, String note, List<Inscrit> inscrits, List<Inscrit> precedents) {
        Map<String, Long> nombres = inscrits.stream().collect(Collectors.groupingBy(i -> i.valeur(axe), Collectors.counting()));
        Map<String, Long> avant = precedents == null ? Map.of() : precedents.stream().collect(Collectors.groupingBy(i -> i.valeur(axe), Collectors.counting()));
        List<LigneDto> lignes = Stream.concat(nombres.keySet().stream(), avant.keySet().stream()).distinct().sorted(ClassementEtudiants.ordre(axe)).map(v -> {
            long n = nombres.getOrDefault(v, 0L);
            Long passe = precedents == null ? null : avant.getOrDefault(v, 0L);
            return ligne(v, n, part(n, inscrits.size()), passe, difference(n, passe));
        }).toList();
        Long totalPasse = precedents == null ? null : (long) precedents.size();
        return new TableauDto("Par " + axe.getLibelle().substring(0, 1).toLowerCase() + axe.getLibelle().substring(1), note,
                List.of(texte(axe.getLibelle()), nombre("Étudiants"), taux("Part"), nombre("Année précédente"), ecart("Écart")), lignes,
                valeurs("Total", inscrits.size(), part(inscrits.size(), inscrits.size()), totalPasse, difference(inscrits.size(), totalPasse)), 1, false);
    }

    private static boolean nouveau(Inscrit i) {
        return i.inscription().getType() == TypeInscriptionUniversitaire.ADMISSION;
    }

    private static long compter(Collection<Inscrit> inscrits, Predicate<Inscrit> choix) {
        return inscrits.stream().filter(choix).count();
    }

    private static Map<Niveau, List<Inscrit>> parNiveau(List<Inscrit> inscrits) {
        return inscrits.stream().collect(Collectors.groupingBy(i -> new Niveau(i.formation().intitule(), i.inscription().getNiveau())));
    }

    private static <T> Set<T> cles(Map<T, ?> unes, Map<T, ?> autres) {
        Set<T> cles = new TreeSet<>(unes.keySet());
        cles.addAll(autres.keySet());
        return cles;
    }

    // --- Admissions et inscriptions ---

    private record Admission(long capacite, long candidatures, long admis, long inscrits) {

        private static final Admission VIDE = new Admission(0, 0, 0, 0);

        Admission plus(Admission a) {
            return new Admission(capacite + a.capacite, candidatures + a.candidatures, admis + a.admis, inscrits + a.inscrits);
        }
    }

    Resultat admissions(Annees annees) {
        Map<Niveau, Admission> maintenant = admissions(annees.annee());
        Map<Niveau, Admission> avant = annees.precedente() == null ? Map.of() : admissions(annees.precedente());
        boolean compare = annees.precedente() != null;
        Admission total = maintenant.values().stream().reduce(Admission.VIDE, Admission::plus);
        Admission passe = avant.values().stream().reduce(Admission.VIDE, Admission::plus);
        List<ChiffreDto> chiffres = List.of(
                chiffre("Places ouvertes", total.capacite(), compare, passe.capacite(), "Capacité de toutes les campagnes d'admission de l'année."),
                chiffre("Candidatures", total.candidatures(), compare, passe.candidatures(), "Dossiers déposés, sans les brouillons."),
                chiffre("Admis", total.admis(), compare, passe.admis(), "Candidatures admises."),
                chiffre("Admis inscrits", total.inscrits(), compare, passe.inscrits(), "Candidats admis dont l'inscription est validée."),
                new ChiffreDto("Places remplies", FormatStatistique.TAUX, part(total.inscrits(), total.capacite()), compare ? part(passe.inscrits(), passe.capacite()) : null,
                        "Admis inscrits, divisés par les places ouvertes."));
        List<LigneDto> lignes = cles(maintenant, avant).stream().map(n -> {
            Admission a = maintenant.getOrDefault(n, Admission.VIDE);
            Admission p = compare ? avant.getOrDefault(n, Admission.VIDE) : null;
            return ligne(n.formation(), n.niveau(), a.capacite(), a.candidatures(), a.admis(), a.inscrits(), part(a.inscrits(), a.capacite()), p == null ? null : p.candidatures(),
                    p == null ? null : p.inscrits(), p == null ? null : a.inscrits() - p.inscrits());
        }).toList();
        TableauDto campagnes = new TableauDto("Admissions par formation", null,
                List.of(texte("Formation"), nombre("Année d'études"), nombre("Places"), nombre("Candidatures"), nombre("Admis"), nombre("Inscrits"), taux("Places remplies"),
                        nombre("Candidatures, année précédente"), nombre("Inscrits, année précédente"), ecart("Écart d'inscrits")), lignes,
                valeurs("Total", null, total.capacite(), total.candidatures(), total.admis(), total.inscrits(), part(total.inscrits(), total.capacite()), compare ? passe.candidatures() : null,
                        compare ? passe.inscrits() : null, compare ? total.inscrits() - passe.inscrits() : null), 6, false);
        return new Resultat(chiffres, List.of(campagnes, inscriptions(annees)));
    }

    private static ChiffreDto chiffre(String titre, long valeur, boolean compare, long passe, String definition) {
        return new ChiffreDto(titre, FormatStatistique.NOMBRE, valeur, compare ? passe : null, definition);
    }

    private Map<Niveau, Admission> admissions(AnneeDto annee) {
        List<Campagne> campagnes = perimetre.courant().parFormation(campagneRepository.findByAnneeIdOrderByDebutDesc(annee.id()), Campagne::getFormationId);
        Map<UUID, List<Candidature>> candidatures = candidatureRepository.findByCampagneIdIn(campagnes.stream().map(Campagne::getId).toList()).stream()
                .filter(c -> c.getStatut() != StatutCandidature.BROUILLON).collect(Collectors.groupingBy(Candidature::getCampagneId));
        Set<UUID> inscrites = inscriptionRepository.findByAnneeIdAndStatut(annee.id(), StatutInscription.VALIDEE).stream().map(InscriptionUniversitaire::getCandidatureId)
                .filter(id -> id != null).collect(Collectors.toSet());
        Map<UUID, String> formations = classement.intitules();
        Map<Niveau, Admission> admissions = new TreeMap<>();
        for (Campagne c : campagnes) {
            List<Candidature> siennes = candidatures.getOrDefault(c.getId(), List.of());
            admissions.merge(new Niveau(formations.get(c.getFormationId()), c.getNiveau()), new Admission(c.getCapacite(), siennes.size(),
                    siennes.stream().filter(x -> x.getStatut() == StatutCandidature.ADMISE).count(), siennes.stream().filter(x -> inscrites.contains(x.getId())).count()), Admission::plus);
        }
        return admissions;
    }

    private TableauDto inscriptions(Annees annees) {
        Map<StatutInscription, Long> nombres = parStatut(annees.annee());
        Map<StatutInscription, Long> avant = annees.precedente() == null ? null : parStatut(annees.precedente());
        List<LigneDto> lignes = Stream.of(StatutInscription.values()).map(s -> {
            long n = nombres.getOrDefault(s, 0L);
            Long passe = avant == null ? null : avant.getOrDefault(s, 0L);
            return ligne(switch (s) {
                case EN_ATTENTE -> "En attente";
                case VALIDEE -> "Validées";
                case ANNULEE -> "Annulées";
            }, n, passe, difference(n, passe));
        }).toList();
        long total = nombres.values().stream().mapToLong(Long::longValue).sum();
        Long passe = avant == null ? null : avant.values().stream().mapToLong(Long::longValue).sum();
        return new TableauDto("Inscriptions, réinscriptions comprises", null, List.of(texte("État"), nombre("Inscriptions"), nombre("Année précédente"), ecart("Écart")), lignes,
                valeurs("Total", total, passe, difference(total, passe)), null, false);
    }

    private Map<StatutInscription, Long> parStatut(AnneeDto annee) {
        return perimetre.courant().inscriptions(inscriptionRepository.findByAnneeIdOrderByDateInscriptionDesc(annee.id())).stream().collect(Collectors.groupingBy(InscriptionUniversitaire::getStatut, Collectors.counting()));
    }

    // --- Réussite, redoublement, abandon ---

    private record Semestre(String formation, int semestre) implements Comparable<Semestre> {

        @Override
        public int compareTo(Semestre autre) {
            return new Niveau(formation, semestre).compareTo(new Niveau(autre.formation, autre.semestre));
        }
    }

    private record Parcours(long inscrits, long redoublants, long abandons) {

        private static final Parcours VIDE = new Parcours(0, 0, 0);

        Parcours plus(Parcours p) {
            return new Parcours(inscrits + p.inscrits, redoublants + p.redoublants, abandons + p.abandons);
        }
    }

    Resultat reussite(Annees annees) {
        Map<Semestre, List<DecisionJury>> decisions = decisions(annees.annee());
        Map<Semestre, List<DecisionJury>> avant = annees.precedente() == null ? null : decisions(annees.precedente());
        Map<String, Parcours> parcours = parcours(annees.annee());
        Map<String, Parcours> parcoursAvant = annees.precedente() == null ? null : parcours(annees.precedente());
        List<DecisionJury> toutes = decisions.values().stream().flatMap(List::stream).toList();
        List<DecisionJury> toutesAvant = avant == null ? null : avant.values().stream().flatMap(List::stream).toList();
        Parcours total = parcours.values().stream().reduce(Parcours.VIDE, Parcours::plus);
        Parcours passe = parcoursAvant == null ? null : parcoursAvant.values().stream().reduce(Parcours.VIDE, Parcours::plus);
        List<ChiffreDto> chiffres = List.of(
                new ChiffreDto("Taux de réussite", FormatStatistique.TAUX, reussite(toutes), toutesAvant == null ? null : reussite(toutesAvant),
                        "Semestres validés, divisés par les semestres jugés. On prend la dernière décision signée du jury pour chaque étudiant et chaque semestre. "
                                + "Un étudiant qui attend le rattrapage n'est pas encore compté. Un passage avec dette n'est pas une réussite."),
                new ChiffreDto("Taux de redoublement", FormatStatistique.TAUX, part(total.redoublants(), total.inscrits()), passe == null ? null : part(passe.redoublants(), passe.inscrits()),
                        "Étudiants inscrits cette année comme redoublants, divisés par tous les inscrits de l'année."),
                new ChiffreDto("Taux d'abandon", FormatStatistique.TAUX, part(total.abandons(), total.inscrits()), passe == null ? null : part(passe.abandons(), passe.inscrits()),
                        "Étudiants inscrits cette année et sortis pour abandon entre le premier et le dernier jour de l'année, divisés par tous les inscrits de l'année."));

        Map<Semestre, List<DecisionJury>> passees = avant == null ? Map.of() : avant;
        List<LigneDto> semestres = cles(decisions, passees).stream()
                .map(s -> new LigneDto(resultats(s.formation(), s.semestre(), decisions.getOrDefault(s, List.of()), passees.getOrDefault(s, List.of())), null)).toList();
        List<LigneDto> formations = cles(parcours, parcoursAvant == null ? Map.of() : parcoursAvant).stream().map(f -> {
            Parcours p = parcours.getOrDefault(f, Parcours.VIDE);
            Parcours a = parcoursAvant == null ? Parcours.VIDE : parcoursAvant.getOrDefault(f, Parcours.VIDE);
            return ligne(f, p.inscrits(), p.redoublants(), part(p.redoublants(), p.inscrits()), part(a.redoublants(), a.inscrits()), p.abandons(), part(p.abandons(), p.inscrits()),
                    part(a.abandons(), a.inscrits()));
        }).toList();
        Parcours ancien = passe == null ? Parcours.VIDE : passe;
        return new Resultat(chiffres, List.of(
                new TableauDto("Résultats des jurys par semestre", "Seuls les jurys signés comptent.",
                        List.of(texte("Formation"), nombre("Semestre"), nombre("Jugés"), nombre("Validés"), nombre("Avec dette"), nombre("Ajournés"), nombre("Exclus"),
                                nombre("Attendent le rattrapage"), taux("Réussite"), taux("Réussite, année précédente")), semestres,
                        resultats("Total", null, toutes, toutesAvant == null ? List.of() : toutesAvant), 8, false),
                new TableauDto("Redoublement et abandon par formation", null,
                        List.of(texte("Formation"), nombre("Inscrits"), nombre("Redoublants"), taux("Redoublement"), taux("Redoublement, année précédente"), nombre("Abandons"), taux("Abandon"),
                                taux("Abandon, année précédente")), formations,
                        valeurs("Total", total.inscrits(), total.redoublants(), part(total.redoublants(), total.inscrits()), part(ancien.redoublants(), ancien.inscrits()), total.abandons(),
                                part(total.abandons(), total.inscrits()), part(ancien.abandons(), ancien.inscrits())), null, false)));
    }

    private static List<Object> resultats(String nom, Integer semestre, List<DecisionJury> decisions, List<DecisionJury> avant) {
        return valeurs(nom, semestre, juges(decisions), rendues(decisions, DecisionJury.VALIDE), rendues(decisions, DecisionJury.DETTE), rendues(decisions, DecisionJury.AJOURNE),
                rendues(decisions, DecisionJury.EXCLUSION), rendues(decisions, DecisionJury.RATTRAPAGE), reussite(decisions), reussite(avant));
    }

    private static long rendues(List<DecisionJury> decisions, DecisionJury decision) {
        return decisions.stream().filter(d -> d == decision).count();
    }

    private static long juges(List<DecisionJury> decisions) {
        return decisions.size() - rendues(decisions, DecisionJury.RATTRAPAGE);
    }

    private static Double reussite(List<DecisionJury> decisions) {
        return part(rendues(decisions, DecisionJury.VALIDE), juges(decisions));
    }

    /** Dernière décision signée de chaque étudiant inscrit, par formation et semestre. */
    private Map<Semestre, List<DecisionJury>> decisions(AnneeDto annee) {
        Set<UUID> inscrits = inscriptionRepository.findByAnneeIdAndStatut(annee.id(), StatutInscription.VALIDEE).stream().map(InscriptionUniversitaire::getId).collect(Collectors.toSet());
        Map<UUID, Jury> jurys = perimetre.courant().parFormation(juryRepository.findByAnneeIdAndStatut(annee.id(), StatutJury.SIGNE), Jury::getFormationId).stream().collect(Collectors.toMap(Jury::getId, Function.identity()));
        Map<UUID, String> formations = classement.intitules();
        Map<Semestre, Map<UUID, DecisionJury>> dernieres = new HashMap<>();
        decisionRepository.findByJuryIdIn(jurys.keySet()).stream().filter(d -> inscrits.contains(d.getInscriptionId()) && d.getDecision() != null)
                .sorted(Comparator.comparingInt((JuryDecision d) -> jurys.get(d.getJuryId()).getSession())).forEach(d -> {
                    Jury j = jurys.get(d.getJuryId());
                    dernieres.computeIfAbsent(new Semestre(formations.get(j.getFormationId()), j.getSemestre()), s -> new HashMap<>()).put(d.getInscriptionId(), d.getDecision());
                });
        return dernieres.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, x -> List.copyOf(x.getValue().values())));
    }

    private Map<String, Parcours> parcours(AnneeDto annee) {
        Set<UUID> partis = departRepository.findByEtablissementIdOrderByDateEffetDescSaisiLeDesc(TenantContext.get()).stream()
                .filter(d -> d.getMotif() == MotifDepart.ABANDON && d.getDateRetour() == null && !d.getDateEffet().isBefore(annee.dateDebut()) && !d.getDateEffet().isAfter(annee.dateFin()))
                .map(Depart::getEleveId).collect(Collectors.toSet());
        return classement.inscrits(annee.id()).stream().collect(Collectors.toMap(i -> i.formation().intitule(), i -> {
            Eleve e = i.eleve();
            return new Parcours(1, i.inscription().getType() == TypeInscriptionUniversitaire.REDOUBLEMENT ? 1 : 0, partis.contains(e.getId()) ? 1 : 0);
        }, Parcours::plus));
    }
}
