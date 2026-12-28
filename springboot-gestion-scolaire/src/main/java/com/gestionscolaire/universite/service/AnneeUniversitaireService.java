package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AnneeScolaireService;
import com.gestionscolaire.universite.model.AnneeUniversitaire;
import com.gestionscolaire.universite.model.EtatAnnee;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.Groupe;
import com.gestionscolaire.universite.model.PeriodeUniversitaire;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.StatutMaquette;
import com.gestionscolaire.universite.model.Tarif;
import com.gestionscolaire.universite.model.TypePeriode;
import com.gestionscolaire.universite.repository.AnneeUniversitaireRepository;
import com.gestionscolaire.universite.repository.CampagneRepository;
import com.gestionscolaire.universite.repository.FormationRepository;
import com.gestionscolaire.universite.repository.GroupeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.PeriodeUniversitaireRepository;
import com.gestionscolaire.universite.repository.ReglageFinanceRepository;
import com.gestionscolaire.universite.repository.TarifRepository;
import com.gestionscolaire.universite.web.ScolariteDto.AnneeDetailDto;
import com.gestionscolaire.universite.web.ScolariteDto.AnneeDto;
import com.gestionscolaire.universite.web.ScolariteDto.AnneeSaisieDto;
import com.gestionscolaire.universite.web.ScolariteDto.CalendrierDto;
import com.gestionscolaire.universite.web.ScolariteDto.PeriodeDto;
import com.gestionscolaire.universite.web.ScolariteDto.TarifDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Années académiques, calendrier, contrôle avant ouverture et tarifs (EF-STR-02, 03, 04, 09, PR-04). */
@Service
@RequiredArgsConstructor
@Transactional
public class AnneeUniversitaireService {

    private static final Pattern LIBELLE = Pattern.compile("(\\d{4})-(\\d{4})");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int DUREE_MIN_JOURS = 180;

    private final AnneeScolaireService anneeScolaireService;
    private final AnneeScolaireRepository anneeScolaireRepository;
    private final AnneeUniversitaireRepository etatRepository;
    private final PeriodeUniversitaireRepository periodeRepository;
    private final TarifRepository tarifRepository;
    private final ReglageFinanceRepository reglageFinanceRepository;
    private final GroupeRepository groupeRepository;
    private final CampagneRepository campagneRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final FormationRepository formationRepository;
    private final MaquetteRepository maquetteRepository;
    private final StructureService structureService;
    private final ContexteUniversite contexte;

    // --- Années ---

    @Transactional(readOnly = true)
    public List<AnneeDto> lister() {
        Map<UUID, EtatAnnee> etats = etatRepository.findByEtablissementId(TenantContext.get()).stream()
                .collect(Collectors.toMap(AnneeUniversitaire::getAnneeId, AnneeUniversitaire::getEtat));
        return anneeScolaireRepository.findByEtablissementId(TenantContext.get()).stream()
                .sorted(Comparator.comparing(AnneeScolaire::getLibelle).reversed())
                .map(a -> toDto(a, etats.getOrDefault(a.getId(), EtatAnnee.PREPARATION))).toList();
    }

    public AnneeDetailDto creer(AnneeSaisieDto dto) {
        verifierLibelleLibre(dto.libelle().trim(), null);
        verifierDates(dto);
        AnneeScolaire annee = anneeScolaireRepository.save(AnneeScolaire.builder().libelle(dto.libelle().trim())
                .dateDebut(dto.dateDebut()).dateFin(dto.dateFin()).statut(StatutAnneeScolaire.ARCHIVEE).build());
        changerEtat(annee.getId(), EtatAnnee.PREPARATION);
        contexte.tracer("CREATION_ANNEE", "AnneeScolaire", annee.getId(), null, decrire(annee));
        return detail(annee.getId());
    }

