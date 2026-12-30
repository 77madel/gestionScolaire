package com.gestionscolaire.examens;

import com.gestionscolaire.dto.ExamensDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.ClasseurSimple;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Notes d'un examen blanc, saisies par code, et résultats une fois l'anonymat levé (EXA-04). */
@Service
@RequiredArgsConstructor
@Transactional
public class CopiesExamen {

    private static final BigDecimal VINGT = BigDecimal.valueOf(20), DIX = BigDecimal.TEN, CENT = BigDecimal.valueOf(100);

    private final ProgrammeExamen programme;
    private final NoteExamenRepository repository;
    private final EpreuveExamenRepository epreuveRepository;
    private final SurveillanceExamenRepository surveillanceRepository;
    private final EnseignantRepository enseignantRepository;
    private final CandidatureExamenRepository candidatureRepository;
    private final AuteurCourant auteur;

    // --- L'enseignant ---

    @Transactional(readOnly = true)
    public MesExamensDto miens() {
        Enseignant moi = moi();
        return new MesExamensDto(surveillanceRepository.aVenir(moi.getId(), LocalDate.now()).stream().map(v -> new MaSurveillanceDto(v.getEpreuve().getSession().getLibelle(), v.getEpreuve().getMatiere().getLibelle(), v.getEpreuve().getJour(),
                v.getEpreuve().getHeureDebut(), v.getEpreuve().getHeureFin(), v.getSalle().getNom())).toList(),
                epreuveRepository.aCorriger(moi.getId()).stream().filter(e -> e.getSession().getType() == TypeSessionExamen.BLANC).map(e -> new MaCorrectionDto(e.getId(), e.getSession().getLibelle(), titre(e), e.getJour(),
                        candidats(e).size(), repository.findByEpreuveId(e.getId()).size(), e.getNotesRenduesLe())).toList());
    }

    private static String titre(EpreuveExamen e) {
        return e.getMatiere().getLibelle() + (ProgrammeExamen.pour(e) == null ? "" : ", " + ProgrammeExamen.pour(e));
    }

    @Transactional(readOnly = true)
    public CopiesDto miennes(UUID epreuve) {
        return lire(laMienne(epreuve));
    }

    public CopiesDto corriger(UUID epreuve, CopiesSaisieDto dto) {
        EpreuveExamen e = laMienne(epreuve);
        if (e.getNotesRenduesLe() != null) {
            throw new RegleGestionException("Vous avez déjà rendu ces notes. Pour une correction, voyez la direction.");
        }
        return noter(e, dto);
    }

    public void rendre(UUID epreuve) {
        EpreuveExamen e = laMienne(epreuve);
        int restent = candidats(e).size() - repository.findByEpreuveId(epreuve).size();
        if (restent > 0) {
            throw new RegleGestionException("Il reste " + restent + " copie(s) sans note.");
        }
        e.setNotesRenduesLe(LocalDateTime.now());
        auteur.tracer("COPIES_RENDUES", "EpreuveExamen", epreuve, null, titre(e));
    }

    private Enseignant moi() {
        return Optional.ofNullable(auteur.id()).flatMap(enseignantRepository::findByUtilisateurId).orElseThrow(() -> new ResourceNotFoundException("Aucune fiche d'enseignant n'est liée à ce compte."));
    }

    private EpreuveExamen laMienne(UUID id) {
        EpreuveExamen e = programme.epreuve(id);
        if (e.getCorrecteur() == null || !e.getCorrecteur().getId().equals(moi().getId())) {
            throw new ResourceNotFoundException("Épreuve", id);
        }
        return e;
    }

    // --- Le bureau des examens ---

    @Transactional(readOnly = true)
    public CopiesDto copies(UUID epreuve) {
        return lire(programme.epreuve(epreuve));
    }

    public CopiesDto noter(UUID epreuve, CopiesSaisieDto dto) {
        return noter(programme.epreuve(epreuve), dto);
    }

    private List<CandidatureExamen> candidats(EpreuveExamen e) {
        return candidatureRepository.deLaSession(e.getSession().getId()).stream().filter(c -> c.getCodeAnonymat() != null && e.concerne(c.getClasse())).toList();
    }

    /** Dans l'ordre des codes : l'ordre alphabétique trahirait les noms. */
    private CopiesDto lire(EpreuveExamen e) {
        blanc(e.getSession());
        Map<UUID, NoteExamen> notes = repository.findByEpreuveId(e.getId()).stream().collect(Collectors.toMap(n -> n.getCandidature().getId(), n -> n));
        return new CopiesDto(e.getId(), e.getSession().getLibelle(), titre(e), e.getBareme(), e.getNotesRenduesLe(), candidats(e).stream().sorted(Comparator.comparing(CandidatureExamen::getCodeAnonymat)).map(c -> {
            NoteExamen n = notes.get(c.getId());
            return new CopieDto(c.getCodeAnonymat(), n == null ? null : n.getValeur(), n != null && n.isAbsent());
        }).toList());
    }

