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
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.Appel;
import com.gestionscolaire.universite.model.Ec;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Justificatif;
import com.gestionscolaire.universite.model.NiveauAssiduite;
import com.gestionscolaire.universite.model.PartGarant;
import com.gestionscolaire.universite.model.Presence;
import com.gestionscolaire.universite.model.ReglagePresence;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.StatutPresence;
import com.gestionscolaire.universite.model.TypeMessage;
import com.gestionscolaire.universite.repository.AppelRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.PresenceRepository;
import com.gestionscolaire.universite.repository.SeanceRepository;
import com.gestionscolaire.universite.web.PlanningDtos.SeanceDto;
import com.gestionscolaire.universite.web.PresenceDtos.AppelSaisieDto;
import com.gestionscolaire.universite.web.PresenceDtos.AssiduiteEcDto;
import com.gestionscolaire.universite.web.PresenceDtos.FeuilleAppelDto;
import com.gestionscolaire.universite.web.PresenceDtos.LigneAppelDto;
import com.gestionscolaire.universite.web.PresenceDtos.LigneSaisieDto;
import com.gestionscolaire.universite.web.PresenceDtos.SeanceAppelDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Appel des séances publiées (EF-PRE-01 à 04 et 08) : l'enseignant fait celui de ses séances, le personnel peut le corriger. */
@Service
@RequiredArgsConstructor
@Transactional
public class AppelService {

    /** L'appel peut commencer un peu avant l'heure. */
    private static final int AVANCE_MINUTES = 15;

    /** Temps laissé à un appareil pour retrouver la connexion et envoyer un appel saisi pendant le cours. */
    private static final int ENVOI_HEURES = 48;

    private final SeanceRepository seanceRepository;
    private final AppelRepository appelRepository;
    private final PresenceRepository presenceRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final PlanningService planningService;
    private final AnneeUniversitaireService anneeService;
    private final ReferentielPlanning referentiel;
    private final ListeAppel liste;
    private final CalculAssiduite calcul;
    private final VueSeances vue;
    private final AlertePresence alerte;
    private final Messagerie messagerie;
    private final AlerteGarants alerteGarants;
    private final ContexteUniversite contexte;

    /** Séances d'un jour ; un enseignant ne voit que les siennes. */
    @Transactional(readOnly = true)
    public List<SeanceAppelDto> lister(LocalDate jour) {
        LocalDateTime debut = jour.atStartOfDay();
        LocalDateTime fin = jour.atTime(LocalTime.MAX);
        Utilisateur utilisateur = contexte.utilisateur();
        List<Seance> seances = (utilisateur.getRole() == Role.ENSEIGNANT
                ? seanceRepository.findByEnseignantIdAndDebutBetweenOrderByDebutAsc(enseignant(utilisateur), debut, fin)
                : contexte.perimetre().seances(seanceRepository.findByEtablissementIdAndDebutBetweenOrderByDebutAsc(TenantContext.get(), debut, fin)))
                .stream().filter(s -> s.isPubliee() && s.isOccupe()).toList();
        Map<UUID, Appel> appels = appelRepository.findAllById(seances.stream().map(Seance::getId).toList()).stream()
                .collect(Collectors.toMap(Appel::getSeanceId, Function.identity()));
        Map<UUID, List<Presence>> presences = presenceRepository.findBySeanceIdIn(appels.keySet()).stream().collect(Collectors.groupingBy(Presence::getSeanceId));
        Map<UUID, List<UUID>> attendus = liste.attendus(seances);
        int delai = calcul.reglage().getDelaiHeures();
        return vue.presenter(seances).stream().map(s -> {
            Appel appel = appels.get(s.id());
            List<Presence> siennes = presences.getOrDefault(s.id(), List.of());
            return new SeanceAppelDto(s, ouverture(s.debut()), s.fin().plusHours(delai), appel == null ? null : appel.getFaitLe(),
                    appel == null ? attendus.get(s.id()).size() : siennes.size(), compter(siennes, StatutPresence.ABSENT), compter(siennes, StatutPresence.RETARD));
        }).toList();
    }

    @Transactional(readOnly = true)
    public FeuilleAppelDto feuille(UUID seanceId) {
        return presenter(tenue(planningService.seanceAccessible(seanceId)));
    }

