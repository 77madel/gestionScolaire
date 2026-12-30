package com.gestionscolaire.viescolaire;

import com.gestionscolaire.absences.SeuilsAbsenceService;
import com.gestionscolaire.acces.DetenteursDroit;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.acces.DroitsEcole;
import com.gestionscolaire.dto.VieScolaireDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.messages.MessagesFamilles;
import com.gestionscolaire.messages.MessagesFamilles.Message;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.*;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.ClasseurSimple;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Incidents, félicitations et sanctions (VIE-01, VIE-04). L'enseignant signale, la surveillance examine, la direction décide des mesures les plus
 * lourdes. La famille n'apprend et ne voit que ce qui est décidé.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class Discipline {

    private static final String LIEN = "/ecole/vie-scolaire", LIEN_FAMILLE = "/espace-eleve/vie-scolaire";
    private static final Set<TypeSanction> DE_LA_DIRECTION = EnumSet.of(TypeSanction.EXCLUSION_TEMPORAIRE, TypeSanction.CONSEIL_DISCIPLINE);

    private final IncidentDisciplineRepository repository;
    private final SanctionEleveRepository sanctionRepository;
    private final EleveRepository eleveRepository;
    private final PeriodeRepository periodeRepository;
    private final TuteurRepository tuteurRepository;
    private final AbsenceRepository absenceRepository;
    private final ReglagesVieScolaire reglages;
    private final SeuilsAbsenceService absences;
    private final ElevesPresents eleves;
    private final MessagesFamilles messages;
    private final NotificationInterneService notifications;
    private final DetenteursDroit personnel;
    private final DroitsEcole droits;
    private final SecurityService securite;
    private final AuteurCourant auteur;

    // --- Lecture ---

    /** Un enseignant ne voit que ce qu'il a signalé lui-même. */
    @Transactional(readOnly = true)
    public List<FaitDto> entre(LocalDate du, LocalDate au) {
        if (au.isBefore(du) || du.plusYears(1).isBefore(au)) {
            throw new RegleGestionException("Choisissez une période d'un an au plus.");
        }
        Utilisateur moi = auteur.utilisateur();
        boolean tout = droits.de(moi).contains(DroitEcole.DISCIPLINE_VOIR);
        return presenter(repository.findByEtablissementIdAndDateBetweenOrderByDateDescDateSaisieDesc(TenantContext.get(), du, au).stream().filter(i -> tout || i.getSaisiPar().getId().equals(moi.getId())).toList(), true);
    }

    @Transactional(readOnly = true)
    public List<FaitDto> deLEleve(UUID eleveId) {
        return presenter(repository.findByEleveIdAndEtablissementIdOrderByDateDesc(eleveId, TenantContext.get()), true);
    }

    /** Pour la famille : les faits traités et les sanctions décidées, sans le nom de qui a signalé. */
    @Transactional(readOnly = true)
    public List<FaitDto> pourLaFamille(UUID eleveId) {
        return presenter(repository.findByEleveIdAndEtablissementIdOrderByDateDesc(eleveId, TenantContext.get()).stream().filter(i -> i.getStatut() == StatutFait.TRAITE).toList(), false);
    }

    private List<FaitDto> presenter(List<IncidentDiscipline> faits, boolean ecole) {
        if (faits.isEmpty()) {
            return List.of();
        }
        Map<UUID, Inscription> classes = eleves.parEleve();
        Map<UUID, List<SanctionEleve>> sanctions = sanctionRepository.findByIncidentIdIn(faits.stream().map(IncidentDiscipline::getId).toList()).stream().collect(Collectors.groupingBy(s -> s.getIncident().getId()));
        return faits.stream().map(i -> new FaitDto(i.getId(), i.getEleve().getId(), ElevesPresents.nom(i.getEleve()), ElevesPresents.classe(classes, i.getEleve().getId()), i.getDate(), i.getType(), i.getMotif(), ecole ? i.getDescription() : null,
                i.getStatut(), ecole ? nom(i.getSaisiPar()) : null, i.getFamilleInformeeLe(), sanctions.getOrDefault(i.getId(), List.of()).stream().filter(s -> ecole || s.getDecideeLe() != null).sorted(Comparator.comparing(SanctionEleve::getDateDebut))
                .map(s -> new SanctionDto(s.getId(), s.getType(), s.getDateDebut(), s.getDateFin(), s.getDetail(), s.getDecideeLe(), ecole ? nom(s.getDecideePar()) : null, s.getFamilleInformeeLe())).toList())).toList();
    }

    private static String nom(Utilisateur u) {
        return u == null ? null : u.getPrenom() + " " + u.getNom();
    }

    // --- Le fait ---

    /** Traité tout de suite par qui gère la discipline ; sinon, il attend son examen. */
    public UUID noter(FaitSaisiDto dto) {
        Eleve e = eleveRepository.findById(dto.eleveId()).filter(x -> x.getEtablissementId().equals(TenantContext.get())).orElseThrow(() -> new ResourceNotFoundException("Élève", dto.eleveId()));
        Utilisateur moi = auteur.utilisateur();
        boolean gere = droits.de(moi).contains(DroitEcole.DISCIPLINE_GERER);
        if (!gere && !securite.enseignantAffecteAEleve(e.getId())) {
            throw new AccessDeniedException("Cet élève n'est pas dans vos classes.");
        }
        AnneeScolaire annee = eleves.annee().orElseThrow(() -> new RegleGestionException("L'école n'a pas d'année en cours."));
        Periode periode = periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId()).stream().filter(p -> !dto.date().isBefore(p.getDateDebut()) && !dto.date().isAfter(p.getDateFin())).findFirst().orElse(null);
        IncidentDiscipline i = repository.save(IncidentDiscipline.builder().eleve(e).periode(periode).date(dto.date()).type(dto.type()).motif(dto.motif().trim()).description(dto.description() == null || dto.description().isBlank() ? null : dto.description().trim())
                .saisiPar(moi).dateSaisie(LocalDateTime.now()).statut(StatutFait.A_EXAMINER).build());
        auteur.tracer("FAIT_NOTE", "IncidentDiscipline", i.getId(), null, dto.type() + ", " + ElevesPresents.nom(e) + " : " + i.getMotif());
        if (gere) {
            traiter(i, dto.informer());
        } else {
            personnel.prevenir(DroitEcole.DISCIPLINE_GERER, dto.type() == TypeFait.INCIDENT ? "Un incident à examiner" : "Une félicitation à examiner", nom(moi) + " a signalé " + ElevesPresents.nom(e) + " : " + i.getMotif(), LIEN);
        }
        return i.getId();
    }

    public void examiner(UUID id, SuiteFaitDto dto) {
        IncidentDiscipline i = fait(id);
        if (dto.statut() == StatutFait.TRAITE) {
            traiter(i, dto.informer());
        } else {
            if (!sanctionRepository.findByIncidentIdIn(List.of(id)).isEmpty()) {
                throw new RegleGestionException("Une sanction est liée à cet incident. Retirez-la d'abord.");
            }
            i.setStatut(dto.statut());
            i.setTraitePar(auteur.utilisateur());
            i.setTraiteLe(LocalDateTime.now());
        }
        auteur.tracer("FAIT_EXAMINE", "IncidentDiscipline", id, null, i.getStatut() + " : " + i.getMotif());
    }

    private void traiter(IncidentDiscipline i, boolean informer) {
        if (i.getStatut() != StatutFait.TRAITE) {
            i.setStatut(StatutFait.TRAITE);
            i.setTraitePar(auteur.utilisateur());
            i.setTraiteLe(LocalDateTime.now());
        }
        if (informer && i.getFamilleInformeeLe() == null) {
            boolean bravo = i.getType() == TypeFait.FELICITATION;
            if (ecrire(i.getEleve(), bravo ? TypeMessageFamille.FELICITATION : TypeMessageFamille.INCIDENT, bravo ? "Félicitations" : "Incident à l'école", Map.of("enfant", ElevesPresents.nom(i.getEleve()), "jour", Francs.DATE.format(i.getDate()), "motif", propre(i.getMotif())))) {
                i.setFamilleInformeeLe(LocalDateTime.now());
            }
        }
    }

    public void supprimer(UUID id) {
        IncidentDiscipline i = fait(id);
        if (sanctionRepository.findByIncidentIdIn(List.of(id)).stream().anyMatch(s -> s.getDecideeLe() != null)) {
            throw new RegleGestionException("Une sanction a été décidée pour cet incident. Retirez-la d'abord.");
        }
        repository.delete(i);
        auteur.tracer("FAIT_SUPPRIME", "IncidentDiscipline", id, i.getType() + ", " + ElevesPresents.nom(i.getEleve()) + " : " + i.getMotif(), null);
    }

    // --- La sanction ---

    /** Une mesure qui revient à la direction reste une proposition jusqu'à sa réponse. */
    public UUID sanctionner(UUID incident, SanctionSaisieDto dto) {
        IncidentDiscipline i = fait(incident);
        if (i.getType() != TypeFait.INCIDENT) {
            throw new RegleGestionException("Une félicitation n'a pas de sanction.");
        }
        if (dto.dateDebut().isBefore(i.getDate()) || dto.dateFin() != null && dto.dateFin().isBefore(dto.dateDebut())) {
            throw new RegleGestionException("Vérifiez les dates : la sanction vient après l'incident, et finit après son début.");
        }
        if (dto.type() == TypeSanction.EXCLUSION_TEMPORAIRE && dto.dateFin() == null) {
            throw new RegleGestionException("Une exclusion temporaire a une date de fin.");
        }
        Utilisateur moi = auteur.utilisateur();
        SanctionEleve s = sanctionRepository.save(SanctionEleve.builder().incident(i).type(dto.type()).dateDebut(dto.dateDebut()).dateFin(dto.dateFin()).detail(dto.detail() == null || dto.detail().isBlank() ? null : dto.detail().trim()).proposeePar(moi).build());
        boolean direction = moi.getRole() == Role.ADMINISTRATEUR;
        if (direction || !DE_LA_DIRECTION.contains(dto.type()) && !reglages.courant().isSanctionsParDirection()) {
            decider(s, dto.informer());
        } else {
            notifications.signalerALaDirection("Une sanction à valider", libelle(s) + " proposée pour " + ElevesPresents.nom(i.getEleve()) + " : " + i.getMotif(), LIEN);
        }
        auteur.tracer("SANCTION", "IncidentDiscipline", incident, null, libelle(s) + ", " + ElevesPresents.nom(i.getEleve()) + (s.getDecideeLe() == null ? ", proposée" : ", décidée"));
        return s.getId();
    }

    /** Réponse de la direction ; refusée, la proposition disparaît et reste dans le journal. */
    public void repondre(UUID id, AvisSanctionDto dto) {
        SanctionEleve s = sanction(id);
        if (s.getDecideeLe() != null) {
            throw new RegleGestionException("Cette sanction est déjà décidée.");
        }
        String texte = libelle(s) + ", " + ElevesPresents.nom(s.getIncident().getEleve());
        if (dto.accepter()) {
            decider(s, dto.informer());
        } else {
            sanctionRepository.delete(s);
        }
        if (s.getProposeePar() != null) {
            notifications.signaler(s.getProposeePar(), dto.accepter() ? "Sanction validée" : "Sanction refusée", texte + ".", LIEN, null);
        }
        auteur.tracer(dto.accepter() ? "SANCTION_VALIDEE" : "SANCTION_REFUSEE", "IncidentDiscipline", s.getIncident().getId(), null, texte);
    }

    private void decider(SanctionEleve s, boolean informer) {
        IncidentDiscipline i = s.getIncident();
        s.setDecideePar(auteur.utilisateur());
        s.setDecideeLe(LocalDateTime.now());
        traiter(i, false);
        String mesure = libelle(s).toLowerCase() + (s.getDateFin() == null || s.getDateFin().equals(s.getDateDebut()) ? " le " + Francs.DATE.format(s.getDateDebut()) : " du " + Francs.DATE.format(s.getDateDebut()) + " au " + Francs.DATE.format(s.getDateFin()));
        if (informer && ecrire(i.getEleve(), TypeMessageFamille.SANCTION, "Décision de l'école", Map.of("enfant", ElevesPresents.nom(i.getEleve()), "motif", propre(i.getMotif()), "sanction", mesure))) {
            s.setFamilleInformeeLe(LocalDateTime.now());
            i.setFamilleInformeeLe(LocalDateTime.now());
        }
    }

    public void retirer(UUID id) {
        SanctionEleve s = sanction(id);
        if (s.getDecideeLe() != null && DE_LA_DIRECTION.contains(s.getType()) && auteur.utilisateur().getRole() != Role.ADMINISTRATEUR) {
            throw new AccessDeniedException("Seule la direction retire cette sanction.");
        }
        sanctionRepository.delete(s);
        auteur.tracer("SANCTION_RETIREE", "IncidentDiscipline", s.getIncident().getId(), libelle(s) + ", " + ElevesPresents.nom(s.getIncident().getEleve()), null);
    }

    private static String libelle(SanctionEleve s) {
        return switch (s.getType()) {
            case AVERTISSEMENT -> "Avertissement";
            case RETENUE -> "Retenue";
            case EXCLUSION_TEMPORAIRE -> "Exclusion temporaire";
            case CONSEIL_DISCIPLINE -> "Conseil de discipline";
        };
    }

    private static String propre(String motif) {
        return motif.trim().replaceAll("[.!?]+$", "");
    }

    /** Vrai si au moins un responsable peut le recevoir. */
    private boolean ecrire(Eleve e, TypeMessageFamille type, String objet, Map<String, String> valeurs) {
        boolean recu = false;
        for (Tuteur t : tuteurRepository.findPourAlertes(e.getId())) {
            recu |= messages.envoyer(new Message(t, e, type, objet, valeurs, LIEN_FAMILLE, null));
        }
        return recu;
    }

    // --- Le conseil de discipline ---

    /** Élèves à examiner ; la liste ne propose aucune mesure, la décision revient au conseil (VIE-04). */
    @Transactional(readOnly = true)
    public List<ConseilDisciplineDto> conseil() {
        var periode = absences.periode().orElse(null);
        if (periode == null) {
            return List.of();
        }
        int seuil = reglages.courant().getIncidentsConseil();
        List<IncidentDiscipline> faits = repository.findByEtablissementIdAndDateBetweenOrderByDateDescDateSaisieDesc(TenantContext.get(), periode.debut(), periode.fin()).stream()
                .filter(i -> i.getType() == TypeFait.INCIDENT && i.getStatut() != StatutFait.CLASSE).toList();
        if (faits.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<SanctionEleve>> sanctions = sanctionRepository.findByIncidentIdIn(faits.stream().map(IncidentDiscipline::getId).toList()).stream().collect(Collectors.groupingBy(s -> s.getIncident().getEleve().getId()));
        Map<UUID, Long> manquees = absenceRepository.compterNonJustifiees(TenantContext.get(), periode.debut(), periode.fin()).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> ((Number) l[1]).longValue()));
        Map<UUID, Inscription> presents = eleves.parEleve();
        List<ConseilDisciplineDto> liste = new ArrayList<>();
        faits.stream().collect(Collectors.groupingBy(i -> i.getEleve().getId())).forEach((eleve, siens) -> {
            if (!presents.containsKey(eleve) || presents.get(eleve).getEleve().getStatutScolarite() == StatutScolarite.SORTI) {
                return;
            }
            long traites = siens.stream().filter(i -> i.getStatut() == StatutFait.TRAITE).count();
            List<SanctionEleve> mesures = sanctions.getOrDefault(eleve, List.of());
            List<String> raisons = new ArrayList<>();
            if (traites >= seuil) {
                raisons.add(traites + (traites > 1 ? " incidents" : " incident") + " sur la période");
            }
            if (mesures.stream().anyMatch(s -> s.getType() == TypeSanction.CONSEIL_DISCIPLINE)) {
                raisons.add("renvoyé devant le conseil");
            }
            if (mesures.stream().filter(s -> s.getType() == TypeSanction.EXCLUSION_TEMPORAIRE).count() > 1) {
                raisons.add("plusieurs exclusions temporaires");
            }
            if (!raisons.isEmpty()) {
                liste.add(new ConseilDisciplineDto(eleve, ElevesPresents.nom(siens.get(0).getEleve()), ElevesPresents.classe(presents, eleve), traites, manquees.getOrDefault(eleve, 0L),
                        mesures.stream().map(s -> libelle(s) + (s.getDecideeLe() == null ? " (proposée)" : "")).toList(), raisons));
            }
        });
        liste.sort(Comparator.comparing(ConseilDisciplineDto::classe).thenComparing(ConseilDisciplineDto::eleve));
        return liste;
    }

    @Transactional(readOnly = true)
    public byte[] conseilExcel() {
        List<ConseilDisciplineDto> liste = conseil();
        if (liste.isEmpty()) {
            throw new RegleGestionException("Aucun élève à examiner.");
        }
        return ClasseurSimple.generer("Conseil de discipline", List.of("Élève", "Classe", "Incidents", "Absences non justifiées", "Sanctions", "Pourquoi"),
                liste.stream().map(c -> List.of(c.eleve(), c.classe(), c.incidents(), c.absences(), String.join(", ", c.sanctions()), String.join(", ", c.raisons()))).toList());
    }

    private IncidentDiscipline fait(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Incident", id));
    }

    private SanctionEleve sanction(UUID id) {
        return sanctionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Sanction", id));
    }
}