    private CopiesDto noter(EpreuveExamen e, CopiesSaisieDto dto) {
        blanc(e.getSession());
        if (e.getSession().getAnonymatLeveLe() != null) {
            throw new RegleGestionException("L'anonymat est levé : les notes ne changent plus.");
        }
        Map<String, CandidatureExamen> copies = candidats(e).stream().collect(Collectors.toMap(CandidatureExamen::getCodeAnonymat, c -> c));
        Map<UUID, NoteExamen> notes = repository.findByEpreuveId(e.getId()).stream().collect(Collectors.toMap(n -> n.getCandidature().getId(), n -> n));
        for (CopieDto copie : dto.copies()) {
            CandidatureExamen c = copies.get(copie.code().trim().toUpperCase());
            if (c == null) {
                throw new RegleGestionException("Aucune copie ne porte le code " + copie.code() + " dans cette épreuve.");
            }
            if (!copie.absent() && copie.valeur() != null && (copie.valeur().signum() < 0 || copie.valeur().compareTo(e.getBareme()) > 0 || copie.valeur().stripTrailingZeros().scale() > 2)) {
                throw new RegleGestionException("Copie " + c.getCodeAnonymat() + " : la note va de 0 à " + e.getBareme().stripTrailingZeros().toPlainString() + ", avec deux chiffres après la virgule au plus.");
            }
            NoteExamen n = notes.get(c.getId());
            if (!copie.absent() && copie.valeur() == null) {
                if (n != null) {
                    repository.delete(n);
                }
                continue;
            }
            if (n == null) {
                n = NoteExamen.builder().epreuve(e).candidature(c).build();
            }
            n.setAbsent(copie.absent());
            n.setValeur(copie.absent() ? null : copie.valeur());
            n.setSaisiPar(auteur.utilisateur());
            n.setSaisiLe(LocalDateTime.now());
            repository.save(n);
        }
        repository.flush();
        return lire(e);
    }

    private static void blanc(SessionExamen s) {
        if (s.getType() != TypeSessionExamen.BLANC) {
            throw new RegleGestionException("Les notes des compositions s'écrivent dans « Notes », et le résultat d'un examen national dans la liste des candidats.");
        }
    }

    // --- Résultats ---

    /** Les notes rejoignent les noms, et ne changent plus. */
    public void leverAnonymat(UUID session, boolean malgreTout) {
        ProgrammeExamen.Etat etat = programme.etat(session);
        blanc(etat.session());
        if (etat.session().getAnonymatLeveLe() != null) {
            throw new RegleGestionException("L'anonymat est déjà levé.");
        }
        int attendues = attendues(etat), saisies = repository.findByEpreuveSessionId(session).size();
        if (saisies == 0) {
            throw new RegleGestionException("Aucune note n'est encore saisie.");
        }
        if (saisies < attendues && !malgreTout) {
            throw new RegleGestionException("Il manque " + (attendues - saisies) + " note(s) sur " + attendues + ".");
        }
        etat.session().setAnonymatLeveLe(LocalDateTime.now());
        auteur.tracer("ANONYMAT_LEVE", "SessionExamen", session, null, etat.session().getLibelle() + " : " + saisies + " note(s) sur " + attendues);
    }

    private static int attendues(ProgrammeExamen.Etat etat) {
        return (int) etat.epreuves().stream().mapToLong(e -> etat.candidats().stream().filter(c -> e.concerne(c.getClasse())).count()).sum();
    }

    /** Avant la levée de l'anonymat : seulement l'avancement et les statistiques par matière. */
    @Transactional(readOnly = true)
    public ResultatsBlancDto resultats(UUID session) {
        ProgrammeExamen.Etat etat = programme.etat(session);
        blanc(etat.session());
        List<NoteExamen> notes = repository.findByEpreuveSessionId(session);
        List<StatMatiereDto> matieres = etat.epreuves().stream().map(e -> statistiques(e, notes.stream().filter(n -> n.getEpreuve().getId().equals(e.getId())).toList())).toList();
        boolean leve = etat.session().getAnonymatLeveLe() != null;
        List<LigneResultatDto> lignes = leve ? classer(etat, notes) : List.of();
        List<BigDecimal> moyennes = lignes.stream().map(LigneResultatDto::moyenne).filter(Objects::nonNull).toList();
        return new ResultatsBlancDto(leve, attendues(etat), notes.size(), matieres, lignes, moyenne(moyennes), part(moyennes.stream().filter(m -> m.compareTo(DIX) >= 0).count(), moyennes.size()));
    }

    private static StatMatiereDto statistiques(EpreuveExamen e, List<NoteExamen> notes) {
        List<BigDecimal> valeurs = notes.stream().map(NoteExamen::getValeur).filter(Objects::nonNull).toList();
        BigDecimal moitie = e.getBareme().divide(BigDecimal.valueOf(2), 4, RoundingMode.HALF_UP);
        return new StatMatiereDto(e.getId(), e.getMatiere().getLibelle(), ProgrammeExamen.pour(e), e.getBareme(), valeurs.size(), notes.size() - valeurs.size(), moyenne(valeurs), valeurs.stream().min(Comparator.naturalOrder()).orElse(null),
                valeurs.stream().max(Comparator.naturalOrder()).orElse(null), part(valeurs.stream().filter(v -> v.compareTo(moitie) >= 0).count(), valeurs.size()));
    }

