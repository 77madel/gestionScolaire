package com.gestionscolaire.edt;

import com.gestionscolaire.dto.EdtDtos.GenerationDto;
import com.gestionscolaire.dto.EdtDtos.ResultatGenerationDto;
import com.gestionscolaire.edt.ProgrammeService.Programme;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Dès que toutes les matières ont un enseignant, un premier projet attend le responsable pédagogique (AUT-04). Rien n'est publié sans lui. */
@Service
@RequiredArgsConstructor
@Transactional
public class PropositionEdtService {

    private final EtablissementRepository etablissementRepository;
    private final ProgrammeService programmes;
    private final EmploiDuTempsService emplois;
    private final UtilisateurRepository utilisateurRepository;
    private final NotificationInterneService notifications;

    public void proposer() {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).map(e -> e.getAnneeScolaireActive()).orElse(null);
        if (annee == null || !emplois.versions(annee.getId()).isEmpty()) {
            return;
        }
        Programme programme = programmes.lire(annee.getId());
        if (programme.demandes().isEmpty() || programme.salles().isEmpty() || programme.demandes().stream().anyMatch(d -> d.enseignant() == null)) {
            return;
        }
        UUID projet = emplois.preparer(annee.getId(), null).id();
        ResultatGenerationDto r = emplois.generer(projet, new GenerationDto(null, false));
        String message = r.places() == r.demandes() ? "Toutes les matières ont un enseignant : un premier emploi du temps est prêt. Vérifiez-le, puis publiez-le."
                : "Toutes les matières ont un enseignant : un premier emploi du temps est prêt, avec " + (r.demandes() - r.places()) + " cours encore à placer.";
        utilisateurRepository.findByEtablissementIdAndRoleIn(TenantContext.get(), List.of(Role.RESPONSABLE_PEDAGOGIQUE, Role.ADMINISTRATEUR)).stream().filter(u -> Boolean.TRUE.equals(u.getStatutActif()))
                .forEach(u -> notifications.signaler(u, "Emploi du temps à vérifier", message, "/ecole/emploi-du-temps", projet));
    }
}
