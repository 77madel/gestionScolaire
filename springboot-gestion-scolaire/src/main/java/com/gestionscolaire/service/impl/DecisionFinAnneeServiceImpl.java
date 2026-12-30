package com.gestionscolaire.service.impl;

import com.gestionscolaire.dto.PassageDtos.ChoixConseilDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.ResultatExamenManquantException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Bulletin;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.DecisionFinAnnee;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.Filiere;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.Niveau;
import com.gestionscolaire.model.Periode;
import com.gestionscolaire.model.ReglagePassage;
import com.gestionscolaire.model.ResultatExamenNational;
import com.gestionscolaire.model.SortieEleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.model.enums.MotifSortie;
import com.gestionscolaire.model.enums.PropositionFinAnnee;
import com.gestionscolaire.model.enums.ResultatExamen;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeDecision;
import com.gestionscolaire.model.enums.TypeInscription;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.CandidatureExamenRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.DecisionFinAnneeRepository;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.FiliereRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.NiveauRepository;
import com.gestionscolaire.repository.PeriodeRepository;
import com.gestionscolaire.repository.ReglagePassageRepository;
import com.gestionscolaire.repository.SortieEleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.DecisionFinAnneeService;
import com.gestionscolaire.service.InscriptionService;
import com.gestionscolaire.service.SortieEleveService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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
    private final CandidatureExamenRepository candidatureExamenRepository;
    private final ReglagePassageRepository reglagePassageRepository;
    private final FiliereRepository filiereRepository;
    private final SortieEleveService sortieEleveService;
    private final SortieEleveRepository sortieEleveRepository;

    private static final BigDecimal SEUIL_PASSAGE_DEFAUT = new BigDecimal("10.00");
    private static final BigDecimal SEUIL_CONSEIL_DEFAUT = new BigDecimal("9.00");

    @Override
    public DecisionFinAnnee proposer(Eleve eleve, UUID anneeScolaireId) {
        if (eleve.getStatutScolarite() == StatutScolarite.SORTI) {
            throw new RegleGestionException(
                    "L'élève " + eleve.getMatricule() + " a déjà quitté l'établissement : aucune décision de fin d'année ne peut être proposée.");
        }

        AnneeScolaire anneeScolaire = anneeScolaireRepository.findById(anneeScolaireId)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeScolaireId));

        // Déjà proposée, elle est refaite avec les dernières notes ; validée, elle ne bouge plus.
        DecisionFinAnnee decision = decisionFinAnneeRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId)
                .orElseGet(() -> DecisionFinAnnee.builder().eleve(eleve).anneeScolaire(anneeScolaire).statut(StatutDecision.EN_ATTENTE).build());
        if (decision.getStatut() == StatutDecision.VALIDEE) {
            throw new RegleGestionException("La décision de fin d'année de l'élève " + eleve.getMatricule() + " est déjà validée.");
        }

        PropositionAutomatique proposition = calculerPropositionAutomatique(eleve, anneeScolaireId);
        decision.setTypeDecision(proposition.type());
        decision.setProposition(proposition.aExaminer() ? PropositionFinAnnee.CAS_A_EXAMINER : PropositionFinAnnee.valueOf(proposition.type().name()));
        decision.setNiveauPropose(proposition.niveau());
        decision.setMotifSortie(proposition.motif());
        decision.setMoyenneAnnuelle(proposition.moyenneAnnuelle());
        decision.setAExaminer(proposition.aExaminer());
        decision.setAlerteRedoublements(proposition.type() == TypeDecision.REDOUBLEMENT && eleve.getNombreRedoublements() != null
                && eleve.getNombreRedoublements() >= redoublementsMax());
        decision.setDateProposition(LocalDate.now());

        eleve.setStatutScolarite(StatutScolarite.EN_ATTENTE_DECISION);
        eleveRepository.save(eleve);

        return decisionFinAnneeRepository.save(decision);
    }

    /** Au-delà, la décision est signalée au conseil ; une exclusion n'est jamais proposée. */
    private int redoublementsMax() {
        return reglagePassageRepository.findById(TenantContext.get()).map(ReglagePassage::getRedoublementsMax).orElse(2);
    }

    /** L'examen qui décide de l'année de cet élève : le CAP ou le BT s'il s'y présente, sinon le DEF ou le BAC en fin de cycle. */
    private Optional<ExamenNational> examenDe(Eleve eleve, UUID anneeId, Niveau niveau) {
        return candidatureExamenRepository.examensNationaux(eleve.getId(), anneeId).stream().map(TypeSessionExamen::examen)
                .filter(e -> e == ExamenNational.CAP || e == ExamenNational.BT).findFirst()
                .or(() -> examensFinDeCycle.examenPour(niveau, TenantContext.get()));
    }

    private Optional<ResultatExamen> resultat(Eleve eleve, UUID anneeId, ExamenNational examen) {
        return resultatExamenRepository.findByEleveIdAndAnneeScolaireIdAndExamen(eleve.getId(), anneeId, examen).map(ResultatExamenNational::getResultat);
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
            Optional<ExamenNational> examen = examenDe(eleve, anneeScolaireId, niveauActuel);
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
        Bulletin dernier = niveauActuel == null ? null : periodeFinale(anneeScolaireId)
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
            if (!periode.getId().equals(dernier.getPeriode().getId())) {
                bulletinRepository.findFirstByEleveIdAndPeriodeIdOrderByVersionDesc(eleve.getId(), periode.getId())
                        .map(Bulletin::getMoyenneGenerale).ifPresent(moyennes::add);
            }
        }
        BigDecimal somme = moyennes.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Moyenne(somme.divide(BigDecimal.valueOf(moyennes.size()), 2, java.math.RoundingMode.HALF_UP), dernier.getClasse());
    }

    /** Celle que l'école a désignée, sinon la dernière de l'année. */
    @Override
    @Transactional(readOnly = true)
    public Optional<Periode> periodeFinale(UUID anneeScolaireId) {
        return periodeRepository.findByAnneeScolaireIdAndPeriodeFinaleTrue(anneeScolaireId)
                .or(() -> periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(anneeScolaireId).stream().reduce((a, b) -> b));
    }

    /** Passage au niveau suivant de l'établissement ou, s'il n'y en a pas, sortie de l'élève qui a terminé. */
    private PropositionAutomatique passage(Niveau niveauActuel, MotifSortie motifSortie) {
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
                                                          ExamenNational examen) {
        ResultatExamen resultat = resultat(eleve, anneeScolaireId, examen).orElseThrow(() -> new ResultatExamenManquantException(examen, eleve.getMatricule()));
        if (resultat != ResultatExamen.ADMIS) {
            return new PropositionAutomatique(TypeDecision.REDOUBLEMENT, niveauActuel, null);
        }
        MotifSortie motifSortie = examen == ExamenNational.DEF ? MotifSortie.ORIENTE_LYCEE : MotifSortie.DIPLOME;
        return passage(niveauActuel, motifSortie);
    }

    /**
     * En classe d'examen, le résultat officiel décide, même contre un choix fait à la main : admis, l'élève ne redouble pas ; non admis,
     * il redouble seulement si la famille le demande et si le conseil l'accepte, ou il quitte l'école.
     */
    private void verifierExamen(DecisionFinAnnee decision, TypeDecision voulu, boolean demandeFamille) {
        Eleve eleve = decision.getEleve();
        UUID anneeId = decision.getAnneeScolaire().getId();
        Niveau niveauActuel = classeActuelle(decision).map(Classe::getNiveau).orElse(null);
        Optional<ExamenNational> examen = examenDe(eleve, anneeId, niveauActuel);
        if (voulu == TypeDecision.EXCLUSION) {
            return;
        }
        if (examen.isEmpty()) {
            if (voulu == TypeDecision.SORTIE && decision.getProposition() != PropositionFinAnnee.SORTIE && decision.getTypeDecision() != TypeDecision.SORTIE) {
                throw new RegleGestionException("Une sortie ne se décide pas ici : utilisez la fiche de l'élève.");
            }
            return;
        }
        boolean admis = resultat(eleve, anneeId, examen.get()).orElseThrow(() -> new ResultatExamenManquantException(examen.get(), eleve.getMatricule())) == ResultatExamen.ADMIS;
        if (!admis && voulu != TypeDecision.REDOUBLEMENT && voulu != TypeDecision.SORTIE) {
            throw new RegleGestionException("L'élève " + eleve.getMatricule() + " est ajourné au " + examen.get().libelle()
                    + " : il ne peut pas passer au niveau supérieur.");
        }
        if (!admis && voulu == TypeDecision.REDOUBLEMENT && !demandeFamille) {
            throw new RegleGestionException("Non admis au " + examen.get().libelle() + ", l'élève redouble seulement si sa famille le demande : indiquez cette demande, ou choisissez la sortie.");
        }
        if (admis && voulu == TypeDecision.REDOUBLEMENT) {
            throw new RegleGestionException("L'élève " + eleve.getMatricule() + " est admis au " + examen.get().libelle() + " : il ne redouble pas.");
        }
    }

    private Optional<Classe> classeActuelle(DecisionFinAnnee decision) {
        return inscriptionRepository.findByEleveIdAndAnneeScolaireId(decision.getEleve().getId(), decision.getAnneeScolaire().getId()).map(Inscription::getClasse);
    }

    private record PropositionAutomatique(TypeDecision type, Niveau niveau,
                                          MotifSortie motif,
                                          BigDecimal moyenneAnnuelle, boolean aExaminer) {

        PropositionAutomatique(TypeDecision type, Niveau niveau, MotifSortie motif) {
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
    public Propositions proposerPourClasse(UUID classeId, UUID anneeScolaireId) {
        List<DecisionFinAnnee> propositions = new ArrayList<>();
        List<Refus> refus = new ArrayList<>();
        for (Inscription inscription : inscriptionRepository.findAdmis(classeId)) {
            Eleve eleve = inscription.getEleve();
            if (eleve.getStatutScolarite() == StatutScolarite.SORTI
                    || decisionFinAnneeRepository.findByEleveIdAndAnneeScolaireId(eleve.getId(), anneeScolaireId).filter(d -> d.getStatut() == StatutDecision.VALIDEE).isPresent()) {
                continue;
            }
            try {
                propositions.add(proposer(eleve, anneeScolaireId));
            } catch (RegleGestionException echec) {
                refus.add(new Refus(eleve, echec.getMessage()));
            }
        }
        return new Propositions(propositions, refus);
    }

    @Override
    public DecisionFinAnnee valider(UUID decisionId, UUID utilisateurValidateurId, ChoixConseilDto choix) {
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
        if (choix.type() == null && decision.isAExaminer()) {
            throw new RegleGestionException("La moyenne de cet élève est juste sous le seuil : choisissez le passage ou le redoublement.");
        }
        TypeDecision type = choix.type() == null ? decision.getTypeDecision() : choix.type();
        verifierExamen(decision, type, choix.demandeFamille());
        appliquerChoixDuConseil(decision, type, choix, validateur);

        if (decision.getTypeDecision() == TypeDecision.SORTIE || decision.getTypeDecision() == TypeDecision.EXCLUSION) {
            // Même effet que le départ enregistré sur la fiche : carte annulée, compte fermé.
            sortieEleveService.enregistrerSortie(SortieEleve.builder().eleve(eleve).motif(decision.getMotifSortie() == null ? MotifSortie.DIPLOME : decision.getMotifSortie()).dateSortie(LocalDate.now()).validePar(validateur).build());
            eleve.setStatutScolarite(StatutScolarite.SORTI);
        } else {
            UUID niveauId = choix.niveauId() != null || decision.getNiveauPropose() == null ? choix.niveauId() : decision.getNiveauPropose().getId();
            if (niveauId == null) {
                throw new RegleGestionException("Un niveau validé est requis pour valider un passage ou un redoublement.");
            }
            Niveau niveauValide = niveauRepository.findById(niveauId)
                    .orElseThrow(() -> new ResourceNotFoundException("Niveau", niveauId));
            verifierCoherenceNiveauValide(decision, niveauValide);
            decision.setNiveauValide(niveauValide);
            // Le passage/redoublement n'est pas encore effectif : il ne le devient qu'à la validation
            // explicite de la réinscription elle-même (cf. InscriptionService.validerInscription()).
            eleve.setStatutScolarite(StatutScolarite.EN_ATTENTE_PASSAGE);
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
            anneeScolaireRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, decision.getEtablissementId())
                    .filter(active -> !active.getId().equals(decision.getAnneeScolaire().getId())).ifPresent(active -> preparerReinscription(decisionValidee, active));
        }

        return decisionValidee;
    }

    /** Le conseil peut suivre la proposition, ou choisir autre chose avec ce qui le justifie. */
    private void appliquerChoixDuConseil(DecisionFinAnnee decision, TypeDecision type, ChoixConseilDto choix, Utilisateur validateur) {
        decision.setMotif(choix.motif() == null || choix.motif().isBlank() ? null : choix.motif().trim());
        decision.setDemandeRedoublement(choix.demandeFamille() && type == TypeDecision.REDOUBLEMENT);
        decision.setFamilleEntendueLe(type == TypeDecision.EXCLUSION ? choix.familleEntendueLe() : null);
        Filiere filiere = choix.filiereId() == null ? null : filiereRepository.findById(choix.filiereId()).orElseThrow(() -> new ResourceNotFoundException("Filière", choix.filiereId()));
        decision.setFiliereValidee(type == TypeDecision.SORTIE || type == TypeDecision.EXCLUSION ? null : filiere);
        switch (type) {
            case EXCLUSION -> {
                if (validateur.getRole() != Role.ADMINISTRATEUR) {
                    throw new RegleGestionException("Seule la direction prononce une exclusion.");
                }
                if (decision.getMotif() == null || choix.familleEntendueLe() == null) {
                    throw new RegleGestionException("Une exclusion demande un motif, et la date où la famille a été entendue.");
                }
                changer(decision, new PropositionAutomatique(TypeDecision.EXCLUSION, null, MotifSortie.EXCLUSION));
            }
            case REORIENTATION -> {
                Classe classe = classeActuelle(decision).orElseThrow(() -> new RegleGestionException("Cet élève n'a plus d'inscription pour cette année."));
                if (filiere == null || classe.getFiliere() != null && classe.getFiliere().getId().equals(filiere.getId())) {
                    throw new RegleGestionException("Pour une réorientation, choisissez une autre série que celle de l'élève.");
                }
                changer(decision, new PropositionAutomatique(TypeDecision.REORIENTATION, classe.getNiveau(), null));
            }
            case SORTIE -> {
                if (decision.getTypeDecision() != TypeDecision.SORTIE) {
                    changer(decision, new PropositionAutomatique(TypeDecision.SORTIE, null, MotifSortie.NON_ADMIS));
                }
            }
            case PASSAGE, REDOUBLEMENT -> {
                if (type != decision.getTypeDecision()) {
                    Niveau niveauActuel = classeActuelle(decision).map(Classe::getNiveau)
                            .orElseThrow(() -> new RegleGestionException("Cet élève n'a plus d'inscription pour cette année."));
                    changer(decision, type == TypeDecision.PASSAGE ? passage(niveauActuel, decision.getMotifSortie()) : new PropositionAutomatique(TypeDecision.REDOUBLEMENT, niveauActuel, null));
                }
            }
        }
    }

    private static void changer(DecisionFinAnnee decision, PropositionAutomatique nouvelle) {
        decision.setTypeDecision(nouvelle.type());
        decision.setNiveauPropose(nouvelle.niveau());
        decision.setMotifSortie(nouvelle.motif());
    }

    /** Une décision prise par erreur redevient une proposition, tant que l'élève n'est pas admis dans sa nouvelle classe. */
    @Override
    public DecisionFinAnnee rouvrir(UUID id) {
        DecisionFinAnnee decision = findById(id);
        if (decision.getStatut() != StatutDecision.VALIDEE) {
            throw new RegleGestionException("Cette décision n'est pas encore validée.");
        }
        Eleve eleve = decision.getEleve();
        LocalDate fin = decision.getAnneeScolaire().getDateFin();
        List<Inscription> suivantes = inscriptionRepository.findByEleveIdOrderByAnneeScolaireIdDesc(eleve.getId()).stream()
                .filter(i -> i.getAnneeScolaire().getDateFin().isAfter(fin) && i.getStatut() != StatutDossier.REJETE).toList();
        if (suivantes.stream().anyMatch(i -> i.getStatut().estAdmis())) {
            throw new RegleGestionException("L'élève " + eleve.getMatricule() + " est déjà admis dans sa nouvelle classe : la décision ne se rouvre plus.");
        }
        inscriptionRepository.deleteAll(suivantes);
        if (eleve.getStatutScolarite() == StatutScolarite.SORTI) {
            sortieEleveRepository.findByEleveId(eleve.getId()).ifPresent(sortieEleveRepository::delete);
            if (eleve.getUtilisateur() != null) {
                eleve.getUtilisateur().setStatutActif(Boolean.TRUE);
            }
        }
        eleve.setStatutScolarite(StatutScolarite.EN_ATTENTE_DECISION);
        if (decision.getTypeDecision() == TypeDecision.EXCLUSION || decision.getTypeDecision() == TypeDecision.REORIENTATION) {
            changer(decision, new PropositionAutomatique(TypeDecision.REDOUBLEMENT, classeActuelle(decision).map(Classe::getNiveau).orElse(null), null));
            decision.setMotif(null);
            decision.setFamilleEntendueLe(null);
        }
        decision.setNiveauValide(null);
        decision.setFiliereValidee(null);
        decision.setDateValidation(null);
        decision.setValidePar(null);
        decision.setStatut(StatutDecision.EN_ATTENTE);
        // Refaite avec les notes ou le résultat d'aujourd'hui ; sans eux, elle reste telle qu'elle était.
        try {
            return proposer(eleve, decision.getAnneeScolaire().getId());
        } catch (RegleGestionException e) {
            return decisionFinAnneeRepository.save(decision);
        }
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
        boolean suivant = niveauRepository.findFirstByOrdreGreaterThanAndEtablissementIdOrderByOrdreAsc(niveauActuel.getOrdre(), TenantContext.get())
                .map(n -> n.getId().equals(niveauValide.getId())).orElse(niveauValide.getOrdre() == niveauActuel.getOrdre() + 1);
        boolean meme = niveauValide.getId().equals(niveauActuel.getId());
        if (decision.getTypeDecision() == TypeDecision.REORIENTATION && !meme && !suivant) {
            throw new RegleGestionException("Une réorientation mène au même niveau ou au niveau suivant de " + niveauActuel.getLibelle() + ".");
        }
        if (decision.getTypeDecision() == TypeDecision.PASSAGE && !suivant) {
            throw new RegleGestionException(
                    "Un passage ne peut mener qu'au niveau immédiatement supérieur à " + niveauActuel.getLibelle()
                            + " : " + niveauValide.getLibelle() + " n'est pas ce niveau.");
        }
        if (decision.getTypeDecision() == TypeDecision.REDOUBLEMENT && !meme) {
            throw new RegleGestionException(
                    "Un redoublement doit laisser l'élève au même niveau (" + niveauActuel.getLibelle()
                            + "), pas le faire passer à " + niveauValide.getLibelle() + ".");
        }
    }

    @Override
    public String reinscrire(UUID decisionId, UUID anneeId) {
        return preparerReinscription(findById(decisionId), anneeScolaireRepository.findById(anneeId).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", anneeId)));
    }

    /**
     * Prépare le dossier de l'élève dans la classe la moins remplie du niveau et de la série validés. Le dossier reste « en attente » :
     * c'est sa validation qui rend le passage effectif. Rend la raison si ce n'est pas possible, null si c'est fait ; l'élève reste alors
     * dans la liste des réinscriptions à faire à la main.
     */
    private String preparerReinscription(DecisionFinAnnee decision, AnneeScolaire annee) {
        Eleve eleve = decision.getEleve();
        if (inscriptionRepository.existsByEleveIdAndAnneeScolaireId(eleve.getId(), annee.getId())) {
            return "A déjà un dossier pour cette année.";
        }
        List<Classe> classes = classeRepository.findByNiveauIdAndAnneeScolaireId(decision.getNiveauValide().getId(), annee.getId());
        if (classes.isEmpty()) {
            return "Aucune classe de " + decision.getNiveauValide().getLibelle() + " dans cette année.";
        }
        Filiere serie = decision.getFiliereValidee() != null ? decision.getFiliereValidee() : classeActuelle(decision).map(Classe::getFiliere).orElse(null);
        if (serie == null && classes.stream().map(Classe::getFiliere).filter(java.util.Objects::nonNull).map(Filiere::getId).distinct().count() > 1) {
            return "Aucune série n'est validée pour cet élève.";
        }
        List<Classe> possibles = serie == null ? classes : classes.stream().filter(c -> c.getFiliere() == null || c.getFiliere().getId().equals(serie.getId())).toList();
        if (possibles.isEmpty()) {
            return "Aucune classe de " + decision.getNiveauValide().getLibelle() + " en " + serie.getLibelle() + ".";
        }
        Classe choisie = possibles.stream().filter(c -> inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(c.getId(), StatutScolarite.SORTI) < c.getEffectifMax())
                .min(Comparator.comparingLong(c -> inscriptionRepository.countByClasseIdAndEleveStatutScolariteNot(c.getId(), StatutScolarite.SORTI))).orElse(null);
        if (choisie == null) {
            return "Les classes de " + decision.getNiveauValide().getLibelle() + " sont pleines.";
        }
        inscriptionService.inscrire(eleve, choisie, decision.getTypeDecision() == TypeDecision.REDOUBLEMENT ? TypeInscription.REDOUBLEMENT : TypeInscription.REINSCRIPTION);
        return null;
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
        return decisionFinAnneeRepository.findAReinscrire(TenantContext.get(), StatutDecision.VALIDEE,
                List.of(TypeDecision.PASSAGE, TypeDecision.REDOUBLEMENT, TypeDecision.REORIENTATION), anneeScolaireActiveId);
    }
}
