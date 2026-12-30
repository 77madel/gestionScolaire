package com.gestionscolaire.pilotage;

import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.dto.PilotageEcoleDtos.*;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.ReglagePilotage;
import com.gestionscolaire.model.enums.TypeFait;
import com.gestionscolaire.pilotage.FichiersPilotage.Mesure;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Une page pour la direction, chaque semaine : les chiffres et ce qui reste à traiter (STA-05, AUT-18). */
@Component
@RequiredArgsConstructor
@Transactional
public class SyntheseSemaine {

    /** Avec ces nombres de lignes, tout tient sur une page. */
    private static final int POINTS = 11, CLASSES = 5, NOMS = 5;

    private final TableauDirection tableau;
    private final Presences presences;
    private final PointsATraiter points;
    private final EtablissementRepository etablissementRepository;
    private final IncidentDisciplineRepository incidentRepository;
    private final PaiementScolariteRepository paiementRepository;
    private final ReglagePilotageRepository reglageRepository;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    /** Les sept derniers jours finis, face aux sept d'avant. */
    @Transactional(readOnly = true)
    public byte[] pdf() {
        UUID ecole = TenantContext.get();
        AnneeScolaire annee = tableau.annee();
        LocalDate au = LocalDate.now().minusDays(1), du = au.minusDays(6), avantAu = du.minusDays(1), avantDu = avantAu.minusDays(6);
        TableauDirectionDto t = tableau.lire(EnumSet.allOf(DroitEcole.class), true);
        TableauDirection.Appels appels = tableau.appels(du, au, annee), avant = tableau.appels(avantDu, avantAu, annee);
        List<Mesure> mesures = List.of(
                new Mesure("Absences des élèves", FichiersPilotage.taux(presences.entre(du, au).taux()), FichiersPilotage.taux(presences.entre(avantDu, avantAu).taux())),
                new Mesure("Appels faits", faits(appels), faits(avant)),
                new Mesure("Incidents signalés", "" + incidents(ecole, du, au), "" + incidents(ecole, avantDu, avantAu)),
                new Mesure("Argent reçu", Francs.ecrire(paiementRepository.recu(ecole, du, au)), Francs.ecrire(paiementRepository.recu(ecole, avantDu, avantAu))),
                new Mesure("Frais de l'année déjà payés", t.recouvrement().pourcentage() + " %", ""),
                new Mesure("Élèves", "" + t.eleves(), ""));
        return FichiersPilotage.synthese(ecole().getNom(), "du " + Francs.DATE.format(du) + " au " + Francs.DATE.format(au), mesures, t.points().stream().limit(POINTS).toList(),
                t.classes().stream().filter(c -> c.absences() != null && c.absences() > 0).sorted(Comparator.comparing(ClasseTableauDto::absences).reversed()).limit(CLASSES).toList(),
                resumer(appels.manquants(), AppelManquantDto::enseignant, "appel", "appels"), resumer(t.notesManquantes(), NoteManquanteDto::enseignant, "matière à compléter", "matières à compléter"));
    }

    /** « Moussa Diarra : 3 appels », les plus nombreux d'abord. */
    private static <T> List<String> resumer(List<T> liste, Function<T, String> nom, String un, String plusieurs) {
        Map<String, Long> parNom = liste.stream().collect(Collectors.groupingBy(nom, TreeMap::new, Collectors.counting()));
        List<String> lignes = new ArrayList<>(parNom.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(NOMS).map(e -> e.getKey() + " : " + e.getValue() + " " + (e.getValue() == 1 ? un : plusieurs)).toList());
        if (parNom.size() > NOMS) {
            lignes.add("et " + (parNom.size() - NOMS) + " autres");
        }
        return lignes;
    }

    private long incidents(UUID ecole, LocalDate du, LocalDate au) {
        return incidentRepository.countByEtablissementIdAndTypeAndDateBetween(ecole, TypeFait.INCIDENT, du, au);
    }

    private static String faits(TableauDirection.Appels a) {
        return a.prevus() == 0 ? "aucun cours" : (a.prevus() - a.manquants().size()) + " sur " + a.prevus();
    }

    /** Le jour choisi par l'école ; un redémarrage du serveur n'en envoie pas une deuxième. */
    public void annoncer() {
        LocalDate jour = LocalDate.now();
        ReglagePilotage reglage = reglageRepository.de(TenantContext.get());
        if (reglage.getJourSynthese() != jour.getDayOfWeek().getValue() || jour.equals(reglage.getDerniereSynthese()) || ecole().getAnneeScolaireActive() == null) {
            return;
        }
        reglage.setDerniereSynthese(jour);
        reglageRepository.save(reglage);
        List<PointDto> aTraiter = points.lire(EnumSet.allOf(DroitEcole.class), true);
        Double taux = presences.entre(jour.minusDays(7), jour.minusDays(1)).taux();
        notifications.signalerALaDirection("Synthèse de la semaine", (taux == null ? "Aucun appel n'a été fait la semaine passée." : "Absences de la semaine passée : " + FichiersPilotage.taux(taux) + ".")
                + (aTraiter.isEmpty() ? " Rien n'attend votre réponse." : " À traiter : " + aTraiter.stream().map(p -> p.titre().toLowerCase() + " (" + p.nombre() + ")").collect(Collectors.joining(", ")) + ".") + " La page à imprimer est dans le tableau de bord.", "/dashboard/main");
    }

    @Transactional(readOnly = true)
    public ReglagePilotageDto reglage() {
        return new ReglagePilotageDto(reglageRepository.de(TenantContext.get()).getJourSynthese());
    }

    public void regler(ReglagePilotageDto dto) {
        ReglagePilotage reglage = reglageRepository.de(TenantContext.get());
        auteur.tracer("REGLAGE_PILOTAGE", "Etablissement", TenantContext.get(), "Jour de la synthèse : " + reglage.getJourSynthese(), "Jour de la synthèse : " + dto.jourSynthese());
        reglage.setJourSynthese(dto.jourSynthese());
        reglageRepository.save(reglage);
    }

    private Etablissement ecole() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow();
    }
}