    /** Avant l'ouverture, un calendrier qui déborde n'empêche pas de corriger les dates : ses périodes sont signalées dans les manques. */
    public AnneeDetailDto modifier(UUID id, AnneeSaisieDto dto) {
        AnneeScolaire annee = nonCloturee(id);
        String avant = decrire(annee);
        verifierLibelleLibre(dto.libelle().trim(), id);
        verifierDates(dto);
        boolean ouverte = etat(id) == EtatAnnee.OUVERTE;
        if (ouverte && dto.dateDebut().isAfter(LocalDate.now())) {
            throw new RegleGestionException("Cette année est ouverte : son début ne peut pas être dans le futur.");
        }
        List<String> horsAnnee = periodesHorsAnnee(calendriers(id), dto.dateDebut(), dto.dateFin());
        if (ouverte && !horsAnnee.isEmpty()) {
            throw new RegleGestionException("Cette année est ouverte. Modifiez d'abord son calendrier, qui sort de ces dates : "
                    + String.join(" ; ", horsAnnee) + ".");
        }
        annee.setLibelle(dto.libelle().trim());
        annee.setDateDebut(dto.dateDebut());
        annee.setDateFin(dto.dateFin());
        contexte.tracer("MODIFICATION_ANNEE", "AnneeScolaire", id, avant, decrire(annee));
        return detail(id);
    }

    public void supprimer(UUID id) {
        AnneeScolaire annee = annee(id);
        if (etat(id) != EtatAnnee.PREPARATION || annee.getStatut() == StatutAnneeScolaire.ACTIVE) {
            throw new RegleGestionException("Seule une année en préparation, qui n'est pas l'année courante, peut être supprimée.");
        }
        if (campagneRepository.existsByAnneeId(id) || !tarifRepository.findByAnneeIdAndRemplaceLeIsNull(id).isEmpty()
                || !groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(id).isEmpty()) {
            throw new RegleGestionException("L'année " + annee.getLibelle()
                    + " a déjà des tarifs, des groupes ou des campagnes : elle ne peut pas être supprimée.");
        }
        etatRepository.deleteById(id);
        periodeRepository.deleteAll(periodeRepository.findByAnneeId(id));
        periodeRepository.flush();
        anneeScolaireService.deleteById(id);
        contexte.tracer("SUPPRESSION_ANNEE", "AnneeScolaire", id, decrire(annee), null);
    }

    /** Année affichée par défaut dans les écrans communs (enseignants, emploi du temps...). */
    public AnneeDetailDto definirCourante(UUID id) {
        if (etat(annee(id).getId()) != EtatAnnee.OUVERTE) {
            throw new RegleGestionException("Ouvrez d'abord cette année.");
        }
        anneeScolaireService.activer(id);
        return detail(id);
    }

