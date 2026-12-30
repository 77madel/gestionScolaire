package com.gestionscolaire.edt;

import com.gestionscolaire.dto.EdtDtos.ControleDto;
import com.gestionscolaire.dto.EdtDtos.ManqueDto;
import com.gestionscolaire.dto.EdtDtos.ProblemeDto;
import com.gestionscolaire.edt.ProgrammeService.Demande;
import com.gestionscolaire.edt.ProgrammeService.Programme;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.PlageHoraire;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Dit ce qui empêche un emploi du temps complet, et comment y remédier (EDT-02, EDT-09). */
final class ControleEdt {

    private ControleEdt() {
    }

    static ControleDto controler(Programme p, List<CreneauEdt> cours) {
        List<ProblemeDto> problemes = new ArrayList<>();
        conflits(cours, problemes);
        classes(p, problemes);
        enseignants(p, problemes);
        salles(p, problemes);
        hors(p, cours, problemes);
        programme(p, cours, problemes);
        return new ControleDto(problemes, manques(p, cours));
    }

    /** Pourquoi ce cours ne peut pas aller là ; vide s'il peut. */
    static List<String> conflits(CreneauEdt nouveau, List<CreneauEdt> autres) {
        List<String> conflits = new ArrayList<>();
        for (CreneauEdt a : autres) {
            if (!a.plage().chevauche(nouveau.plage())) {
                continue;
            }
            if (a.getClasse().getId().equals(nouveau.getClasse().getId())) {
                conflits.add("la classe " + a.getClasse().getNom() + " a déjà " + a.getMatiere().getLibelle() + " " + quand(a.plage()));
            } else if (nouveau.getCodeRegroupement() != null && nouveau.getCodeRegroupement().equals(a.getCodeRegroupement())) {
                continue;
            }
            if (a.getEnseignant().getId().equals(nouveau.getEnseignant().getId())) {
                conflits.add(nom(a.getEnseignant()) + " a déjà cours en " + a.getClasse().getNom() + " " + quand(a.plage()));
            }
            if (a.getSalle().getId().equals(nouveau.getSalle().getId())) {
                conflits.add("la salle " + a.getSalle().getNom() + " est déjà prise par " + a.getClasse().getNom() + " " + quand(a.plage()));
            }
        }
        return conflits.stream().distinct().toList();
    }

    private static void conflits(List<CreneauEdt> cours, List<ProblemeDto> vers) {
        for (int i = 0; i < cours.size(); i++) {
            for (String c : conflits(cours.get(i), cours.subList(i + 1, cours.size()))) {
                vers.add(new ProblemeDto(true, cours.get(i).getClasse().getNom(), "Deux cours en même temps : " + c + ".", "Déplacez ou retirez l'un des deux."));
            }
        }
    }

    private static void classes(Programme p, List<ProblemeDto> vers) {
        for (Classe classe : p.classes()) {
            List<Demande> siennes = p.demandes().stream().filter(d -> d.classes().contains(classe)).toList();
            if (siennes.isEmpty()) {
                vers.add(new ProblemeDto(false, classe.getNom(), "Aucune matière n'est prévue pour ce niveau.", "Ajoutez les matières et leurs heures dans « Matières »."));
                continue;
            }
            int demandes = siennes.stream().mapToInt(Demande::nombre).sum(), heures = p.semaines().get(classe.getId()).seances().size();
            if (demandes > heures) {
                vers.add(new ProblemeDto(true, classe.getNom(), demandes + " cours demandés pour " + heures + " heures de cours dans la semaine.",
                        "Retirez " + (demandes - heures) + " heure(s) à une matière, ou ajoutez des heures dans « Horaires »."));
            }
            List<String> sans = siennes.stream().filter(d -> d.enseignant() == null).map(d -> d.matiere().getLibelle()).toList();
            if (!sans.isEmpty()) {
                vers.add(new ProblemeDto(false, classe.getNom(), "Sans enseignant : " + String.join(", ", sans) + ".", "Confiez ces matières dans « Affectations »."));
            }
        }
    }

