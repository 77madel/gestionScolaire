package com.gestionscolaire.absences;

import com.gestionscolaire.dto.AbsencesDtos.RisqueDto;
import com.gestionscolaire.dto.AbsencesDtos.SeuilAtteintDto;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Élèves qui dépassent un seuil d'absences ou qui risquent de décrocher (ABS-05, ABS-08, ABS-11). */
@Service
@RequiredArgsConstructor
@Transactional
public class SeuilsAbsenceService {

    static final String LIEN = "/ecole/absences";

    private final AbsenceRepository absenceRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EtablissementRepository etablissementRepository;
    private final PeriodeRepository periodeRepository;
    private final LettreAvertissementRepository lettreRepository;
    private final BulletinRepository bulletinRepository;
    private final ReglageAbsenceService reglages;
    private final Surveillance surveillance;
    private final NotificationInterneService notifications;

    public record Dates(LocalDate debut, LocalDate fin) {
    }

    /** Période du bulletin en cours, ou l'année entière si l'école n'en a pas à cette date. */
    @Transactional(readOnly = true)
    public Optional<Dates> periode() {
        AnneeScolaire annee = ecole().getAnneeScolaireActive();
        if (annee == null) {
            return Optional.empty();
        }
        LocalDate jour = LocalDate.now();
        return Optional.of(periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(annee.getId()).stream().filter(p -> !jour.isBefore(p.getDateDebut()) && !jour.isAfter(p.getDateFin())).findFirst()
                .map(p -> new Dates(p.getDateDebut(), p.getDateFin())).orElseGet(() -> new Dates(annee.getDateDebut(), annee.getDateFin())));
    }

    /** Prévient la surveillance le jour où un élève atteint un seuil, une seule fois. */
    public void verifier(Collection<Eleve> eleves) {
        if (eleves.isEmpty()) {
            return;
        }
        absenceRepository.flush();
        Etablissement ecole = ecole();
        periode().ifPresent(p -> {
            Map<UUID, long[]> comptes = comptes(p.debut(), p.fin());
            for (Eleve e : eleves) {
                long[] n = comptes.getOrDefault(e.getId(), new long[2]);
                if (n[0] == ecole.getSeuilAlerteAbsencesNonJustifiees() || n[1] == ecole.getSeuilAlerteRetardsNonJustifies()) {
                    surveillance.prevenir("Seuil d'absences atteint", e.getPrenom() + " " + e.getNom() + " a " + ecrire(n) + " sur la période. Une lettre à la famille est proposée dans « Absences ».", LIEN);
                }
            }
        });
    }

    /** Élèves au-dessus d'un seuil sans lettre depuis le début de la période. */
    @Transactional(readOnly = true)
    public List<SeuilAtteintDto> atteints(Dates p) {
        Etablissement ecole = ecole();
        Set<UUID> avertis = lettreRepository.elevesAvertisDepuis(TenantContext.get(), p.debut().atStartOfDay());
        Map<UUID, Inscription> presents = presents(ecole);
        return comptes(p.debut(), p.fin()).entrySet().stream()
                .filter(c -> (c.getValue()[0] >= ecole.getSeuilAlerteAbsencesNonJustifiees() || c.getValue()[1] >= ecole.getSeuilAlerteRetardsNonJustifies()) && presents.containsKey(c.getKey()) && !avertis.contains(c.getKey()))
                .map(c -> new SeuilAtteintDto(c.getKey(), nom(presents.get(c.getKey()).getEleve()), presents.get(c.getKey()).getClasse().getNom(), c.getValue()[0], c.getValue()[1]))
                .sorted(Comparator.comparing(SeuilAtteintDto::absences).reversed().thenComparing(SeuilAtteintDto::eleve)).toList();
    }

    @Transactional(readOnly = true)
    public List<RisqueDto> risques() {
        return risquesParEleve().entrySet().stream().map(r -> new RisqueDto(r.getKey().getEleve().getId(), nom(r.getKey().getEleve()), r.getKey().getClasse().getNom(), r.getValue()))
                .sorted(Comparator.comparing(RisqueDto::classe).thenComparing(RisqueDto::eleve)).toList();
    }

