package com.gestionscolaire.pilotage;

import com.gestionscolaire.dto.PilotageEcoleDtos.*;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Chiffres demandés par le CAP et l'académie, à une date donnée (STA-04). */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class EtatsOfficiels {

    private static final int AGE_MIN = 3, AGE_MAX = 30;

    private final EtablissementRepository etablissementRepository;
    private final InscriptionRepository inscriptionRepository;
    private final SortieEleveRepository sortieRepository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final UtilisateurRepository utilisateurRepository;

    EtatStatistiqueDto calculer(AnneeScolaire annee, LocalDate au) {
        UUID ecole = TenantContext.get();
        int anneeAge = annee.getDateDebut().getYear();
        Map<UUID, SortieEleve> sorties = sortieRepository.findByEtablissementId(ecole).stream().filter(s -> !s.getDateSortie().isBefore(annee.getDateDebut()) && !s.getDateSortie().isAfter(au)).collect(Collectors.toMap(s -> s.getEleve().getId(), s -> s));
        List<Inscription> venus = inscriptionRepository.findComptes(annee.getId(), ecole).stream().filter(i -> !i.getDateInscription().isAfter(au)).toList();
        List<Inscription> presents = venus.stream().filter(i -> !sorties.containsKey(i.getEleve().getId())).toList(), partis = venus.stream().filter(i -> sorties.containsKey(i.getEleve().getId())).toList();
        List<Classe> classes = classeRepository.findCompletes(annee.getId(), ecole);
        List<Niveau> niveaux = new ArrayList<>(classes.stream().map(Classe::getNiveau).collect(Collectors.toMap(Niveau::getId, n -> n, (a, b) -> a, LinkedHashMap::new)).values());

        List<NiveauEtatDto> lignes = niveaux.stream().map(n -> {
            List<Inscription> siens = du(presents, n);
            Predicate<Inscription> redouble = EtatsOfficiels::redouble, abandon = i -> sorties.get(i.getEleve().getId()).getMotif() == MotifSortie.DEMISSION, nouveau = i -> i.getType() == TypeInscription.NOUVELLE && !redouble(i);
            return new NiveauEtatDto(n.getLibelle(), (int) classes.stream().filter(c -> c.getNiveau().getId().equals(n.getId())).count(), nombre(siens, Sexe.M, i -> true), nombre(siens, Sexe.F, i -> true), nombre(siens, Sexe.M, nouveau), nombre(siens, Sexe.F, nouveau),
                    nombre(siens, Sexe.M, redouble), nombre(siens, Sexe.F, redouble), nombre(du(partis, n), Sexe.M, abandon), nombre(du(partis, n), Sexe.F, abandon));
        }).toList();

        List<Integer> ages = presents.stream().map(i -> age(i, anneeAge)).filter(EtatsOfficiels::possible).distinct().sorted().toList();
        List<LigneAgeDto> parAge = niveaux.stream().map(n -> new LigneAgeDto(n.getLibelle(), parAge(du(presents, n), ages, anneeAge, Sexe.M), parAge(du(presents, n), ages, anneeAge, Sexe.F))).toList();
        List<RepartitionDto> statuts = Arrays.stream(OrigineInscription.values()).map(o -> new RepartitionDto(libelle(o), nombre(presents, Sexe.M, i -> i.getOrigine() == o), nombre(presents, Sexe.F, i -> i.getOrigine() == o))).filter(r -> r.garcons() + r.filles() > 0).toList();
        List<RepartitionDto> departs = Arrays.stream(MotifSortie.values())
                .map(m -> new RepartitionDto(libelle(m), nombre(partis, Sexe.M, i -> sorties.get(i.getEleve().getId()).getMotif() == m), nombre(partis, Sexe.F, i -> sorties.get(i.getEleve().getId()).getMotif() == m))).filter(r -> r.garcons() + r.filles() > 0).toList();

        List<Enseignant> enseignants = enseignantRepository.findByEtablissementId(ecole).stream().filter(e -> e.getStatut() == StatutCompte.ACTIF && (e.getDateEmbauche() == null || !e.getDateEmbauche().isAfter(au))).toList();
        return new EtatStatistiqueDto(etablissementRepository.findById(ecole).orElseThrow().getNom(), annee.getLibelle(), au, anneeAge, lignes, new AgesDto(ages, parAge), statuts, departs, personnel(ecole, enseignants),
                enseignants.stream().collect(Collectors.groupingBy(e -> e.getDiplome() == null ? "Non précisé" : e.getDiplome(), TreeMap::new, Collectors.counting())).entrySet().stream().map(d -> new NombreDto(d.getKey(), d.getValue().intValue())).toList(),
                aVerifier(presents, enseignants, anneeAge, ecole));
    }

    private List<PersonnelEtatDto> personnel(UUID ecole, List<Enseignant> enseignants) {
        Stream<PersonnelEtatDto> cours = Arrays.stream(TypePersonnel.values()).map(t -> {
            List<Enseignant> siens = enseignants.stream().filter(e -> e.getTypePersonnel() == t).toList();
            return new PersonnelEtatDto(libelle(t), (int) siens.stream().filter(e -> e.getSexe() == Sexe.M).count(), (int) siens.stream().filter(e -> e.getSexe() == Sexe.F).count(), (int) siens.stream().filter(e -> e.getSexe() == null).count());
        });
        Map<Role, Long> comptes = utilisateurRepository.findByEtablissementId(ecole).stream().filter(Utilisateur::accesOuvert).collect(Collectors.groupingBy(Utilisateur::getRole, Collectors.counting()));
        Stream<PersonnelEtatDto> autres = Stream.of(Role.ADMINISTRATEUR, Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE, Role.SURVEILLANCE, Role.ECONOME).map(r -> new PersonnelEtatDto(libelle(r), 0, 0, comptes.getOrDefault(r, 0L).intValue()));
        return Stream.concat(cours, autres).filter(p -> p.hommes() + p.femmes() + p.nonPrecise() > 0).toList();
    }

    private List<String> aVerifier(List<Inscription> presents, List<Enseignant> enseignants, int anneeAge, UUID ecole) {
        List<String> liste = new ArrayList<>();
        long attente = inscriptionRepository.countByEtablissementIdAndStatut(ecole, StatutDossier.EN_ATTENTE);
        if (attente > 0) {
            liste.add(attente == 1 ? "1 inscription attend encore votre validation : elle n'est pas comptée." : attente + " inscriptions attendent encore votre validation : elles ne sont pas comptées.");
        }
        List<Inscription> douteux = presents.stream().filter(i -> !possible(age(i, anneeAge))).toList();
        if (!douteux.isEmpty()) {
            liste.add("Date de naissance à corriger, l'élève n'est pas dans le tableau des âges : " + douteux.stream().limit(5).map(i -> i.getEleve().getPrenom() + " " + i.getEleve().getNom()).collect(Collectors.joining(", ")) + (douteux.size() > 5 ? " et " + (douteux.size() - 5) + " autres." : "."));
        }
        long sansSexe = enseignants.stream().filter(e -> e.getSexe() == null).count(), sansDiplome = enseignants.stream().filter(e -> e.getDiplome() == null).count();
        if (sansSexe > 0) {
            liste.add("Homme ou femme n'est pas indiqué pour " + sansSexe + (sansSexe == 1 ? " enseignant" : " enseignants") + ". Complétez leur fiche.");
        }
        if (sansDiplome > 0) {
            liste.add("Le diplôme n'est pas indiqué pour " + sansDiplome + (sansDiplome == 1 ? " enseignant." : " enseignants."));
        }
        return liste;
    }

    private static List<Inscription> du(List<Inscription> liste, Niveau n) {
        return liste.stream().filter(i -> i.getClasse().getNiveau().getId().equals(n.getId())).toList();
    }

    private static int nombre(List<Inscription> liste, Sexe sexe, Predicate<Inscription> si) {
        return (int) liste.stream().filter(i -> i.getEleve().getSexe() == sexe && si.test(i)).count();
    }

    private static List<Integer> parAge(List<Inscription> liste, List<Integer> ages, int annee, Sexe sexe) {
        return ages.stream().map(a -> nombre(liste, sexe, i -> age(i, annee) == a)).toList();
    }

    private static boolean redouble(Inscription i) {
        return i.getType() == TypeInscription.REDOUBLEMENT || i.getOrigine() == OrigineInscription.REDOUBLANT;
    }

    /** Atteint au 31 décembre : juste même pour un élève « né vers », dont seule l'année est connue. */
    private static int age(Inscription i, int annee) {
        return annee - i.getEleve().getDateNaissance().getYear();
    }

    private static boolean possible(int age) {
        return age >= AGE_MIN && age <= AGE_MAX;
    }

    private static String libelle(OrigineInscription o) {
        return switch (o) {
            case FAMILLE -> "Inscrits par leur famille";
            case ORIENTE_ETAT -> "Orientés par l'État";
            case TRANSFERT -> "Venus d'une autre école";
            case REDOUBLANT -> "Redoublants";
            case CANDIDAT_LIBRE -> "Candidats libres";
        };
    }

    private static String libelle(MotifSortie m) {
        return switch (m) {
            case DIPLOME -> "Diplômés";
            case DEMISSION -> "Abandons";
            case TRANSFERT -> "Partis dans une autre école";
            case EXCLUSION -> "Exclus";
            case ORIENTE_LYCEE -> "Orientés au lycée";
            case NON_ADMIS -> "Non admis à l'examen";
        };
    }

    private static String libelle(TypePersonnel t) {
        return switch (t) {
            case PERMANENT -> "Enseignants permanents";
            case VACATAIRE -> "Enseignants vacataires";
            case FONCTIONNAIRE -> "Enseignants fonctionnaires";
        };
    }

    private static String libelle(Role r) {
        return switch (r) {
            case ADMINISTRATEUR -> "Direction";
            case SECRETARIAT -> "Secrétariat";
            case RESPONSABLE_PEDAGOGIQUE -> "Responsables pédagogiques";
            case SURVEILLANCE -> "Surveillance";
            default -> "Économat";
        };
    }
}
