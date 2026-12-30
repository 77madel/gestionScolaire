package com.gestionscolaire.edt;

import com.gestionscolaire.edt.DisponibiliteService.Disponibilites;
import com.gestionscolaire.edt.HoraireService.Semaine;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.GrilleHoraire;
import com.gestionscolaire.model.Matiere;
import com.gestionscolaire.model.MatiereNiveau;
import com.gestionscolaire.model.PlageHoraire;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.MatiereNiveauRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Ce que l'école doit placer dans la semaine : matières, heures, enseignants, salles et disponibilités. À appeler pendant la transaction. */
@Component
@RequiredArgsConstructor
class ProgrammeService {

    private final ClasseRepository classeRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final MatiereNiveauRepository matiereNiveauRepository;
    private final InscriptionRepository inscriptionRepository;
    private final SalleRepository salleRepository;
    private final HoraireService horaires;
    private final DisponibiliteService disponibilites;

    /** nombre : cours par semaine. enseignant vide : personne n'est affecté. */
    record Demande(List<Classe> classes, Matiere matiere, Enseignant enseignant, int nombre) {

        String nomsDesClasses() {
            return classes.stream().map(Classe::getNom).collect(Collectors.joining(" + "));
        }
    }

    record Programme(List<Classe> classes, Map<UUID, Semaine> semaines, Map<UUID, Integer> effectifs, List<Salle> salles, Disponibilites disponibilites, List<Demande> demandes) {

        int effectif(List<Classe> reunies) {
            return reunies.stream().mapToInt(c -> effectifs.getOrDefault(c.getId(), 0)).sum();
        }

        /** Heures communes à toutes les classes, où l'enseignant peut venir. */
        List<PlageHoraire> heures(Demande d) {
            return semaines.get(d.classes().get(0).getId()).seances().stream()
                    .filter(p -> d.classes().stream().allMatch(c -> semaines.get(c.getId()).seances().contains(p)))
                    .filter(p -> d.enseignant() == null || disponibilites.peut(d.enseignant().getId(), p)).toList();
        }

        boolean salleDuType(String type) {
            return salles.stream().anyMatch(s -> type.equalsIgnoreCase(s.getTypeEquipement()));
        }

        /** La salle de la classe, puis une salle ordinaire assez grande, puis les autres. Un type exigé n'en laisse pas d'autre, s'il existe dans l'école. */
        List<UUID> salles(Demande d) {
            String type = d.matiere().getTypeSalle();
            int effectif = effectif(d.classes());
            Set<UUID> habituelles = classes.stream().filter(c -> c.getSalle() != null).map(c -> c.getSalle().getId()).collect(Collectors.toSet());
            Comparator<Salle> taille = Comparator.comparing((Salle s) -> s.getCapacite() < effectif).thenComparing(s -> s.getCapacite() < effectif ? -s.getCapacite() : s.getCapacite());
            if (type != null && salleDuType(type)) {
                return salles.stream().filter(s -> type.equalsIgnoreCase(s.getTypeEquipement())).sorted(taille).map(Salle::getId).toList();
            }
            Set<UUID> ordre = new LinkedHashSet<>();
            d.classes().stream().map(Classe::getSalle).filter(s -> s != null && s.getCapacite() >= effectif).forEach(s -> ordre.add(s.getId()));
            salles.stream().sorted(Comparator.comparing((Salle s) -> s.getCapacite() < effectif).thenComparing(s -> s.getTypeEquipement() != null)
                    .thenComparing(s -> habituelles.contains(s.getId())).thenComparing(taille)).forEach(s -> ordre.add(s.getId()));
            return List.copyOf(ordre);
        }
    }

    Disponibilites lireDisponibilites(UUID anneeId) {
        return disponibilites.pour(anneeId);
    }

