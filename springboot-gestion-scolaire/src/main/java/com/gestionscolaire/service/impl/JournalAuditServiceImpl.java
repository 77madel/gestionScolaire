package com.gestionscolaire.service.impl;

import com.gestionscolaire.security.ExtensionSecurite;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.JournalAudit;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.JournalAuditRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class JournalAuditServiceImpl implements JournalAuditService {

    private final JournalAuditRepository journalAuditRepository;
    private final ObjectProvider<ExtensionSecurite> extensionSecurite;

    @Override
    public JournalAudit tracer(Utilisateur auteur, String action, String entiteConcernee, UUID idEntite,
                                String ancienneValeur, String nouvelleValeur) {
        ExtensionSecurite extension = extensionSecurite.getIfAvailable();
        JournalAudit entree = JournalAudit.builder()
                .utilisateur(auteur)
                .action(action)
                .entiteConcernee(entiteConcernee)
                .idEntite(idEntite)
                .ancienneValeur(ancienneValeur)
                .nouvelleValeur(nouvelleValeur)
                .dateAction(LocalDateTime.now())
                .adresse(extension == null ? null : extension.adresseAJournaliser(auteur))
                .build();
        return journalAuditRepository.save(entree);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalAudit> findByUtilisateur(UUID utilisateurId) {
        return journalAuditRepository.findByUtilisateurIdAndEtablissementIdOrderByDateActionDesc(utilisateurId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<JournalAudit> findByEntite(String entiteConcernee, UUID idEntite) {
        return journalAuditRepository.findByEntiteConcerneeAndIdEntiteAndEtablissementIdOrderByDateActionDesc(
                entiteConcernee, idEntite, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JournalAudit> findByUtilisateur(UUID utilisateurId, Pageable pageable) {
        return journalAuditRepository.findByUtilisateurIdAndEtablissementId(utilisateurId, TenantContext.get(), pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JournalAudit> findByEntite(String entiteConcernee, UUID idEntite, Pageable pageable) {
        return journalAuditRepository.findByEntiteConcerneeAndIdEntiteAndEtablissementId(
                entiteConcernee, idEntite, TenantContext.get(), pageable);
    }

    /** Bornes par défaut quand depuis/jusqua ne sont pas fournis - cf. rechercherPourPlateforme. */
    private static final LocalDateTime DEPUIS_PAR_DEFAUT = LocalDateTime.of(1970, 1, 1, 0, 0);
    private static final int ANNEES_HORIZON_PAR_DEFAUT = 100;

    @Override
    @Transactional(readOnly = true)
    public Page<JournalAudit> findPourPlateforme(UUID etablissementId, UUID utilisateurId, String action,
            String entiteConcernee, LocalDateTime depuis, LocalDateTime jusqua, Pageable pageable) {
        // Volontairement sans TenantContext.get() : c'est précisément ce qui permet au SUPER_ADMIN
        // de voir tous les établissements (cf. SecurityConfig pour la restriction de rôle).
        // depuis/jusqua ne doivent jamais être null au moment de l'appel repository - cf. le
        // commentaire sur JournalAuditRepository.rechercherPourPlateforme.
        LocalDateTime depuisEffectif = depuis != null ? depuis : DEPUIS_PAR_DEFAUT;
        LocalDateTime jusquaEffectif = jusqua != null ? jusqua : LocalDateTime.now().plusYears(ANNEES_HORIZON_PAR_DEFAUT);
        return journalAuditRepository.rechercherPourPlateforme(
                etablissementId, utilisateurId, action, entiteConcernee, depuisEffectif, jusquaEffectif, pageable);
    }
}