    private static void enseignants(Programme p, List<ProblemeDto> vers) {
        Map<Enseignant, List<Demande>> parEnseignant = new LinkedHashMap<>();
        Map<UUID, Enseignant> connus = new LinkedHashMap<>();
        for (Demande d : p.demandes()) {
            if (d.enseignant() != null) {
                parEnseignant.computeIfAbsent(connus.computeIfAbsent(d.enseignant().getId(), k -> d.enseignant()), k -> new ArrayList<>()).add(d);
            }
        }
        parEnseignant.forEach((enseignant, siennes) -> {
            int demandes = siennes.stream().mapToInt(Demande::nombre).sum();
            Set<PlageHoraire> heures = new HashSet<>();
            siennes.forEach(d -> heures.addAll(p.heures(d)));
            // Des classes n'ont pas toujours les mêmes horaires : on compte ce que l'enseignant peut faire sans se dédoubler.
            int possibles = sansChevauchement(heures);
            if (demandes > possibles) {
                boolean limite = p.disponibilites().limite(enseignant.getId());
                vers.add(new ProblemeDto(true, nom(enseignant), demandes + " cours à faire pour " + possibles + " heures " + (limite ? "où il ou elle peut venir." : "de cours dans la semaine."),
                        "Confiez " + (demandes - possibles) + " cours à un autre enseignant" + (limite ? ", ou élargissez ses disponibilités." : ".")));
            }
        });
    }

    private static int sansChevauchement(Set<PlageHoraire> heures) {
        int total = 0;
        PlageHoraire dernier = null;
        for (PlageHoraire h : heures.stream().sorted(java.util.Comparator.comparing(PlageHoraire::jour).thenComparing(PlageHoraire::fin)).toList()) {
            if (dernier == null || !dernier.chevauche(h)) {
                total++;
                dernier = h;
            }
        }
        return total;
    }

    private static void salles(Programme p, List<ProblemeDto> vers) {
        if (p.salles().isEmpty()) {
            vers.add(new ProblemeDto(true, "Salles", "Aucune salle n'est enregistrée.", "Créez vos salles dans « Salles »."));
            return;
        }
        Map<String, Integer> parType = new LinkedHashMap<>();
        for (Demande d : p.demandes()) {
            String type = d.matiere().getTypeSalle();
            if (type == null) {
                continue;
            }
            if (!p.salleDuType(type)) {
                String probleme = "Cette matière demande une salle « " + type + " », et l'école n'en a pas.";
                if (vers.stream().noneMatch(v -> v.probleme().equals(probleme) && v.sujet().equals(d.matiere().getLibelle()))) {
                    vers.add(new ProblemeDto(false, d.matiere().getLibelle(), probleme, "Créez cette salle, ou retirez ce besoin de la matière. En attendant, une salle ordinaire est prise."));
                }
            } else {
                parType.merge(type.toLowerCase(), d.nombre(), Integer::sum);
            }
        }
        int heures = p.semaines().values().stream().mapToInt(s -> s.seances().size()).max().orElse(0);
        parType.forEach((type, demandes) -> {
            long salles = p.salles().stream().filter(s -> type.equalsIgnoreCase(s.getTypeEquipement())).count();
            if (demandes > salles * heures) {
                vers.add(new ProblemeDto(true, "Salles « " + type + " »", demandes + " cours demandés pour " + salles * heures + " heures de salle.", "Ajoutez une salle de ce type, ou réduisez les heures."));
            }
        });
        // À une même heure, il faut une salle par classe présente ; les deux vacations se suivent dans les mêmes salles.
        int total = p.demandes().stream().mapToInt(Demande::nombre).sum();
        long distinctes = p.semaines().values().stream().flatMap(s -> s.seances().stream()).distinct().count();
        if (total > p.salles().size() * distinctes) {
            vers.add(new ProblemeDto(true, "Salles", total + " cours à placer pour " + p.salles().size() * distinctes + " heures de salle.", "Ajoutez une salle, ou passez des classes en double vacation."));
        }
    }

