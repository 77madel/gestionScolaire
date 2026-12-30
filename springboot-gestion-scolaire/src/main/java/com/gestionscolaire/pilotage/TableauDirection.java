package com.gestionscolaire.pilotage;

import com.gestionscolaire.absences.AppelsEcoleService;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.acces.DroitsEcole;
import com.gestionscolaire.bulletins.StatistiquesNotes;
import com.gestionscolaire.dto.AbsencesDtos.CoursAppelDto;
import com.gestionscolaire.dto.PilotageEcoleDtos.*;
import com.gestionscolaire.dto.StatistiqueFinanciereDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.frais.VueFrais;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.notes.NotesManquantes;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Effectifs, absences, réussite, recouvrement, appels et notes qui manquent (STA-01). Chacun ne reçoit que ce que ses droits ouvrent. */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
class TableauDirection {

    private static final int SEMAINES = 8, JOURS_APPELS = 7, JOURS_CLASSE = 30;

    private final EtablissementRepository etablissementRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final PeriodeRepository periodeRepository;
    private final BulletinRepository bulletinRepository;
    private final Presences presences;
    private final PointsATraiter points;
    private final AppelsEcoleService appels;
    private final NotesManquantes notes;
    private final VueFrais frais;
    private final ReglesCycleResolver reglesCycle;
    private final DroitsEcole droits;
    private final AuteurCourant auteur;

    /** Appels attendus entre deux jours, et ceux qui n'ont pas été faits. */
    record Appels(int prevus, List<AppelManquantDto> manquants) {
    }

    TableauDirectionDto lire() {
        Utilisateur moi = auteur.utilisateur();
        return lire(droits.de(moi), moi.getRole() == Role.ADMINISTRATEUR);
    }

