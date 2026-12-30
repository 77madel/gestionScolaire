package com.gestionscolaire.acces;

import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.RefreshTokenService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** L'accès est déjà refusé dès le lendemain du dernier jour (Utilisateur.accesOuvert) : ici, le compte se ferme et le journal le garde. */
@Service
@RequiredArgsConstructor
public class ComptesTermines {

    private final UtilisateurRepository utilisateurRepository;
    private final RefreshTokenService refreshTokenService;
    private final JournalAuditService journal;

    @Transactional
    public int fermer() {
        var comptes = utilisateurRepository.findByStatutActifTrueAndFinAccesBefore(LocalDate.now());
        for (Utilisateur u : comptes) {
            u.setStatutActif(Boolean.FALSE);
            u.setSessionId(null);
            refreshTokenService.revoquerTous(u);
            TenantContext.set(u.getEtablissementId());
            try {
                journal.tracer(null, "FIN_ACCES", "Utilisateur", u.getId(), null, u.getLogin() + ", dernier jour : " + u.getFinAcces());
            } finally {
                TenantContext.clear();
            }
        }
        return comptes.size();
    }
}
