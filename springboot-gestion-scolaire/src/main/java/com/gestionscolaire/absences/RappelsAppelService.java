package com.gestionscolaire.absences;

import com.gestionscolaire.absences.AppelsEcoleService.Attendu;
import com.gestionscolaire.model.AppelClasse;
import com.gestionscolaire.model.ReglageAbsence;
import com.gestionscolaire.model.enums.StatutAppelClasse;
import com.gestionscolaire.repository.AppelClasseRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/** Un appel oublié : l'enseignant est prévenu, puis la surveillance (ABS-10). */
@Service
@RequiredArgsConstructor
@Transactional
public class RappelsAppelService {

    /** Une école qui n'a fait aucun appel depuis deux semaines ne s'en sert pas : elle n'est pas dérangée. */
    private static final int JOURS_SANS_APPEL = 14;

    private final AppelClasseRepository repository;
    private final AppelsEcoleService appels;
    private final ReglageAbsenceService reglages;
    private final NotificationInterneService notifications;
    private final Surveillance surveillance;

    public void rappeler() {
        rappeler(LocalDateTime.now());
    }

    void rappeler(LocalDateTime maintenant) {
        ReglageAbsence reglage = reglages.courant();
        LocalDate jour = maintenant.toLocalDate();
        if (!reglage.isRappelsActifs() || !repository.existsByEtablissementIdAndStatutAndDateGreaterThanEqual(TenantContext.get(), StatutAppelClasse.FAIT, jour.minusDays(JOURS_SANS_APPEL))) {
            return;
        }
        LocalTime heure = maintenant.toLocalTime();
        Map<String, AppelClasse> connus = appels.enregistres(jour, jour);
        List<String> oublies = new ArrayList<>();
        for (Attendu a : appels.attendus(jour)) {
            AppelClasse appel = connus.get(a.cle());
            if (heure.isBefore(a.debut().plusMinutes(reglage.getRappelMinutes())) || heure.isAfter(a.fin()) || appel != null && appel.getStatut() == StatutAppelClasse.FAIT) {
                continue;
            }
            if (appel == null) {
                appel = AppelClasse.builder().classe(a.classe()).creneau(a.creneau()).date(jour).demiJournee(a.demi()).statut(StatutAppelClasse.A_FAIRE).build();
            }
            String cours = a.classe().getNom() + ", " + a.matiere() + " de " + a.debut();
            if (appel.getRappelLe() == null) {
                appel.setRappelLe(maintenant);
                a.enseignants().stream().filter(e -> e.getUtilisateur() != null).forEach(e -> notifications.signaler(e.getUtilisateur(), "Appel à faire", cours + ".", "/ecole/appel", null));
            }
            if (appel.getSignaleLe() == null && !heure.isBefore(a.debut().plusMinutes(reglage.getSignalementMinutes()))) {
                appel.setSignaleLe(maintenant);
                oublies.add(cours);
            }
            repository.save(appel);
        }
        if (!oublies.isEmpty()) {
            surveillance.prevenir("Appel pas encore fait", String.join(" ; ", oublies) + ".", SeuilsAbsenceService.LIEN);
        }
    }
}
