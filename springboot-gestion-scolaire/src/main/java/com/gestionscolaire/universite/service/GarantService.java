package com.gestionscolaire.universite.service;

import com.gestionscolaire.util.Telephone;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.TypeNotificationInterne;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.universite.model.Garant;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.LienGarant;
import com.gestionscolaire.universite.model.PartGarant;
import com.gestionscolaire.universite.model.ReglageGarant;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.CoordonneesRepository;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.GarantRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.ReglageGarantRepository;
import com.gestionscolaire.universite.web.FinanceDtos.MonCompteDto;
import com.gestionscolaire.universite.web.GarantDtos.AccordDto;
import com.gestionscolaire.universite.web.GarantDtos.EtudiantGarantDto;
import com.gestionscolaire.universite.web.GarantDtos.EtudiantSuiviDto;
import com.gestionscolaire.universite.web.GarantDtos.GarantDto;
import com.gestionscolaire.universite.web.GarantDtos.GarantSaisieDto;
import com.gestionscolaire.universite.web.GarantDtos.MonGarantDto;
import com.gestionscolaire.universite.web.GarantDtos.ReglageGarantDto;
import com.gestionscolaire.universite.web.JuryDtos.MonResultatDto;
import com.gestionscolaire.universite.web.PresenceDtos.MesAbsencesDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Comptes garants (EF-POR-03, PR-25). La scolarité crée le compte, toujours relié à un étudiant. L'étudiant majeur décide de
 * ce que son garant voit ; avant sa majorité, le garant voit tout.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class GarantService {

    private static final String LIEN_ETUDIANT = "/espace-eleve/garants";

    private final GarantRepository garantRepository;
    private final ReglageGarantRepository reglageRepository;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CoordonneesRepository coordonneesRepository;
    private final CandidatureRepository candidatureRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final UtilisateurService utilisateurService;
    private final StructureService structureService;
    private final AnneeUniversitaireService anneeService;
    private final PaiementService paiementService;
    private final JuryService juryService;
    private final AssiduiteService assiduiteService;
    private final JustificatifService justificatifService;
    private final AlerteGarants alerteGarants;
    private final AlertePresence alerte;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    // --- Scolarité ---

    @Transactional(readOnly = true)
    public List<GarantDto> lister() {
        return presenter(contexte.perimetre().parEtudiant(garantRepository.findByEtablissementId(TenantContext.get()), Garant::getEleveId));
    }

    @Transactional(readOnly = true)
    public EtudiantGarantDto chercher(String matricule) {
        Eleve e = etudiant(matricule);
        var coordonnees = coordonneesRepository.findById(e.getId()).filter(c -> c.getGarantNom() != null);
        var candidature = candidatureRepository.findByEleveIdInOrderByNumeroAsc(List.of(e.getId())).stream().filter(c -> c.getGarantNom() != null).reduce((ancienne, recente) -> recente);
        return coordonnees.map(c -> trouve(e, c.getGarantNom(), c.getGarantLien(), c.getGarantTelephone()))
                .or(() -> candidature.map(c -> trouve(e, c.getGarantNom(), c.getGarantLien(), c.getGarantTelephone())))
                .orElseGet(() -> trouve(e, null, null, null));
    }

    private EtudiantGarantDto trouve(Eleve e, String nom, LienGarant lien, String telephone) {
        return new EtudiantGarantDto(e.getMatricule(), AlerteGarants.nom(e), AlerteGarants.majeurLe(e, alerteGarants.reglage()), nom, lien, telephone);
    }

    /** Le parent de deux étudiants garde un seul compte : la même adresse e-mail le retrouve. */
    public GarantDto creer(GarantSaisieDto dto) {
        Eleve eleve = etudiant(dto.matricule());
        contexte.verrouiller("garants");
        String email = dto.email().trim();
        Utilisateur connu = utilisateurRepository.findByEmail(email).orElse(null);
        boolean nouveau = connu == null;
        Utilisateur compte = nouveau ? utilisateurService.genererCompteSansEnvoi(Utilisateur.builder().nom(dto.nom().trim()).prenom(dto.prenom().trim()).email(email)
                .telephone(Telephone.normaliser(dto.telephone())).login(utilisateurService.genererLoginUnique(dto.prenom().trim(), dto.nom().trim())).role(Role.PARENT).build()).utilisateur()
                : reprendre(connu, dto, eleve);
        AccordDto a = dto.accord();
        boolean accord = a.resultats() || a.paiements() || a.absences();
        Garant g = garantRepository.saveAndFlush(Garant.builder().eleveId(eleve.getId()).utilisateurId(compte.getId()).lien(dto.lien()).resultats(a.resultats()).paiements(a.paiements())
                .absences(a.absences()).accordLe(accord ? LocalDateTime.now() : null).accordParId(accord ? contexte.utilisateurId() : null).creeLe(LocalDateTime.now()).build());
        contexte.tracer("CREATION_GARANT", "Garant", g.getId(), null, decrire(g, compte, eleve));
        prevenirEtudiant(eleve, "Un compte garant est relié à ton dossier", nom(compte) + " peut suivre ton dossier avec un compte garant. Vérifie ce que tu acceptes de lui montrer.");
        if (nouveau) {
            utilisateurService.envoyerIdentifiants(compte);
        } else {
            alerteGarants.prevenir(g, eleve, "Un étudiant de plus à suivre", "Votre compte garant est maintenant relié à " + AlerteGarants.nom(eleve) + ".");
        }
        return presenter(List.of(g)).get(0);
    }

    private Utilisateur reprendre(Utilisateur connu, GarantSaisieDto dto, Eleve eleve) {
        if (connu.getRole() != Role.PARENT || !TenantContext.get().equals(connu.getEtablissementId())) {
            throw new RegleGestionException("Cette adresse e-mail est déjà utilisée par un autre compte.");
        }
        if (!cle(nom(connu)).equals(cle(dto.prenom() + " " + dto.nom()))) {
            throw new RegleGestionException("Cette adresse e-mail est déjà celle du garant " + nom(connu) + ". S'il s'agit de la même personne, écrivez son nom de la même façon.");
        }
        if (garantRepository.existsByEleveIdAndUtilisateurId(eleve.getId(), connu.getId())) {
            throw new RegleGestionException(nom(connu) + " est déjà le garant de " + AlerteGarants.nom(eleve) + ".");
        }
        if (!Boolean.TRUE.equals(connu.getStatutActif())) {
            if (garantRepository.existsByUtilisateurId(connu.getId())) {
                throw new RegleGestionException("Le compte de " + nom(connu) + " est désactivé : voyez avec la direction.");
            }
            utilisateurService.activerCompte(connu.getId());
        }
        return connu;
    }

    /** L'étudiant a donné ou retiré son accord sur papier ; il en est prévenu. */
    public GarantDto accordEcrit(UUID id, AccordDto dto) {
        Garant g = garant(id);
        Eleve eleve = eleve(g);
        accorder(g, eleve, dto);
        prevenirEtudiant(eleve, "Accord pour ton garant modifié", "La scolarité a enregistré ton accord écrit pour " + nom(compte(g)) + ". Vérifie ce qu'il peut voir.");
        return presenter(List.of(g)).get(0);
    }

    public void renvoyerActivation(UUID id) {
        Utilisateur compte = compte(garant(id));
        if (!compte.isMotDePasseAChanger()) {
            throw new RegleGestionException(nom(compte) + " a déjà choisi son mot de passe. S'il l'a oublié, il utilise « Mot de passe oublié » sur la page de connexion.");
        }
        utilisateurService.envoyerIdentifiants(compte);
    }

    /** Un compte qui ne suit plus personne est fermé. */
    public void retirer(UUID id) {
        Garant g = garant(id);
        Eleve eleve = eleve(g);
        Utilisateur compte = compte(g);
        contexte.verrouiller("garants");
        garantRepository.delete(g);
        garantRepository.flush();
        if (!garantRepository.existsByUtilisateurId(compte.getId())) {
            utilisateurService.desactiverCompte(compte.getId());
        }
        contexte.tracer("RETRAIT_GARANT", "Garant", id, decrire(g, compte, eleve), null);
        prevenirEtudiant(eleve, "Compte garant retiré", nom(compte) + " ne peut plus suivre ton dossier.");
    }

    @Transactional(readOnly = true)
    public ReglageGarantDto reglage() {
        return new ReglageGarantDto(alerteGarants.reglage().getMajorite());
    }

    public ReglageGarantDto regler(ReglageGarantDto dto) {
        ReglageGarant r = alerteGarants.reglage();
        String avant = "Majorité à " + r.getMajorite() + " ans";
        r.setMajorite(dto.majorite());
        reglageRepository.saveAndFlush(r);
        contexte.tracer("REGLAGE_GARANTS", "Etablissement", r.getEtablissementId(), avant, "Majorité à " + r.getMajorite() + " ans");
        return dto;
    }

    // --- Étudiant ---

    @Transactional(readOnly = true)
    public List<MonGarantDto> miens() {
        Eleve moi = justificatifService.etudiantConnecte();
        return garantRepository.findByEleveIdIn(List.of(moi.getId())).stream().sorted(Comparator.comparing(Garant::getCreeLe)).map(g -> mien(g, moi)).toList();
    }

    public MonGarantDto autoriser(UUID id, AccordDto dto) {
        Eleve moi = justificatifService.etudiantConnecte();
        Garant g = garantRepository.findById(id).filter(x -> x.getEleveId().equals(moi.getId())).orElseThrow(() -> new ResourceNotFoundException("Garant", id));
        accorder(g, moi, dto);
        return mien(g, moi);
    }

    private MonGarantDto mien(Garant g, Eleve moi) {
        Utilisateur compte = compte(g);
        return new MonGarantDto(g.getId(), nom(compte), g.getLien(), compte.getTelephone(), AlerteGarants.majeurLe(moi, alerteGarants.reglage()), accord(g));
    }

    // --- Garant ---

    @Transactional(readOnly = true)
    public List<EtudiantSuiviDto> suivis() {
        List<Garant> suivis = garantRepository.findByUtilisateurId(contexte.utilisateurId());
        Map<UUID, Eleve> eleves = eleves(suivis);
        ReglageGarant reglage = alerteGarants.reglage();
        return suivis.stream().filter(g -> eleves.containsKey(g.getEleveId())).sorted(Comparator.comparing((Garant g) -> eleves.get(g.getEleveId()).getPrenom())).map(g -> {
            Eleve e = eleves.get(g.getEleveId());
            InscriptionUniversitaire i = inscriptionRepository.findByEleveId(e.getId()).stream().filter(x -> x.getStatut() != StatutInscription.ANNULEE)
                    .max(Comparator.comparing((InscriptionUniversitaire x) -> anneeService.annee(x.getAnneeId()).getDateDebut()).thenComparing(InscriptionUniversitaire::getDateInscription)).orElse(null);
            return new EtudiantSuiviDto(g.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), i == null ? null : structureService.formation(i.getFormationId()).getIntitule(),
                    i == null ? null : i.getNiveau(), i == null ? null : anneeService.annee(i.getAnneeId()).getLibelle(), new AccordDto(AlerteGarants.voit(g, e, PartGarant.RESULTATS, reglage),
                    AlerteGarants.voit(g, e, PartGarant.PAIEMENTS, reglage), AlerteGarants.voit(g, e, PartGarant.ABSENCES, reglage)));
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<MonResultatDto> resultats(UUID id) {
        return juryService.resultatsPublies(suivi(id, PartGarant.RESULTATS).getId());
    }

    @Transactional(readOnly = true)
    public List<MonCompteDto> paiements(UUID id) {
        return paiementService.comptes(suivi(id, PartGarant.PAIEMENTS).getId());
    }

    public PlanningService.Document recu(UUID id, UUID inscriptionId, UUID versementId) {
        return paiementService.recuDe(suivi(id, PartGarant.PAIEMENTS).getId(), inscriptionId, versementId);
    }

    /** Sans les justificatifs : le motif d'une absence peut être médical. */
    @Transactional(readOnly = true)
    public MesAbsencesDto absences(UUID id) {
        MesAbsencesDto a = assiduiteService.absences(suivi(id, PartGarant.ABSENCES));
        return new MesAbsencesDto(a.reglage(), a.cours(), a.absences(), List.of());
    }

    /** L'étudiant relié à ce garant, si celui-ci peut voir cette partie de son dossier. */
    private Eleve suivi(UUID id, PartGarant part) {
        Garant g = garantRepository.findById(id).filter(x -> x.getUtilisateurId().equals(contexte.utilisateurId())).orElseThrow(() -> new ResourceNotFoundException("Étudiant", id));
        Eleve e = eleve(g);
        if (!AlerteGarants.voit(g, e, part, alerteGarants.reglage())) {
            throw new RegleGestionException(AlerteGarants.nom(e) + " ne vous a pas autorisé à voir " + part.getLibelle() + ".");
        }
        return e;
    }

    // --- Outils ---

    private void accorder(Garant g, Eleve eleve, AccordDto dto) {
        if (AlerteGarants.majeurLe(eleve, alerteGarants.reglage()) != null) {
            throw new RegleGestionException("Avant la majorité de l'étudiant, son garant voit ses résultats, ses paiements et ses absences.");
        }
        String avant = decrire(accord(g));
        g.setResultats(dto.resultats());
        g.setPaiements(dto.paiements());
        g.setAbsences(dto.absences());
        g.setAccordLe(LocalDateTime.now());
        g.setAccordParId(contexte.utilisateurId());
        garantRepository.saveAndFlush(g);
        contexte.tracer("ACCORD_GARANT", "Garant", g.getId(), avant, decrire(accord(g)));
    }

    private Garant garant(UUID id) {
        Garant g = garantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Garant", id));
        securityService.verifierMemeEtablissement(g.getEtablissementId());
        return g;
    }

    private Eleve etudiant(String matricule) {
        Eleve e = eleveRepository.findByMatricule(matricule.trim()).filter(x -> x.getEtablissementId().equals(TenantContext.get()))
                .orElseThrow(() -> new RegleGestionException("Aucun étudiant ne porte le matricule " + matricule.trim() + "."));
        contexte.exigerVisible(e);
        return e;
    }

    private Eleve eleve(Garant g) {
        return eleveRepository.findById(g.getEleveId()).orElseThrow(() -> new ResourceNotFoundException("Étudiant", g.getEleveId()));
    }

    private Utilisateur compte(Garant g) {
        return utilisateurRepository.findById(g.getUtilisateurId()).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", g.getUtilisateurId()));
    }

    private Map<UUID, Eleve> eleves(Collection<Garant> garants) {
        return eleveRepository.findAllById(garants.stream().map(Garant::getEleveId).distinct().toList()).stream().collect(Collectors.toMap(Eleve::getId, Function.identity()));
    }

    private List<GarantDto> presenter(Collection<Garant> garants) {
        Map<UUID, Eleve> eleves = eleves(garants);
        Map<UUID, Utilisateur> comptes = utilisateurRepository.findAllById(garants.stream().map(Garant::getUtilisateurId).distinct().toList()).stream()
                .collect(Collectors.toMap(Utilisateur::getId, Function.identity()));
        ReglageGarant reglage = alerteGarants.reglage();
        return garants.stream().filter(g -> eleves.containsKey(g.getEleveId()) && comptes.containsKey(g.getUtilisateurId())).map(g -> {
            Eleve e = eleves.get(g.getEleveId());
            Utilisateur c = comptes.get(g.getUtilisateurId());
            boolean parLui = e.getUtilisateur() != null && e.getUtilisateur().getId().equals(g.getAccordParId());
            return new GarantDto(g.getId(), e.getId(), e.getMatricule(), AlerteGarants.nom(e), nom(c), g.getLien(), c.getTelephone(), c.getEmail(), !c.isMotDePasseAChanger(),
                    AlerteGarants.majeurLe(e, reglage), accord(g), g.getAccordLe(), parLui ? null : contexte.nomComplet(g.getAccordParId()));
        }).sorted(Comparator.comparing(GarantDto::etudiant).thenComparing(GarantDto::garant)).toList();
    }

    private void prevenirEtudiant(Eleve eleve, String titre, String message) {
        if (eleve.getUtilisateur() != null) {
            alerte.creer(eleve.getUtilisateur(), TypeNotificationInterne.INFO, titre, message, LIEN_ETUDIANT);
        }
    }

    private static AccordDto accord(Garant g) {
        return new AccordDto(g.isResultats(), g.isPaiements(), g.isAbsences());
    }

    private static String nom(Utilisateur u) {
        return u.getPrenom() + " " + u.getNom();
    }

    private static String cle(String nom) {
        return Normalizer.normalize(nom, Normalizer.Form.NFD).replaceAll("[^\\p{L}]", "").toLowerCase(Locale.ROOT);
    }

    private static String decrire(AccordDto a) {
        return "résultats " + (a.resultats() ? "oui" : "non") + ", paiements " + (a.paiements() ? "oui" : "non") + ", absences " + (a.absences() ? "oui" : "non");
    }

    private static String decrire(Garant g, Utilisateur compte, Eleve eleve) {
        return nom(compte) + ", garant de " + AlerteGarants.nom(eleve) + " (" + eleve.getMatricule() + ") ; " + decrire(accord(g));
    }
}
