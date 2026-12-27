package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.AffectationCours;
import com.gestionscolaire.universite.model.CommentaireEnquete;
import com.gestionscolaire.universite.model.CompteEnquete;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.Enquete;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.ParticipationEnquete;
import com.gestionscolaire.universite.model.ReglageEnquete;
import com.gestionscolaire.universite.repository.CommentaireEnqueteRepository;
import com.gestionscolaire.universite.repository.CompteEnqueteRepository;
import com.gestionscolaire.universite.repository.EcRepository;
import com.gestionscolaire.universite.repository.EnqueteRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.ParticipationEnqueteRepository;
import com.gestionscolaire.universite.repository.ReglageEnqueteRepository;
import com.gestionscolaire.universite.service.EspaceCours.Acces;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import com.gestionscolaire.universite.web.EnqueteDtos.AvisDto;
import com.gestionscolaire.universite.web.EnqueteDtos.CommentaireDto;
import com.gestionscolaire.universite.web.EnqueteDtos.CoursAEvaluerDto;
import com.gestionscolaire.universite.web.EnqueteDtos.EnqueteDto;
import com.gestionscolaire.universite.web.EnqueteDtos.EnqueteSaisieDto;
import com.gestionscolaire.universite.web.EnqueteDtos.EtatEnquete;
import com.gestionscolaire.universite.web.EnqueteDtos.MonEnqueteDto;
import com.gestionscolaire.universite.web.EnqueteDtos.ReglageEnqueteDto;
import com.gestionscolaire.universite.web.EnqueteDtos.ResultatCoursDto;
import com.gestionscolaire.universite.web.EnqueteDtos.ResultatQuestionDto;
import com.gestionscolaire.universite.web.EnqueteDtos.ResultatsDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Évaluation des enseignements par les étudiants (EF-ENS-09). Les réponses sont anonymes, et rien ne se lit avant la fin
 * ni sous le nombre minimal de réponses : on ne peut pas deviner un avis en comparant deux lectures.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class EnqueteService {

    private final EnqueteRepository enqueteRepository;
    private final ReglageEnqueteRepository reglageRepository;
    private final ParticipationEnqueteRepository participationRepository;
    private final CompteEnqueteRepository compteRepository;
    private final CommentaireEnqueteRepository commentaireRepository;
    private final GroupeRepository groupeRepository;
    private final EcRepository ecRepository;
    private final EnseignantRepository enseignantRepository;
    private final ReferentielNotes referentielNotes;
    private final ReferentielPlanning referentiel;
    private final EspaceCours espace;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    /** Un enseignant dans un cours : c'est lui que l'étudiant évalue. */
    private record Cle(String ecCode, UUID enseignantId) {
    }

    // --- Réglage ---

    @Transactional(readOnly = true)
    public ReglageEnqueteDto reglage() {
        ReglageEnquete r = lireReglage();
        return new ReglageEnqueteDto(List.of(r.getQuestions().split("\n")), r.getMinimum(), r.isCommentaires());
    }

    /** Les enquêtes déjà créées gardent leur questionnaire. */
    public ReglageEnqueteDto regler(ReglageEnqueteDto dto) {
        String avant = reglage().toString();
        ReglageEnquete r = lireReglage();
        r.setQuestions(dto.questions().stream().map(q -> q.trim().replaceAll("\\s+", " ")).collect(Collectors.joining("\n")));
        r.setMinimum(dto.minimum());
        r.setCommentaires(dto.commentaires());
        reglageRepository.saveAndFlush(r);
        ReglageEnqueteDto apres = reglage();
        contexte.tracer("REGLAGE_ENQUETE", "ReglageEnquete", r.getEtablissementId(), avant, apres.toString());
        return apres;
    }

    private ReglageEnquete lireReglage() {
        UUID id = TenantContext.get();
        return reglageRepository.findById(id).orElseGet(() -> ReglageEnquete.builder().etablissementId(id).build());
    }

    // --- Enquêtes ---

    @Transactional(readOnly = true)
    public List<EnqueteDto> lister(UUID anneeId) {
        anneeService.annee(anneeId);
        return contexte.perimetre().parFormation(enqueteRepository.findByAnneeIdOrderByDebutDesc(anneeId), Enquete::getFormationId).stream().map(this::toDto).toList();
    }

    public EnqueteDto creer(EnqueteSaisieDto dto) {
        anneeService.ouverte(dto.annee());
        if (dto.formation() != null) {
            structureService.formation(dto.formation());
        }
        if (dto.debut().isBefore(LocalDate.now())) {
            throw new RegleGestionException("L'enquête commence aujourd'hui au plus tôt.");
        }
        verifierFin(dto.debut(), dto.fin());
        contexte.verrouiller("ENQUETE");
        boolean chevauche = enqueteRepository.findByAnneeIdOrderByDebutDesc(dto.annee()).stream().anyMatch(e -> !e.terminee()
                && !e.getDebut().isAfter(dto.fin()) && !e.getFin().isBefore(dto.debut())
                && (e.getFormationId() == null || dto.formation() == null || e.getFormationId().equals(dto.formation()))
                && (e.getSemestre() == null || dto.semestre() == null || e.getSemestre().equals(dto.semestre())));
        if (chevauche) {
            throw new RegleGestionException("Une autre enquête porte déjà sur ces cours pendant cette période.");
        }
        ReglageEnquete r = lireReglage();
        Enquete e = enqueteRepository.saveAndFlush(Enquete.builder().anneeId(dto.annee()).titre(dto.titre().trim()).formationId(dto.formation()).semestre(dto.semestre())
                .debut(dto.debut()).fin(dto.fin()).questions(r.getQuestions()).minimum(r.getMinimum()).commentaires(r.isCommentaires()).creeLe(LocalDateTime.now()).build());
        contexte.tracer("CREATION_ENQUETE", "Enquete", e.getId(), null, e.getTitre() + " du " + e.getDebut() + " au " + e.getFin());
        annoncer(e);
        return toDto(e);
    }

    /** Une enquête terminée ne se rouvre pas : ses résultats ont pu être lus. */
    public EnqueteDto changerFin(UUID id, LocalDate fin) {
        Enquete e = enCours(id);
        if (fin.isBefore(LocalDate.now())) {
            throw new RegleGestionException("La nouvelle fin ne peut pas être déjà passée.");
        }
        verifierFin(e.getDebut(), fin);
        contexte.tracer("FIN_ENQUETE", "Enquete", id, e.getFin().toString(), fin.toString());
        e.setFin(fin);
        return toDto(e);
    }

    public EnqueteDto arreter(UUID id) {
        Enquete e = enCours(id);
        if (!e.commencee()) {
            throw new RegleGestionException("Cette enquête n'a pas encore commencé : supprimez-la.");
        }
        contexte.tracer("ARRET_ENQUETE", "Enquete", id, "fin " + e.getFin(), "arrêtée");
        e.setArreteeLe(LocalDateTime.now());
        e.setFin(LocalDate.now());
        conclure(e);
        return toDto(e);
    }

    public void supprimer(UUID id) {
        Enquete e = verrouillee(id);
        if (compteRepository.existsByEnqueteId(id)) {
            throw new RegleGestionException("Des étudiants ont déjà répondu : cette enquête ne se supprime plus.");
        }
        enqueteRepository.delete(e);
        enqueteRepository.flush();
        contexte.tracer("SUPPRESSION_ENQUETE", "Enquete", id, e.getTitre(), null);
    }

    private static void verifierFin(LocalDate debut, LocalDate fin) {
        if (fin.isBefore(debut) || fin.isAfter(debut.plusMonths(3))) {
            throw new RegleGestionException("La fin doit suivre le début, et l'enquête dure trois mois au plus.");
        }
    }

    private Enquete enCours(UUID id) {
        Enquete e = verrouillee(id);
        if (e.terminee()) {
            throw new RegleGestionException("Cette enquête est terminée.");
        }
        return e;
    }

    /** Une réponse et la fin de l'enquête ne se croisent pas. */
    private Enquete verrouillee(UUID id) {
        contexte.verrouiller("ENQUETE");
        return enquete(id);
    }

    private Enquete enquete(UUID id) {
        Enquete e = enqueteRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enquête", id));
        securityService.verifierMemeEtablissement(e.getEtablissementId());
        return e;
    }

    private EnqueteDto toDto(Enquete e) {
        return new EnqueteDto(e.getId(), e.getAnneeId(), e.getTitre(), e.getFormationId(), e.getFormationId() == null ? null : structureService.formation(e.getFormationId()).getIntitule(),
                e.getSemestre(), e.getDebut(), e.getFin(), e.terminee() ? EtatEnquete.TERMINEE : e.commencee() ? EtatEnquete.OUVERTE : EtatEnquete.A_VENIR, e.getMinimum(),
                e.isCommentaires(), !compteRepository.existsByEnqueteId(e.getId()));
    }

    // --- Résultats ---

    @Transactional(readOnly = true)
    public ResultatsDto resultats(UUID id) {
        Enquete e = enquete(id);
        return new ResultatsDto(toDto(e), resultats(e, null));
    }

    /** L'enseignant connecté ne lit que ses propres résultats, une fois l'enquête terminée. */
    @Transactional(readOnly = true)
    public List<ResultatsDto> lesMiens() {
        UUID moi = referentiel.moi().getId();
        return enqueteRepository.findByEtablissementIdAndConclueLeIsNotNullOrderByDebutDesc(TenantContext.get()).stream()
                .map(e -> new ResultatsDto(toDto(e), resultats(e, moi))).filter(r -> !r.cours().isEmpty()).toList();
    }

    /** Une insulte se retire ; le journal ne garde pas son texte. */
    public void retirerCommentaire(UUID id) {
        CommentaireEnquete c = commentaireRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Commentaire", id));
        securityService.verifierMemeEtablissement(c.getEtablissementId());
        if (!enquete(c.getEnqueteId()).terminee()) {
            throw new ResourceNotFoundException("Commentaire", id);
        }
        commentaireRepository.delete(c);
        contexte.tracer("RETRAIT_COMMENTAIRE_ENQUETE", "Enquete", c.getEnqueteId(), c.getEcCode(), null);
    }

    private List<ResultatCoursDto> resultats(Enquete e, UUID enseignantId) {
        Map<Cle, List<CompteEnquete>> comptes = compteRepository.findByEnqueteId(e.getId()).stream().collect(Collectors.groupingBy(c -> new Cle(c.getEcCode(), c.getEnseignantId())));
        Map<Cle, List<CommentaireEnquete>> commentaires = commentaireRepository.findByEnqueteIdOrderByTexteAsc(e.getId()).stream()
                .collect(Collectors.groupingBy(c -> new Cle(c.getEcCode(), c.getEnseignantId())));
        Map<Cle, Set<UUID>> attendus = e.commencee() ? attendus(e).entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                x -> x.getValue().stream().map(Etudiant::id).collect(Collectors.toSet()))) : Map.of();
        Set<Cle> cles = new HashSet<>(attendus.keySet());
        cles.addAll(comptes.keySet());
        cles.removeIf(c -> enseignantId != null && !c.enseignantId().equals(enseignantId));
        Map<UUID, String> noms = noms(cles);
        Map<String, String> intitules = new HashMap<>();
        List<String> questions = e.listeQuestions();
        return cles.stream().map(cle -> {
            List<CompteEnquete> siens = comptes.getOrDefault(cle, List.of());
            int reponses = siens.stream().filter(c -> c.getQuestion() == 0).mapToInt(CompteEnquete::getNombre).sum();
            boolean lisible = e.terminee() && reponses >= e.getMinimum();
            List<ResultatQuestionDto> notes = !lisible ? null : IntStream.range(0, questions.size()).mapToObj(q -> question(questions.get(q), siens.stream()
                    .filter(c -> c.getQuestion() == q).toList())).toList();
            return new ResultatCoursDto(cle.ecCode(), intitules.computeIfAbsent(cle.ecCode(), this::intitule), cle.enseignantId(), noms.get(cle.enseignantId()), reponses,
                    Math.max(reponses, attendus.getOrDefault(cle, Set.of()).size()),
                    notes == null ? null : arrondi(notes.stream().mapToDouble(ResultatQuestionDto::moyenne).average().orElseThrow()), notes,
                    !lisible || !e.isCommentaires() ? null : commentaires.getOrDefault(cle, List.of()).stream().map(c -> new CommentaireDto(c.getId(), c.getTexte())).toList());
        }).sorted(Comparator.comparing(ResultatCoursDto::ecCode).thenComparing(ResultatCoursDto::enseignant)).toList();
    }

    private static ResultatQuestionDto question(String question, List<CompteEnquete> comptes) {
        List<Integer> notes = IntStream.rangeClosed(1, 5).mapToObj(n -> comptes.stream().filter(c -> c.getNote() == n).mapToInt(CompteEnquete::getNombre).sum()).toList();
        int total = notes.stream().mapToInt(Integer::intValue).sum();
        return new ResultatQuestionDto(question, notes, arrondi(IntStream.range(0, 5).mapToDouble(i -> (i + 1) * notes.get(i)).sum() / total));
    }

    private static double arrondi(double valeur) {
        return Math.round(valeur * 100) / 100d;
    }

    private String intitule(String ecCode) {
        return ecRepository.findByEtablissementIdAndCodeIgnoreCase(TenantContext.get(), ecCode).stream().max(Comparator.comparing(referentielNotes::valide))
                .map(Ec::getIntitule).orElse(ecCode);
    }

    private Map<UUID, String> noms(Collection<Cle> cles) {
        return enseignantRepository.findAllById(cles.stream().map(Cle::enseignantId).distinct().toList()).stream().collect(Collectors.toMap(Enseignant::getId, ReferentielPlanning::nom));
    }

    /** Étudiants appelés à donner leur avis, par cours et par enseignant de leurs groupes. */
    private Map<Cle, List<Etudiant>> attendus(Enquete e) {
        Map<String, Cours> cours = new LinkedHashMap<>();
        groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(e.getAnneeId()).stream().filter(g -> e.concerne(g.getFormationId(), g.getSemestre()))
                .map(g -> List.of(g.getFormationId(), g.getSemestre())).distinct()
                .forEach(s -> referentielNotes.semestre(e.getAnneeId(), (UUID) s.get(0), (Integer) s.get(1)).forEach(c -> cours.putIfAbsent(c.code(), c)));
        Map<Cle, List<Etudiant>> attendus = new HashMap<>();
        for (Cours c : cours.values()) {
            for (Etudiant etudiant : referentielNotes.etudiants(c)) {
                if (e.concerne(etudiant.inscription().getFormationId(), c.ue().getSemestre())) {
                    enseignants(c, etudiant.groupes().stream().map(Groupe::getId).collect(Collectors.toSet()))
                            .forEach(id -> attendus.computeIfAbsent(new Cle(c.code(), id), cle -> new ArrayList<>()).add(etudiant));
                }
            }
        }
        return attendus;
    }

    private static Set<UUID> enseignants(Cours cours, Set<UUID> groupes) {
        return cours.affectations().stream().filter(a -> groupes.contains(a.getGroupeId())).map(AffectationCours::getEnseignantId).collect(Collectors.toSet());
    }

    // --- Étudiant ---

    @Transactional(readOnly = true)
    public List<MonEnqueteDto> aRemplir() {
        List<Acces> suivis = espace.suivis();
        return enqueteRepository.findByEtablissementIdAndConclueLeIsNull(TenantContext.get()).stream().filter(Enquete::ouverte).sorted(Comparator.comparing(Enquete::getFin))
                .map(e -> new MonEnqueteDto(e.getId(), e.getTitre(), e.getFin(), e.getMinimum(), e.isCommentaires(), e.listeQuestions(), aEvaluer(e, suivis)))
                .filter(e -> !e.cours().isEmpty()).toList();
    }

    /** La réponse et l'étudiant sont enregistrés chacun de leur côté ; une réponse envoyée ne se modifie plus. */
    public void repondre(UUID enqueteId, AvisDto dto) {
        Enquete e = verrouillee(enqueteId);
        if (!e.ouverte()) {
            throw new RegleGestionException("Cette enquête n'est pas ouverte.");
        }
        Cle cle = new Cle(dto.ecCode(), dto.enseignant());
        UUID inscription = miens(e, espace.suivis()).entrySet().stream().filter(x -> x.getKey().equals(cle)).map(x -> x.getValue().inscription().getId()).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Ce cours n'est pas à évaluer."));
        if (dejaFaits(e, Set.of(inscription)).contains(cle)) {
            throw new RegleGestionException("Vous avez déjà donné votre avis sur ce cours.");
        }
        if (dto.notes().size() != e.listeQuestions().size()) {
            throw new RegleGestionException("Répondez à toutes les questions.");
        }
        participationRepository.saveAndFlush(ParticipationEnquete.builder().enqueteId(enqueteId).ecCode(cle.ecCode()).enseignantId(cle.enseignantId()).inscriptionId(inscription).build());
        for (int q = 0; q < dto.notes().size(); q++) {
            compteRepository.compter(TenantContext.get(), enqueteId, cle.ecCode(), cle.enseignantId(), q, dto.notes().get(q));
        }
        String commentaire = AdmissionService.vide(dto.commentaire());
        if (commentaire != null && e.isCommentaires()) {
            commentaireRepository.saveAndFlush(CommentaireEnquete.builder().enqueteId(enqueteId).ecCode(cle.ecCode()).enseignantId(cle.enseignantId()).texte(commentaire).build());
        }
        compteRepository.brouiller(enqueteId, cle.ecCode(), cle.enseignantId());
        commentaireRepository.brouiller(enqueteId, cle.ecCode(), cle.enseignantId());
    }

    private Map<Cle, Acces> miens(Enquete e, List<Acces> suivis) {
        Map<Cle, Acces> miens = new LinkedHashMap<>();
        suivis.stream().filter(a -> a.cours().annee().getId().equals(e.getAnneeId()) && e.concerne(a.inscription().getFormationId(), a.cours().ue().getSemestre()))
                .forEach(a -> enseignants(a.cours(), a.groupes()).forEach(id -> miens.put(new Cle(a.cours().code(), id), a)));
        return miens;
    }

    private Set<Cle> dejaFaits(Enquete e, Collection<UUID> inscriptions) {
        return inscriptions.stream().flatMap(i -> participationRepository.findByEnqueteIdAndInscriptionId(e.getId(), i).stream())
                .map(p -> new Cle(p.getEcCode(), p.getEnseignantId())).collect(Collectors.toSet());
    }

    private List<CoursAEvaluerDto> aEvaluer(Enquete e, List<Acces> suivis) {
        Map<Cle, Acces> miens = miens(e, suivis);
        Set<Cle> faits = dejaFaits(e, miens.values().stream().map(a -> a.inscription().getId()).collect(Collectors.toSet()));
        Map<UUID, String> noms = noms(miens.keySet());
        return miens.entrySet().stream().map(x -> new CoursAEvaluerDto(x.getKey().ecCode(), x.getValue().cours().ec().getIntitule(), x.getKey().enseignantId(),
                        noms.get(x.getKey().enseignantId()), faits.contains(x.getKey())))
                .sorted(Comparator.comparing(CoursAEvaluerDto::ecIntitule).thenComparing(CoursAEvaluerDto::enseignant)).toList();
    }

    // --- Suivi de chaque matin ---

    /** Annonce, un rappel la veille de la fin, puis la clôture. */
    public void suivre() {
        contexte.verrouiller("ENQUETE");
        for (Enquete e : enqueteRepository.findByEtablissementIdAndConclueLeIsNull(TenantContext.get())) {
            if (e.terminee()) {
                conclure(e);
            } else if (e.ouverte() && e.getAnnonceeLe() == null) {
                annoncer(e);
            } else if (e.ouverte() && e.getRappeleeLe() == null && !e.getFin().isAfter(LocalDate.now().plusDays(1))) {
                Set<UUID> participants = participationRepository.findByEnqueteId(e.getId()).stream().map(ParticipationEnquete::getInscriptionId).collect(Collectors.toSet());
                prevenir(e, participants, "Donne ton avis sur tes cours", "L'enquête « " + e.getTitre() + " » se termine le " + e.getFin().format(ControlePlanning.DATE)
                        + ". Tes réponses sont anonymes.");
                e.setRappeleeLe(LocalDateTime.now());
            }
        }
    }

    private void annoncer(Enquete e) {
        if (e.ouverte() && e.getAnnonceeLe() == null) {
            prevenir(e, Set.of(), "Donne ton avis sur tes cours", "L'enquête « " + e.getTitre() + " » est ouverte jusqu'au " + e.getFin().format(ControlePlanning.DATE)
                    + ". Tes réponses sont anonymes.");
            e.setAnnonceeLe(LocalDateTime.now());
        }
    }

    private void prevenir(Enquete e, Set<UUID> sauf, String titre, String message) {
        attendus(e).values().stream().flatMap(List::stream).filter(x -> !sauf.contains(x.id())).map(x -> x.eleve().getUtilisateur()).filter(Objects::nonNull)
                .collect(Collectors.toMap(Utilisateur::getId, Function.identity(), (a, b) -> a)).values()
                .forEach(u -> alerte.creer(u, TypeNotificationInterne.INFO, titre, message, "/espace-eleve/avis"));
    }

    private void conclure(Enquete e) {
        if (e.getConclueLe() != null) {
            return;
        }
        e.setConclueLe(LocalDateTime.now());
        enqueteRepository.saveAndFlush(e);
        participationRepository.effacer(e.getId());
        List<UUID> lisibles = compteRepository.findByEnqueteId(e.getId()).stream().filter(c -> c.getQuestion() == 0)
                .collect(Collectors.groupingBy(c -> new Cle(c.getEcCode(), c.getEnseignantId()), Collectors.summingInt(CompteEnquete::getNombre)))
                .entrySet().stream().filter(x -> x.getValue() >= e.getMinimum()).map(x -> x.getKey().enseignantId()).distinct().toList();
        enseignantRepository.findAllById(lisibles).stream().map(Enseignant::getUtilisateur).filter(Objects::nonNull)
                .forEach(u -> alerte.creer(u, TypeNotificationInterne.INFO, "Avis des étudiants", "Les résultats de l'enquête « " + e.getTitre() + " » sont disponibles.",
                        "/espace-enseignant/avis"));
    }
}
