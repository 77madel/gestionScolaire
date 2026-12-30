package com.gestionscolaire.universite.service;

import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.universite.model.Droit;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Etablissement;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutDossier;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.universite.model.Campagne;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.Coordonnees;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.InscriptionUe;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Maquette;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutCandidature;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.StatutRemise;
import com.gestionscolaire.universite.model.Tarif;
import com.gestionscolaire.universite.model.TypeInscriptionUniversitaire;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.CoordonneesRepository;
import com.gestionscolaire.universite.repository.EcheancePersonnelleRepository;
import com.gestionscolaire.universite.repository.InscriptionUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.RemiseRepository;
import com.gestionscolaire.universite.repository.TarifRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.FinanceDtos.CompteDto;
import com.gestionscolaire.universite.web.ScolariteDto.DerogationDto;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionDto;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionResumeDto;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionsDto;
import com.gestionscolaire.universite.web.ScolariteDto.PrerequisManquantDto;
import com.gestionscolaire.universite.web.ScolariteDto.ReinscriptionDto;
import com.gestionscolaire.universite.web.ScolariteDto.SemestreSuiviDto;
import com.gestionscolaire.universite.web.ScolariteDto.UeSuivieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Inscription administrative (frais, validation) et pédagogique (UE suivies) : EF-INS-01 à 04, 06, 09. */
@Service
@RequiredArgsConstructor
@Transactional
public class InscriptionUniversitaireService {

    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final InscriptionUeRepository inscriptionUeRepository;
    private final RemiseRepository remiseRepository;
    private final EcheancePersonnelleRepository echeanceRepository;
    private final TarifRepository tarifRepository;
    private final CoordonneesRepository coordonneesRepository;
    private final MaquetteRepository maquetteRepository;
    private final UeRepository ueRepository;
    private final EleveRepository eleveRepository;
    private final EtablissementRepository etablissementRepository;
    private final EleveService eleveService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final AdmissionService admissionService;
    private final GroupeService groupeService;
    private final SituationService situationService;
    private final SecurityService securityService;
    private final EffetsJury effetsJury;
    private final CompteEtudiant compteEtudiant;
    private final Nationalites nationalites;
    private final VueFinance vueFinance;
    private final ReglageFinanceService reglageFinance;
    private final ControlePrerequis controlePrerequis;
    private final UeReconnues ueReconnues;
    private final EquivalenceService equivalences;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public InscriptionsDto lister(UUID anneeId, String recherche, UUID formationId, Integer niveau, StatutInscription statut, int page) {
        List<Trouvee> trouvees = trouver(anneeId, formationId, niveau, statut).stream()
                .filter(t -> PageListe.correspond(recherche, t.eleve().getNom(), t.eleve().getPrenom(), t.eleve().getMatricule())).toList();
        // Comptes et situations : seulement pour les lignes montrées.
        List<Trouvee> montrees = PageListe.page(trouvees, page);
        Map<UUID, Situation> situations = situationService.situations(montrees.stream().map(Trouvee::eleve).distinct().toList());
        Map<UUID, String> formations = structureService.formations().stream().collect(Collectors.toMap(f -> f.id(), f -> f.intitule()));
        Map<UUID, CompteEtudiant.Etat> etats = compteEtudiant.etats(montrees.stream().map(Trouvee::inscription).toList());
        return new InscriptionsDto(trouvees.size(), montrees.stream().map(t -> {
            InscriptionUniversitaire i = t.inscription();
            Eleve e = t.eleve();
            return new InscriptionResumeDto(i.getId(), i.getFormationId(), formations.get(i.getFormationId()), i.getNiveau(),
                    e.getMatricule(), e.getNom(), e.getPrenom(), i.getType(), i.getStatut(), i.getStatutTarif(),
                    etats.get(i.getId()).compte(), situations.get(e.getId()));
        }).toList());
    }

    private record Trouvee(InscriptionUniversitaire inscription, Eleve eleve) {
    }