    /** Chaque semaine : la surveillance reçoit la liste, et chaque professeur principal ceux de sa classe. */
    public void signalerLesRisques() {
        Map<Inscription, String> risques = risquesParEleve();
        if (risques.isEmpty()) {
            return;
        }
        surveillance.prevenir("Risque de décrochage", (risques.size() == 1 ? "1 élève est" : risques.size() + " élèves sont") + " souvent absents ou en forte baisse. La liste est dans « Absences ».", LIEN);
        risques.keySet().stream().filter(i -> i.getClasse().getProfesseurPrincipal() != null && i.getClasse().getProfesseurPrincipal().getUtilisateur() != null)
                .collect(Collectors.groupingBy(i -> i.getClasse().getId())).values().forEach(eleves -> notifications.signaler(eleves.get(0).getClasse().getProfesseurPrincipal().getUtilisateur(),
                        "Élèves à suivre en " + eleves.get(0).getClasse().getNom(), eleves.stream().map(i -> nom(i.getEleve()) + " : " + risques.get(i)).collect(Collectors.joining(" ; ")), "/ecole/ma-journee", null));
    }

    private Map<Inscription, String> risquesParEleve() {
        ReglageAbsence reglage = reglages.courant();
        Etablissement ecole = ecole();
        Map<UUID, long[]> mois = comptes(LocalDate.now().minusDays(30), LocalDate.now());
        Map<UUID, BigDecimal> baisses = new HashMap<>();
        if (ecole.getAnneeScolaireActive() != null) {
            for (Object[] b : bulletinRepository.baisses(ecole.getAnneeScolaireActive().getId(), BigDecimal.valueOf(reglage.getDecrochageBaisse()))) {
                baisses.put((UUID) b[0], (BigDecimal) b[1]);
            }
        }
        Map<Inscription, String> risques = new LinkedHashMap<>();
        for (Inscription i : presents(ecole).values()) {
            long absences = mois.getOrDefault(i.getEleve().getId(), new long[2])[0];
            BigDecimal baisse = baisses.get(i.getEleve().getId());
            List<String> raisons = new ArrayList<>();
            if (absences >= reglage.getDecrochageAbsences()) {
                raisons.add(absences + " absences non justifiées en 30 jours");
            }
            if (baisse != null) {
                raisons.add("moyenne en baisse de " + baisse.stripTrailingZeros().toPlainString().replace('.', ',') + " points");
            }
            if (!raisons.isEmpty()) {
                risques.put(i, String.join(", ", raisons));
            }
        }
        return risques;
    }

    private Map<UUID, Inscription> presents(Etablissement ecole) {
        return ecole.getAnneeScolaireActive() == null ? Map.of() : inscriptionRepository.findComptes(ecole.getAnneeScolaireActive().getId(), TenantContext.get()).stream()
                .filter(i -> i.getEleve().getStatutScolarite() != StatutScolarite.SORTI).collect(Collectors.toMap(i -> i.getEleve().getId(), i -> i, (a, b) -> a, LinkedHashMap::new));
    }

    private Map<UUID, long[]> comptes(LocalDate debut, LocalDate fin) {
        return absenceRepository.compterNonJustifiees(TenantContext.get(), debut, fin).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> new long[]{((Number) l[1]).longValue(), ((Number) l[2]).longValue()}));
    }

    private Etablissement ecole() {
        return etablissementRepository.findById(TenantContext.get()).orElseThrow();
    }

    private static String ecrire(long[] n) {
        return n[0] + (n[0] > 1 ? " absences non justifiées" : " absence non justifiée") + " et " + n[1] + (n[1] > 1 ? " retards" : " retard");
    }

    private static String nom(Eleve e) {
        return e.getPrenom() + " " + e.getNom();
    }
}
