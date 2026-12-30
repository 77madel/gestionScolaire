package com.gestionscolaire.absences;

import com.gestionscolaire.dto.AbsencesDtos.ReglageAbsenceDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.ReglageAbsence;
import com.gestionscolaire.repository.ReglageAbsenceRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ce que chaque école choisit pour ses appels et ses messages d'absence. */
@Service
@RequiredArgsConstructor
@Transactional
public class ReglageAbsenceService {

    private final ReglageAbsenceRepository repository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public ReglageAbsence courant() {
        return repository.findById(TenantContext.get()).orElseGet(() -> ReglageAbsence.builder().etablissementId(TenantContext.get()).build());
    }

    @Transactional(readOnly = true)
    public ReglageAbsenceDto lire() {
        ReglageAbsence r = courant();
        return new ReglageAbsenceDto(r.isMessagesActifs(), r.isMessagesRetard(), r.getDelaiCorrection(), r.isRappelsActifs(), r.getRappelMinutes(), r.getSignalementMinutes(),
                r.isDemiJourneeCycle1(), r.getDecrochageAbsences(), r.getDecrochageBaisse());
    }

    public ReglageAbsenceDto enregistrer(ReglageAbsenceDto d) {
        if (d.signalementMinutes() < d.rappelMinutes()) {
            throw new RegleGestionException("La surveillance est prévenue après l'enseignant : mettez au moins " + d.rappelMinutes() + " minutes.");
        }
        repository.save(new ReglageAbsence(TenantContext.get(), d.messagesActifs(), d.messagesRetard(), d.delaiCorrection(), d.rappelsActifs(), d.rappelMinutes(), d.signalementMinutes(),
                d.demiJourneeCycle1(), d.decrochageAbsences(), d.decrochageBaisse()));
        auteur.tracer("REGLAGE_ABSENCES", "Etablissement", TenantContext.get(), null, "Messages aux familles " + (d.messagesActifs() ? "ouverts" : "fermés") + ", délai " + d.delaiCorrection()
                + " min, rappels d'appel " + (d.rappelsActifs() ? "ouverts" : "fermés"));
        return lire();
    }
}
