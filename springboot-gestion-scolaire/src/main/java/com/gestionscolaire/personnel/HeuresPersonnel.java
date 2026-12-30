package com.gestionscolaire.personnel;

import com.gestionscolaire.acces.DetenteursDroit;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.dto.PersonnelDtos.*;
import com.gestionscolaire.edt.RemplacementService;
import com.gestionscolaire.edt.RemplacementService.Occupation;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.AppelClasse;
import com.gestionscolaire.model.CreneauEdt;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.HeureEffectuee;
import com.gestionscolaire.model.enums.DemiJournee;
import com.gestionscolaire.model.enums.StatutAppelClasse;
import com.gestionscolaire.model.enums.StatutHeure;
import com.gestionscolaire.model.enums.TypePersonnel;
import com.gestionscolaire.repository.AppelClasseRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.HeureEffectueeRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Heures faites, tirées de l'emploi du temps réel et des appels : un cours sans appel n'est pas compté (PER-02, PER-03).
 * Une heure validée ne change plus, même si l'emploi du temps ou l'appel sont corrigés ensuite.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class HeuresPersonnel {

    static final DateTimeFormatter MOIS = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH);
    private static final String LIEN = "/ecole/personnel";

    private final HeureEffectueeRepository repository;
    private final AppelClasseRepository appelRepository;
    private final EnseignantRepository enseignantRepository;
    private final RemplacementService emplois;
    private final NotificationInterneService notifications;
    private final DetenteursDroit personnel;
    private final AuteurCourant auteur;

    static YearMonth mois(String texte) {
        try {
            return YearMonth.parse(texte);
        } catch (DateTimeParseException e) {
            throw new RegleGestionException("Choisissez un mois.");
        }
    }

    // --- Relevé ---

    /** Met à jour les heures à valider de ces jours ; un appel fait sans internet peut arriver plus tard. */
    public void relever(LocalDate du, LocalDate au) {
        LocalDate fin = au.isAfter(LocalDate.now()) ? LocalDate.now() : au;
        if (fin.isBefore(du)) {
            return;
        }
        Map<LocalDate, List<AppelClasse>> appels = appelRepository.findByEtablissementIdAndDateBetween(TenantContext.get(), du, fin).stream().filter(a -> a.getStatut() == StatutAppelClasse.FAIT).collect(Collectors.groupingBy(AppelClasse::getDate));
        Map<String, HeureEffectuee> connues = repository.findByEtablissementIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(TenantContext.get(), du, fin).stream()
                .collect(Collectors.toMap(h -> cle(h.getEnseignant(), h.getDateCours(), h.getHeureDebut()), h -> h));
        Set<String> vues = new HashSet<>();
        appels.forEach((jour, faits) -> {
            for (List<Occupation> cours : parCours(emplois.occupations(jour))) {
                Occupation o = cours.get(0);
                AppelClasse appel = cours.stream().map(k -> preuve(k, faits)).filter(Objects::nonNull).findFirst().orElse(null);
                if (appel == null) {
                    continue;
                }
                String cle = cle(o.enseignant(), jour, o.heure().debut());
                vues.add(cle);
                HeureEffectuee h = connues.computeIfAbsent(cle, k -> HeureEffectuee.builder().enseignant(o.enseignant()).dateCours(jour).heureDebut(o.heure().debut()).build());
                if (h.getStatut() != StatutHeure.A_VALIDER || h.isAjoutee()) {
                    continue;
                }
                h.setAppel(appel);
                h.setHeureFin(o.heure().fin());
                h.setDureeHeures(duree(o.heure().debut(), o.heure().fin()));
                h.setCours(ecrire(cours));
                h.setRemplacement(!o.enseignant().getId().equals(o.creneau().getEnseignant().getId()));
                repository.save(h);
            }
        });
        // L'appel a été repris par un autre, ou le cours déplacé : l'heure n'est plus la sienne.
        repository.deleteAll(connues.entrySet().stream().filter(e -> !vues.contains(e.getKey())).map(Map.Entry::getValue).filter(h -> h.getId() != null && h.getStatut() == StatutHeure.A_VALIDER && !h.isAjoutee()).toList());
    }

    private static String cle(Enseignant e, LocalDate jour, LocalTime debut) {
        return e.getId() + "/" + jour + "/" + debut;
    }

    /** Des classes réunies font un seul cours. */
    private static Collection<List<Occupation>> parCours(List<Occupation> occupations) {
        return occupations.stream().collect(Collectors.groupingBy(o -> o.enseignant().getId() + "/" + o.heure().debut(), LinkedHashMap::new, Collectors.toList())).values();
    }

    private static AppelClasse preuve(Occupation o, List<AppelClasse> faits) {
        return faits.stream().filter(a -> a.getCreneau() != null ? a.getCreneau().getId().equals(o.creneau().getId())
                : a.getClasse().getId().equals(o.creneau().getClasse().getId()) && a.getDemiJournee() == DemiJournee.de(o.heure().debut())).findFirst().orElse(null);
    }

    private static String ecrire(List<Occupation> cours) {
        String texte = cours.stream().map(Occupation::creneau).map(CreneauEdt::getClasse).map(c -> c.getNom()).distinct().sorted().collect(Collectors.joining(" + ")) + ", " + cours.get(0).creneau().getMatiere().getLibelle();
        return texte.length() > 255 ? texte.substring(0, 255) : texte;
    }

    private static BigDecimal duree(LocalTime debut, LocalTime fin) {
        return BigDecimal.valueOf(Duration.between(debut, fin).toMinutes()).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    public List<MoisEnseignantDto> relever(String mois) {
        YearMonth m = mois(mois);
        relever(m.atDay(1), m.atEndOfMonth());
        repository.flush();
        return duMois(mois);
    }

    // --- Lecture ---

    @Transactional(readOnly = true)
    public List<MoisEnseignantDto> duMois(String mois) {
        YearMonth m = mois(mois);
        Map<UUID, List<HeureEffectuee>> parEnseignant = repository.findByEtablissementIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(TenantContext.get(), m.atDay(1), m.atEndOfMonth()).stream()
                .collect(Collectors.groupingBy(h -> h.getEnseignant().getId()));
        return parEnseignant.values().stream().map(heures -> {
            Enseignant e = heures.get(0).getEnseignant();
            return new MoisEnseignantDto(e.getId(), ContratsPersonnel.nom(e), e.getTypePersonnel(), total(heures, StatutHeure.A_VALIDER), total(heures, StatutHeure.VALIDEE), total(heures, StatutHeure.CONTESTEE));
        }).sorted(Comparator.comparing((MoisEnseignantDto e) -> e.type() != TypePersonnel.VACATAIRE).thenComparing(MoisEnseignantDto::enseignant, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private static BigDecimal total(List<HeureEffectuee> heures, StatutHeure statut) {
        return heures.stream().filter(h -> h.getStatut() == statut).map(HeureEffectuee::getDureeHeures).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Les heures d'un enseignant, et ses cours passés dont l'appel manque. */
    @Transactional(readOnly = true)
    public DetailHeuresDto detail(UUID enseignantId, String mois) {
        Enseignant e = enseignant(enseignantId);
        YearMonth m = mois(mois);
        List<HeureEffectuee> heures = repository.findByEnseignantIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(e.getId(), m.atDay(1), m.atEndOfMonth());
        Set<String> connues = heures.stream().map(h -> cle(e, h.getDateCours(), h.getHeureDebut())).collect(Collectors.toSet());
        List<CoursSansAppelDto> sansAppel = new ArrayList<>();
        LocalDate hier = LocalDate.now().minusDays(1), fin = m.atEndOfMonth().isAfter(hier) ? hier : m.atEndOfMonth();
        Map<LocalDate, List<AppelClasse>> appels = fin.isBefore(m.atDay(1)) ? Map.of() : appelRepository.findByEtablissementIdAndDateBetween(TenantContext.get(), m.atDay(1), fin).stream()
                .filter(a -> a.getStatut() == StatutAppelClasse.FAIT).collect(Collectors.groupingBy(AppelClasse::getDate));
        for (LocalDate jour = m.atDay(1); !jour.isAfter(fin); jour = jour.plusDays(1)) {
            for (List<Occupation> cours : parCours(emplois.duJour(e.getId(), jour))) {
                Occupation o = cours.get(0);
                List<AppelClasse> faits = appels.getOrDefault(jour, List.of());
                if (!connues.contains(cle(e, jour, o.heure().debut())) && cours.stream().allMatch(k -> preuve(k, faits) == null)) {
                    sansAppel.add(new CoursSansAppelDto(jour, o.heure().debut(), o.heure().fin(), ecrire(cours)));
                }
            }
        }
        return new DetailHeuresDto(heures.stream().map(HeuresPersonnel::presenter).toList(), sansAppel);
    }

    private static HeureDto presenter(HeureEffectuee h) {
        return new HeureDto(h.getId(), h.getDateCours(), h.getHeureDebut(), h.getHeureFin(), h.getDureeHeures(), h.getCours(), h.isRemplacement(), h.isAjoutee(), h.getStatut(), h.getMotif());
    }

    // --- Décisions ---

    /** Un cours fait sans appel, par exemple un jour de panne. */
    public void ajouter(HeureSaisieDto dto) {
        if (!dto.fin().isAfter(dto.debut())) {
            throw new RegleGestionException("L'heure de fin doit être après l'heure de début.");
        }
        Enseignant e = enseignant(dto.enseignantId());
        if (repository.findByEnseignantIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(e.getId(), dto.date(), dto.date()).stream().anyMatch(h -> h.getHeureDebut().isBefore(dto.fin()) && dto.debut().isBefore(h.getHeureFin()))) {
            throw new RegleGestionException(ContratsPersonnel.nom(e) + " a déjà une heure comptée à ce moment.");
        }
        HeureEffectuee h = repository.save(HeureEffectuee.builder().enseignant(e).dateCours(dto.date()).heureDebut(dto.debut()).heureFin(dto.fin()).dureeHeures(duree(dto.debut(), dto.fin())).cours(dto.cours().trim()).motif(dto.motif().trim()).ajoutee(true).build());
        auteur.tracer("HEURE_AJOUTEE", "HeureEffectuee", h.getId(), null, ecrire(h) + " : " + h.getMotif());
    }

    public void decider(UUID id, DecisionHeureDto dto) {
        HeureEffectuee h = heure(id);
        boolean motif = dto.motif() != null && !dto.motif().isBlank();
        if (dto.statut() == StatutHeure.ECARTEE && !motif) {
            throw new RegleGestionException("Écrivez pourquoi cette heure n'est pas retenue.");
        }
        if (dto.statut() == StatutHeure.CONTESTEE) {
            throw new RegleGestionException("Seul l'enseignant conteste une heure.");
        }
        String avant = h.getStatut() + ", " + h.getDureeHeures() + " h";
        if (dto.duree() != null) {
            h.setDureeHeures(dto.duree());
        }
        if (motif) {
            h.setMotif(dto.motif().trim());
        }
        h.setStatut(dto.statut());
        h.setDecideePar(auteur.utilisateur());
        h.setDecideeLe(LocalDateTime.now());
        auteur.tracer("HEURE_DECIDEE", "HeureEffectuee", id, avant, h.getStatut() + ", " + h.getDureeHeures() + " h");
        if (dto.statut() == StatutHeure.ECARTEE && h.getEnseignant().getUtilisateur() != null) {
            notifications.signaler(h.getEnseignant().getUtilisateur(), "Une heure n'est pas retenue", ecrire(h) + " : " + h.getMotif(), "/ecole/mon-dossier", null);
        }
    }

    /** Les heures contestées restent à trancher une par une. */
    public List<MoisEnseignantDto> valider(ValidationMoisDto dto) {
        YearMonth m = mois(dto.mois());
        LocalDateTime maintenant = LocalDateTime.now();
        BigDecimal total = BigDecimal.ZERO;
        for (HeureEffectuee h : repository.findByEtablissementIdAndDateCoursBetweenOrderByDateCoursAscHeureDebutAsc(TenantContext.get(), m.atDay(1), m.atEndOfMonth())) {
            if (h.getStatut() == StatutHeure.A_VALIDER && dto.enseignants().contains(h.getEnseignant().getId())) {
                h.setStatut(StatutHeure.VALIDEE);
                h.setDecideePar(auteur.utilisateur());
                h.setDecideeLe(maintenant);
                total = total.add(h.getDureeHeures());
            }
        }
        if (total.signum() == 0) {
            throw new RegleGestionException("Aucune heure à valider pour ce choix.");
        }
        auteur.tracer("HEURES_VALIDEES", "HeureEffectuee", dto.enseignants().get(0), null, MOIS.format(m) + ", " + dto.enseignants().size() + " enseignant(s), " + total.stripTrailingZeros().toPlainString() + " h");
        repository.flush();
        return duMois(dto.mois());
    }

    /** L'enseignant n'est pas d'accord avec une heure qui n'est pas encore validée. */
    public void contester(UUID id, UUID enseignantId, String motif) {
        HeureEffectuee h = heure(id);
        if (!h.getEnseignant().getId().equals(enseignantId)) {
            throw new ResourceNotFoundException("Heure", id);
        }
        if (h.getStatut() != StatutHeure.A_VALIDER && h.getStatut() != StatutHeure.CONTESTEE) {
            throw new RegleGestionException("Cette heure est déjà décidée. Voyez le responsable pédagogique.");
        }
        h.setStatut(StatutHeure.CONTESTEE);
        h.setMotif(motif.trim());
        personnel.prevenir(DroitEcole.HEURES_GERER, "Une heure est contestée", ContratsPersonnel.nom(h.getEnseignant()) + ", " + ecrire(h) + " : " + h.getMotif(), LIEN);
    }

    /** Le premier du mois : l'état du mois passé est prêt (automatisme 17). */
    public void annoncerLeMois() {
        YearMonth m = YearMonth.now().minusMonths(1);
        List<MoisEnseignantDto> vacataires = relever(m.toString()).stream().filter(e -> e.type() == TypePersonnel.VACATAIRE && e.aValider().signum() > 0).toList();
        if (!vacataires.isEmpty()) {
            personnel.prevenir(DroitEcole.HEURES_GERER, "Heures de " + MOIS.format(m) + " à valider", (vacataires.size() == 1 ? "1 vacataire a" : vacataires.size() + " vacataires ont") + " des heures à valider : "
                    + vacataires.stream().map(MoisEnseignantDto::aValider).reduce(BigDecimal.ZERO, BigDecimal::add).stripTrailingZeros().toPlainString().replace('.', ',') + " h au total.", LIEN + "?mois=" + m);
        }
    }

    private static String ecrire(HeureEffectuee h) {
        return "cours du " + Francs.DATE.format(h.getDateCours()) + " à " + h.getHeureDebut() + ", " + h.getCours();
    }

    private Enseignant enseignant(UUID id) {
        return enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
    }

    private HeureEffectuee heure(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Heure", id));
    }
}
