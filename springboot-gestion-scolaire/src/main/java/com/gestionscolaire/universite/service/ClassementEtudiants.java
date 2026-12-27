package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.universite.model.AxeEtat;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeUnite;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import com.gestionscolaire.universite.web.UniversiteDto.UniteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.Period;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Range les étudiants d'une année selon chaque critère : les effectifs et les états de la tutelle comptent ainsi les mêmes personnes. */
@Component
@RequiredArgsConstructor
class ClassementEtudiants {

    static final String PRESENT = "Présent";
    private static final String INCONNU = "Non renseigné";
    private static final List<String> AGES = List.of("Moins de 18 ans", "18 à 20 ans", "21 à 23 ans", "24 à 26 ans", "27 à 30 ans", "Plus de 30 ans");

    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final StructureService structureService;
    private final SituationService situationService;
    private final AnneeUniversitaireService anneeService;
    private final Nationalites nationalites;
    private final VueFinance vue;
    private final PerimetreCompte perimetre;

    record Inscrit(InscriptionUniversitaire inscription, Eleve eleve, FormationDto formation, Map<AxeEtat, String> valeurs) {

        String valeur(AxeEtat axe) {
            return valeurs.get(axe);
        }
    }

    /** Les inscriptions validées de l'année. */
    List<Inscrit> inscrits(UUID anneeId) {
        AnneeScolaire annee = anneeService.annee(anneeId);
        LocalDate reference = LocalDate.of(annee.getDateDebut().getYear(), 12, 31);
        List<InscriptionUniversitaire> inscriptions = perimetre.courant().inscriptions(inscriptionRepository.findByAnneeIdAndStatut(anneeId, StatutInscription.VALIDEE));
        Map<UUID, Eleve> eleves = vue.eleves(inscriptions);
        Map<UUID, Situation> situations = situationService.situations(eleves.values());
        Map<UUID, String> nations = nationalites.de(eleves.keySet());
        Map<UUID, FormationDto> formations = structureService.formations().stream().collect(Collectors.toMap(FormationDto::id, Function.identity()));
        Map<UUID, UniteDto> unites = structureService.unites().stream().collect(Collectors.toMap(UniteDto::id, Function.identity()));
        return inscriptions.stream().filter(i -> eleves.containsKey(i.getEleveId())).map(i -> {
            Eleve e = eleves.get(i.getEleveId());
            FormationDto f = formations.get(i.getFormationId());
            UniteDto unite = unites.get(f.uniteId());
            boolean departement = unite.type() == TypeUnite.DEPARTEMENT;
            Map<AxeEtat, String> valeurs = new EnumMap<>(AxeEtat.class);
            valeurs.put(AxeEtat.FACULTE, departement ? unites.get(unite.parentId()).intitule() : unite.intitule());
            valeurs.put(AxeEtat.DEPARTEMENT, departement ? unite.intitule() : "Sans département");
            valeurs.put(AxeEtat.DOMAINE, f.domaine() == null ? INCONNU : f.domaine());
            valeurs.put(AxeEtat.FORMATION, f.intitule());
            valeurs.put(AxeEtat.DIPLOME, switch (f.diplome()) {
                case LICENCE -> "Licence";
                case LICENCE_PRO -> "Licence professionnelle";
                case MASTER -> "Master";
                case DOCTORAT -> "Doctorat";
                case AUTRE -> "Autre";
            });
            valeurs.put(AxeEtat.ANNEE_ETUDES, "Année " + i.getNiveau());
            valeurs.put(AxeEtat.SEXE, e.getSexe() == Sexe.F ? "Femmes" : "Hommes");
            valeurs.put(AxeEtat.AGE, age(Period.between(e.getDateNaissance(), reference).getYears()));
            valeurs.put(AxeEtat.NATIONALITE, nations.getOrDefault(e.getId(), INCONNU));
            valeurs.put(AxeEtat.TYPE_INSCRIPTION, switch (i.getType()) {
                case ADMISSION -> "Admission";
                case PASSAGE -> "Passage";
                case REDOUBLEMENT -> "Redoublement";
                case EQUIVALENCE -> "Équivalence";
                case REPRISE -> "Reprise";
            });
            valeurs.put(AxeEtat.STATUT_FRAIS, i.getStatutTarif());
            valeurs.put(AxeEtat.SITUATION, switch (situations.get(e.getId())) {
                case PRESENT -> PRESENT;
                case SUSPENDU -> "Suspendu";
                case SORTI -> "Sorti";
            });
            return new Inscrit(i, e, f, valeurs);
        }).toList();
    }

    Map<UUID, String> intitules() {
        return structureService.formations().stream().collect(Collectors.toMap(FormationDto::id, FormationDto::intitule));
    }

    /** Les âges du plus jeune au plus vieux, le reste par ordre alphabétique, ce qu'on ignore à la fin. */
    static Comparator<String> ordre(AxeEtat axe) {
        return axe == AxeEtat.AGE ? Comparator.comparingInt(AGES::indexOf)
                : Comparator.comparing((String v) -> v.equals(INCONNU)).thenComparing(String.CASE_INSENSITIVE_ORDER).thenComparing(Comparator.naturalOrder());
    }

    private static String age(int ans) {
        return AGES.get(ans < 18 ? 0 : ans <= 20 ? 1 : ans <= 23 ? 2 : ans <= 26 ? 3 : ans <= 30 ? 4 : 5);
    }
}