    /** Inscriptions visibles de l'année, par nom ; un filtre absent garde tout. */
    private List<Trouvee> trouver(UUID anneeId, UUID formationId, Integer niveau, StatutInscription statut) {
        anneeService.annee(anneeId);
        List<InscriptionUniversitaire> inscriptions = contexte.perimetre().inscriptions(inscriptionRepository.findByAnneeIdOrderByDateInscriptionDesc(anneeId)).stream()
                .filter(i -> (formationId == null || formationId.equals(i.getFormationId())) && (niveau == null || niveau == i.getNiveau()) && (statut == null || statut == i.getStatut())).toList();
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(inscriptions.stream().map(InscriptionUniversitaire::getEleveId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
        return inscriptions.stream().filter(i -> eleves.containsKey(i.getEleveId())).map(i -> new Trouvee(i, eleves.get(i.getEleveId())))
                .sorted(Comparator.comparing((Trouvee t) -> t.eleve().getNom(), String.CASE_INSENSITIVE_ORDER).thenComparing(t -> t.eleve().getPrenom(), String.CASE_INSENSITIVE_ORDER)).toList();
    }

    /** Elle suit l'étudiant d'une année à l'autre ; vide, celle de sa candidature revient. */
    public InscriptionDto changerNationalite(UUID id, String nationalite) {
        InscriptionUniversitaire i = inscription(id);
        String avant = nationalites.de(List.of(i.getEleveId())).get(i.getEleveId());
        nationalites.enregistrer(i.getEleveId(), nationalite);
        contexte.tracer("MODIFICATION_NATIONALITE", "Eleve", i.getEleveId(), avant, AdmissionService.vide(nationalite));
        return toDto(i);
    }

    @Transactional(readOnly = true)
    public InscriptionDto detail(UUID id) {
        return toDto(inscription(id));
    }

    // --- Création ---

    /**
     * Inscrit un admis sans ressaisie (EF-ADM-09). Son dossier d'étudiant et son matricule sont créés
     * ici, sauf s'il était déjà étudiant. homonymeConfirme : l'agent a vérifié qu'il s'agit d'une autre personne.
     */
    public InscriptionDto inscrireAdmis(UUID candidatureId, boolean homonymeConfirme) {
        Candidature candidature = admissionService.candidature(candidatureId);
        if (candidature.getStatut() != StatutCandidature.ADMISE) {
            throw new RegleGestionException("Seul un candidat admis peut être inscrit.");
        }
        Campagne campagne = admissionService.campagne(candidature.getCampagneId());
        Formation formation = structureService.formation(campagne.getFormationId());
        AnneeScolaire annee = anneeService.ouverte(campagne.getAnneeId());
        List<Eleve> homonymes = homonymeConfirme ? List.of() : admissionService.homonymes(candidature);
        if (!homonymes.isEmpty()) {
            throw new RegleGestionException("Un étudiant a déjà la même identité (matricule " + homonymes.get(0).getMatricule()
                    + ") : vérifiez avant de créer un second dossier.");
        }
        Eleve eleve = candidature.getEleveId() == null ? creerEtudiant(candidature)
                : eleveService.findById(candidature.getEleveId());
        admissionService.rattacherEtudiant(candidature, eleve.getId());
        return creer(annee, formation, campagne.getNiveau(), eleve, candidatureId, TypeInscriptionUniversitaire.ADMISSION,
                candidature.getEquivalence(), maquetteEnVigueur(formation));
    }

    private Eleve creerEtudiant(Candidature c) {
        return eleveService.create(Eleve.builder().nom(c.getNom()).prenom(c.getPrenom()).dateNaissance(c.getDateNaissance())
                .lieuNaissance(c.getLieuNaissance()).sexe(c.getSexe()).adresse(c.getAdresse())
                .statutScolarite(StatutScolarite.ACTIF).statutDossier(StatutDossier.EN_ATTENTE)
                .dateInscriptionInitiale(LocalDate.now()).build());
    }

    /** Réinscrit un étudiant connu, dans le respect de son parcours (EF-INS-02, PR-07). */
    public InscriptionDto reinscrire(ReinscriptionDto dto) {
        AnneeScolaire annee = anneeService.ouverte(dto.anneeId());
        Formation formation = structureService.formationActive(dto.formationId());
        StructureService.verifierNiveau(formation, dto.niveau());
        Eleve eleve = eleveRepository.findByMatricule(dto.matricule().trim())
                .filter(e -> e.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + dto.matricule().trim() + "."));
        contexte.exigerVisible(eleve);
        List<InscriptionUniversitaire> validees = inscriptionRepository.findByEleveId(eleve.getId()).stream()
                .filter(i -> i.getStatut() == StatutInscription.VALIDEE).toList();
        Optional<InscriptionUniversitaire> derniere = validees.stream()
                .filter(i -> i.getFormationId().equals(formation.getId()) && !i.getAnneeId().equals(annee.getId()))
                .max(Comparator.comparing(i -> anneeService.annee(i.getAnneeId()).getLibelle()));
        TypeInscriptionUniversitaire type;
        Maquette maquette;
        if (derniere.isPresent()) {
            type = typeReinscription(derniere.get(), annee, dto);
            effetsJury.verifierSuite(derniere.get(), type != TypeInscriptionUniversitaire.REDOUBLEMENT);
            // La promotion garde ses règles, même si une maquette plus récente existe.
            maquette = maquetteRepository.findById(derniere.get().getMaquetteId()).orElseThrow();
        } else {
            if (!validees.isEmpty()) {
                throw new RegleGestionException("Cet étudiant n'a jamais suivi « " + formation.getIntitule()
                        + " » : il doit passer par une candidature.");
            }
            contexte.exiger(Droit.INSCRIPTIONS_DEROGER, "L'inscription d'un étudiant sans admission ni historique");
            type = TypeInscriptionUniversitaire.REPRISE;
            maquette = maquetteEnVigueur(formation);
        }
        return creer(annee, formation, dto.niveau(), eleve, null, type, dto.justification().trim(), maquette);
    }

    /** Identité d'un étudiant repris d'un classeur, sans candidature. */
    record NouvelEtudiant(String nom, String prenom, LocalDate dateNaissance, String lieuNaissance, Sexe sexe, String adresse, String nationalite) {
    }

    /** etudiant : null si le matricule désigne un étudiant connu ; nom et prénom servent alors à vérifier le matricule. */
    record LigneInscription(UUID anneeId, UUID formationId, int niveau, String justification, String matricule,
                            String nom, String prenom, NouvelEtudiant etudiant) {
    }

    /** Une ligne de classeur, avec les règles de la saisie à l'écran (EF-INS-08). */
    void importer(LigneInscription ligne, UUID importId) {
        InscriptionDto creee;
        if (ligne.etudiant() == null) {
            verifierIdentite(ligne);
            creee = reinscrire(new ReinscriptionDto(ligne.matricule(), ligne.anneeId(), ligne.formationId(), ligne.niveau(),
                    ligne.justification(), false));
        } else {
            creee = inscrireRepris(ligne);
        }
        InscriptionUniversitaire inscription = inscriptionRepository.findById(creee.id()).orElseThrow();
        inscription.setImportId(importId);
        inscription.setEleveCree(ligne.etudiant() != null);
        inscriptionRepository.save(inscription);
    }

    /** Un matricule mal recopié ne doit pas inscrire quelqu'un d'autre. */
    private void verifierIdentite(LigneInscription ligne) {
        eleveRepository.findByMatricule(ligne.matricule()).filter(e -> e.getEtablissementId().equals(TenantContext.get()))
                .filter(e -> differe(ligne.nom(), e.getNom()) || differe(ligne.prenom(), e.getPrenom())).ifPresent(e -> {
                    throw new RegleGestionException("Le matricule " + ligne.matricule() + " est celui de " + e.getPrenom() + " " + e.getNom() + ".");
                });
    }

    private static boolean differe(String saisi, String connu) {
        return saisi != null && !LecteurClasseur.cle(saisi).equals(LecteurClasseur.cle(connu));
    }

    private InscriptionDto inscrireRepris(LigneInscription ligne) {
        contexte.exiger(Droit.INSCRIPTIONS_DEROGER, "L'inscription d'un étudiant sans matricule ni admission");
        NouvelEtudiant n = ligne.etudiant();
        LocalDate jour = LocalDate.now();
        if (n.dateNaissance().isAfter(jour.minusYears(AdmissionService.AGE_MINIMAL)) || n.dateNaissance().isBefore(jour.minusYears(100))) {
            throw new RegleGestionException("La date de naissance n'est pas plausible pour un étudiant.");
        }
        eleveRepository.findByEtablissementIdAndNomIgnoreCaseAndPrenomIgnoreCaseAndDateNaissance(TenantContext.get(), n.nom(), n.prenom(),
                n.dateNaissance()).stream().findFirst().ifPresent(e -> {
                    throw new RegleGestionException("Cet étudiant existe déjà : indiquez son matricule " + e.getMatricule() + ".");
                });
        AnneeScolaire annee = anneeService.ouverte(ligne.anneeId());
        Formation formation = structureService.formationActive(ligne.formationId());
        StructureService.verifierNiveau(formation, ligne.niveau());
        Eleve eleve = eleveService.create(Eleve.builder().nom(n.nom()).prenom(n.prenom()).dateNaissance(n.dateNaissance())
                .lieuNaissance(n.lieuNaissance()).sexe(n.sexe()).adresse(n.adresse()).statutScolarite(StatutScolarite.ACTIF)
                .statutDossier(StatutDossier.EN_ATTENTE).dateInscriptionInitiale(jour).build());
        nationalites.enregistrer(eleve.getId(), n.nationalite());
        return creer(annee, formation, ligne.niveau(), eleve, null, TypeInscriptionUniversitaire.REPRISE, ligne.justification(),
                maquetteEnVigueur(formation));
    }

    String matricule(UUID eleveId) {
        return eleveService.findById(eleveId).getMatricule();
    }

    private TypeInscriptionUniversitaire typeReinscription(InscriptionUniversitaire derniere, AnneeScolaire annee, ReinscriptionDto dto) {
        if (anneeService.annee(derniere.getAnneeId()).getLibelle().compareTo(annee.getLibelle()) > 0) {
            throw new RegleGestionException("Cet étudiant est déjà inscrit pour une année plus récente.");
        }
        int ecart = dto.niveau() - derniere.getNiveau();
        if (ecart == 0) {
            return TypeInscriptionUniversitaire.REDOUBLEMENT;
        }
        if (ecart == 1 && !dto.equivalence()) {
            return TypeInscriptionUniversitaire.PASSAGE;
        }
        if (ecart > 0 && dto.equivalence()) {
            contexte.exiger(Droit.INSCRIPTIONS_DEROGER, "Un saut de niveau");
            return TypeInscriptionUniversitaire.EQUIVALENCE;
        }
        throw new RegleGestionException("La dernière inscription validée est en année " + derniere.getNiveau() + " : l'année "
                + dto.niveau() + " n'est pas cohérente" + (ecart > 0 ? " sans décision d'équivalence." : "."));
    }

    private InscriptionDto creer(AnneeScolaire annee, Formation formation, int niveau, Eleve eleve, UUID candidatureId,
                                 TypeInscriptionUniversitaire type, String justification, Maquette maquette) {
        situationService.exigerPresent(eleve);
        if (inscriptionRepository.findByEleveId(eleve.getId()).stream().anyMatch(i -> i.getAnneeId().equals(annee.getId())
                && i.getFormationId().equals(formation.getId()) && i.getStatut() != StatutInscription.ANNULEE)) {
            throw new RegleGestionException("L'étudiant " + eleve.getMatricule() + " est déjà inscrit dans cette formation pour "
                    + annee.getLibelle() + ".");
        }
        Tarif tarif = tarif(annee, formation, niveau, Tarif.NORMAL);
        InscriptionUniversitaire inscription = inscriptionRepository.saveAndFlush(InscriptionUniversitaire.builder()
                .anneeId(annee.getId()).formationId(formation.getId()).maquetteId(maquette.getId()).eleveId(eleve.getId())
                .candidatureId(candidatureId).niveau(niveau).type(type).statut(StatutInscription.EN_ATTENTE)
                .dateInscription(LocalDate.now()).justification(justification)
                .montant(tarif.getMontant()).minimum(tarif.getMinimum()).build());
        inscriptionUeRepository.saveAll(uesDuNiveau(inscription).stream().filter(ue -> ue.getNature() != NatureUe.OPTIONNELLE)
                .map(ue -> InscriptionUe.builder().inscriptionId(inscription.getId()).ueId(ue.getId()).build()).toList());
        if (type == TypeInscriptionUniversitaire.REDOUBLEMENT) {
            equivalences.garderAcquis(inscription);
        }
        contexte.tracer("CREATION_INSCRIPTION", "InscriptionUniversitaire", inscription.getId(), null,
                eleve.getMatricule() + " " + formation.getCode() + " année " + niveau + " " + annee.getLibelle() + " (" + type + ")");
        return toDto(inscription);
    }

    private Maquette maquetteEnVigueur(Formation formation) {
        return maquetteRepository.findByFormationIdOrderByVersionDesc(formation.getId()).stream()
                .filter(m -> m.getStatut() == StatutMaquette.VALIDEE).findFirst()
                .orElseThrow(() -> new RegleGestionException("« " + formation.getIntitule() + " » n'a pas de maquette validée."));
    }

    // --- Frais et validation ---

    /**
     * Change le statut qui fixe les frais (EF-FIN-01). Une inscription validée ne change qu'avec l'accord de la direction, et une
     * remise déjà saisie doit d'abord être retirée : son montant dépend des frais.
     */
    public InscriptionDto changerStatutTarif(UUID id, String statut) {
        InscriptionUniversitaire inscription = active(id);
        String choisi = reglageFinance.reglage().listeStatuts().stream().filter(s -> s.equalsIgnoreCase(statut.trim())).findFirst()
                .orElseThrow(() -> new RegleGestionException("Le statut « " + statut.trim() + " » n'est pas dans les réglages des finances."));
        if (choisi.equals(inscription.getStatutTarif())) {
            return toDto(inscription);
        }
        if (inscription.getStatut() == StatutInscription.VALIDEE) {
            contexte.exiger(Droit.INSCRIPTIONS_DEROGER, "Changer les frais d'une inscription validée");
        }
        if (remiseRepository.findByInscriptionIdInOrderBySaisieLe(List.of(id)).stream()
                .anyMatch(r -> r.getStatut() == StatutRemise.A_VALIDER || r.getStatut() == StatutRemise.VALIDEE)) {
            throw new RegleGestionException("Une bourse ou une remise est en cours : annulez-la avant de changer le statut.");
        }
        Tarif tarif = tarif(anneeService.annee(inscription.getAnneeId()), structureService.formation(inscription.getFormationId()), inscription.getNiveau(), choisi);
        contexte.tracer("STATUT_FRAIS", "InscriptionUniversitaire", id, inscription.getStatutTarif() + " : " + inscription.getMontant() + " FCFA",
                choisi + " : " + tarif.getMontant() + " FCFA");
        inscription.setStatutTarif(choisi);
        inscription.setMontant(tarif.getMontant());
        inscription.setMinimum(tarif.getMinimum());
        return toDto(inscriptionRepository.saveAndFlush(inscription));
    }

    private Tarif tarif(AnneeScolaire annee, Formation formation, int niveau, String statut) {
        return tarifRepository.findByAnneeIdAndFormationIdAndNiveauAndStatutAndRemplaceLeIsNull(annee.getId(), formation.getId(), niveau, statut)
                .orElseThrow(() -> new RegleGestionException("Les frais de « " + formation.getIntitule() + " », année " + niveau
                        + (statut.equals(Tarif.NORMAL) ? "" : ", statut « " + statut + " »") + ", ne sont pas fixés pour " + annee.getLibelle() + "."));
    }

    public InscriptionDto accorderDerogation(UUID id, DerogationDto dto) {
        InscriptionUniversitaire inscription = active(id);
        if (dto.echeance().isBefore(LocalDate.now()) || dto.echeance().isAfter(anneeService.annee(inscription.getAnneeId()).getDateFin())) {
            throw new RegleGestionException("L'échéance se place entre aujourd'hui et la fin de l'année académique.");
        }
        inscription.setDerogationMotif(dto.motif().trim());
        inscription.setDerogationEcheance(dto.echeance());
        inscription.setDerogationParId(contexte.utilisateurId());
        contexte.tracer("DEROGATION_FRAIS", "InscriptionUniversitaire", id, null, "jusqu'au " + dto.echeance() + " ; " + dto.motif().trim());
        return toDto(inscriptionRepository.save(inscription));
    }

    /** La direction laisse l'étudiant suivre des UE dont il n'a pas acquis les prérequis (EF-MAQ-05). */
    public InscriptionDto autoriserSansPrerequis(UUID id, String motif) {
        InscriptionUniversitaire inscription = active(id);
        inscription.setPrerequisMotif(motif.trim());
        inscription.setPrerequisLe(LocalDateTime.now());
        inscription.setPrerequisParId(contexte.utilisateurId());
        contexte.tracer("DEROGATION_PREREQUIS", "InscriptionUniversitaire", id, null, motif.trim());
        return toDto(inscriptionRepository.save(inscription));
    }

    public InscriptionDto valider(UUID id) {
        InscriptionUniversitaire inscription = active(id);
        if (inscription.getStatut() == StatutInscription.VALIDEE) {
            throw new RegleGestionException("Cette inscription est déjà validée.");
        }
        situationService.exigerPresent(eleveService.findById(inscription.getEleveId()));
        controlePrerequis.exiger(inscription, suivies(inscription));
        CompteDto compte = compteEtudiant.etat(inscription).compte();
        long verse = compte.verse();
        long minimum = minimum(inscription, compte);
        if (verse < minimum && !derogationValable(inscription)) {
            throw new RegleGestionException("Il manque " + (minimum - verse)
                    + " FCFA pour atteindre le minimum à verser, ou une dérogation de la direction.");
        }
        inscription.setStatut(StatutInscription.VALIDEE);
        inscription.setValideeParId(contexte.utilisateurId());
        inscription.setValideeLe(LocalDateTime.now());
        Eleve eleve = eleveService.findById(inscription.getEleveId());
        eleve.setStatutDossier(StatutDossier.VALIDE);
        contexte.tracer("VALIDATION_INSCRIPTION", "InscriptionUniversitaire", id, null, eleve.getMatricule()
                + (verse < minimum ? " par dérogation" : " ; versé : " + verse + " FCFA"));
        return toDto(inscriptionRepository.save(inscription));
    }

    public InscriptionDto annuler(UUID id, String motif) {
        InscriptionUniversitaire inscription = active(id);
        inscription.setStatut(StatutInscription.ANNULEE);
        inscription.setMotifAnnulation(motif.trim());
        groupeService.libererPlaces(id);
        contexte.tracer("ANNULATION_INSCRIPTION", "InscriptionUniversitaire", id, null, motif.trim());
        return toDto(inscriptionRepository.saveAndFlush(inscription));
    }

    // --- UE suivies ---

    /** Remplace les UE optionnelles choisies : une seule par groupe d'options. */
    public InscriptionDto choisirOptions(UUID id, List<UUID> options) {
        InscriptionUniversitaire inscription = active(id);
        Map<UUID, Ue> possibles = uesDuNiveau(inscription).stream().filter(ue -> ue.getNature() == NatureUe.OPTIONNELLE)
                .collect(Collectors.toMap(Ue::getId, Function.identity()));
        Set<UUID> choisies = new HashSet<>(options);
        if (!possibles.keySet().containsAll(choisies)) {
            throw new RegleGestionException("Une des UE choisies n'est pas une option de cette année d'études.");
        }
        Map<Integer, Set<String>> groupes = new HashMap<>();
        for (UUID ueId : choisies) {
            Ue ue = possibles.get(ueId);
            if (!groupes.computeIfAbsent(ue.getSemestre(), s -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER)).add(ue.getGroupeOption())) {
                throw new RegleGestionException("Une seule UE par groupe d'options : « " + ue.getGroupeOption() + " ».");
            }
        }
        controlePrerequis.exiger(inscription, choisies.stream().map(possibles::get).toList());
        inscriptionUeRepository.deleteAll(inscriptionUeRepository.findByInscriptionId(id).stream()
                .filter(l -> possibles.containsKey(l.getUeId())).toList());
        inscriptionUeRepository.flush();
        inscriptionUeRepository.saveAllAndFlush(choisies.stream()
                .map(ueId -> InscriptionUe.builder().inscriptionId(id).ueId(ueId).build()).toList());
        contexte.tracer("CHOIX_UE", "InscriptionUniversitaire", id, null, choisies.stream().map(u -> possibles.get(u).getCode())
                .sorted().collect(Collectors.joining(", ")));
        return toDto(inscription);
    }

