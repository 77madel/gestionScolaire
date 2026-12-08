package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.ComptageRoleDto;
import com.gestionscolaire.dto.JournalAuditDto;
import com.gestionscolaire.dto.StatistiquesPlateformeDto;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.PaiementScolariteRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.StatistiquePlateformeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Agrégats tous établissements confondus (cf. StatistiquesPlateformeDto) - délibérément aucun
 * TenantContext.get() ici, même esprit que JournalAuditServiceImpl.findPourPlateforme.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatistiquePlateformeServiceImpl implements StatistiquePlateformeService {

    private final EtablissementRepository etablissementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EleveRepository eleveRepository;
    private final PaiementScolariteRepository paiementScolariteRepository;
    private final JournalAuditService journalAuditService;

    @Override
    public StatistiquesPlateformeDto genererStatistiquesPlateforme() {
        List<ComptageRoleDto> comptesParRole = utilisateurRepository.compterParRolePourPlateforme();

        long connexionsEchoueesDernieres24h = journalAuditService.findPourPlateforme(
                null, null, "CONNEXION_ECHOUEE", null, LocalDateTime.now().minusHours(24), null,
                PageRequest.of(0, 1)).getTotalElements();

        List<JournalAuditDto> dernieresActions = journalAuditService.findPourPlateforme(
                null, null, null, null, null, null, PageRequest.of(0, 5))
                .map(JournalAuditDto::fromEntity).getContent();

        return new StatistiquesPlateformeDto(
                etablissementRepository.count(),
                etablissementRepository.countByStatutActifTrue(),
                comptesParRole,
                eleveRepository.count(),
                paiementScolariteRepository.count(),
                paiementScolariteRepository.sommeMontantsPourPlateforme(),
                connexionsEchoueesDernieres24h,
                dernieresActions);
    }
}
