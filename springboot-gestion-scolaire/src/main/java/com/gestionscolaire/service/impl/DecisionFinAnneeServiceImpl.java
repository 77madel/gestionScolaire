package com.gestionscolaire.service.impl;

import java.util.Optional;
import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.model.enums.TypeInscription;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.DecisionFinAnneeService;
import com.gestionscolaire.service.InscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Implémente la règle de gestion centrale du cahier des charges : un élève ne passe
 * au niveau supérieur, ne redouble ou ne sort de l'établissement QUE si l'administration
 * valide explicitement la décision. Tant que valider() n'a pas été appelé, l'élève reste
 * au statut EN_ATTENTE_DECISION et n'est inscrit dans aucune classe de la nouvelle année.
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class DecisionFinAnneeServiceImpl implements DecisionFinAnneeService {

    private final DecisionFinAnneeRepository decisionFinAnneeRepository;
    private final NiveauRepository niveauRepository;
    private final EleveRepository eleveRepository;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final InscriptionRepository inscriptionRepository;
    private final PeriodeRepository periodeRepository;
    private final BulletinRepository bulletinRepository;
    private final EtablissementRepository etablissementRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionService inscriptionService;
    private final SecurityService securityService;
    private final com.gestionscolaire.regles.ReglesCycleResolver reglesCycleResolver;
    private final com.gestionscolaire.regles.ExamensFinDeCycle examensFinDeCycle;
    private final com.gestionscolaire.repository.ResultatExamenNationalRepository resultatExamenRepository;

    private static final BigDecimal SEUIL_PASSAGE_DEFAUT = new BigDecimal("10.00");
    private static final BigDecimal SEUIL_CONSEIL_DEFAUT = new BigDecimal("9.00");
    /** Deux redoublements au plus : au-delà, la décision est signalée à l'administration, jamais une exclusion proposée. */
    private static final int REDOUBLEMENTS_MAX = 2;

    @Override
    public DecisionFinAnnee proposer(Eleve eleve, UUID anneeScolaireId) {
        if (eleve.getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException(
                    "L'élève " + eleve.getMatricule() + " a déjà quitté l'établissement : aucune décision de fin d'année ne peut être proposée.");
        }

        AnneeScolaire anneeScolaire = anneeScolaireRepository.findById(anneeScolaireId)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeScolaireId));

        PropositionAutomatique proposition = calculerPropositionAutomatique(eleve, anneeScolaireId);

        DecisionFinAnnee decision = DecisionFinAnnee.builder()
                .eleve(eleve)
                .anneeScolaire(anneeScolaire)
                .typeDecision(proposition.type())
                .niveauPropose(proposition.niveau())
                .motifSortie(proposition.motif())
                .moyenneAnnuelle(proposition.moyenneAnnuelle())
                .aExaminer(proposition.aExaminer())
                .alerteRedoublements(proposition.type() == TypeDecision.REDOUBLEMENT
                        && eleve.getNombreRedoublements() != null && eleve.getNombreRedoublements() >= REDOUBLEMENTS_MAX)
                .dateProposition(LocalDate.now())
                .statut(StatutDecision.EN_ATTENTE)
                .build();

        eleve.setStatutScolarite(StatutScolarite.EN_ATTENTE_DECISION);
        eleveRepository.save(eleve);

        return decisionFinAnneeRepository.save(decision);
    }

    /**
     * Détermine automatiquement passage/redoublement/sortie et le niveau de destination à partir
     * de la moyenne des trimestres suivis et des seuils de l'établissement - cf. INS-09, EXA-05.
     * Si la période finale, l'inscription en cours ou le bulletin (avec une moyenne calculée) sont
     * introuvables, échoue explicitement plutôt que de proposer un passage par défaut non fondé.
     */
    private PropositionAutomatique calculerPropositionAutomatique(Eleve eleve, UUID anneeScolaireId) {
        Niveau niveauActuel = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId)
                .map(inscription -> inscription.getClasse().getNiveau())
                .orElse(null);

        // Classe d'examen (9e, Terminale) : la décision suit le résultat au DEF ou au BAC.
        if (niveauActuel != null) {
            java.util.Optional<com.gestionscolaire.model.enums.ExamenNational> examen =
                    examensFinDeCycle.examenPour(niveauActuel, TenantContext.get());
            if (examen.isPresent()) {
                return propositionSelonExamen(eleve, anneeScolaireId, niveauActuel, examen.get());
            }
        }

        Moyenne annuelle = moyenneAnnuelle(eleve, anneeScolaireId, niveauActuel);

        // Les seuils sont paramétrés sur 20 ; ils sont ramenés à l'échelle du cycle de la classe.
        com.gestionscolaire.regles.ReglesCycle regles = reglesCycleResolver.pour(annuelle.classe());
        Optional<Etablissement> etablissement = etablissementRepository.findById(TenantContext.get());
        BigDecimal seuilPassage = regles.depuisParametrage(etablissement.map(Etablissement::getSeuilPassage).orElse(SEUIL_PASSAGE_DEFAUT));
        BigDecimal seuilConseil = regles.depuisParametrage(etablissement.map(Etablissement::getSeuilExamenConseil).orElse(SEUIL_CONSEIL_DEFAUT));

        if (annuelle.valeur().compareTo(seuilPassage) >= 0) {
            return passage(niveauActuel, null).avec(annuelle.valeur(), false);
        }
        // Juste sous le seuil, rien n'est proposé : le conseil choisira (cf. valider()).
        boolean aExaminer = annuelle.valeur().compareTo(seuilConseil) >= 0;
        return new PropositionAutomatique(TypeDecision.REDOUBLEMENT, niveauActuel, null, annuelle.valeur(), aExaminer);
    }

    private record Moyenne(BigDecimal valeur, Classe classe) {
    }

    /**
     * Moyenne des trimestres suivis par l'élève (dernière version de chaque bulletin). Un élève arrivé en cours d'année
     * est jugé sur ceux qu'il a suivis, mais le dernier trimestre est toujours exigé.
     */
    private Moyenne moyenneAnnuelle(Eleve eleve, UUID anneeScolaireId, Niveau niveauActuel) {
        Bulletin dernier = niveauActuel == null ? null : periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(anneeScolaireId)
                .flatMap(p -> bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve.getId(), p.getId())
                        .filter(b -> b.getMoyenneGenerale() != null))
                .orElse(null);
        if (dernier == null) {
            // Proposer "Passage" par défaut en l'absence de toute note donnait l'illusion d'une
            // décision fondée sur des résultats réels - l'administration doit statuer elle-même.
            throw new RegleGestionException(
                    "Aucune note disponible pour l'élève " + eleve.getMatricule()
                            + " sur la période finale : impossible de calculer une proposition automatique.");
        }
        List<BigDecimal> moyennes = new ArrayList<>();
        moyennes.add(dernier.getMoyenneGenerale());
        for (Periode periode : periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(anneeScolaireId)) {
            if (!periode.isPeriodeFinale()) {
                bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve.getId(), periode.getId())
                        .map(Bulletin::getMoyenneGenerale).ifPresent(moyennes::add);
            }
        }
        BigDecimal somme = moyennes.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Moyenne(somme.divide(BigDecimal.valueOf(moyennes.size()), 2, java.math.RoundingMode.HALF_UP), dernier.getClasse());
    }

    /** Passage au niveau suivant de l'établissement ou, s'il n'y en a pas, sortie de l'élève qui a terminé. */
    private PropositionAutomatique passage(Niveau niveauActuel, com.gestionscolaire.model.enums.MotifSortie motifSortie) {
        return niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(niveauActuel.getOrdre(), TenantContext.get())
                .map(suivant -> new PropositionAutomatique(TypeDecision.PASSAGE, suivant, null))
                .orElseGet(() -> new PropositionAutomatique(TypeDecision.SORTIE, null, motifSortie));
    }

    /**
     * Admis : passage au niveau suivant de l'établissement s'il existe (10e dans un groupe scolaire),
     * sinon sortie (orienté vers le lycée après le DEF, diplômé après le BAC). Ajourné : redoublement.
     * Sans résultat saisi : aucune proposition.
     */
    private PropositionAutomatique propositionSelonExamen(Eleve eleve, UUID anneeScolaireId, Niveau niveauActuel,
                                                          com.gestionscolaire.model.enums.ExamenNational examen) {
        com.gestionscolaire.model.enums.ResultatExamen resultat = resultatExamenRepository
                .findByEleveIdAndAnneeScolaireIdAndExamen(eleve.getId(), anneeScolaireId, examen)
                .map(com.gestionscolaire.model.ResultatExamenNational::getResultat)
                .orElseThrow(() -> new com.gestionscolaire.exception.ResultatExamenManquantException(examen, eleve.getMatricule()));
        if (resultat == com.gestionscolaire.model.enums.ResultatExamen.AJOURNE) {
            return new PropositionAutomatique(TypeDecision.REDOUBLEMENT, niveauActuel, null);
        }
        com.gestionscolaire.model.enums.MotifSortie motifSortie = examen == com.gestionscolaire.model.enums.ExamenNational.BAC
                ? com.gestionscolaire.model.enums.MotifSortie.DIPLOME
                : com.gestionscolaire.model.enums.MotifSortie.ORIENTE_LYCEE;
        return passage(niveauActuel, motifSortie);
    }

    /**
     * Un passage depuis une classe d'examen exige un résultat « admis » : même une décision modifiée
     * à la main ne peut pas faire passer un élève de 9e en 10e sans DEF.
     */
    private void verifierExamenAvantPassage(DecisionFinAnnee decision) {
        Eleve eleve = decision.getEleve();
        UUID anneeId = decision.getAnneeScolaire().getId();
        Niveau niveauActuel = inscriptionRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeId)
                .map(inscription -> inscription.getClasse().getNiveau())
                .orElse(null);
        examensFinDeCycle.examenPour(niveauActuel, TenantContext.get()).ifPresent(examen -> {
            com.gestionscolaire.model.enums.ResultatExamen resultat = resultatExamenRepository
                    .findByEleveIdAndAnneeScolaireIdAndExamen(eleve.getId(), anneeId, examen)
                    .map(com.gestionscolaire.model.ResultatExamenNational::getResultat)
                    .orElseThrow(() -> new com.gestionscolaire.exception.ResultatExamenManquantException(examen, eleve.getMatricule()));
            if (resultat != com.gestionscolaire.model.enums.ResultatExamen.ADMIS) {
                throw new RegleGestionException("L'élève " + eleve.getMatricule() + " est ajourné au " + examen.libelle()
                        + " : il ne peut pas passer au niveau supérieur.");
            }
        });
    }

    private record PropositionAutomatique(TypeDecision type, Niveau niveau,
                                          com.gestionscolaire.model.enums.MotifSortie motif,
                                          BigDecimal moyenneAnnuelle, boolean aExaminer) {

        PropositionAutomatique(TypeDecision type, Niveau niveau, com.gestionscolaire.model.enums.MotifSortie motif) {
            this(type, niveau, motif, null, false);
        }

        PropositionAutomatique avec(BigDecimal moyenne, boolean cas) {
            return new PropositionAutomatique(type, niveau, motif, moyenne, cas);
        }
    }

    /**
     * Campagne de fin d'année : propose automatiquement une décision pour chaque élève inscrit
     * et validé dans cette classe, qui n'a pas déjà de décision pour l'année scolaire donnée. Un
     * élève déjà sorti est exclu (cf. SOR-03), et l'absence de note pour un élève donné n'interrompt
     * pas la génération des autres - cf. proposer()/calculerPropositionAutomatique().
     */
    @Override
    public List<DecisionFinAnnee> proposerPourClasse(UUID classeId, UUID anneeScolaireId) {
        List<DecisionFinAnnee> propositions = new ArrayList<>();
        for (Inscription inscription : inscriptionRepository.findByClasseIdAndStatut(classeId, StatutDossier.VALIDE)) {
            Eleve eleve = inscription.getEleve();
            if (eleve.getStatutScolarite() == StatutScolarite.SORTI) {
                continue;
            }
            if (!decisionFinAnneeRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId).isEmpty()) {
                continue;
            }
            try {
                propositions.add(proposer(eleve, anneeScolaireId));
            } catch (RegleGestionException echec) {
                log.warn("Proposition automatique impossible pour l'élève {} (classe {}) : {}",
                        eleve.getMatricule(), classeId, echec.getMessage());
            }
        }
        return propositions;
    }

    @Override
    public DecisionFinAnnee valider(UUID decisionId, UUID utilisateurValidateurId, UUID niveauValideId, TypeDecision choix) {
        DecisionFinAnnee decision = findById(decisionId);
        if (decision.getStatut() == StatutDecision.VALIDEE) {
            throw new RegleGestionException("Cette décision de fin d'année a déjà été validée.");
        }

        Utilisateur validateur = utilisateurRepository.findById(utilisateurValidateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur", utilisateurValidateurId));

        Eleve eleve = decision.getEleve();
        if (eleve.getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException(
                    "L'élève " + eleve.getMatricule() + " a déjà quitté l'établissement : cette décision ne peut plus être validée.");
        }

        if (choix == TypeDecision.PASSAGE || decision.getTypeDecision() == TypeDecision.PASSAGE && choix == null) {
            verifierExamenAvantPassage(decision);
        }
        appliquerChoixDuConseil(decision, choix);

        switch (decision.getTypeDecision()) {
            case PASSAGE, REDOUBLEMENT -> {
                if (niveauValideId == null) {
                    throw new RegleGestionException("Un niveau validé est requis pour valider un passage ou un redoublement.");
                }
                Niveau niveauValide = niveauRepository.findById(niveauValideId)
                        .orElseThrow(() -> new ResourceNotFoundException("Niveau", niveauValideId));
                verifierCoherenceNiveauValide(decision, niveauValide);
                decision.setNiveauValide(niveauValide);
                // Le passage/redoublement n'est pas encore effectif : il ne le devient qu'à la validation
                // explicite de la réinscription elle-même (cf. InscriptionService.validerInscription()).
                eleve.setStatutScolarite(StatutScolarite.EN_ATTENTE_PASSAGE);
            }
            case SORTIE -> eleve.setStatutScolarite(StatutScolarite.SORTI);
        }

        decision.setStatut(StatutDecision.VALIDEE);
        decision.setDateValidation(LocalDate.now());
        decision.setValidePar(validateur);

        eleveRepository.save(eleve);
        DecisionFinAnnee decisionValidee = decisionFinAnneeRepository.save(decision);

        // Le dossier doit déjà porter le statut VALIDEE en base avant cet appel : le garde-fou
        // niveau/classe de InscriptionService.inscrire() relit cette même décision pour vérifier
        // la cohérence de la réinscription.
        if (decisionValidee.getNiveauValide() != null) {
            tenterReinscriptionAutomatique(decisionValidee);
        }

        return decisionValidee;
    }

    /** Le conseil choisit entre passage et redoublement : obligatoire pour un cas à examiner, possible pour toute proposition. */
    private void appliquerChoixDuConseil(DecisionFinAnnee decision, TypeDecision choix) {
        if (choix == null) {
            if (decision.isAExaminer()) {
                throw new RegleGestionException("La moyenne de cet élève est juste sous le seuil : choisissez le passage ou le redoublement.");
            }
            return;
        }
        if (choix == TypeDecision.SORTIE) {
            throw new RegleGestionException("Une sortie ne se décide pas ici : utilisez la fiche de l'élève.");
        }
        if (choix == decision.getTypeDecision() || decision.getTypeDecision() == TypeDecision.SORTIE) {
            return;
        }
        Niveau niveauActuel = inscriptionRepository.findByEleveIdAndAnneeScolaireId(decision.getEleve().getId(), decision.getAnneeScolaire().getId())
                .map(inscription -> inscription.getClasse().getNiveau())
                .orElseThrow(() -> new RegleGestionException("Cet élève n'a plus d'inscription pour cette année."));
        PropositionAutomatique nouvelle = choix == TypeDecision.PASSAGE ? passage(niveauActuel, null)
                : new PropositionAutomatique(TypeDecision.REDOUBLEMENT, niveauActuel, null);
        decision.setTypeDecision(nouvelle.type());
        decision.setNiveauPropose(nouvelle.niveau());
        decision.setMotifSortie(nouvelle.motif());
    }

    /**
     * Un passage ne peut faire avancer l'élève que d'un seul niveau à la fois (jamais en sauter un,
     * ex. 7e -> 9e directement), et un redoublement doit le laisser au même niveau - sans ce
     * garde-fou, rien n'empêchait l'administration de valider n'importe quel niveau de destination.
     */
    private void verifierCoherenceNiveauValide(DecisionFinAnnee decision, Niveau niveauValide) {
        Niveau niveauActuel = inscriptionRepository
                .findByEleveIdAndAnneeScolaireId(decision.getEleve().getId(), decision.getAnneeScolaire().getId())
                .map(inscription -> inscription.getClasse().getNiveau())
                .orElse(null);
        if (niveauActuel == null) {
            return; // Niveau actuel inconnu (ex. élève transféré) : aucun garde-fou possible, l'administration tranche.
        }
        if (decision.getTypeDecision() == TypeDecision.PASSAGE && niveauValide.getOrdre() != niveauActuel.getOrdre() + 1) {
            throw new RegleGestionException(
                    "Un passage ne peut mener qu'au niveau immédiatement supérieur à " + niveauActuel.getLibelle()
                            + " : " + niveauValide.getLibelle() + " n'est pas ce niveau.");
        }
        if (decision.getTypeDecision() == TypeDecision.REDOUBLEMENT && !niveauValide.getId().equals(niveauActuel.getId())) {
            throw new RegleGestionException(
                    "Un redoublement doit laisser l'élève au même niveau (" + niveauActuel.getLibelle()
                            + "), pas le faire passer à " + niveauValide.getLibelle() + ".");
        }
    }

    /**
     * Une fois le passage/redoublement validé, crée automatiquement le nouveau dossier
     * d'inscription dans une classe du niveau validé, pour l'année scolaire active (si elle est
     * différente de celle de la décision). Le dossier créé reste "en attente" - il ne devient
     * effectif pour l'élève qu'après validation explicite de cette inscription elle-même
     * (cf. InscriptionService.validerInscription()). Si aucune classe n'est disponible (nouvelle
     * année pas encore activée, niveau sans classe, classes toutes complètes...), ne bloque pas
     * la validation de la décision : l'élève reste détectable dans la campagne de réinscription
     * manuelle, qui sert alors de filet de sécurité.
     */
    private void tenterReinscriptionAutomatique(DecisionFinAnnee decision) {
        Eleve eleve = decision.getEleve();

        AnneeScolaire anneeActive = anneeScolaireRepository
                .findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, decision.getEtablissementId())
                .orElse(null);
        if (anneeActive == null || anneeActive.getId().equals(decision.getAnneeScolaire().getId())) {
            return;
        }
        if (inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), anneeActive.getId())) {
            return;
        }

        Classe classeChoisie = classeRepository
                .findByNiveauIdAndAnneeScolaireId(decision.getNiveauValide().getId(), anneeActive.getId())
                .stream()
                .filter(classe -> inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(classe.getId(), StatutScolarite.SORTI) < classe.getEffectifMax())
                .min(Comparator.comparingLong(classe -> inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(classe.getId(), StatutScolarite.SORTI)))
                .orElse(null);
        if (classeChoisie == null) {
            return;
        }

        TypeInscription type = decision.getTypeDecision() == TypeDecision.REDOUBLEMENT
                ? TypeInscription.REDOUBLEMENT
                : TypeInscription.REINSCRIPTION;

        try {
            inscriptionService.inscrire(eleve, classeChoisie, type);
        } catch (RegleGestionException ignoree) {
            // Création automatique impossible : la campagne de réinscription manuelle reste disponible.
        }
    }

    @Override
    @Transactional(readOnly = true)
    public DecisionFinAnnee findById(UUID id) {
        DecisionFinAnnee decision = decisionFinAnneeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Décision de fin d'année", id));
        securityService.verifierMemeEtablissement(decision.getEtablissementId());
        return decision;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DecisionFinAnnee> findEnAttente(UUID anneeScolaireId) {
        return decisionFinAnneeRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDecision.EN_ATTENTE);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DecisionFinAnnee> findEnAttente(UUID anneeScolaireId, Pageable pageable) {
        return decisionFinAnneeRepository.findByAnneeScolaireIdAndStatut(anneeScolaireId, StatutDecision.EN_ATTENTE, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DecisionFinAnnee> findAReinscrire(UUID anneeScolaireActiveId) {
        return decisionFinAnneeRepository.findAReinscrire(StatutDecision.VALIDEE,
                List.of(TypeDecision.PASSAGE, TypeDecision.REDOUBLEMENT), anneeScolaireActiveId);
    }
}
