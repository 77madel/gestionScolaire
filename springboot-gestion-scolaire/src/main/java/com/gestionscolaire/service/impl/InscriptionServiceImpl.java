package com.gestionscolaire.service.impl;

import com.gestionscolaire.repository.EleveRepository;
import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.model.enums.TypeInscription;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.InscriptionService;
import com.gestionscolaire.service.JournalAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gestionscolaire.model.enums.CanalSaisie;
import com.gestionscolaire.model.enums.OrigineInscription;
import com.gestionscolaire.service.AuteurCourant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class InscriptionServiceImpl implements InscriptionService {

    private final InscriptionRepository inscriptionRepository;
    private final DecisionFinAnneeRepository decisionFinAnneeRepository;
    private final ClasseRepository classeRepository;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final JournalAuditService journalAuditService;
    private final SecurityService securityService;
    private final AuteurCourant auteur;

    @Override
    public Inscription inscrire(Eleve eleve, Classe classe, TypeInscription type) {
        return inscrire(eleve, classe, type, new Provenance(null, null, CanalSaisie.SECRETARIAT));
    }

    @Override
    public Inscription inscrire(Eleve eleve, Classe classe, TypeInscription type, Provenance provenance) {
        securityService.verifierMemeEtablissement(eleve.getEtablissementId());
        securityService.verifierMemeEtablissement(classe.getEtablissementId());
        if (eleve.getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException(
                    "L'élève " + eleve.getMatricule() + " est marqué sorti de l'établissement : il ne peut pas être (ré)inscrit.");
        }

        boolean dejaInscrit = inscriptionRepository
                .existsByEleveIdAndAnneeScolaireId(eleve.getId(), classe.getAnneeScolaire().getId());
        if (dejaInscrit) {
            throw new RegleGestionException(
                    "L'élève " + eleve.getMatricule() + " a déjà une inscription active pour cette année scolaire.");
        }

        if (type == TypeInscription.REDOUBLEMENT && !inscriptionRepository.existsByEleveId(eleve.getId())) {
            throw new RegleGestionException(
                    "L'élève " + eleve.getMatricule() + " n'a aucun historique d'inscription : un redoublement suppose "
                            + "qu'il ait déjà été inscrit auparavant. Utilisez \"Nouvelle inscription\" à la place.");
        }

        if (type == TypeInscription.REINSCRIPTION || type == TypeInscription.REDOUBLEMENT) {
            verifierCoherenceNiveauReinscription(eleve, classe);
        }

        if (eleve.getStatutDossier() == StatutDossier.REJETE) {
            eleve.setStatutDossier(StatutDossier.EN_ATTENTE);
            eleveRepository.save(eleve);
        }
        Inscription inscription = Inscription.builder()
                .eleve(eleve)
                .classe(classe)
                .anneeScolaire(classe.getAnneeScolaire())
                .type(type)
                .dateInscription(LocalDate.now())
                .statut(StatutDossier.EN_ATTENTE)
                .origine(provenance.origine() != null ? provenance.origine()
                        : type == TypeInscription.REDOUBLEMENT ? OrigineInscription.REDOUBLANT : OrigineInscription.FAMILLE)
                .etablissementOrigine(provenance.etablissementOrigine() == null || provenance.etablissementOrigine().isBlank() ? null : provenance.etablissementOrigine().trim())
                .canalSaisie(provenance.canal())
                .saisiPar(auteur.utilisateur())
                .soumisLe(LocalDateTime.now())
                .build();
        return inscriptionRepository.save(inscription);
    }

    /**
     * Garde-fou INS-04 : une réinscription/redoublement doit respecter le niveau validé lors
     * de la décision de fin d'année précédente (si connue) - évite de réinscrire un élève
     * dans une classe d'un niveau différent de celui décidé par l'administration.
     */
    private void verifierCoherenceNiveauReinscription(Eleve eleve, Classe classe) {
        Optional<DecisionFinAnnee> decisionOpt = decisionFinAnneeRepository
                .findTopByEleveIdAndStatutOrderByDateValidationDesc(eleve.getId(), StatutDecision.VALIDEE);
        if (decisionOpt.isEmpty()) {
            return; // Pas de décision connue (ex. élève transféré d'un autre établissement) : pas de blocage.
        }
        DecisionFinAnnee decision = decisionOpt.get();

        if (decision.getTypeDecision() == TypeDecision.SORTIE) {
            throw new RegleGestionException(
                    "L'élève " + eleve.getMatricule() + " a une décision de sortie validée : il ne peut pas être réinscrit.");
        }
        if (decision.getNiveauValide() != null && !decision.getNiveauValide().getId().equals(classe.getNiveau().getId())) {
            throw new RegleGestionException(
                    "La classe choisie ne correspond pas au niveau validé pour cet élève lors de la décision de fin d'année.");
        }
    }

    @Override
    public Inscription update(UUID id, Inscription inscription) {
        findById(id);
        inscription.setId(id);
        return inscriptionRepository.save(inscription);
    }

    /**
     * Transfert de classe en cours d'année - cf. CLS-03. L'ancienne et la nouvelle classe sont
     * tracées dans le journal d'audit (Inscription.classe n'étant pas versionnée elle-même,
     * c'est le seul moyen de retrouver l'historique des classes successives d'un élève).
     */
    @Override
    public Inscription transfererClasse(UUID inscriptionId, UUID nouvelleClasseId, UUID utilisateurId, String motif) {
        Inscription inscription = findById(inscriptionId);
        Classe ancienneClasse = inscription.getClasse();

        Classe nouvelleClasse = classeRepository.findById(nouvelleClasseId)
                .orElseThrow(() -> new ResourceNotFoundException("Classe", nouvelleClasseId));

        if (nouvelleClasse.getId().equals(ancienneClasse.getId())) {
            throw new RegleGestionException("L'élève est déjà inscrit dans cette classe.");
        }
        if (!nouvelleClasse.getAnneeScolaire().getId().equals(inscription.getAnneeScolaire().getId())) {
            throw new RegleGestionException(
                    "La nouvelle classe doit appartenir à la même année scolaire que l'inscription en cours.");
        }

        inscription.setClasse(nouvelleClasse);
        Inscription transferee = inscriptionRepository.save(inscription);

        Utilisateur auteur = utilisateurId != null ? utilisateurRepository.findById(utilisateurId).orElse(null) : null;
        String nouvelleValeur = nouvelleClasse.getNom() + (motif != null && !motif.isBlank() ? " (motif : " + motif + ")" : "");
        journalAuditService.tracer(auteur, "TRANSFERT_CLASSE", "Inscription", inscriptionId,
                ancienneClasse.getNom(), nouvelleValeur);

        return transferee;
    }

    @Override
    @Transactional(readOnly = true)
    public Inscription findById(UUID id) {
        Inscription inscription = inscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inscription", id));
        securityService.verifierMemeEtablissement(inscription.getEtablissementId());
        return inscription;
    }

    /**
     * Valide le dossier. La génération de la carte d'élève est déclenchée séparément
     * par CarteEleveService, appelé par la couche appelante (contrôleur/orchestrateur)
     * juste après cette validation - cf. règle de gestion "carte générée seulement si dossier validé".
     *
     * C'est aussi LE moment où un passage/redoublement devient effectif : tant que la
     * réinscription (cette validation) n'a pas eu lieu, l'élève reste EN_ATTENTE_PASSAGE
     * même si la décision de fin d'année a déjà été validée par ailleurs.
     */
    @Override
    public Inscription validerInscription(UUID id) {
        Inscription inscription = findById(id);
        // Sans ce garde-fou, valider deux fois (double clic, nouvel essai réseau...) incrémente
        // nombreRedoublements une seconde fois et régénère une carte élève pour rien.
        if (inscription.getStatut() == StatutDossier.VALIDE) {
            throw new RegleGestionException("Ce dossier est déjà validé.");
        }
        verifierPasRemplacee(inscription);
        boolean dejaAdmis = inscription.getStatut().estAdmis();
        decider(inscription, StatutDossier.VALIDE, null);
        inscription.setProvisoireJusquAu(null);
        if (!dejaAdmis) {
            admettre(inscription);
        }
        return inscriptionRepository.save(inscription);
    }

    @Override
    public Inscription accepterProvisoirement(UUID id, LocalDate jusquAu, String motif) {
        Inscription inscription = findById(id);
        if (inscription.getStatut() == StatutDossier.VALIDE) {
            throw new RegleGestionException("Ce dossier est déjà validé.");
        }
        if (!jusquAu.isAfter(LocalDate.now())) {
            throw new RegleGestionException("La fin de l'accueil provisoire doit être une date à venir.");
        }
        verifierPasRemplacee(inscription);
        boolean dejaAdmis = inscription.getStatut().estAdmis();
        inscription.setProvisoireJusquAu(jusquAu);
        decider(inscription, StatutDossier.PROVISOIRE, motif);
        if (!dejaAdmis) {
            admettre(inscription);
        }
        return inscriptionRepository.save(inscription);
    }

    private void decider(Inscription inscription, StatutDossier statut, String motif) {
        inscription.setStatut(statut);
        inscription.setMotifStatut(motif == null || motif.isBlank() ? null : motif.trim());
        inscription.setDecideParId(auteur.id());
        inscription.setDecideLe(LocalDateTime.now());
        inscription.getEleve().setStatutDossier(statut);
    }

    /** L'élève devient effectif dans sa classe. */
    private void admettre(Inscription inscription) {
        Eleve eleve = inscription.getEleve();
        if (inscription.getType() == TypeInscription.REDOUBLEMENT) {
            eleve.setStatutScolarite(StatutScolarite.REDOUBLANT);
            eleve.setNombreRedoublements((eleve.getNombreRedoublements() != null ? eleve.getNombreRedoublements() : 0) + 1);
        } else {
            eleve.setStatutScolarite(StatutScolarite.ACTIF);
        }
    }

    @Override
    public Inscription demanderCorrection(UUID id, String motif) {
        Inscription inscription = nonAdmise(id);
        verifierPasRemplacee(inscription);
        decider(inscription, StatutDossier.A_CORRIGER, exiger(motif));
        return inscriptionRepository.save(inscription);
    }

    @Override
    public Inscription soumettreDeNouveau(UUID id) {
        Inscription inscription = nonAdmise(id);
        if (inscription.getStatut() == StatutDossier.EN_ATTENTE) {
            throw new RegleGestionException("Ce dossier attend déjà la validation de la direction.");
        }
        verifierPasRemplacee(inscription);
        inscription.setStatut(StatutDossier.EN_ATTENTE);
        inscription.setMotifStatut(null);
        inscription.setSoumisLe(LocalDateTime.now());
        inscription.setRappelValidationLe(null);
        inscription.getEleve().setStatutDossier(StatutDossier.EN_ATTENTE);
        return inscriptionRepository.save(inscription);
    }

    private Inscription nonAdmise(UUID id) {
        Inscription inscription = findById(id);
        if (inscription.getStatut().estAdmis()) {
            throw new RegleGestionException(inscription.getStatut() == StatutDossier.VALIDE
                    ? "Ce dossier est déjà validé : son statut ne peut plus être modifié." : "Cet élève est déjà accueilli à titre provisoire.");
        }
        return inscription;
    }

    private static String exiger(String motif) {
        if (motif == null || motif.isBlank()) {
            throw new RegleGestionException("Indiquez le motif.");
        }
        if (motif.trim().length() > 255) {
            throw new RegleGestionException("Le motif est trop long : 255 caractères au plus.");
        }
        return motif.trim();
    }

    /** Un dossier refusé puis remplacé par un nouveau reste refusé. */
    private void verifierPasRemplacee(Inscription inscription) {
        if (inscription.getStatut() == StatutDossier.REJETE && inscriptionRepository.existsByEleveIdAndAnneeScolaireId(
                inscription.getEleve().getId(), inscription.getAnneeScolaire().getId())) {
            throw new RegleGestionException("Ce dossier a été refusé et l'élève a depuis un nouveau dossier pour cette année.");
        }
    }

    /**
     * Marque le dossier comme incomplet (pièces manquantes, etc.) - cf. INS-06. Un dossier déjà
     * validé est final et ne peut pas être rétrogradé.
     */
    @Override
    public Inscription marquerIncomplet(UUID id, String motif) {
        Inscription inscription = nonAdmise(id);
        verifierPasRemplacee(inscription);
        inscription.setStatut(StatutDossier.INCOMPLET);
        inscription.setMotifStatut(exiger(motif));
        inscription.getEleve().setStatutDossier(StatutDossier.INCOMPLET);
        return inscriptionRepository.save(inscription);
    }

    /**
     * Rejette le dossier - cf. INS-06. Un dossier déjà validé est final et ne peut pas être
     * rétrogradé.
     */
    @Override
    public Inscription rejeter(UUID id, String motif) {
        Inscription inscription = findById(id);
        if (inscription.getStatut() == StatutDossier.VALIDE) {
            throw new RegleGestionException("Ce dossier est déjà validé : son statut ne peut plus être modifié.");
        }
        // L'élève accueilli provisoirement ne l'est plus : il n'est inscrit nulle part.
        if (inscription.getStatut() == StatutDossier.PROVISOIRE) {
            inscription.getEleve().setStatutScolarite(StatutScolarite.EN_ATTENTE_DECISION);
        }
        inscription.setProvisoireJusquAu(null);
        decider(inscription, StatutDossier.REJETE, exiger(motif));
        return inscriptionRepository.save(inscription);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Inscription> findByClasse(UUID classeId) {
        return inscriptionRepository.findByClasseIdAndEtablissementId(classeId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Inscription> findActifsByClasse(UUID classeId, Pageable pageable) {
        return inscriptionRepository.findByClasseIdAndEtablissementIdAndEleveStatutScolariteNot(
                classeId, TenantContext.get(), StatutScolarite.SORTI, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Inscription> historiqueEleve(UUID eleveId) {
        return inscriptionRepository.findByEleveIdOrderByAnneeScolaireIdDesc(eleveId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Inscription> historiqueEleve(UUID eleveId, Pageable pageable) {
        return inscriptionRepository.findByEleveId(eleveId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Inscription> findByClasse(UUID classeId, Pageable pageable) {
        return inscriptionRepository.findByClasseIdAndEtablissementId(classeId, TenantContext.get(), pageable);
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        inscriptionRepository.deleteById(id);
    }
}
