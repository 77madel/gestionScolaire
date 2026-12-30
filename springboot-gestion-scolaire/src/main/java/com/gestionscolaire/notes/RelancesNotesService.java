package com.gestionscolaire.notes;

import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Rappelle à chaque enseignant les notes qui lui restent à saisir, 7, 3 et 1 jours avant la date limite (NOT-13). */
@Service
@RequiredArgsConstructor
@Transactional
public class RelancesNotesService {

    private final EtablissementRepository etablissementRepository;
    private final PeriodeRepository periodeRepository;
    private final NotesManquantes manquantes;
    private final ReglageBulletinRepository reglageRepository;
    private final NotificationInterneService notifications;

    public void rappeler() {
        UUID ecole = TenantContext.get();
        AnneeScolaire annee = etablissementRepository.findById(ecole).map(Etablissement::getAnneeScolaireActive).orElse(null);
        if (annee == null || !reglageRepository.de(ecole).isRelancesEnseignants()) {
            return;
        }
        LocalDate jour = LocalDate.now();
        for (Periode p : periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId())) {
            long reste = p.getDateLimiteSaisieNotes() == null ? -1 : ChronoUnit.DAYS.between(jour, p.getDateLimiteSaisieNotes());
            // Un jour sauté (serveur arrêté) se rattrape le lendemain, une seule fois par palier.
            int palier = reste < 0 || reste > 7 ? 0 : reste <= 1 ? 1 : reste <= 3 ? 3 : 7;
            if (palier > 0 && periodeRepository.noterRelance(p.getId(), p.getDateLimiteSaisieNotes(), palier) > 0) {
                rappeler(p, reste);
            }
        }
    }

    private void rappeler(Periode p, long reste) {
        Map<Enseignant, List<String>> manques = new LinkedHashMap<>();
        for (NotesManquantes.Manque m : manquantes.dePeriode(p)) {
            if (m.affectation().getEnseignant().getUtilisateur() != null) {
                manques.computeIfAbsent(m.affectation().getEnseignant(), x -> new ArrayList<>()).add(m.affectation().getMatiere().getLibelle() + " en " + m.affectation().getClasse().getNom() + " (" + m.quoi() + ")");
            }
        }
        String quand = reste == 0 ? "aujourd'hui" : reste == 1 ? "demain" : "dans " + reste + " jours, le " + Francs.DATE.format(p.getDateLimiteSaisieNotes());
        manques.forEach((e, liste) -> notifications.signaler(e.getUtilisateur(), "Notes à saisir : " + p.getLibelle(), "La saisie se ferme " + quand + ". Il manque : " + String.join(", ", liste) + ".", "/ecole/notes", null));
    }
}
