package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.DemandeTransfertEleve;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.StatutDemandeTransfert;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.DemandeTransfertEleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.DemandeTransfertEleveService;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.service.JournalAuditService;
import com.gestionscolaire.service.NotificationInterneService;
import com.gestionscolaire.service.SortieEleveService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class DemandeTransfertEleveServiceImpl implements DemandeTransfertEleveService {

    private final DemandeTransfertEleveRepository demandeTransfertEleveRepository;
    private final EleveService eleveService;
    private final SortieEleveService sortieEleveService;
    private final EtablissementRepository etablissementRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final SecurityService securityService;
    private final JournalAuditService journalAuditService;
    private final NotificationInterneService notificationInterneService;
    private final com.gestionscolaire.service.CompatibiliteTransfert compatibiliteTransfert;

    @Override
    public DemandeTransfertEleve proposer(UUID eleveId, UUID etablissementDestinationId, String motif, UUID utilisateurProposantId) {
        // eleveService.findById vérifie déjà que l'élève appartient bien à l'établissement courant.
        Eleve eleve = eleveService.findById(eleveId);
        UUID etablissementOrigineId = TenantContext.get();

        if (eleve.getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException("Cet élève a déjà quitté l'établissement.");
        }
        if (demandeTransfertEleveRepository.existsByEleveOrigineIdAndStatut(eleveId, StatutDemandeTransfert.EN_ATTENTE)) {
            throw new RegleGestionException("Une demande de transfert est déjà en attente pour cet élève.");
        }
        if (etablissementDestinationId.equals(etablissementOrigineId)) {
            throw new RegleGestionException("L'établissement de destination doit être différent de l'établissement d'origine.");
        }
        Etablissement destination = etablissementRepository.findById(etablissementDestinationId)
                .orElseThrow(() -> new ResourceNotFoundException("Établissement", etablissementDestinationId));
        if (!destination.isStatutActif()) {
            throw new RegleGestionException("L'établissement de destination n'est pas actif.");
        }
        // S2 : une élève de 7e ne peut pas être transférée vers une université (même par un appel direct à l'API).
        if (!compatibiliteTransfert.accepte(destination, eleve)) {
            throw new RegleGestionException("L'établissement " + destination.getNom()
                    + " n'accueille pas le cycle de cet élève : transfert impossible.");
        }

        Utilisateur proposant = utilisateurRepository.findById(utilisateurProposantId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", utilisateurProposantId));

        DemandeTransfertEleve demande = DemandeTransfertEleve.builder()
                .eleveOrigineId(eleve.getId())
                .etablissementOrigineId(etablissementOrigineId)
                .etablissementDestinationId(etablissementDestinationId)
                .nom(eleve.getNom())
                .prenom(eleve.getPrenom())
                .dateNaissance(eleve.getDateNaissance())
                .lieuNaissance(eleve.getLieuNaissance())
                .sexe(eleve.getSexe())
                .motif(motif)
                .statut(StatutDemandeTransfert.EN_ATTENTE)
                .proposePar(proposant)
                .dateProposition(LocalDateTime.now())
                .build();

        DemandeTransfertEleve enregistree = demandeTransfertEleveRepository.save(demande);
        journalAuditService.tracer(proposant, "PROPOSITION_TRANSFERT_ELEVE", "DemandeTransfertEleve", enregistree.getId(),
                null, "Vers établissement " + destination.getNom());
        notificationInterneService.notifierPropositionTransfert(enregistree);
        return enregistree;
    }

    @Override
    public DemandeTransfertEleve accepter(UUID demandeId, UUID utilisateurTraitantId) {
        DemandeTransfertEleve demande = findById(demandeId);
        verifierEstDestinataire(demande);
        verifierEnAttente(demande);

        Utilisateur traitant = utilisateurRepository.findById(utilisateurTraitantId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", utilisateurTraitantId));

        // 1. Nouveau dossier élève, indépendant, dans l'établissement destinataire (tenant courant).
        // Les valeurs par défaut (statuts, date d'inscription) sont normalement posées par
        // EleveController.toEntity() avant l'appel au service - on les reproduit ici à l'identique
        // puisqu'on appelle directement le service, sans passer par ce contrôleur.
        Eleve nouvelEleve = new Eleve();
        nouvelEleve.setNom(demande.getNom());
        nouvelEleve.setPrenom(demande.getPrenom());
        nouvelEleve.setDateNaissance(demande.getDateNaissance());
        nouvelEleve.setLieuNaissance(demande.getLieuNaissance());
        nouvelEleve.setSexe(demande.getSexe());
        nouvelEleve.setStatutScolarite(StatutScolarite.EN_ATTENTE_DECISION);
        nouvelEleve.setStatutDossier(StatutDossier.EN_ATTENTE);
        nouvelEleve.setDateInscriptionInitiale(LocalDate.now());
        nouvelEleve.setNombreRedoublements(0);
        Eleve eleveCree = eleveService.create(nouvelEleve);

        // 2. Finalise la sortie côté établissement d'origine. Seul endroit du projet où le
        // TenantContext est délibérément basculé en cours de requête : le temps de cet appel, on
        // agit "en tant que" l'établissement d'origine pour que les vérifications normales
        // (verifierMemeEtablissement, @PrePersist de EntiteEtablissement) s'appliquent correctement
        // à la sortie créée là-bas, puis on restaure le contexte de la destination.
        UUID etablissementDestinationCourant = TenantContext.get();
        try {
            TenantContext.set(demande.getEtablissementOrigineId());
            Eleve eleveOrigine = eleveService.findById(demande.getEleveOrigineId());
            SortieEleve sortie = SortieEleve.builder()
                    .eleve(eleveOrigine)
                    .motif(MotifSortie.TRANSFERT)
                    .dateSortie(LocalDate.now())
                    .validePar(demande.getProposePar())
                    .build();
            sortieEleveService.enregistrerSortie(sortie);
        } finally {
            TenantContext.set(etablissementDestinationCourant);
        }

        demande.setStatut(StatutDemandeTransfert.ACCEPTEE);
        demande.setTraiteePar(traitant);
        demande.setDateTraitement(LocalDateTime.now());
        DemandeTransfertEleve traitee = demandeTransfertEleveRepository.save(demande);

        journalAuditService.tracer(traitant, "ACCEPTATION_TRANSFERT_ELEVE", "DemandeTransfertEleve", demandeId,
                null, "Nouveau dossier élève créé : " + eleveCree.getId());
        notificationInterneService.notifierReponseTransfert(traitee);
        return traitee;
    }

    @Override
    public DemandeTransfertEleve refuser(UUID demandeId, UUID utilisateurTraitantId, String commentaire) {
        DemandeTransfertEleve demande = findById(demandeId);
        verifierEstDestinataire(demande);
        verifierEnAttente(demande);

        Utilisateur traitant = utilisateurRepository.findById(utilisateurTraitantId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", utilisateurTraitantId));

        demande.setStatut(StatutDemandeTransfert.REFUSEE);
        demande.setTraiteePar(traitant);
        demande.setDateTraitement(LocalDateTime.now());
        demande.setCommentaireReponse(commentaire);
        DemandeTransfertEleve traitee = demandeTransfertEleveRepository.save(demande);

        journalAuditService.tracer(traitant, "REFUS_TRANSFERT_ELEVE", "DemandeTransfertEleve", demandeId,
                null, commentaire);
        notificationInterneService.notifierReponseTransfert(traitee);
        return traitee;
    }

    @Override
    public DemandeTransfertEleve annuler(UUID demandeId, UUID utilisateurAnnulantId) {
        DemandeTransfertEleve demande = findById(demandeId);
        verifierEstOrigine(demande);
        verifierEnAttente(demande);

        Utilisateur annulant = utilisateurRepository.findById(utilisateurAnnulantId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", utilisateurAnnulantId));

        demande.setStatut(StatutDemandeTransfert.ANNULEE);
        demande.setTraiteePar(annulant);
        demande.setDateTraitement(LocalDateTime.now());
        DemandeTransfertEleve annulee = demandeTransfertEleveRepository.save(demande);

        journalAuditService.tracer(annulant, "ANNULATION_TRANSFERT_ELEVE", "DemandeTransfertEleve", demandeId, null, null);
        return annulee;
    }

    private void verifierEstOrigine(DemandeTransfertEleve demande) {
        UUID etablissementCourant = TenantContext.get();
        if (etablissementCourant == null || !etablissementCourant.equals(demande.getEtablissementOrigineId())) {
            throw new RegleGestionException("Seul l'établissement à l'origine de la demande peut l'annuler.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DemandeTransfertEleve findById(UUID id) {
        DemandeTransfertEleve demande = demandeTransfertEleveRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de transfert", id));
        securityService.verifierPartiePrenanteTransfert(demande.getEtablissementOrigineId(), demande.getEtablissementDestinationId());
        return demande;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeTransfertEleve> findEntrantes() {
        return demandeTransfertEleveRepository.findByEtablissementDestinationIdAndStatut(
                TenantContext.get(), StatutDemandeTransfert.EN_ATTENTE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DemandeTransfertEleve> findSortantes() {
        return demandeTransfertEleveRepository.findByEtablissementOrigineId(TenantContext.get());
    }

    private void verifierEstDestinataire(DemandeTransfertEleve demande) {
        UUID etablissementCourant = TenantContext.get();
        if (etablissementCourant == null || !etablissementCourant.equals(demande.getEtablissementDestinationId())) {
            throw new RegleGestionException("Seul l'établissement destinataire peut accepter ou refuser ce transfert.");
        }
    }

    private void verifierEnAttente(DemandeTransfertEleve demande) {
        if (demande.getStatut() != StatutDemandeTransfert.EN_ATTENTE) {
            throw new RegleGestionException("Cette demande de transfert a déjà été traitée.");
        }
    }
}