    /** Cours placés que les réglages d'aujourd'hui n'acceptent plus. */
    private static void hors(Programme p, List<CreneauEdt> cours, List<ProblemeDto> vers) {
        for (CreneauEdt c : cours) {
            if (!p.disponibilites().peut(c.getEnseignant().getId(), c.plage())) {
                vers.add(new ProblemeDto(false, nom(c.getEnseignant()), "Cours en " + c.getClasse().getNom() + " " + quand(c.plage()) + ", hors de ses disponibilités.", "Déplacez ce cours."));
            }
            int effectif = p.effectifs().getOrDefault(c.getClasse().getId(), 0);
            if (c.getSalle().getCapacite() < effectif && vers.stream().noneMatch(v -> v.sujet().equals(c.getClasse().getNom()) && v.probleme().startsWith("La salle " + c.getSalle().getNom() + " "))) {
                vers.add(new ProblemeDto(false, c.getClasse().getNom(), "La salle " + c.getSalle().getNom() + " a " + c.getSalle().getCapacite() + " places pour " + effectif + " élèves.", "Choisissez une salle plus grande."));
            }
        }
    }

    /** Le projet ne suit plus les affectations ou les heures du programme. */
    private static void programme(Programme p, List<CreneauEdt> cours, List<ProblemeDto> vers) {
        for (Demande d : p.demandes()) {
            int places = d.enseignant() == null ? 0 : places(p, d, cours);
            if (places > d.nombre()) {
                vers.add(new ProblemeDto(false, d.nomsDesClasses(), d.matiere().getLibelle() + " : " + places + " cours placés pour " + d.nombre() + " prévus.", "Retirez " + (places - d.nombre()) + " cours, ou augmentez les heures de la matière."));
            }
        }
        Set<String> vus = new HashSet<>();
        for (CreneauEdt c : cours) {
            boolean affecte = p.demandes().stream().anyMatch(d -> d.enseignant() != null && d.enseignant().getId().equals(c.getEnseignant().getId()) && d.matiere().getId().equals(c.getMatiere().getId())
                    && d.classes().stream().anyMatch(k -> k.getId().equals(c.getClasse().getId())));
            if (!affecte && vus.add(c.getClasse().getId() + "/" + c.getMatiere().getId() + "/" + c.getEnseignant().getId())) {
                vers.add(new ProblemeDto(false, c.getClasse().getNom(), nom(c.getEnseignant()) + " n'est plus affecté à " + c.getMatiere().getLibelle() + ".", "Retirez ces cours, ou refaites l'affectation."));
            }
        }
    }

    private static List<ManqueDto> manques(Programme p, List<CreneauEdt> cours) {
        List<ManqueDto> manques = new ArrayList<>();
        for (Demande d : p.demandes()) {
            int places = places(p, d, cours);
            if (places < d.nombre()) {
                manques.add(new ManqueDto(d.classes().stream().map(Classe::getId).toList(), d.nomsDesClasses(), d.matiere().getId(), d.matiere().getLibelle(),
                        d.enseignant() == null ? null : d.enseignant().getId(), d.enseignant() == null ? null : nom(d.enseignant()), d.nombre(), places));
            }
        }
        return manques;
    }

    /** Cours déjà placés pour cette demande, comptés en temps : un cours de deux heures en vaut deux. */
    static int places(Programme p, Demande d, List<CreneauEdt> cours) {
        Classe classe = d.classes().get(0);
        long minutes = cours.stream().filter(c -> c.getClasse().getId().equals(classe.getId()) && c.getMatiere().getId().equals(d.matiere().getId()))
                .filter(c -> d.enseignant() != null && Objects.equals(c.getEnseignant().getId(), d.enseignant().getId())).mapToLong(c -> Duration.between(c.getHeureDebut(), c.getHeureFin()).toMinutes()).sum();
        return (int) Math.round((double) minutes / p.semaines().get(classe.getId()).dureeMinutes());
    }

    static String quand(PlageHoraire p) {
        return "le " + HoraireService.jour(p.jour()) + " de " + heure(p.debut()) + " à " + heure(p.fin());
    }

    static String heure(java.time.LocalTime h) {
        return h.getHour() + " h" + (h.getMinute() == 0 ? "" : " " + String.format("%02d", h.getMinute()));
    }

    static String nom(Enseignant e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