    private List<Ue> uesDuNiveau(InscriptionUniversitaire i) {
        int dernier = 2 * i.getNiveau();
        return ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(i.getMaquetteId()).stream()
                .filter(ue -> ue.getSemestre() == dernier - 1 || ue.getSemestre() == dernier).toList();
    }

    private List<Ue> suivies(InscriptionUniversitaire i) {
        Set<UUID> suivies = inscriptionUeRepository.findByInscriptionId(i.getId()).stream().map(InscriptionUe::getUeId).collect(Collectors.toSet());
        return uesDuNiveau(i).stream().filter(ue -> suivies.contains(ue.getId())).toList();
    }

    private List<SemestreSuiviDto> semestres(InscriptionUniversitaire i, Maquette maquette) {
        Set<UUID> suivies = inscriptionUeRepository.findByInscriptionId(i.getId()).stream().map(InscriptionUe::getUeId).collect(Collectors.toSet());
        List<Ue> ues = uesDuNiveau(i);
        Map<UUID, List<PrerequisManquantDto>> manquants = controlePrerequis.manquants(i, ues);
        Set<String> reconnues = ueReconnues.de(i).keySet();
        return IntStream.rangeClosed(2 * i.getNiveau() - 1, 2 * i.getNiveau())
                .filter(numero -> ues.stream().anyMatch(ue -> ue.getSemestre() == numero)).mapToObj(numero -> {
                    List<UeSuivieDto> lignes = ues.stream().filter(ue -> ue.getSemestre() == numero)
                            .map(ue -> new UeSuivieDto(ue.getId(), ue.getCode(), ue.getIntitule(), ue.getCredits(),
                                    ue.getNature() != NatureUe.OPTIONNELLE, ue.getGroupeOption(), suivies.contains(ue.getId()),
                                    reconnues.contains(UeReconnues.cle(ue.getCode())), manquants.getOrDefault(ue.getId(), List.of()))).toList();
                    return new SemestreSuiviDto(numero, lignes.stream().filter(UeSuivieDto::suivie).mapToInt(UeSuivieDto::credits).sum(),
                            maquette.getRegles().getCreditsParSemestre(), lignes);
                }).toList();
    }

