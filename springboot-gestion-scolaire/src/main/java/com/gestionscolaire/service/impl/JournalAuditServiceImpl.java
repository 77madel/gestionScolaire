package com.gestionscolaire.service.impl;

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

    @Override
    public JournalAudit tracer(Utilisateur auteur, String action, String entiteConcernee, UUID idEntite,
                                String ancienneValeur, String nouvelleValeur) {
        JournalAudit entree = JournalAudit.builder()
                .utilisateur(auteur)
                .action(action)
                .entiteConcernee(entiteConcernee)
                .idEntite(idEntite)
                .ancienneValeur(ancienneValeur)
                .nouvelleValeur(nouvelleValeur)
                .dateAction(LocalDateTime.now())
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
}