    Programme lire(UUID anneeId) {
        UUID ecole = TenantContext.get();
        List<Classe> classes = classeRepository.findCompletes(anneeId, ecole);
        List<GrilleHoraire> grilles = horaires.grilles();
        Map<UUID, Semaine> semaines = new HashMap<>();
        classes.forEach(c -> semaines.put(c.getId(), HoraireService.semaine(grilles, c)));
        Map<UUID, Integer> effectifs = new HashMap<>();
        inscriptionRepository.compterParClasse(anneeId, ecole).forEach(l -> effectifs.put((UUID) l[0], ((Number) l[1]).intValue()));
        Map<UUID, List<AffectationEnseignant>> affectations = affectationRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, ecole).stream().collect(Collectors.groupingBy(a -> a.getClasse().getId()));
        Map<UUID, List<MatiereNiveau>> programmes = matiereNiveauRepository.findByEtablissementId(ecole).stream().collect(Collectors.groupingBy(m -> m.getNiveau().getId()));

        Map<String, Demande> demandes = new LinkedHashMap<>();
        for (Classe classe : classes) {
            Map<UUID, MatiereNiveau> programme = programme(programmes.getOrDefault(classe.getNiveau().getId(), List.of()), classe);
            Map<UUID, List<AffectationEnseignant>> parMatiere = affectations.getOrDefault(classe.getId(), List.of()).stream()
                    .collect(Collectors.groupingBy(a -> a.getMatiere().getId(), LinkedHashMap::new, Collectors.toList()));
            int duree = semaines.get(classe.getId()).dureeMinutes();
            for (MatiereNiveau m : programme.values()) {
                if (!parMatiere.containsKey(m.getMatiere().getId())) {
                    ajouter(demandes, classe.getId() + "/" + m.getMatiere().getId(), new Demande(List.of(classe), m.getMatiere(), null, nombre(m.getVolumeHoraireHebdo(), duree)));
                }
            }
            parMatiere.forEach((matiereId, siennes) -> {
                for (AffectationEnseignant a : siennes) {
                    // Un seul enseignant fait toutes les heures du programme ; à plusieurs, chacun fait celles qui lui sont confiées.
                    BigDecimal volume = siennes.size() == 1 && programme.containsKey(matiereId) ? programme.get(matiereId).getVolumeHoraireHebdo() : a.getVolumeHoraire();
                    String cle = a.getCodeRegroupement() == null ? a.getId().toString() : a.getCodeRegroupement() + "/" + matiereId + "/" + a.getEnseignant().getId();
                    ajouter(demandes, cle, new Demande(List.of(classe), a.getMatiere(), a.getEnseignant(), nombre(volume, duree)));
                }
            });
        }
        return new Programme(classes, semaines, effectifs, salleRepository.findByEtablissementId(ecole), disponibilites.pour(anneeId), demandes.values().stream().filter(d -> d.nombre() > 0).toList());
    }

    /** Une ligne de la série de la classe l'emporte sur celle du niveau. */
    static Map<UUID, MatiereNiveau> programme(List<MatiereNiveau> lignes, Classe classe) {
        Map<UUID, MatiereNiveau> programme = new LinkedHashMap<>();
        lignes.stream().filter(m -> m.getFiliere() == null).forEach(m -> programme.put(m.getMatiere().getId(), m));
        if (classe.getFiliere() != null) {
            lignes.stream().filter(m -> m.getFiliere() != null && m.getFiliere().getId().equals(classe.getFiliere().getId())).forEach(m -> programme.put(m.getMatiere().getId(), m));
        }
        return programme;
    }

    private static void ajouter(Map<String, Demande> demandes, String cle, Demande nouvelle) {
        demandes.merge(cle, nouvelle, (a, b) -> {
            List<Classe> reunies = new ArrayList<>(a.classes());
            reunies.addAll(b.classes());
            return new Demande(reunies, a.matiere(), a.enseignant(), Math.max(a.nombre(), b.nombre()));
        });
    }

    private static int nombre(BigDecimal heures, int duree) {
        return heures.multiply(BigDecimal.valueOf(60)).divide(BigDecimal.valueOf(duree), 0, RoundingMode.HALF_UP).intValue();
    }
}