    TableauDirectionDto lire(Set<DroitEcole> droits, boolean direction) {
        UUID ecole = TenantContext.get();
        AnneeScolaire annee = annee();
        LocalDate jour = LocalDate.now();
        Map<UUID, Object[]> effectifs = inscriptionRepository.compterEffectifs(annee.getId(), ecole).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> l));
        List<Classe> classes = classeRepository.findCompletes(annee.getId(), ecole);
        boolean voitNotes = droits.contains(DroitEcole.NOTES_VOIR), voitAbsences = droits.contains(DroitEcole.ABSENCES_VOIR);

        List<Periode> commencees = periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId()).stream().filter(p -> !p.getDateDebut().isAfter(jour)).toList();
        Periode enCours = commencees.isEmpty() ? null : commencees.get(commencees.size() - 1);
        Map<UUID, Integer> reussites = new HashMap<>();
        ReussiteDto reussite = reussite(commencees, classes, reussites);
        Map<UUID, Presences.Compte> presenceClasses = voitAbsences ? presences.parClasse(jour.minusDays(JOURS_CLASSE), jour) : Map.of();
        Appels faits = voitAbsences ? appels(jour.minusDays(JOURS_APPELS - 1L), jour, annee) : new Appels(0, List.of());
        List<NoteManquanteDto> manquantes = voitNotes && enCours != null ? notesManquantes(enCours) : List.of();
        List<ClasseTableauDto> lignes = classes.stream().map(c -> new ClasseTableauDto(c.getId(), c.getNom(), c.getNiveau().getLibelle(), nombre(effectifs.get(c.getId()), 1), nombre(effectifs.get(c.getId()), 2), c.getEffectifMax(),
                presenceClasses.containsKey(c.getId()) ? presenceClasses.get(c.getId()).taux() : null, reussites.get(c.getId()))).toList();
        return new TableauDirectionDto(annee.getLibelle(), lignes.stream().mapToLong(ClasseTableauDto::eleves).sum(), lignes.stream().mapToLong(ClasseTableauDto::filles).sum(), points.lire(droits, direction),
                voitAbsences ? presences.semaines(SEMAINES, annee.getDateDebut()) : List.of(), faits.prevus(), faits.manquants(), voitNotes && enCours != null ? enCours.getLibelle() : null, enCours == null ? null : enCours.getDateLimiteSaisieNotes(),
                manquantes, reussite, droits.contains(DroitEcole.PAIEMENTS_ENSEMBLE) ? recouvrement(annee) : null, lignes);
    }

    AnneeScolaire annee() {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).orElseThrow().getAnneeScolaireActive();
        if (annee == null) {
            throw new RegleGestionException("Ouvrez d'abord une année scolaire.");
        }
        return annee;
    }

    /** Un cours qui n'est pas encore fini n'est pas en retard. Les plus récents d'abord. */
    Appels appels(LocalDate du, LocalDate au, AnneeScolaire annee) {
        LocalDateTime maintenant = LocalDateTime.now();
        LocalDate debut = du.isBefore(annee.getDateDebut()) ? annee.getDateDebut() : du, fin = au.isAfter(annee.getDateFin()) ? annee.getDateFin() : au;
        List<CoursAppelDto> cours = fin.isBefore(debut) ? List.of() : debut.datesUntil(fin.plusDays(1)).flatMap(j -> appels.duJour(j).stream()).filter(c -> c.appel() != null || c.date().atTime(c.fin()).isBefore(maintenant)).toList();
        return new Appels(cours.size(), cours.stream().filter(c -> c.appel() == null).sorted(Comparator.comparing(CoursAppelDto::date).thenComparing(CoursAppelDto::debut).reversed())
                .map(c -> new AppelManquantDto(c.date(), c.debut(), c.classe(), c.matiere(), c.enseignant())).toList());
    }

    private List<NoteManquanteDto> notesManquantes(Periode periode) {
        return notes.dePeriode(periode).stream().map(m -> new NoteManquanteDto(m.affectation().getEnseignant().getPrenom() + " " + m.affectation().getEnseignant().getNom(), m.affectation().getClasse().getNom(), m.affectation().getMatiere().getLibelle(), m.quoi()))
                .sorted(Comparator.comparing(NoteManquanteDto::enseignant).thenComparing(NoteManquanteDto::classe).thenComparing(NoteManquanteDto::matiere)).toList();
    }

    /** La dernière période qui a des bulletins ; remplit aussi la réussite de chaque classe. */
    private ReussiteDto reussite(List<Periode> commencees, List<Classe> classes, Map<UUID, Integer> parClasse) {
        for (int i = commencees.size() - 1; i >= 0; i--) {
            Map<UUID, List<Object[]>> bulletins = bulletinRepository.moyennesDeLaPeriode(commencees.get(i).getId(), TenantContext.get()).stream().collect(Collectors.groupingBy(b -> (UUID) b[0]));
            if (bulletins.isEmpty()) {
                continue;
            }
            long total = 0, publies = 0, bons = 0;
            for (Classe c : classes) {
                BigDecimal bareme = reglesCycle.pour(c).bareme().echelleMoyenne();
                List<BigDecimal> moyennes = bulletins.getOrDefault(c.getId(), List.of()).stream().map(b -> (BigDecimal) b[1]).toList();
                parClasse.put(c.getId(), StatistiquesNotes.reussite(moyennes, bareme));
                total += moyennes.size();
                bons += moyennes.stream().filter(m -> m.add(m).compareTo(bareme) >= 0).count();
                publies += bulletins.getOrDefault(c.getId(), List.of()).stream().filter(b -> b[2] == StatutBulletin.PUBLIE).count();
            }
            return new ReussiteDto(commencees.get(i).getLibelle(), total, publies, total == 0 ? null : (int) Math.round(100.0 * bons / total));
        }
        return null;
    }

    private RecouvrementDto recouvrement(AnneeScolaire annee) {
        StatistiqueFinanciereDto f = frais.statistiques(annee.getId());
        return new RecouvrementDto(f.pourcentageRecouvrement(), f.totalDu(), f.resteAPercevoir());
    }

    private static long nombre(Object[] ligne, int colonne) {
        return ligne == null || ligne[colonne] == null ? 0 : ((Number) ligne[colonne]).longValue();
    }
}
