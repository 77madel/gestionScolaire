package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.AffectationCours;
import com.gestionscolaire.universite.model.AvisDemande;
import com.gestionscolaire.universite.model.DemandeEtudiant;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.GroupeMembre;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.LigneProcesVerbal;
import com.gestionscolaire.universite.model.NatureDemande;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.model.ReglageDemande;
import com.gestionscolaire.universite.model.ServiceDemande;
import com.gestionscolaire.universite.model.StatutDemande;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeDemande;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.AvisDemandeRepository;
import com.gestionscolaire.universite.repository.DemandeEtudiantRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.GroupeMembreRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.LigneProcesVerbalRepository;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import com.gestionscolaire.universite.web.DemandeDtos.AvisSaisieDto;
import com.gestionscolaire.universite.web.DemandeDtos.DemandeDto;
import com.gestionscolaire.universite.web.DemandeDtos.DemandeSaisieDto;
import com.gestionscolaire.universite.web.DemandeDtos.EtapeDto;
import com.gestionscolaire.universite.web.DemandeDtos.FormationCibleDto;
import com.gestionscolaire.universite.web.DemandeDtos.MesDemandesDto;
import com.gestionscolaire.universite.web.DemandeDtos.NoteContestableDto;
import com.gestionscolaire.universite.web.DemandeDtos.ResultatContestableDto;
import com.gestionscolaire.universite.web.JuryDtos.EntetePvDto;
import com.gestionscolaire.universite.web.JuryDtos.LignePvDto;
import com.gestionscolaire.universite.web.UniversiteDto.FormationDto;
import java.util.HashSet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Demandes et réclamations des étudiants, du dépôt à la décision (EF-REC-01 à 06, PR-21). */
@Service
@RequiredArgsConstructor
@Transactional
public class DemandeService {

    private static final String DOSSIER = "universite-demandes";
    private static final String LIEN = "/universite/demandes";
    private static final Set<StatutDemande> OUVERTES = Set.of(StatutDemande.RECUE, StatutDemande.EN_COURS);

    private final DemandeEtudiantRepository demandeRepository;
    private final AvisDemandeRepository avisRepository;
    private final ProcesVerbalRepository pvRepository;
    private final LigneProcesVerbalRepository ligneRepository;
    private final EcRepository ecRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final GroupeMembreRepository membreRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final ReglageDemandeService reglageService;
    private final JustificatifService justificatifService;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final JuryService juryService;
    private final ReferentielNotes referentielNotes;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    // --- Étudiant ---

    /** Écrit les types de départ si besoin : pas en lecture seule. */
    public MesDemandesDto miennes() {
        Eleve eleve = justificatifService.etudiantConnecte();
        List<DemandeEtudiant> demandes = demandeRepository.findByEleveIdOrderByDeposeeLeDesc(eleve.getId());
        return new MesDemandesDto(reglageService.types().stream().filter(TypeDemande::isActif).map(reglageService::toDto).toList(), resultats(eleve, demandes),
                formations(eleve).stream().map(f -> new FormationCibleDto(f.id(), f.intitule())).toList(), presenter(demandes, false));
    }