    /**
     * Enregistre toutes les valeurs envoyées. Renvoyer deux fois le même appel ne change rien : un téléphone qui n'a pas
     * reçu la réponse peut recommencer (EF-PRE-03).
     */
    public FeuilleAppelDto enregistrer(UUID seanceId, AppelSaisieDto dto) {
        planningService.seanceAccessible(seanceId);
        Seance seance = tenue(seanceRepository.verrouiller(seanceId).orElseThrow(() -> new ResourceNotFoundException("Séance", seanceId)));
        anneeService.nonCloturee(seance.getAnneeId());
        LocalDateTime maintenant = LocalDateTime.now();
        if (maintenant.isBefore(ouverture(seance.getDebut()))) {
            throw new RegleGestionException("L'appel s'ouvre " + AVANCE_MINUTES + " minutes avant le début de la séance.");
        }
        Map<UUID, Presence> actuelles = presences(seanceId);
        List<UUID> attendus = liste.attendus(List.of(seance)).get(seanceId);
        // Un étudiant qui a quitté le groupe depuis que la feuille a été ouverte n'empêche pas d'enregistrer les autres.
        Map<UUID, LigneSaisieDto> saisies = dto.lignes().stream().filter(l -> attendus.contains(l.inscriptionId()) || actuelles.containsKey(l.inscriptionId()))
                .collect(Collectors.toMap(LigneSaisieDto::inscriptionId, Function.identity(), (premiere, derniere) -> derniere));
        List<LigneSaisieDto> changees = saisies.values().stream().filter(l -> !identique(l, actuelles.get(l.inscriptionId()))).toList();
        if (changees.isEmpty()) {
            return presenter(seance);
        }
        Appel appel = appelRepository.findById(seanceId).orElse(null);
        int version = appel == null ? 0 : appel.getVersion();
        if (dto.version() != version && !dto.remplacer()) {
            throw new RegleGestionException(appel == null ? "Cet appel a été effacé entre-temps."
                    : "Cet appel a été modifié entre-temps, le " + appel.getFaitLe().format(ControlePlanning.DATE) + " à "
                    + appel.getFaitLe().format(ControlePlanning.HEURE) + ".");
        }
        LocalDateTime limite = seance.getFin().plusHours(calcul.reglage().getDelaiHeures());
        String motif = AdmissionService.vide(dto.motif());
        if (maintenant.isAfter(limite) && contexte.utilisateur().getRole() == Role.ENSEIGNANT && !saisiATemps(dto.saisiLe(), seance, limite, maintenant)) {
            throw new RegleGestionException("L'appel est fermé depuis le " + limite.format(ControlePlanning.DATE) + " à " + limite.format(ControlePlanning.HEURE)
                    + ". Demandez à la scolarité de le saisir ou de le corriger.");
        }
        if (maintenant.isAfter(limite) && motif == null) {
            throw new RegleGestionException("L'appel est fermé depuis le " + limite.format(ControlePlanning.DATE) + " à " + limite.format(ControlePlanning.HEURE)
                    + " : indiquez le motif de cette saisie tardive.");
        }

        List<InscriptionUniversitaire> concernees = inscriptionRepository.findAllById(changees.stream().map(LigneSaisieDto::inscriptionId).toList());
        Map<UUID, AssiduiteEcDto> avant = assiduite(concernees, seance.getEcId());
        String anciennes = resumer(actuelles.values());
        Appel enregistre = appel == null ? Appel.builder().seanceId(seanceId).build() : appel;
        enregistre.setVersion(version + 1);
        enregistre.setFaitLe(maintenant);
        enregistre.setFaitParId(contexte.utilisateurId());
        appelRepository.saveAndFlush(enregistre);
        presenceRepository.saveAllAndFlush(changees.stream().map(l -> {
            Presence p = actuelles.getOrDefault(l.inscriptionId(), Presence.builder().seanceId(seanceId).inscriptionId(l.inscriptionId()).build());
            p.setStatut(l.statut());
            p.setMinutesRetard(minutesRetard(l));
            p.setSaisieLe(maintenant);
            return p;
        }).toList());
        contexte.tracer(appel == null ? "APPEL_SEANCE" : "CORRECTION_APPEL", "Seance", seanceId, appel == null ? null : anciennes,
                resumer(presences(seanceId).values()) + (motif == null ? "" : " ; " + motif));
        signaler(concernees, avant, seance);
        return presenter(seance);
    }