    // --- Documents (EF-INS-09) ---

    public record Document(String nom, byte[] contenu) {
    }

    @Transactional(readOnly = true)
    public Document certificat(UUID id) {
        InscriptionDto i = detail(id);
        if (i.statut() != StatutInscription.VALIDEE) {
            throw new RegleGestionException("Le certificat n'est délivré que pour une inscription validée.");
        }
        // Celui d'une année close reste dû à un étudiant parti depuis.
        if (anneeService.estOuverte(i.anneeId())) {
            situationService.exigerPresent(eleveService.findById(i.eleveId()));
        }
        return new Document("certificat-" + i.matricule() + ".pdf", DocumentInscriptionPdf.certificat(etablissement(), i));
    }

    /** Liste nominative des inscriptions validées, sans les étudiants partis si l'année est en cours ; formation et niveau facultatifs. */
    @Transactional(readOnly = true)
    public Document listeNominative(UUID anneeId, UUID formationId, Integer niveau) {
        AnneeScolaire annee = anneeService.annee(anneeId);
        boolean enCours = anneeService.estOuverte(anneeId);
        List<Trouvee> validees = trouver(anneeId, formationId, niveau, StatutInscription.VALIDEE);
        Map<UUID, Situation> situations = situationService.situations(validees.stream().map(Trouvee::eleve).distinct().toList());
        Map<UUID, String> formations = structureService.formations().stream().collect(Collectors.toMap(f -> f.id(), f -> f.intitule()));
        List<List<String>> lignes = validees.stream().filter(t -> !enCours || situations.get(t.eleve().getId()) == Situation.PRESENT)
                .map(t -> List.of(t.eleve().getMatricule(), t.eleve().getNom(), t.eleve().getPrenom(), formations.get(t.inscription().getFormationId()), "Année " + t.inscription().getNiveau())).toList();
        return new Document("inscrits-" + annee.getLibelle() + ".xlsx", ClasseurSimple.generer("Inscrits " + annee.getLibelle(),
                List.of("Matricule", "Nom", "Prénom", "Formation", "Niveau"), lignes));
    }