    /** Une année clôturée qui a des points à corriger repasse en préparation : elle ne se modifierait pas autrement. */
    public AnneeDetailDto ouvrir(UUID id) {
        AnneeScolaire annee = annee(id);
        if (etat(id) == EtatAnnee.OUVERTE) {
            throw new RegleGestionException("L'année " + annee.getLibelle() + " est déjà ouverte.");
        }
        List<String> manques = manques(id);
        if (!manques.isEmpty() && etat(id) == EtatAnnee.CLOTUREE) {
            changerEtat(id, EtatAnnee.PREPARATION);
            contexte.tracer("REPRISE_ANNEE", "AnneeScolaire", id, null, decrire(annee));
            return detail(id);
        }
        if (!manques.isEmpty()) {
            throw new RegleGestionException("L'année ne peut pas encore être ouverte. " + String.join(" ", manques));
        }
        changerEtat(id, EtatAnnee.OUVERTE);
        if (anneeScolaireRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, TenantContext.get()).isEmpty()) {
            anneeScolaireService.activer(id);
        }
        contexte.tracer("OUVERTURE_ANNEE", "AnneeScolaire", id, null, decrire(annee));
        return detail(id);
    }

    public AnneeDetailDto cloturer(UUID id) {
        AnneeScolaire annee = ouverte(id);
        long enAttente = inscriptionRepository.findByAnneeIdOrderByDateInscriptionDesc(id).stream()
                .filter(i -> i.getStatut() == StatutInscription.EN_ATTENTE).count();
        if (enAttente > 0) {
            throw new RegleGestionException(enAttente + " inscription(s) en attente : validez-les ou annulez-les avant de clôturer.");
        }
        changerEtat(id, EtatAnnee.CLOTUREE);
        contexte.tracer("CLOTURE_ANNEE", "AnneeScolaire", id, null, decrire(annee));
        return detail(id);
    }

    @Transactional(readOnly = true)
    public AnneeDetailDto detail(UUID id) {
        AnneeScolaire annee = annee(id);
        List<CalendrierDto> visibles = calendriers(id).stream().filter(c -> c.formationId() == null || contexte.perimetre().contient(c.formationId())).toList();
        return new AnneeDetailDto(toDto(annee, etat(id)), visibles, manques(id), avertissements(id));
    }

    // --- Calendrier ---

    /** Remplace tout le calendrier commun, ou celui de la formation donnée. */
    public AnneeDetailDto enregistrerCalendrier(UUID anneeId, UUID formationId, List<PeriodeDto> periodes) {
        AnneeScolaire annee = nonCloturee(anneeId);
        String cible = formationId == null ? "commun" : structureService.formation(formationId).getCode();
        verifierCalendrier(annee, periodes);
        remplacerCalendrier(anneeId, formationId, periodes);
        contexte.tracer("MODIFICATION_CALENDRIER", "AnneeScolaire", anneeId, null, "calendrier " + cible + " : " + periodes);
        return detail(anneeId);
    }

    /** La formation suit de nouveau le calendrier commun. */
    public AnneeDetailDto supprimerCalendrier(UUID anneeId, UUID formationId) {
        nonCloturee(anneeId);
        Formation formation = structureService.formation(formationId);
        remplacerCalendrier(anneeId, formationId, List.of());
        contexte.tracer("SUPPRESSION_CALENDRIER", "AnneeScolaire", anneeId, "calendrier " + formation.getCode(), null);
        return detail(anneeId);
    }

    private void remplacerCalendrier(UUID anneeId, UUID formationId, List<PeriodeDto> periodes) {
        periodeRepository.deleteAll(periodeRepository.findByAnneeId(anneeId).stream()
                .filter(p -> Objects.equals(p.getFormationId(), formationId)).toList());
        periodeRepository.flush();
        periodeRepository.saveAllAndFlush(periodes.stream().map(p -> PeriodeUniversitaire.builder().anneeId(anneeId)
                .formationId(formationId).semestre(p.semestre()).type(p.type()).debut(p.debut()).fin(p.fin()).build()).toList());
    }

    private static void verifierCalendrier(AnneeScolaire annee, List<PeriodeDto> periodes) {
        Map<Integer, Map<TypePeriode, PeriodeDto>> parSemestre = periodes.stream().collect(Collectors.groupingBy(
                PeriodeDto::semestre, Collectors.toMap(PeriodeDto::type, p -> p, (a, b) -> {
                    throw new RegleGestionException("Une même période est donnée deux fois.");
                }, () -> new EnumMap<>(TypePeriode.class))));
        for (PeriodeDto p : periodes) {
            if (p.fin().isBefore(p.debut())) {
                throw new RegleGestionException(nom(p) + " : la fin précède le début.");
            }
            if (p.debut().isBefore(annee.getDateDebut()) || p.fin().isAfter(annee.getDateFin())) {
                throw new RegleGestionException(nom(p) + " : les dates sortent de l'année " + annee.getLibelle() + ".");
            }
        }
        for (Map<TypePeriode, PeriodeDto> semestre : parSemestre.values()) {
            PeriodeDto precedente = null;
            for (PeriodeDto p : semestre.values()) { // dans l'ordre cours, session normale, rattrapage
                if (precedente != null && !p.debut().isAfter(precedente.fin())) {
                    throw new RegleGestionException(nom(p) + " : commence avant la fin de « " + nom(precedente) + " ».");
                }
                precedente = p;
            }
        }
        LocalDate debutUn = debutCours(parSemestre.get(1));
        LocalDate debutDeux = debutCours(parSemestre.get(2));
        if (debutUn != null && debutDeux != null && !debutDeux.isAfter(debutUn)) {
            throw new RegleGestionException("Le deuxième semestre commence avant le premier.");
        }
    }

    private static List<String> periodesHorsAnnee(List<CalendrierDto> calendriers, LocalDate debut, LocalDate fin) {
        return calendriers.stream().flatMap(c -> c.periodes().stream()
                .filter(p -> p.debut().isBefore(debut) || p.fin().isAfter(fin))
                .map(p -> cible(c) + ", " + nom(p).toLowerCase() + " (du " + p.debut().format(DATE) + " au " + p.fin().format(DATE) + ")")).toList();
    }

    private static String cible(CalendrierDto calendrier) {
        return calendrier.formationId() == null ? "Calendrier commun" : "Calendrier de « " + calendrier.formationIntitule() + " »";
    }

    private static LocalDate debutCours(Map<TypePeriode, PeriodeDto> semestre) {
        PeriodeDto cours = semestre == null ? null : semestre.get(TypePeriode.COURS);
        return cours == null ? null : cours.debut();
    }

    private static String nom(PeriodeDto p) {
        return switch (p.type()) {
            case COURS -> "Cours du semestre ";
            case SESSION_NORMALE -> "Session normale du semestre ";
            case RATTRAPAGE -> "Rattrapage du semestre ";
        } + p.semestre();
    }

    private List<CalendrierDto> calendriers(UUID anneeId) {
        Map<UUID, String> formations = formationRepository.findByEtablissementIdOrderByCode(TenantContext.get()).stream()
                .collect(Collectors.toMap(Formation::getId, Formation::getIntitule));
        List<PeriodeUniversitaire> toutes = periodeRepository.findByAnneeId(anneeId);
        List<CalendrierDto> calendriers = new ArrayList<>();
        calendriers.add(new CalendrierDto(null, null, periodes(toutes, null)));
        toutes.stream().map(PeriodeUniversitaire::getFormationId).filter(Objects::nonNull).distinct()
                .map(f -> new CalendrierDto(f, formations.get(f), periodes(toutes, f)))
                .sorted(Comparator.comparing(CalendrierDto::formationIntitule)).forEach(calendriers::add);
        return calendriers;
    }

    private static List<PeriodeDto> periodes(List<PeriodeUniversitaire> toutes, UUID formationId) {
        return toutes.stream().filter(p -> Objects.equals(p.getFormationId(), formationId))
                .sorted(Comparator.comparingInt(PeriodeUniversitaire::getSemestre).thenComparing(PeriodeUniversitaire::getType))
                .map(p -> new PeriodeDto(p.getSemestre(), p.getType(), p.getDebut(), p.getFin())).toList();
    }

    // --- Contrôle avant ouverture (PR-04) ---

    private List<String> manques(UUID anneeId) {
        List<String> manques = new ArrayList<>();
        AnneeScolaire annee = annee(anneeId);
        if (annee.getDateDebut().isAfter(LocalDate.now())) {
            manques.add("L'année commence le " + annee.getDateDebut().format(DATE) + " : elle ne s'ouvre pas avant cette date.");
        }
        if (depasseDouzeMois(annee.getDateDebut(), annee.getDateFin())) {
            manques.add("L'année dure plus de douze mois : corrigez ses dates.");
        }
        List<CalendrierDto> calendriers = calendriers(anneeId);
        periodesHorsAnnee(calendriers, annee.getDateDebut(), annee.getDateFin())
                .forEach(p -> manques.add(p + " : hors de l'année, à corriger dans le calendrier."));
        for (CalendrierDto calendrier : calendriers) {
            String cible = cible(calendrier);
            for (int semestre = 1; semestre <= 2; semestre++) {
                for (TypePeriode type : List.of(TypePeriode.COURS, TypePeriode.SESSION_NORMALE)) {
                    int numero = semestre;
                    if (calendrier.periodes().stream().noneMatch(p -> p.semestre() == numero && p.type() == type)) {
                        manques.add(cible + " : " + (type == TypePeriode.COURS ? "dates du semestre " : "session normale du semestre ")
                                + semestre + " à saisir.");
                    }
                }
            }
        }
        return manques;
    }

    private List<String> avertissements(UUID anneeId) {
        UUID etablissementId = TenantContext.get();
        List<String> avertissements = new ArrayList<>();
        List<Formation> formations = formationRepository.findByEtablissementIdOrderByCode(etablissementId).stream()
                .filter(f -> !f.isArchivee()).toList();
        if (formations.isEmpty()) {
            avertissements.add("Aucune formation créée.");
        }
        Set<UUID> avecMaquette = maquetteRepository.findByEtablissementIdOrderByVersionDesc(etablissementId).stream()
                .filter(m -> m.getStatut() == StatutMaquette.VALIDEE).map(m -> m.getFormationId()).collect(Collectors.toSet());
        Map<UUID, Long> tarifs = tarifRepository.findByAnneeIdAndRemplaceLeIsNull(anneeId).stream()
                .filter(t -> t.getStatut().equals(Tarif.NORMAL)).collect(Collectors.groupingBy(Tarif::getFormationId, Collectors.counting()));
        for (Formation f : formations) {
            if (!avecMaquette.contains(f.getId())) {
                avertissements.add("« " + f.getIntitule() + " » : aucune maquette validée (contenu et règles d'évaluation).");
            }
            long manquants = StructureService.niveaux(f) - tarifs.getOrDefault(f.getId(), 0L);
            if (manquants > 0) {
                avertissements.add("« " + f.getIntitule() + " » : frais d'inscription à fixer pour " + manquants + " niveau(x).");
            }
        }
        return avertissements;
    }

    // --- Tarifs ---

    @Transactional(readOnly = true)
    public List<TarifDto> tarifs(UUID anneeId) {
        annee(anneeId);
        return contexte.perimetre().parFormation(tarifRepository.findByAnneeIdAndRemplaceLeIsNull(anneeId), Tarif::getFormationId).stream()
                .map(t -> new TarifDto(t.getFormationId(), t.getNiveau(), t.getMontant(), t.getMinimum(), t.getStatut())).toList();
    }

    public TarifDto enregistrerTarif(UUID anneeId, TarifDto dto) {
        nonCloturee(anneeId);
        Formation formation = structureService.formation(dto.formationId());
        StructureService.verifierNiveau(formation, dto.niveau());
        if (dto.minimum() > dto.montant()) {
            throw new RegleGestionException("Le minimum à verser dépasse le montant des frais.");
        }
        String statut = dto.statut() == null || dto.statut().isBlank() ? Tarif.NORMAL : dto.statut().trim();
        if (!statut.equals(Tarif.NORMAL) && reglageFinanceRepository.findById(TenantContext.get()).filter(r -> r.listeStatuts().contains(statut)).isEmpty()) {
            throw new RegleGestionException("Le statut « " + statut + " » n'est pas dans les réglages des finances.");
        }
        Tarif actuel = tarifRepository.findByAnneeIdAndFormationIdAndNiveauAndStatutAndRemplaceLeIsNull(anneeId, dto.formationId(), dto.niveau(), statut).orElse(null);
        String avant = actuel == null ? null : actuel.getMontant() + " (minimum " + actuel.getMinimum() + ")";
        if (actuel != null && inscriptionRepository.existsByAnneeIdAndFormationIdAndNiveauAndStatutTarif(anneeId, dto.formationId(), dto.niveau(), statut)) {
            // Cette ligne a servi à calculer des frais : elle reste telle quelle, et une nouvelle la remplace.
            actuel.setRemplaceLe(LocalDateTime.now());
            tarifRepository.saveAndFlush(actuel);
            actuel = null;
        }
        Tarif tarif = actuel != null ? actuel : Tarif.builder().anneeId(anneeId).formationId(dto.formationId()).niveau(dto.niveau()).statut(statut).build();
        tarif.setMontant(dto.montant());
        tarif.setMinimum(dto.minimum());
        tarif = tarifRepository.save(tarif);
        contexte.tracer("TARIF_INSCRIPTION", "Tarif", tarif.getId(), avant, formation.getCode() + " année " + dto.niveau() + " " + statut
                + " : " + dto.montant() + " (minimum " + dto.minimum() + ")");
        return dto;
    }

    /** Reprend les tarifs et les groupes (sans étudiants) d'une autre année, sans toucher à ce qui existe déjà. */
    public AnneeDetailDto reconduire(UUID anneeId, UUID sourceId) {
        AnneeScolaire annee = nonCloturee(anneeId);
        AnneeScolaire source = annee(sourceId);
        if (anneeId.equals(sourceId)) {
            throw new RegleGestionException("Choisissez une autre année.");
        }
        Set<UUID> actives = formationRepository.findByEtablissementIdOrderByCode(TenantContext.get()).stream()
                .filter(f -> !f.isArchivee()).map(Formation::getId).collect(Collectors.toSet());
        for (Tarif t : tarifRepository.findByAnneeIdAndRemplaceLeIsNull(sourceId)) {
            if (actives.contains(t.getFormationId())
                    && tarifRepository.findByAnneeIdAndFormationIdAndNiveauAndStatutAndRemplaceLeIsNull(anneeId, t.getFormationId(), t.getNiveau(), t.getStatut()).isEmpty()) {
                tarifRepository.save(Tarif.builder().anneeId(anneeId).formationId(t.getFormationId())
                        .niveau(t.getNiveau()).statut(t.getStatut()).montant(t.getMontant()).minimum(t.getMinimum()).build());
            }
        }
        for (Groupe g : groupeRepository.findByAnneeIdOrderByFormationIdAscSemestreAscTypeAscCodeAsc(sourceId)) {
            if (actives.contains(g.getFormationId()) && !groupeRepository.existsByAnneeIdAndFormationIdAndSemestreAndTypeAndCodeIgnoreCase(
                    anneeId, g.getFormationId(), g.getSemestre(), g.getType(), g.getCode())) {
                groupeRepository.save(Groupe.builder().anneeId(anneeId).formationId(g.getFormationId())
                        .semestre(g.getSemestre()).type(g.getType()).code(g.getCode()).capacite(g.getCapacite()).build());
            }
        }
        contexte.tracer("RECONDUCTION_ANNEE", "AnneeScolaire", anneeId, null,
                "tarifs et groupes de " + source.getLibelle() + " vers " + annee.getLibelle());
        return detail(anneeId);
    }

    // --- Accès partagé avec les autres services ---

    AnneeScolaire annee(UUID id) {
        return anneeScolaireService.findById(id);
    }

    AnneeScolaire ouverte(UUID id) {
        AnneeScolaire annee = annee(id);
        if (etat(id) != EtatAnnee.OUVERTE) {
            throw new RegleGestionException("L'année " + annee.getLibelle() + " n'est pas ouverte.");
        }
        return annee;
    }

    AnneeScolaire nonCloturee(UUID id) {
        AnneeScolaire annee = annee(id);
        if (etat(id) == EtatAnnee.CLOTUREE) {
            throw new RegleGestionException("L'année " + annee.getLibelle() + " est clôturée.");
        }
        return annee;
    }

    boolean estOuverte(UUID id) {
        return etat(id) == EtatAnnee.OUVERTE;
    }

    boolean estCloturee(UUID id) {
        return etat(id) == EtatAnnee.CLOTUREE;
    }

    private EtatAnnee etat(UUID anneeId) {
        return etatRepository.findById(anneeId).map(AnneeUniversitaire::getEtat).orElse(EtatAnnee.PREPARATION);
    }

    private void changerEtat(UUID anneeId, EtatAnnee etat) {
        AnneeUniversitaire ligne = etatRepository.findById(anneeId)
                .orElseGet(() -> AnneeUniversitaire.builder().anneeId(anneeId).build());
        ligne.setEtat(etat);
        etatRepository.save(ligne);
    }

    private void verifierLibelleLibre(String libelle, UUID anneeId) {
        if (anneeScolaireRepository.findByEtablissementId(TenantContext.get()).stream()
                .anyMatch(a -> a.getLibelle().equals(libelle) && !a.getId().equals(anneeId))) {
            throw new RegleGestionException("L'année " + libelle + " existe déjà.");
        }
    }

    private static void verifierDates(AnneeSaisieDto dto) {
        Matcher m = LIBELLE.matcher(dto.libelle().trim());
        if (!m.matches() || Integer.parseInt(m.group(2)) != Integer.parseInt(m.group(1)) + 1) {
            throw new RegleGestionException("Le libellé doit être de la forme 2026-2027.");
        }
        if (ChronoUnit.DAYS.between(dto.dateDebut(), dto.dateFin()) < DUREE_MIN_JOURS || depasseDouzeMois(dto.dateDebut(), dto.dateFin())) {
            throw new RegleGestionException("Une année académique dure entre six et douze mois : la fin se place au plus tard le "
                    + dto.dateDebut().plusYears(1).minusDays(1).format(DATE) + ".");
        }
        if (dto.dateDebut().getYear() < Integer.parseInt(m.group(1)) || dto.dateFin().getYear() > Integer.parseInt(m.group(2))) {
            throw new RegleGestionException("L'année " + dto.libelle().trim() + " se place entre le 01/01/" + m.group(1) + " et le 31/12/" + m.group(2) + ".");
        }
    }

    private static boolean depasseDouzeMois(LocalDate debut, LocalDate fin) {
        return !fin.isBefore(debut.plusYears(1));
    }

    private static String decrire(AnneeScolaire a) {
        return a.getLibelle() + " du " + a.getDateDebut() + " au " + a.getDateFin();
    }

    private static AnneeDto toDto(AnneeScolaire a, EtatAnnee etat) {
        return new AnneeDto(a.getId(), a.getLibelle(), a.getDateDebut(), a.getDateFin(), etat,
                a.getStatut() == StatutAnneeScolaire.ACTIVE);
    }
}
