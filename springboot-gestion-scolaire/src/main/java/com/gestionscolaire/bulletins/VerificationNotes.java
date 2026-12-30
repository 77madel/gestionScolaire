package com.gestionscolaire.bulletins;

import com.gestionscolaire.dto.BulletinsDtos.AnomalieDto;
import com.gestionscolaire.dto.BulletinsDtos.AvancementDto;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.EtatRemise;
import com.gestionscolaire.model.enums.StatutBulletin;
import com.gestionscolaire.notes.NotesComptees;
import com.gestionscolaire.regles.ReglesCycle;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Ce qui manque ou étonne dans les notes, avant de les transformer en bulletins (NOT-12). */
@Component
@RequiredArgsConstructor
class VerificationNotes {

    private static final int NOMS_CITES = 4;

    private final CalculBulletins calcul;
    private final EvaluationRepository evaluationRepository;
    private final NoteRepository noteRepository;
    private final PeriodeRepository periodeRepository;
    private final BulletinRepository repository;
    private final InscriptionRepository inscriptionRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglageBulletinRepository reglageRepository;
    private final ReglesCycleResolver reglesCycle;

    List<AnomalieDto> anomalies(Classe classe, Periode periode) {
        List<AnomalieDto> liste = new ArrayList<>();
        List<Inscription> eleves = calcul.eleves(classe);
        if (eleves.isEmpty()) {
            return liste;
        }
        List<Evaluation> evaluations = evaluationRepository.findByClasseIdAndPeriodeIdAndEtablissementId(classe.getId(), periode.getId(), TenantContext.get());
        Map<UUID, Set<UUID>> remplies = new HashMap<>();
        if (!evaluations.isEmpty()) {
            noteRepository.valeurs(evaluations.stream().map(Evaluation::getId).toList()).forEach(n -> remplies.computeIfAbsent((UUID) n[0], x -> new HashSet<>()).add((UUID) n[1]));
        }
        List<ResultatEleve> resultats = calcul.sansConduite(classe, periode);
        BigDecimal poidsComposition = reglesCycle.pour(classe).poids(etablissementRepository.findById(TenantContext.get()).orElseThrow()).composition();
        for (MatiereNiveau m : calcul.programme(classe)) {
            UUID id = m.getMatiere().getId();
            String nom = m.getMatiere().getLibelle();
            List<Evaluation> siennes = evaluations.stream().filter(e -> e.getMatiere().getId().equals(id)).toList();
            if (siennes.isEmpty()) {
                liste.add(new AnomalieDto("SANS_EVALUATION", id, nom, "Aucune évaluation n'a été créée.", true));
                continue;
            }
            if (poidsComposition.signum() > 0 && siennes.stream().noneMatch(NotesComptees::estComposition)) {
                liste.add(new AnomalieDto("SANS_COMPOSITION", id, nom, "Il n'y a pas de composition.", false));
            }
            for (Evaluation e : siennes) {
                Set<UUID> notes = remplies.getOrDefault(e.getId(), Set.of());
                List<Inscription> vides = eleves.stream().filter(i -> !notes.contains(i.getEleve().getId())).toList();
                if (!vides.isEmpty()) {
                    liste.add(new AnomalieDto("CASES_VIDES", id, nom, nomEvaluation(e) + " : " + pluriel(vides.size(), "case vide", "cases vides") + " (" + noms(vides) + ").", false));
                }
            }
            List<Inscription> sans = resultats.stream().filter(r -> r.matieres().stream().anyMatch(x -> x.programme().getMatiere().getId().equals(id) && x.notes().moyenne() == null)).map(ResultatEleve::inscription).toList();
            if (!sans.isEmpty()) {
                liste.add(new AnomalieDto("SANS_NOTE", id, nom, pluriel(sans.size(), "élève n'a aucune note", "élèves n'ont aucune note") + " (" + noms(sans) + ").", true));
            }
        }
        List<Inscription> sansMoyenne = resultats.stream().filter(r -> r.moyenne() == null).map(ResultatEleve::inscription).toList();
        if (!sansMoyenne.isEmpty()) {
            liste.add(new AnomalieDto("SANS_MOYENNE", null, null, pluriel(sansMoyenne.size(), "élève n'a", "élèves n'ont") + " pas de moyenne générale (" + noms(sansMoyenne) + ").", true));
        }
        ecarts(classe, periode, resultats, liste);
        return liste;
    }