    private Etablissement etablissement() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow();
    }

    // --- Aides ---

    InscriptionUniversitaire inscription(UUID id) {
        InscriptionUniversitaire inscription = inscriptionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inscription", id));
        securityService.verifierMemeEtablissement(inscription.getEtablissementId());
        return inscription;
    }

    /** Verrouillée jusqu'à la fin de l'opération. Une dette se règle même après la clôture de l'année. */
    InscriptionUniversitaire verrouillee(UUID id) {
        inscription(id);
        return inscriptionRepository.verrouiller(id).orElseThrow();
    }

    /** Inscription modifiable, verrouillée jusqu'à la fin de l'opération. */
    private InscriptionUniversitaire active(UUID id) {
        InscriptionUniversitaire inscription = verrouillee(id);
        anneeService.nonCloturee(inscription.getAnneeId());
        if (inscription.getStatut() == StatutInscription.ANNULEE) {
            throw new RegleGestionException("Cette inscription est annulée.");
        }
        return inscription;
    }

    private static boolean derogationValable(InscriptionUniversitaire i) {
        return i.getDerogationEcheance() != null && !i.getDerogationEcheance().isBefore(LocalDate.now());
    }

    /** Une bourse peut faire descendre les frais sous le minimum fixé par la grille. */
    static long minimum(InscriptionUniversitaire i, CompteDto compte) {
        return Math.min(i.getMinimum(), compte.du());
    }

    static boolean sousLeMinimum(InscriptionUniversitaire i, CompteDto compte, long verse) {
        return i.getStatut() == StatutInscription.VALIDEE && !derogationValable(i) && verse < minimum(i, compte);
    }

    /** Trop-perçu sur les autres inscriptions du même étudiant. */
    private long avanceAilleurs(InscriptionUniversitaire i) {
        List<InscriptionUniversitaire> autres = inscriptionRepository.findByEleveId(i.getEleveId()).stream().filter(a -> !a.getId().equals(i.getId())).toList();
        return compteEtudiant.etats(autres).values().stream().mapToLong(e -> e.compte().avance()).sum();
    }

    private InscriptionDto toDto(InscriptionUniversitaire i) {
        Eleve e = eleveService.findById(i.getEleveId());
        Formation formation = structureService.formation(i.getFormationId());
        Maquette maquette = maquetteRepository.findById(i.getMaquetteId()).orElseThrow();
        Candidature candidature = i.getCandidatureId() == null ? null : admissionService.candidature(i.getCandidatureId());
        AnneeScolaire annee = anneeService.annee(i.getAnneeId());
        Optional<Coordonnees> coordonnees = coordonneesRepository.findById(e.getId());
        CompteEtudiant.Etat etat = compteEtudiant.etat(i);
        return new InscriptionDto(i.getId(), annee.getLibelle(), annee.getDateFin(), i.getAnneeId(), i.getFormationId(),
                formation.getIntitule(), i.getNiveau(), maquette.getPromotion(), e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(),
                e.getDateNaissance(), coordonnees.map(Coordonnees::getTelephone).orElse(candidature == null ? null : candidature.getTelephone()),
                coordonnees.isPresent() ? coordonnees.get().getEmail() : candidature == null ? null : candidature.getEmail(), i.getCandidatureId(), i.getType(), i.getStatut(),
                i.getDateInscription(), i.getJustification(), i.getStatutTarif(), i.getMontant(), minimum(i, etat.compte()), etat.compte().verse(), etat.compte(),
                i.getDerogationMotif(), i.getDerogationEcheance(), contexte.nomComplet(i.getDerogationParId()),
                contexte.nomComplet(i.getValideeParId()), i.getValideeLe(), i.getMotifAnnulation(),
                avanceAilleurs(i), echeanceRepository.existsByInscriptionId(i.getId()), etat.echeances(), vueFinance.operations(i.getId()), vueFinance.remises(i),
                semestres(i, maquette), groupeService.groupesDe(i.getId()), situationService.situation(e), nationalites.de(List.of(e.getId())).get(e.getId()),
                maquette.getRegles().isPrerequisBloquants(), i.getPrerequisMotif(), i.getPrerequisLe(), contexte.nomComplet(i.getPrerequisParId()));
    }
}
