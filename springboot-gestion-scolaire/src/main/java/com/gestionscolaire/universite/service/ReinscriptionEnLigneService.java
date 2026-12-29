package com.gestionscolaire.universite.service;

import com.gestionscolaire.util.Telephone;
import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.EleveService;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.Coordonnees;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Reinscription;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.Tarif;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.CoordonneesRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.ReinscriptionRepository;
import com.gestionscolaire.universite.repository.TarifRepository;
import com.gestionscolaire.universite.web.CandidatureEnLigneDto.AccesDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.AttenduDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.AutorisationDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.CoordonneesDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.DossierReinscriptionDto;
import com.gestionscolaire.universite.web.ReinscriptionDtos.EtudiantDto;
import com.gestionscolaire.universite.web.ScolariteDto.InscriptionDto;
import com.gestionscolaire.universite.web.ScolariteDto.ReinscriptionDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Réinscription en ligne (EF-INS-05) : la scolarité enregistre le passage ou le redoublement (EF-INS-02),
 * remet un code, puis l'étudiant met à jour ses coordonnées et confirme. L'inscription ainsi créée suit
 * ensuite le circuit habituel : versement, puis validation par la scolarité.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ReinscriptionEnLigneService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ReinscriptionRepository reinscriptionRepository;
    private final CoordonneesRepository coordonneesRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final CandidatureRepository candidatureRepository;
    private final TarifRepository tarifRepository;
    private final EleveRepository eleveRepository;
    private final EleveService eleveService;
    private final AnneeUniversitaireService anneeService;
    private final StructureService structureService;
    private final InscriptionUniversitaireService inscriptionService;
    private final SituationService situationService;
    private final SecurityService securityService;
    private final AccesPublic accesPublic;
    private final Messagerie messagerie;
    private final EffetsJury effetsJury;
    private final ContexteUniversite contexte;

    /** Un étudiant dans une formation : il peut en suivre deux. */
    private record Cle(UUID eleveId, UUID formationId) {
        static Cle de(InscriptionUniversitaire i) {
            return new Cle(i.getEleveId(), i.getFormationId());
        }
    }

    // --- Scolarité ---

    /** Étudiants dont la dernière inscription validée précède cette année, avec ce qui est déjà décidé pour eux. */
    @Transactional(readOnly = true)
    public List<AttenduDto> attendus(UUID anneeId) {
        AnneeScolaire annee = anneeService.annee(anneeId);
        Map<Cle, InscriptionUniversitaire> dernieres = dernieresInscriptions(annee);
        Map<UUID, Eleve> eleves = situationService.presents(eleveRepository.findAllById(
                dernieres.keySet().stream().map(Cle::eleveId).collect(Collectors.toSet())));
        Map<Cle, Reinscription> decidees = reinscriptionRepository.findByAnneeId(anneeId).stream()
                .collect(Collectors.toMap(r -> new Cle(r.getEleveId(), r.getFormationId()), Function.identity()));
        Map<Cle, InscriptionUniversitaire> inscrits = inscrits(anneeId);
        Map<UUID, String> libelles = new HashMap<>();
        Map<UUID, Formation> formations = new HashMap<>();
        Perimetre perimetre = contexte.perimetre();
        return dernieres.entrySet().stream().filter(e -> eleves.containsKey(e.getKey().eleveId()) && perimetre.contient(e.getKey().formationId())).map(e -> {
            InscriptionUniversitaire derniere = e.getValue();
            Eleve eleve = eleves.get(derniere.getEleveId());
            Formation formation = formations.computeIfAbsent(derniere.getFormationId(), structureService::formation);
            Reinscription r = decidees.get(e.getKey());
            InscriptionUniversitaire inscription = inscrits.get(e.getKey());
            return new AttenduDto(eleve.getId(), eleve.getMatricule(), eleve.getNom(), eleve.getPrenom(), formation.getId(),
                    formation.getIntitule(), derniere.getNiveau(),
                    libelles.computeIfAbsent(derniere.getAnneeId(), id -> anneeService.annee(id).getLibelle()),
                    estDerniereAnneeDuCycle(formation, derniere.getNiveau()), r == null ? null : r.getId(), r == null ? null : r.getNiveau(),
                    r == null ? null : r.getDecision(), r == null ? null : r.getLimite(), r != null && r.getCodeEmpreinte() != null,
                    r != null && r.getConfirmeeLe() != null, inscription == null ? null : inscription.getId(),
                    inscription == null ? null : inscription.getStatut());
        }).sorted(Comparator.comparing(AttenduDto::nom, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AttenduDto::prenom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    /** Enregistre la même décision pour plusieurs étudiants ; tout est refusé si l'un d'eux ne convient pas. */
    public List<AttenduDto> autoriser(AutorisationDto dto) {
        AnneeScolaire annee = anneeService.ouverte(dto.anneeId());
        if (dto.limite().isBefore(LocalDate.now()) || dto.limite().isAfter(annee.getDateFin())) {
            throw new RegleGestionException("La date limite se place entre aujourd'hui et le " + annee.getDateFin().format(DATE) + ".");
        }
        Map<Cle, InscriptionUniversitaire> dernieres = dernieresInscriptions(annee);
        Map<Cle, InscriptionUniversitaire> inscrits = inscrits(annee.getId());
        Map<Cle, Reinscription> decidees = reinscriptionRepository.findByAnneeId(annee.getId()).stream()
                .collect(Collectors.toMap(r -> new Cle(r.getEleveId(), r.getFormationId()), Function.identity()));
        for (EtudiantDto etudiant : dto.etudiants().stream().distinct().toList()) {
            Cle cle = new Cle(etudiant.eleveId(), etudiant.formationId());
            Eleve eleve = eleveService.findById(cle.eleveId());
            situationService.exigerPresent(eleve);
            String nom = eleve.getPrenom() + " " + eleve.getNom();
            InscriptionUniversitaire derniere = Optional.ofNullable(dernieres.get(cle)).orElseThrow(() ->
                    new RegleGestionException(nom + " n'a pas d'inscription validée dans cette formation l'année précédente."));
            if (inscrits.containsKey(cle)) {
                throw new RegleGestionException(nom + " est déjà inscrit(e) pour " + annee.getLibelle() + ".");
            }
            Formation formation = structureService.formationActive(cle.formationId());
            if (dto.passage() && estDerniereAnneeDuCycle(formation, derniere.getNiveau())) {
                throw new RegleGestionException(nom + " était en dernière année de « " + formation.getIntitule() + " » : aucun passage n'est possible.");
            }
            effetsJury.verifierSuite(derniere, dto.passage());
            int niveau = derniere.getNiveau() + (dto.passage() ? 1 : 0);
            verifierTarif(annee, formation, niveau);
            Reinscription r = decidees.getOrDefault(cle, Reinscription.builder().anneeId(annee.getId()).eleveId(cle.eleveId())
                    .formationId(cle.formationId()).build());
            r.setNiveau(niveau);
            r.setDecision(dto.decision().trim());
            r.setLimite(dto.limite());
            // Une confirmation dont l'inscription a été annulée ne vaut plus.
            r.setConfirmeeLe(null);
            r.setInscriptionId(null);
            reinscriptionRepository.save(r);
            contexte.tracer("AUTORISATION_REINSCRIPTION", "Reinscription", r.getId(), null, eleve.getMatricule() + " " + formation.getCode()
                    + " année " + niveau + " " + annee.getLibelle() + " ; " + r.getDecision());
        }
        reinscriptionRepository.flush();
        return attendus(annee.getId());
    }

    public void retirer(UUID id) {
        Reinscription r = reinscription(id);
        if (r.getConfirmeeLe() != null) {
            throw new RegleGestionException("L'étudiant a déjà confirmé : annulez plutôt son inscription.");
        }
        reinscriptionRepository.delete(r);
        contexte.tracer("RETRAIT_REINSCRIPTION", "Reinscription", id, r.getDecision(), null);
    }

    /** Donne un nouveau code ; l'ancien ne sert plus. */
    public AccesDto nouveauCode(UUID id) {
        Reinscription r = reinscription(id);
        return new AccesDto(eleveService.findById(r.getEleveId()).getMatricule(), remettreCode(r));
    }

    /** Classeur des codes à remettre aux étudiants choisis : ils ne pourront plus être relus ensuite. */
    public InscriptionUniversitaireService.Document codes(List<UUID> ids) {
        List<List<String>> lignes = new ArrayList<>();
        for (UUID id : ids.stream().distinct().toList()) {
            Reinscription r = reinscription(id);
            Eleve eleve = eleveService.findById(r.getEleveId());
            lignes.add(List.of(eleve.getMatricule(), eleve.getNom(), eleve.getPrenom(), structureService.formation(r.getFormationId()).getIntitule(),
                    "Année " + r.getNiveau(), remettreCode(r), r.getLimite().format(DATE)));
        }
        lignes.sort(Comparator.comparing((List<String> l) -> l.get(3)).thenComparing(l -> l.get(4)).thenComparing(l -> l.get(1)));
        return new InscriptionUniversitaireService.Document("codes-reinscription.xlsx", ClasseurSimple.generer("Codes",
                List.of("Matricule", "Nom", "Prénom", "Formation", "Niveau", "Code d'accès", "À confirmer avant le"), lignes));
    }

    private String remettreCode(Reinscription r) {
        String code = AccesPublic.tirerCode();
        r.setCodeEmpreinte(AccesPublic.empreinte(code));
        reinscriptionRepository.save(r);
        contexte.tracer("CODE_REINSCRIPTION", "Reinscription", r.getId(), null, null);
        return code;
    }

    // --- Étudiant ---

    @Transactional(readOnly = true)
    public DossierReinscriptionDto dossier(String matricule, String code) {
        return toDto(authentifier(matricule, code));
    }

    public DossierReinscriptionDto confirmer(String matricule, String code, CoordonneesDto dto) {
        Reinscription r = authentifier(matricule, code);
        if (r.getLimite().isBefore(LocalDate.now())) {
            throw new RegleGestionException("La date limite est passée : adressez-vous au service de la scolarité.");
        }
        LocalDateTime maintenant = LocalDateTime.now();
        if (reinscriptionRepository.marquerConfirmee(r.getId(), maintenant) == 0) {
            throw new RegleGestionException("Vous avez déjà confirmé votre réinscription.");
        }
        Eleve eleve = eleveService.findById(r.getEleveId());
        enregistrer(eleve, dto);
        InscriptionDto inscription = inscriptionService.reinscrire(new ReinscriptionDto(eleve.getMatricule(), r.getAnneeId(), r.getFormationId(),
                r.getNiveau(), r.getDecision(), false));
        r.setConfirmeeLe(maintenant);
        r.setInscriptionId(inscription.id());
        reinscriptionRepository.save(r);
        contexte.tracer("CONFIRMATION_REINSCRIPTION", "Reinscription", r.getId(), null, eleve.getMatricule() + " en ligne");
        messagerie.etudiant(eleve, new Messagerie.Avis(TypeMessage.REINSCRIPTION, TypeNotificationInterne.INFO, "Votre réinscription " + inscription.annee(), "Votre réinscription en « "
                + inscription.formationIntitule() + " », année " + inscription.niveau() + ", est enregistrée. Elle sera validée après le versement d'au moins "
                + VueFinance.montant(inscription.minimum()) + " à la scolarité.", "/espace-eleve/paiements"));
        return toDto(r);
    }

    @Transactional(readOnly = true)
    public InscriptionUniversitaireService.Document certificat(String matricule, String code) {
        Reinscription r = authentifier(matricule, code);
        if (r.getInscriptionId() == null) {
            throw new RegleGestionException("Confirmez d'abord votre réinscription.");
        }
        return inscriptionService.certificat(r.getInscriptionId());
    }

    private void enregistrer(Eleve eleve, CoordonneesDto dto) {
        String garant = AdmissionService.vide(dto.garantNom());
        if (garant != null && dto.garantLien() == null) {
            throw new RegleGestionException("Indiquez le lien du garant avec vous.");
        }
        Coordonnees c = coordonneesRepository.findById(eleve.getId()).orElseGet(Coordonnees::new);
        c.setEleveId(eleve.getId());
        c.setTelephone(Telephone.normaliser(dto.telephone()));
        c.setEmail(AdmissionService.vide(dto.email()));
        c.setGarantNom(garant);
        c.setGarantLien(garant == null ? null : dto.garantLien());
        c.setGarantTelephone(garant == null ? null : Telephone.normaliser(dto.garantTelephone()));
        c.setMiseAJourLe(LocalDateTime.now());
        coordonneesRepository.save(c);
        eleve.setAdresse(AdmissionService.vide(dto.adresse()));
        eleveRepository.save(eleve);
    }

    /** Même message quel que soit le champ faux : la page ne dit pas si un matricule existe. */
    private Reinscription authentifier(String matricule, String code) {
        return eleveRepository.findByMatricule(matricule.trim()).filter(e -> e.getEtablissementId().equals(TenantContext.get())).stream()
                .flatMap(e -> reinscriptionRepository.findByEleveId(e.getId()).stream())
                .filter(r -> AccesPublic.correspond(code, r.getCodeEmpreinte())).findFirst()
                .orElseThrow(() -> new RegleGestionException("Matricule ou code d'accès incorrect."));
    }

    private DossierReinscriptionDto toDto(Reinscription r) {
        Eleve eleve = eleveService.findById(r.getEleveId());
        AnneeScolaire annee = anneeService.annee(r.getAnneeId());
        Formation formation = structureService.formation(r.getFormationId());
        InscriptionDto inscription = r.getInscriptionId() == null ? null : inscriptionService.detail(r.getInscriptionId());
        Optional<Tarif> tarif = tarifRepository.findByAnneeIdAndFormationIdAndNiveauAndStatutAndRemplaceLeIsNull(annee.getId(), formation.getId(), r.getNiveau(), Tarif.NORMAL);
        List<InscriptionUniversitaire> validees = inscriptionRepository.findByEleveId(eleve.getId()).stream()
                .filter(i -> i.getStatut() == StatutInscription.VALIDEE).toList();
        boolean passage = Optional.ofNullable(dernieres(annee, validees).get(new Cle(eleve.getId(), formation.getId())))
                .map(d -> d.getNiveau() < r.getNiveau()).orElse(false);
        return new DossierReinscriptionDto(accesPublic.nomUniversite(), eleve.getMatricule(), eleve.getNom(), eleve.getPrenom(), annee.getLibelle(),
                formation.getIntitule(), r.getNiveau(), passage, r.getLimite(),
                r.getConfirmeeLe() == null && !r.getLimite().isBefore(LocalDate.now()) && anneeService.estOuverte(annee.getId())
                        && situationService.situation(eleve) == Situation.PRESENT,
                coordonnees(eleve), inscription == null ? null : inscription.statut(),
                inscription == null ? tarif.map(Tarif::getMontant).orElse(0L) : inscription.compte().du(),
                inscription == null ? tarif.map(Tarif::getMinimum).orElse(0L) : inscription.minimum(),
                inscription == null ? 0 : inscription.verse());
    }

    /** Dernières coordonnées connues : celles de l'étudiant, sinon celles de sa candidature. */
    private CoordonneesDto coordonnees(Eleve eleve) {
        return coordonneesRepository.findById(eleve.getId())
                .map(c -> new CoordonneesDto(c.getTelephone(), c.getEmail(), eleve.getAdresse(), c.getGarantNom(), c.getGarantLien(), c.getGarantTelephone()))
                .or(() -> candidatureRepository.findFirstByEleveIdOrderByNumeroDesc(eleve.getId())
                        .map((Candidature c) -> new CoordonneesDto(c.getTelephone(), c.getEmail(), eleve.getAdresse(), c.getGarantNom(), c.getGarantLien(),
                                c.getGarantTelephone())))
                .orElseGet(() -> new CoordonneesDto(null, null, eleve.getAdresse(), null, null, null));
    }

    // --- Aides ---

    private Reinscription reinscription(UUID id) {
        Reinscription r = reinscriptionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Réinscription", id));
        securityService.verifierMemeEtablissement(r.getEtablissementId());
        return r;
    }

    private Map<Cle, InscriptionUniversitaire> dernieresInscriptions(AnneeScolaire annee) {
        return dernieres(annee, inscriptionRepository.findByEtablissementIdAndStatut(TenantContext.get(), StatutInscription.VALIDEE));
    }

    /** Pour chaque étudiant, ses inscriptions validées de l'année la plus récente avant celle-ci. */
    private Map<Cle, InscriptionUniversitaire> dernieres(AnneeScolaire annee, List<InscriptionUniversitaire> validees) {
        Map<UUID, String> libelles = new HashMap<>();
        Function<InscriptionUniversitaire, String> libelle = i -> libelles.computeIfAbsent(i.getAnneeId(), id -> anneeService.annee(id).getLibelle());
        Map<UUID, List<InscriptionUniversitaire>> parEtudiant = validees.stream()
                .filter(i -> libelle.apply(i).compareTo(annee.getLibelle()) < 0).collect(Collectors.groupingBy(InscriptionUniversitaire::getEleveId));
        Map<Cle, InscriptionUniversitaire> dernieres = new HashMap<>();
        for (List<InscriptionUniversitaire> siennes : parEtudiant.values()) {
            String derniere = siennes.stream().map(libelle).max(Comparator.naturalOrder()).orElseThrow();
            siennes.stream().filter(i -> libelle.apply(i).equals(derniere)).forEach(i -> dernieres.put(Cle.de(i), i));
        }
        return dernieres;
    }

    private Map<Cle, InscriptionUniversitaire> inscrits(UUID anneeId) {
        return inscriptionRepository.findByAnneeIdOrderByDateInscriptionDesc(anneeId).stream()
                .filter(i -> i.getStatut() != StatutInscription.ANNULEE).collect(Collectors.toMap(Cle::de, Function.identity(), (a, b) -> a));
    }

    private void verifierTarif(AnneeScolaire annee, Formation formation, int niveau) {
        if (tarifRepository.findByAnneeIdAndFormationIdAndNiveauAndStatutAndRemplaceLeIsNull(annee.getId(), formation.getId(), niveau, Tarif.NORMAL).isEmpty()) {
            throw new RegleGestionException("Les frais de « " + formation.getIntitule() + " », année " + niveau + ", ne sont pas fixés pour "
                    + annee.getLibelle() + ".");
        }
    }

    private static boolean estDerniereAnneeDuCycle(Formation formation, int niveau) {
        return 2 * niveau >= formation.getNombreSemestres();
    }
}