    /** Une moyenne qui saute par rapport à la période d'avant est souvent une faute de frappe. */
    private void ecarts(Classe classe, Periode periode, List<ResultatEleve> resultats, List<AnomalieDto> liste) {
        Periode avant = periodeRepository.findByAnneeScolaireIdOrderByDateDebutAsc(periode.getAnneeScolaire().getId()).stream().filter(p -> p.getDateDebut().isBefore(periode.getDateDebut())).reduce((a, b) -> b).orElse(null);
        if (avant == null) {
            return;
        }
        ReglesCycle regles = reglesCycle.pour(classe);
        BigDecimal limite = regles.depuisParametrage(reglageRepository.de(TenantContext.get()).getEcartInhabituel());
        Map<UUID, ResultatEleve> anciens = calcul.sansConduite(classe, avant).stream().collect(Collectors.toMap(r -> r.inscription().getEleve().getId(), Function.identity()));
        for (ResultatEleve r : resultats) {
            Map<UUID, BigDecimal> passees = new HashMap<>();
            anciens.get(r.inscription().getEleve().getId()).matieres().forEach(m -> passees.put(m.programme().getMatiere().getId(), m.notes().moyenne()));
            for (ResultatEleve.Matiere m : r.matieres()) {
                BigDecimal avantCela = passees.get(m.programme().getMatiere().getId()), maintenant = m.notes().moyenne();
                if (avantCela != null && maintenant != null && maintenant.subtract(avantCela).abs().compareTo(limite) >= 0) {
                    liste.add(new AnomalieDto("ECART", m.programme().getMatiere().getId(), m.programme().getMatiere().getLibelle(), nom(r.inscription()) + " passe de " + ContenuBulletin.nombre(avantCela) + " à "
                            + ContenuBulletin.nombre(maintenant) + ".", false));
                }
            }
        }
    }

    /** Une ligne par classe, avec les notes déjà saisies et l'état des bulletins. retenus : seulement pour la direction. */
    List<AvancementDto> avancement(Periode periode, List<Classe> classes, boolean direction) {
        UUID ecole = TenantContext.get();
        Map<UUID, Long> effectifs = inscriptionRepository.compterParClasse(periode.getAnneeScolaire().getId(), ecole).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> (Long) l[1]));
        Map<UUID, long[]> notes = evaluationRepository.remplissage(periode.getId(), ecole).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> new long[]{(Long) l[1], (Long) l[2]}));
        Map<UUID, int[]> bulletins = new HashMap<>();
        for (Object[] l : repository.compter(periode.getId(), ecole)) {
            int[] c = bulletins.computeIfAbsent((UUID) l[0], x -> new int[4]);
            int n = ((Long) l[3]).intValue();
            c[l[1] == StatutBulletin.BROUILLON ? 0 : l[1] == StatutBulletin.CONTROLE ? 1 : 2] += n;
            c[3] += l[2] == EtatRemise.RETENU ? n : 0;
        }
        return classes.stream().sorted(Comparator.comparing(Classe::getNom)).map(c -> {
            int eleves = effectifs.getOrDefault(c.getId(), 0L).intValue();
            long[] n = notes.getOrDefault(c.getId(), new long[2]);
            int[] b = bulletins.getOrDefault(c.getId(), new int[4]);
            return new AvancementDto(c.getId(), c.getNom(), eleves, (int) n[0] * eleves, (int) n[1], b[0], b[1], b[2], direction ? b[3] : null);
        }).toList();
    }

    private static String nomEvaluation(Evaluation e) {
        String type = switch (e.getTypeEvaluation()) {
            case DEVOIR -> "Devoir";
            case INTERROGATION -> "Interrogation";
            case COMPOSITION -> "Composition";
            case EXAMEN -> "Examen";
        };
        return (e.getLibelle() == null ? type : e.getLibelle()) + " du " + ContenuBulletin.JOUR.format(e.getDate());
    }

    private static String noms(List<Inscription> eleves) {
        return eleves.stream().limit(NOMS_CITES).map(VerificationNotes::nom).collect(Collectors.joining(", ")) + (eleves.size() > NOMS_CITES ? " et " + (eleves.size() - NOMS_CITES) + " de plus" : "");
    }

    private static String nom(Inscription i) {
        return i.getEleve().getPrenom() + " " + i.getEleve().getNom();
    }

    private static String pluriel(int n, String un, String plusieurs) {
        return n + " " + (n > 1 ? plusieurs : un);
    }
}