    /** Efface un appel fait par erreur ; la séance peut alors être déplacée, reportée ou annulée. */
    public void effacer(UUID seanceId, String motif) {
        Seance seance = planningService.seanceAccessible(seanceId);
        anneeService.nonCloturee(seance.getAnneeId());
        Appel appel = appelRepository.findById(seanceId).orElseThrow(() -> new RegleGestionException("L'appel de cette séance n'est pas fait."));
        List<Presence> presences = presenceRepository.findBySeanceIdIn(List.of(seanceId));
        contexte.tracer("EFFACEMENT_APPEL", "Seance", seanceId, resumer(presences), motif.trim());
        presenceRepository.deleteAllInBatch(presences);
        appelRepository.delete(appel);
    }

    /** Feuille d'émargement à remplir à la main, puis à ressaisir. */
    @Transactional(readOnly = true)
    public PlanningService.Document emargement(UUID seanceId) {
        FeuilleAppelDto feuille = feuille(seanceId);
        return DocumentEmargement.pdf(planningService.etablissement(), feuille.seance(), feuille.lignes());
    }

    // --- Seuils (EF-PRE-07) ---

    /** Bilan de ces étudiants dans un EC, par inscription. */
    private Map<UUID, AssiduiteEcDto> assiduite(Collection<InscriptionUniversitaire> inscriptions, UUID ecId) {
        if (calcul.reglage().getSeuilExclusion() == null) {
            return Map.of();
        }
        return calcul.parEc(calcul.lignes(inscriptions)).entrySet().stream()
                .flatMap(e -> e.getValue().stream().filter(b -> b.ecId().equals(ecId)).map(b -> Map.entry(e.getKey(), b)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /** Prévient quand un étudiant franchit un seuil, pas à chaque absence suivante. */
    private void signaler(List<InscriptionUniversitaire> inscriptions, Map<UUID, AssiduiteEcDto> avant, Seance seance) {
        Map<UUID, AssiduiteEcDto> apres = assiduite(inscriptions, seance.getEcId());
        Map<UUID, Eleve> eleves = eleves(inscriptions);
        Ec ec = referentiel.ec(seance.getEcId());
        List<String> franchis = new ArrayList<>();
        for (InscriptionUniversitaire i : inscriptions) {
            AssiduiteEcDto bilan = apres.get(i.getId());
            Eleve eleve = eleves.get(i.getEleveId());
            NiveauAssiduite ancien = avant.containsKey(i.getId()) ? avant.get(i.getId()).niveau() : NiveauAssiduite.NORMAL;
            if (bilan == null || eleve == null || bilan.niveau().compareTo(ancien) <= 0) {
                continue;
            }
            boolean atteint = bilan.niveau() == NiveauAssiduite.EXCLUSION;
            String part = Math.round(CalculAssiduite.part(bilan.heures(), bilan.heuresPrevues())) + " %";
            messagerie.etudiant(eleve, new Messagerie.Avis(TypeMessage.ABSENCE, TypeNotificationInterne.ABSENCE, atteint ? "Seuil d'absences atteint" : "Attention à vos absences",
                    "Vos absences non justifiées en « " + ec.getIntitule() + " » représentent " + part + " des heures prévues. L'exclusion de l'examen est prévue à "
                            + calcul.reglage().getSeuilExclusion() + " %. Si une absence avait une raison, déposez un justificatif.", "/espace-eleve/absences"));
            alerteGarants.prevenir(List.of(eleve), PartGarant.ABSENCES, TypeNotificationInterne.ABSENCE, atteint ? "Seuil d'absences atteint" : "Absences à surveiller",
                    e -> "Les absences non justifiées de " + AlerteGarants.nom(e) + " en « " + ec.getIntitule() + " » représentent " + part + " des heures prévues. L'exclusion de l'examen est prévue à "
                            + calcul.reglage().getSeuilExclusion() + " %.");
            franchis.add(eleve.getPrenom() + " " + eleve.getNom() + " (" + eleve.getMatricule() + ") : " + part + (atteint ? ", seuil d'exclusion atteint" : ""));
        }
        if (!franchis.isEmpty()) {
            alerte.prevenir(Role.RESPONSABLE_PEDAGOGIQUE, "Absences en « " + raccourcir(ec.getIntitule()) + " »",
                    "Absences non justifiées, en part des heures prévues. " + String.join(" ; ", franchis) + ".", "/universite/assiduite");
        }
    }

    /** Le titre d'une notification a 100 caractères au plus. */
    private static String raccourcir(String intitule) {
        return intitule.length() > 70 ? intitule.substring(0, 69) + "…" : intitule;
    }

    // --- Outils ---

    private FeuilleAppelDto presenter(Seance seance) {
        Map<UUID, Presence> presences = presences(seance.getId());
        Set<UUID> ids = new LinkedHashSet<>(liste.attendus(List.of(seance)).get(seance.getId()));
        ids.addAll(presences.keySet());
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(ids);
        Map<UUID, Eleve> eleves = eleves(inscriptions);
        Map<UUID, List<Justificatif>> acceptes = calcul.acceptes(eleves.keySet());
        List<LigneAppelDto> lignes = inscriptions.stream().filter(i -> eleves.containsKey(i.getEleveId())).map(i -> {
            Eleve e = eleves.get(i.getEleveId());
            Presence p = presences.get(i.getId());
            return new LigneAppelDto(i.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), p == null ? null : p.getStatut(), p == null ? null : p.getMinutesRetard(),
                    p == null ? null : p.getSaisieLe(), p != null && p.getStatut() == StatutPresence.ABSENT && CalculAssiduite.justifiee(acceptes, e.getId(), seance));
        }).sorted(Comparator.comparing(LigneAppelDto::nom, String.CASE_INSENSITIVE_ORDER).thenComparing(LigneAppelDto::prenom, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(LigneAppelDto::matricule)).toList();
        Appel appel = appelRepository.findById(seance.getId()).orElse(null);
        SeanceDto dto = vue.presenter(seance);
        return new FeuilleAppelDto(dto, ouverture(seance.getDebut()), seance.getFin().plusHours(calcul.reglage().getDelaiHeures()),
                appel == null ? 0 : appel.getVersion(), appel == null ? null : appel.getFaitLe(), appel == null ? null : contexte.nomComplet(appel.getFaitParId()),
                !anneeService.estCloturee(seance.getAnneeId()), lignes);
    }

    /** Un appel fait pendant le cours sans connexion arrive plus tard. L'heure est celle de l'appareil : l'historique garde le motif qui l'explique. */
    private static boolean saisiATemps(LocalDateTime saisiLe, Seance seance, LocalDateTime limite, LocalDateTime maintenant) {
        return saisiLe != null && !saisiLe.isBefore(ouverture(seance.getDebut())) && !saisiLe.isAfter(limite) && !maintenant.isAfter(limite.plusHours(ENVOI_HEURES));
    }

    private static Seance tenue(Seance seance) {
        if (!seance.isPubliee() || !seance.isOccupe()) {
            throw new RegleGestionException("L'appel se fait pour une séance publiée, ni reportée ni annulée.");
        }
        return seance;
    }

    private Map<UUID, Presence> presences(UUID seanceId) {
        return presenceRepository.findBySeanceIdIn(List.of(seanceId)).stream().collect(Collectors.toMap(Presence::getInscriptionId, Function.identity()));
    }

    private Map<UUID, Eleve> eleves(Collection<InscriptionUniversitaire> inscriptions) {
        return eleveRepository.findAllById(inscriptions.stream().map(InscriptionUniversitaire::getEleveId).distinct().toList()).stream()
                .collect(Collectors.toMap(Eleve::getId, Function.identity()));
    }

    private UUID enseignant(Utilisateur utilisateur) {
        return enseignantRepository.findByUtilisateurId(utilisateur.getId()).map(Enseignant::getId)
                .orElseThrow(() -> new RegleGestionException("Ce compte n'est rattaché à aucune fiche d'enseignant."));
    }

    private static LocalDateTime ouverture(LocalDateTime debut) {
        return debut.minusMinutes(AVANCE_MINUTES);
    }

    private static boolean identique(LigneSaisieDto saisie, Presence actuelle) {
        return actuelle != null && actuelle.getStatut() == saisie.statut() && Objects.equals(actuelle.getMinutesRetard(), minutesRetard(saisie));
    }

    private static Integer minutesRetard(LigneSaisieDto l) {
        return l.statut() == StatutPresence.RETARD ? l.minutesRetard() : null;
    }

    private static int compter(Collection<Presence> presences, StatutPresence statut) {
        return (int) presences.stream().filter(p -> p.getStatut() == statut).count();
    }

    private static String resumer(Collection<Presence> presences) {
        return compter(presences, StatutPresence.PRESENT) + " présents, " + compter(presences, StatutPresence.ABSENT) + " absents, "
                + compter(presences, StatutPresence.RETARD) + " retards, " + compter(presences, StatutPresence.DISPENSE) + " dispensés";
    }
}