    public DemandeDto deposer(DemandeSaisieDto dto, MultipartFile fichier) {
        Eleve eleve = justificatifService.etudiantConnecte();
        contexte.verrouiller("demandes" + eleve.getId());
        TypeDemande type = reglageService.types().stream().filter(t -> t.getId().equals(dto.typeId()) && t.isActif()).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Type de demande", dto.typeId()));
        List<DemandeEtudiant> miennes = demandeRepository.findByEleveIdOrderByDeposeeLeDesc(eleve.getId());
        if (type.getNature() != NatureDemande.CONTESTATION) {
            miennes.stream().filter(d -> d.getTypeId().equals(type.getId()) && d.getStatut().estOuverte()).findFirst().ifPresent(d -> {
                throw new RegleGestionException("Votre demande " + d.getNumero() + " du même type est encore en cours. Retirez-la ou attendez la réponse.");
            });
        }
        boolean joint = fichier != null && !fichier.isEmpty();
        if (type.getPiece() != null && !joint) {
            throw new RegleGestionException("Joignez ce document : " + type.getPiece() + ".");
        }
        LocalDateTime maintenant = LocalDateTime.now();
        DemandeEtudiant.DemandeEtudiantBuilder d = DemandeEtudiant.builder().typeId(type.getId()).eleveId(eleve.getId()).message(dto.message().trim())
                .statut(StatutDemande.RECUE).deposeeLe(maintenant).echeance(maintenant.toLocalDate().plusDays(type.getDelaiJours())).circuit(type.getCircuit()).etapeDepuis(maintenant);
        switch (type.getNature()) {
            case CONTESTATION -> viserNote(d, eleve, miennes, dto, type);
            case CHANGEMENT_FILIERE -> {
                FormationDto formation = formations(eleve).stream().filter(f -> f.id().equals(dto.formationId())).findFirst()
                        .orElseThrow(() -> new RegleGestionException("Choisissez la formation que vous voulez suivre."));
                d.formationId(formation.id()).cible(formation.intitule());
            }
            case TRANSFERT -> {
                String accueil = AdmissionService.vide(dto.etablissementAccueil());
                if (accueil == null) {
                    throw new RegleGestionException("Indiquez l'établissement où vous voulez aller.");
                }
                d.cible(accueil);
            }
            case SIMPLE -> {
                // Le message suffit.
            }
        }
        if (joint) {
            d.fichier(pieceDeposee.ranger(DOSSIER, fichier)).nomFichier(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "document"));
        }
        DemandeEtudiant demande = demandeRepository.saveAndFlush(d.numero(contexte.numeroSuivant("DEM", demandeRepository::dernierNumero)).build());
        contexte.tracer("DEPOT_DEMANDE", "DemandeEtudiant", demande.getId(), null, demande.getNumero() + ", " + type.getIntitule() + ", " + eleve.getMatricule());
        informer(demande, type, "Demande reçue", "Votre demande porte le numéro " + demande.getNumero() + ". Réponse prévue au plus tard le "
                + demande.getEcheance().format(ControlePlanning.DATE) + ".");
        transmettre(demande, type);
        return presenter(List.of(demande), false).get(0);
    }

    /** Possible tant que personne n'a décidé, même si un avis est donné (EF-REC-06, PR-21). */
    public DemandeDto retirer(UUID id) {
        DemandeEtudiant d = mienne(demande(id, true));
        exigerOuverte(d);
        String avant = d.getStatut().name();
        clore(d, StatutDemande.RETIREE, null);
        contexte.tracer("RETRAIT_DEMANDE", "DemandeEtudiant", id, avant, d.getNumero() + " retirée par l'étudiant");
        TypeDemande type = type(d);
        informer(d, type, "Demande retirée", "Votre demande " + d.getNumero() + " est retirée.");
        prevenirService(d, "Demande retirée", type.getIntitule() + ", " + d.getNumero() + " : l'étudiant l'a retirée.");
        return presenter(List.of(d), false).get(0);
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier monFichier(UUID id, boolean reponse) {
        return lire(mienne(demande(id, false)), reponse);
    }

    private void viserNote(DemandeEtudiant.DemandeEtudiantBuilder d, Eleve eleve, List<DemandeEtudiant> miennes, DemandeSaisieDto dto, TypeDemande type) {
        ResultatContestableDto resultat = resultats(eleve, miennes).stream().filter(r -> r.pvId().equals(dto.pvId())).findFirst()
                .orElseThrow(() -> new RegleGestionException("Choisissez la note que vous contestez."));
        NoteContestableDto note = resultat.notes().stream().filter(n -> n.ecId().equals(dto.ecId())).findFirst()
                .orElseThrow(() -> new RegleGestionException("Choisissez la note que vous contestez."));
        if (!resultat.ouverte()) {
            throw new RegleGestionException("Le délai pour contester cette note est passé depuis le " + resultat.limite().format(ControlePlanning.DATE) + ".");
        }
        if (note.contestee()) {
            throw new RegleGestionException("Vous avez déjà contesté cette note.");
        }
        d.pvId(resultat.pvId()).ecId(note.ecId()).cible(note.intitule() + " : " + (note.moyenne() == null ? "sans note" : note.moyenne().toPlainString().replace('.', ','))
                + ", semestre " + resultat.semestre() + ", " + (resultat.session() == 1 ? "première session" : "rattrapage") + ", " + resultat.annee());
        // Sans enseignant qui puisse répondre dans l'application, le service suivant commence.
        if (type.services().contains(ServiceDemande.ENSEIGNANT) && comptes(enseignants(resultat.pvId(), note.ecId(), eleve.getId(), new HashMap<>())).isEmpty()) {
            d.circuit(ServiceDemande.ecrire(type.services().stream().filter(s -> s != ServiceDemande.ENSEIGNANT).toList()));
        }
    }

    /** Notes des résultats publiés, avec le dernier jour pour les contester (EF-REC-02). */
    private List<ResultatContestableDto> resultats(Eleve eleve, List<DemandeEtudiant> miennes) {
        int jours = reglageService.reglage().getContestationJours();
        Set<String> contestees = miennes.stream().filter(d -> d.getPvId() != null && d.getStatut() != StatutDemande.RETIREE).map(d -> d.getPvId() + "/" + d.getEcId())
                .collect(Collectors.toSet());
        List<ResultatContestableDto> resultats = new ArrayList<>();
        for (LigneProcesVerbal l : ligneRepository.enVigueur(List.of(eleve.getId()))) {
            ProcesVerbal pv = pvRepository.findById(l.getPvId()).orElseThrow();
            if (pv.estPublie()) {
                EntetePvDto entete = juryService.lire(pv.getEntete(), EntetePvDto.class);
                LocalDate limite = pv.getPublicationLe().toLocalDate().plusDays(jours);
                resultats.add(new ResultatContestableDto(pv.getId(), entete.annee(), entete.semestre(), entete.session(), limite, !LocalDate.now().isAfter(limite),
                        juryService.lire(l.getDetail(), LignePvDto.class).resultat().ues().stream().flatMap(ue -> ue.ecs().stream())
                                .map(ec -> new NoteContestableDto(ec.ecId(), ec.intitule(), ec.moyenne(), contestees.contains(pv.getId() + "/" + ec.ecId()))).toList()));
            }
        }
        return resultats.stream().sorted(Comparator.comparing(ResultatContestableDto::limite).reversed()).toList();
    }

    /** Formations où l'étudiant n'est pas déjà inscrit. */
    private List<FormationDto> formations(Eleve eleve) {
        InscriptionUniversitaire actuelle = derniereInscription(inscriptionRepository.findByEleveId(eleve.getId()));
        return structureService.formations().stream().filter(f -> !f.archivee() && (actuelle == null || !f.id().equals(actuelle.getFormationId()))).toList();
    }

    // --- Services ---

    /** Ce que la personne connectée peut traiter d'abord. Un enseignant ne voit que les contestations de ses étudiants. */
    @Transactional(readOnly = true)
    public List<DemandeDto> lister() {
        List<DemandeEtudiant> toutes = visibles(demandeRepository.findByEtablissementIdOrderByDeposeeLeDesc(TenantContext.get()));
        if (referentielNotes.estEnseignant()) {
            UUID utilisateurId = contexte.utilisateurId();
            Map<String, ReferentielNotes.Cours> cours = new HashMap<>();
            toutes = toutes.stream().filter(d -> d.getEcId() != null && d.services().contains(ServiceDemande.ENSEIGNANT) && estCharge(utilisateurId, d, cours)).toList();
        }
        return presenter(toutes, true).stream().sorted(Comparator.comparing((DemandeDto d) -> !d.aTraiter()).thenComparing(d -> !d.statut().estOuverte())
                .thenComparing(d -> d.statut().estOuverte() ? d.echeance() : LocalDate.MIN)).toList();
    }

    /** Une demande sur une formation va à cette formation, les autres à celles de l'étudiant. */
    private List<DemandeEtudiant> visibles(List<DemandeEtudiant> demandes) {
        Perimetre perimetre = contexte.perimetre();
        Set<DemandeEtudiant> siennes = new HashSet<>(perimetre.parEtudiant(demandes.stream().filter(d -> d.getFormationId() == null).toList(), DemandeEtudiant::getEleveId));
        return demandes.stream().filter(d -> d.getFormationId() == null ? siennes.contains(d) : perimetre.contient(d.getFormationId())).toList();
    }

    public DemandeDto prendreEnCharge(UUID id) {
        DemandeEtudiant d = aTraiter(id);
        if (d.getStatut() == StatutDemande.EN_COURS) {
            throw new RegleGestionException("Cette demande est déjà en cours.");
        }
        commencer(d);
        demandeRepository.saveAndFlush(d);
        return presenter(List.of(d), true).get(0);
    }

    /** Avis d'un service qui n'est pas le dernier ; la demande passe au suivant, quel que soit l'avis (EF-REC-05). */
    public DemandeDto donnerAvis(UUID id, AvisSaisieDto dto) {
        DemandeEtudiant d = aTraiter(id);
        if (d.estADecider()) {
            throw new RegleGestionException("Votre service est le dernier : il décide.");
        }
        String commentaire = AdmissionService.vide(dto.commentaire());
        if (!dto.favorable() && commentaire == null) {
            throw new RegleGestionException("Expliquez votre avis défavorable au service suivant.");
        }
        avisRepository.saveAndFlush(AvisDemande.builder().demandeId(id).etape(d.getEtape()).favorable(dto.favorable()).commentaire(commentaire).donneLe(LocalDateTime.now())
                .donneParId(contexte.utilisateurId()).build());
        contexte.tracer("AVIS_DEMANDE", "DemandeEtudiant", id, null, d.getNumero() + ", " + d.service() + " : " + (dto.favorable() ? "favorable" : "défavorable")
                + (commentaire == null ? "" : " ; " + commentaire));
        if (d.getStatut() == StatutDemande.RECUE) {
            commencer(d);
        }
        d.setEtape(d.getEtape() + 1);
        d.setEtapeDepuis(LocalDateTime.now());
        d.setRemonteeLe(null);
        demandeRepository.saveAndFlush(d);
        transmettre(d, type(d));
        return presenter(List.of(d), true).get(0);
    }

    /** Décision du dernier service, avec le document demandé s'il est prêt. */
    public DemandeDto decider(UUID id, boolean acceptee, String texte, MultipartFile fichier) {
        DemandeEtudiant d = aTraiter(id);
        if (!d.estADecider()) {
            throw new RegleGestionException("D'autres services répondent après le vôtre : donnez votre avis.");
        }
        String reponse = AdmissionService.vide(texte);
        if (reponse != null && reponse.length() > 1000) {
            throw new RegleGestionException("La réponse compte 1000 caractères au plus.");
        }
        if (!acceptee && reponse == null) {
            throw new RegleGestionException("Expliquez le refus : l'étudiant lira ce motif.");
        }
        if (fichier != null && !fichier.isEmpty()) {
            d.setReponseFichier(pieceDeposee.ranger(DOSSIER, fichier));
            d.setReponseNom(PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "document"));
        }
        String avant = d.getStatut().name();
        clore(d, acceptee ? StatutDemande.ACCEPTEE : StatutDemande.REFUSEE, reponse);
        contexte.tracer(acceptee ? "DEMANDE_ACCEPTEE" : "DEMANDE_REFUSEE", "DemandeEtudiant", id, avant, d.getNumero() + (reponse == null ? "" : " ; " + reponse));
        TypeDemande type = type(d);
        informer(d, type, acceptee ? "Demande acceptée" : "Demande refusée", "Votre demande " + d.getNumero() + (acceptee ? " est acceptée." : " est refusée.")
                + (reponse == null ? "" : " " + reponse) + (d.getReponseFichier() == null ? "" : " Un document vous attend dans vos demandes."));
        if (acceptee) {
            faireSuivre(d, type);
        }
        return presenter(List.of(d), true).get(0);
    }

    @Transactional(readOnly = true)
    public AdmissionService.Fichier fichier(UUID id, boolean reponse) {
        DemandeEtudiant d = demande(id, false);
        if (referentielNotes.estEnseignant() && !(d.services().contains(ServiceDemande.ENSEIGNANT) && estCharge(contexte.utilisateurId(), d, new HashMap<>()))) {
            throw new ResourceNotFoundException("Demande", id);
        }
        return lire(d, reponse);
    }

    /** Accepter une demande ne modifie ni une note ni une inscription : les personnes concernées sont prévenues de ce qu'il reste à faire. */
    private void faireSuivre(DemandeEtudiant d, TypeDemande type) {
        Eleve e = eleveRepository.findById(d.getEleveId()).orElseThrow();
        String etudiant = e.getPrenom() + " " + e.getNom() + " (" + e.getMatricule() + ")";
        switch (type.getNature()) {
            case CONTESTATION -> {
                UUID anneeId = anneeId(d.getPvId());
                String texte = etudiant + ", " + d.getCible() + ". ";
                comptes(enseignants(d.getPvId(), d.getEcId(), d.getEleveId(), new HashMap<>())).forEach(u -> alerte.creer(u, TypeNotificationInterne.NOTE, "Contestation acceptée",
                        texte + "Demandez la correction de la note dans votre cours.", "/ecole/evaluations/" + anneeId + "/" + d.getEcId()));
                alerte.prevenir(Role.ADMINISTRATEUR, "Contestation acceptée", texte + "Le jury doit être rouvert pour que la note puisse être corrigée.", "/universite/jurys");
            }
            case CHANGEMENT_FILIERE -> alerte.prevenir(Role.SECRETARIAT, "Changement de filière accepté", etudiant + " passe en " + d.getCible() + " : modifiez son inscription.",
                    "/universite/inscriptions");
            case TRANSFERT -> alerte.prevenir(Role.SECRETARIAT, "Transfert accepté", etudiant + " part vers " + d.getCible() + " : enregistrez sa sortie.", "/universite/departs");
            case SIMPLE -> {
                // La réponse suffit.
            }
        }
    }

    // --- Circuit (EF-REC-03) ---

    /** Une demande sans réponse remonte au responsable du service, qui peut alors répondre aussi. */
    public void remonterSansReponse() {
        ReglageDemande reglage = reglageService.reglage();
        LocalDateTime maintenant = LocalDateTime.now();
        Map<UUID, TypeDemande> types = null;
        for (DemandeEtudiant d : demandeRepository.findByEtablissementIdAndStatutInAndRemonteeLeIsNull(TenantContext.get(), OUVERTES)) {
            if (d.getEtapeDepuis().plusDays(reglage.getRemonteeJours()).isAfter(maintenant) && !d.getEcheance().isBefore(maintenant.toLocalDate())) {
                continue;
            }
            types = types == null ? parId() : types;
            d.setRemonteeLe(maintenant);
            demandeRepository.save(d);
            contexte.tracer("REMONTEE_DEMANDE", "DemandeEtudiant", d.getId(), null, d.getNumero() + " sans réponse : " + d.service());
            alerte.prevenir(d.service().getSuperieur(), "Demande sans réponse", types.get(d.getTypeId()).getIntitule() + ", " + d.getNumero() + " : " + d.service().getLibelle()
                    + " n'a pas répondu depuis le " + d.getEtapeDepuis().format(ControlePlanning.DATE) + ". Réponse promise pour le " + d.getEcheance().format(ControlePlanning.DATE) + ".", LIEN);
        }
    }

    private void commencer(DemandeEtudiant d) {
        d.setStatut(StatutDemande.EN_COURS);
        contexte.tracer("PRISE_EN_CHARGE_DEMANDE", "DemandeEtudiant", d.getId(), StatutDemande.RECUE.name(), d.getNumero() + " en cours");
        informer(d, type(d), "Demande en cours", "Votre demande " + d.getNumero() + " est en cours de traitement.");
    }

    private void clore(DemandeEtudiant d, StatutDemande statut, String reponse) {
        d.setStatut(statut);
        d.setReponse(reponse);
        d.setCloseLe(LocalDateTime.now());
        d.setCloseParId(contexte.utilisateurId());
        demandeRepository.saveAndFlush(d);
    }

    private void transmettre(DemandeEtudiant d, TypeDemande type) {
        Eleve e = eleveRepository.findById(d.getEleveId()).orElseThrow();
        prevenirService(d, d.estADecider() ? "Demande d'étudiant à décider" : "Avis attendu sur une demande", type.getIntitule() + ", " + d.getNumero() + ", de "
                + e.getPrenom() + " " + e.getNom() + " (" + e.getMatricule() + "). Réponse promise pour le " + d.getEcheance().format(ControlePlanning.DATE) + ".");
    }

    private void prevenirService(DemandeEtudiant d, String titre, String message) {
        if (d.service() == ServiceDemande.ENSEIGNANT) {
            comptes(enseignants(d.getPvId(), d.getEcId(), d.getEleveId(), new HashMap<>())).forEach(u -> alerte.creer(u, TypeNotificationInterne.INFO, titre, message, LIEN));
        } else {
            alerte.prevenir(d.service().getRole(), titre, message, LIEN);
        }
    }

    /** L'étudiant est prévenu à chaque changement d'état (EF-REC-04). */
    private void informer(DemandeEtudiant d, TypeDemande type, String titre, String message) {
        messagerie.etudiant(eleveRepository.findById(d.getEleveId()).orElseThrow(),
                new Messagerie.Avis(TypeMessage.DEMANDE, TypeNotificationInterne.INFO, titre, type.getIntitule() + ". " + message, "/espace-eleve/demandes"));
    }

    private DemandeEtudiant aTraiter(UUID id) {
        DemandeEtudiant d = demande(id, true);
        exigerOuverte(d);
        if (!peutRepondre(d, contexte.utilisateur(), new HashMap<>())) {
            throw new RegleGestionException("Cette demande attend la réponse d'un autre service : " + d.service().getLibelle() + ".");
        }
        return d;
    }

    private boolean peutRepondre(DemandeEtudiant d, Utilisateur utilisateur, Map<String, ReferentielNotes.Cours> cours) {
        if (utilisateur == null || !d.getStatut().estOuverte()) {
            return false;
        }
        if (d.getRemonteeLe() != null && utilisateur.getRole() == d.service().getSuperieur()) {
            return true;
        }
        return utilisateur.getRole() == d.service().getRole() && (d.service() != ServiceDemande.ENSEIGNANT || estCharge(utilisateur.getId(), d, cours));
    }

    // --- Enseignants du cours contesté ---

    private boolean estCharge(UUID utilisateurId, DemandeEtudiant d, Map<String, ReferentielNotes.Cours> cours) {
        return comptes(enseignants(d.getPvId(), d.getEcId(), d.getEleveId(), cours)).stream().anyMatch(u -> u.getId().equals(utilisateurId));
    }

    /** Ceux des groupes de l'étudiant ; tous ceux du cours s'il n'est dans aucun de ses groupes. */
    private List<Enseignant> enseignants(UUID pvId, UUID ecId, UUID eleveId, Map<String, ReferentielNotes.Cours> connus) {
        UUID anneeId = anneeId(pvId);
        List<AffectationCours> affectations = connus.computeIfAbsent(anneeId + "/" + ecId, cle -> {
            Ec ec = ecRepository.findById(ecId).orElseThrow();
            return referentielNotes.cours(anneeService.annee(anneeId), ec);
        }).affectations();
        Set<UUID> groupes = inscriptionRepository.findByEleveId(eleveId).stream().filter(i -> i.getAnneeId().equals(anneeId))
                .flatMap(i -> membreRepository.findByInscriptionId(i.getId()).stream()).map(GroupeMembre::getGroupeId).collect(Collectors.toSet());
        List<AffectationCours> siennes = affectations.stream().filter(a -> groupes.contains(a.getGroupeId())).toList();
        return enseignantRepository.findAllById((siennes.isEmpty() ? affectations : siennes).stream().map(AffectationCours::getEnseignantId).distinct().toList());
    }

    private static List<Utilisateur> comptes(List<Enseignant> enseignants) {
        return enseignants.stream().map(Enseignant::getUtilisateur).filter(u -> u != null && Boolean.TRUE.equals(u.getStatutActif())).toList();
    }

    private UUID anneeId(UUID pvId) {
        return juryService.jury(pvRepository.findById(pvId).orElseThrow().getJuryId()).getAnneeId();
    }

    // --- Outils ---

    private DemandeEtudiant demande(UUID id, boolean verrou) {
        DemandeEtudiant d = (verrou ? demandeRepository.verrouiller(id) : demandeRepository.findById(id)).orElseThrow(() -> new ResourceNotFoundException("Demande", id));
        securityService.verifierMemeEtablissement(d.getEtablissementId());
        return d;
    }

    private DemandeEtudiant mienne(DemandeEtudiant d) {
        if (!d.getEleveId().equals(justificatifService.etudiantConnecte().getId())) {
            throw new ResourceNotFoundException("Demande", d.getId());
        }
        return d;
    }

    private static void exigerOuverte(DemandeEtudiant d) {
        if (!d.getStatut().estOuverte()) {
            throw new RegleGestionException(d.getStatut() == StatutDemande.RETIREE ? "Cette demande est retirée." : "Cette demande est déjà traitée.");
        }
    }

    private AdmissionService.Fichier lire(DemandeEtudiant d, boolean reponse) {
        String chemin = reponse ? d.getReponseFichier() : d.getFichier();
        if (chemin == null) {
            throw new RegleGestionException("Aucun document n'est joint.");
        }
        return new AdmissionService.Fichier(reponse ? d.getReponseNom() : d.getNomFichier(), chemin, storageService.lire(chemin));
    }

    private Map<UUID, TypeDemande> parId() {
        return reglageService.types().stream().collect(Collectors.toMap(TypeDemande::getId, Function.identity()));
    }

    private TypeDemande type(DemandeEtudiant d) {
        return parId().get(d.getTypeId());
    }

    private static InscriptionUniversitaire derniereInscription(Collection<InscriptionUniversitaire> inscriptions) {
        return inscriptions.stream().filter(i -> i.getStatut() == StatutInscription.VALIDEE).max(Comparator.comparing(InscriptionUniversitaire::getDateInscription)).orElse(null);
    }

    /** interne : pour les services, avec le contenu des avis. */
    private List<DemandeDto> presenter(Collection<DemandeEtudiant> demandes, boolean interne) {
        if (demandes.isEmpty()) {
            return List.of();
        }
        List<UUID> eleveIds = demandes.stream().map(DemandeEtudiant::getEleveId).distinct().toList();
        Map<UUID, Eleve> eleves = eleveRepository.findAllById(eleveIds).stream().collect(Collectors.toMap(Eleve::getId, Function.identity()));
        Map<UUID, List<InscriptionUniversitaire>> inscriptions = inscriptionRepository.findByEleveIdIn(eleveIds).stream()
                .collect(Collectors.groupingBy(InscriptionUniversitaire::getEleveId));
        Map<UUID, String> formations = structureService.formations().stream().collect(Collectors.toMap(FormationDto::id, FormationDto::intitule));
        Map<UUID, List<AvisDemande>> avis = avisRepository.findByDemandeIdIn(demandes.stream().map(DemandeEtudiant::getId).toList()).stream()
                .collect(Collectors.groupingBy(AvisDemande::getDemandeId));
        Map<UUID, TypeDemande> types = parId();
        Map<String, ReferentielNotes.Cours> cours = new HashMap<>();
        Utilisateur utilisateur = contexte.utilisateur();
        return demandes.stream().map(d -> {
            Eleve e = eleves.get(d.getEleveId());
            TypeDemande type = types.get(d.getTypeId());
            InscriptionUniversitaire inscription = derniereInscription(inscriptions.getOrDefault(e.getId(), List.of()));
            boolean ouverte = d.getStatut().estOuverte();
            return new DemandeDto(d.getId(), d.getNumero(), type.getIntitule(), type.getNature(), e.getMatricule(), e.getNom() + " " + e.getPrenom(),
                    inscription == null ? null : formations.get(inscription.getFormationId()) + ", année " + inscription.getNiveau(), d.getStatut(), d.getMessage(), d.getCible(),
                    d.getNomFichier(), d.getDeposeeLe(), d.getEcheance(), ouverte && d.getEcheance().isBefore(LocalDate.now()), interne && ouverte && d.getRemonteeLe() != null,
                    etapes(d, avis.getOrDefault(d.getId(), List.of()), interne), d.getReponse(), d.getReponseNom(), interne ? contexte.nomComplet(d.getCloseParId()) : null, d.getCloseLe(),
                    interne && peutRepondre(d, utilisateur, cours), d.estADecider(), interne && d.getPvId() != null ? anneeId(d.getPvId()) : null, d.getEcId());
        }).toList();
    }

    private List<EtapeDto> etapes(DemandeEtudiant d, List<AvisDemande> avis, boolean interne) {
        List<ServiceDemande> services = d.services();
        boolean decidee = d.getStatut() == StatutDemande.ACCEPTEE || d.getStatut() == StatutDemande.REFUSEE;
        return IntStream.range(0, services.size()).mapToObj(i -> {
            AvisDemande a = avis.stream().filter(x -> x.getEtape() == i).findFirst().orElse(null);
            boolean faite = a != null || decidee;
            LocalDateTime le = a != null ? a.getDonneLe() : decidee ? d.getCloseLe() : null;
            boolean visible = interne && a != null;
            return new EtapeDto(services.get(i), faite, !faite && d.getStatut().estOuverte() && i == d.getEtape(), visible ? (Boolean) a.isFavorable() : null, visible ? a.getCommentaire() : null,
                    visible ? contexte.nomComplet(a.getDonneParId()) : null, le);
        }).toList();
    }
}