    private static BigDecimal moyenne(List<BigDecimal> valeurs) {
        return valeurs.isEmpty() ? null : valeurs.stream().reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(valeurs.size()), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal part(long combien, int sur) {
        return sur == 0 ? null : BigDecimal.valueOf(combien).multiply(CENT).divide(BigDecimal.valueOf(sur), 1, RoundingMode.HALF_UP);
    }

    /** Moyenne sur 20 selon les coefficients. Une épreuve manquée ou sans note : non classé. */
    List<LigneResultatDto> classer(ProgrammeExamen.Etat etat, List<NoteExamen> notes) {
        Map<UUID, Map<UUID, NoteExamen>> parCandidat = notes.stream().collect(Collectors.groupingBy(n -> n.getCandidature().getId(), Collectors.toMap(n -> n.getEpreuve().getId(), n -> n)));
        Map<UUID, BigDecimal> moyennes = new HashMap<>();
        for (CandidatureExamen c : etat.candidats()) {
            Map<UUID, NoteExamen> siennes = parCandidat.getOrDefault(c.getId(), Map.of());
            List<EpreuveExamen> epreuves = etat.epreuves().stream().filter(e -> e.concerne(c.getClasse())).toList();
            if (!epreuves.isEmpty() && epreuves.stream().allMatch(e -> siennes.containsKey(e.getId()) && !siennes.get(e.getId()).isAbsent())) {
                BigDecimal points = BigDecimal.ZERO, poids = BigDecimal.ZERO;
                for (EpreuveExamen e : epreuves) {
                    points = points.add(siennes.get(e.getId()).getValeur().multiply(VINGT).multiply(e.getCoefficient()).divide(e.getBareme(), 6, RoundingMode.HALF_UP));
                    poids = poids.add(e.getCoefficient());
                }
                moyennes.put(c.getId(), points.divide(poids, 2, RoundingMode.HALF_UP));
            }
        }
        // Le rang est celui du niveau : des élèves qui n'ont pas passé les mêmes épreuves ne se comparent pas.
        Map<UUID, List<BigDecimal>> parNiveau = etat.candidats().stream().filter(c -> moyennes.containsKey(c.getId())).collect(Collectors.groupingBy(CopiesExamen::groupe, Collectors.mapping(c -> moyennes.get(c.getId()), Collectors.toList())));
        return etat.candidats().stream().map(c -> {
            Map<UUID, NoteExamen> siennes = parCandidat.getOrDefault(c.getId(), Map.of());
            BigDecimal m = moyennes.get(c.getId());
            return new LigneResultatDto(c.getEleve().getId(), c.getEleve().getMatricule(), c.getEleve().getPrenom() + " " + c.getEleve().getNom(), c.getClasse().getNom(), etat.epreuves().stream().map(e -> ecrire(siennes.get(e.getId()))).toList(), m,
                    m == null ? null : 1 + (int) parNiveau.get(groupe(c)).stream().filter(x -> x.compareTo(m) > 0).count());
        }).sorted(Comparator.comparing(LigneResultatDto::moyenne, Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(LigneResultatDto::eleve)).toList();
    }

    private static UUID groupe(CandidatureExamen c) {
        return c.getClasse().getFiliere() == null ? c.getClasse().getNiveau().getId() : new UUID(c.getClasse().getNiveau().getId().getMostSignificantBits(), c.getClasse().getFiliere().getId().getLeastSignificantBits());
    }

    static String ecrire(NoteExamen n) {
        return n == null ? "" : n.isAbsent() ? "abs" : n.getValeur().stripTrailingZeros().toPlainString().replace('.', ',');
    }

    @Transactional(readOnly = true)
    public byte[] excel(UUID session) {
        ResultatsBlancDto r = resultats(session);
        if (!r.anonymatLeve()) {
            throw new RegleGestionException("Levez d'abord l'anonymat.");
        }
        List<String> titres = new ArrayList<>(List.of("Rang", "Matricule", "Élève", "Classe"));
        r.matieres().forEach(m -> titres.add(m.matiere() + (m.pour() == null ? "" : " (" + m.pour() + ")") + " /" + m.bareme().stripTrailingZeros().toPlainString()));
        titres.add("Moyenne /20");
        return ClasseurSimple.generer("Résultats", titres, r.candidats().stream().map(l -> {
            List<Object> ligne = new ArrayList<>(List.of(l.rang() == null ? "" : l.rang(), l.matricule(), l.eleve(), l.classe()));
            ligne.addAll(l.notes());
            ligne.add(l.moyenne() == null ? "" : l.moyenne());
            return ligne;
        }).toList());
    }
}
