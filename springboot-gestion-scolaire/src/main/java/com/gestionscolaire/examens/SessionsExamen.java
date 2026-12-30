package com.gestionscolaire.examens;

import com.gestionscolaire.acces.DetenteursDroit;
import com.gestionscolaire.acces.DroitEcole;
import com.gestionscolaire.dto.ExamensDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.frais.Francs;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.ExamenNational;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.model.enums.StatutDossierExamen;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import com.gestionscolaire.regles.ExamensFinDeCycle;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/** Examens nationaux, examens blancs et compositions d'une année, avec leurs candidats (EXA-01). */
@Service
@RequiredArgsConstructor
@Transactional
public class SessionsExamen {

    private static final Comparator<SessionExamen> ORDRE = Comparator.comparing(SessionExamen::getDateDebut, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(SessionExamen::getLibelle);
    private static final int[] RAPPELS = {3, 7, 15, 30};

    private final SessionExamenRepository repository;
    private final CandidatureExamenRepository candidatureRepository;
    private final NoteExamenRepository noteRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final EtablissementRepository etablissementRepository;
    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EnseignantRepository enseignantRepository;
    private final ExamensFinDeCycle examens;
    private final DossiersExamen dossiers;
    private final DetenteursDroit personnel;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public ChoixSessionDto choix(UUID anneeId) {
        annee(anneeId);
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        List<TypeSessionExamen> types = Arrays.stream(TypeSessionExamen.values()).filter(t -> ouvert(ecole, t)).toList();
        return new ChoixSessionDto(types, classeRepository.findCompletes(anneeId, TenantContext.get()).stream().map(c -> new ClasseExamenDto(c.getId(), c.getNom(), c.getNiveau().getId(), c.getNiveau().getLibelle(),
                c.getFiliere() == null ? null : c.getFiliere().getId(), c.getFiliere() == null ? null : c.getFiliere().getLibelle(),
                examens.examenPour(c.getNiveau(), TenantContext.get()).map(e -> TypeSessionExamen.valueOf(e.name())).orElse(null))).toList(),
                enseignantRepository.findByEtablissementId(TenantContext.get()).stream().filter(e -> e.getStatut() == StatutCompte.ACTIF).map(e -> new EnseignantExamenDto(e.getId(), e.getPrenom() + " " + e.getNom())).sorted(Comparator.comparing(EnseignantExamenDto::nom)).toList());
    }

    private static boolean ouvert(Etablissement ecole, TypeSessionExamen type) {
        ExamenNational examen = type.examen();
        return examen == null || ecole.getProfil().moduleActif(examen.module());
    }

    @Transactional(readOnly = true)
    public List<SessionDto> lister(UUID anneeId) {
        annee(anneeId);
        Map<UUID, Long> nombres = candidatureRepository.compter(TenantContext.get()).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> (Long) l[1]));
        return repository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).stream().sorted(ORDRE).map(s -> presenter(s, nombres.getOrDefault(s.getId(), 0L))).toList();
    }

    static SessionDto presenter(SessionExamen s, long candidats) {
        return new SessionDto(s.getId(), s.getType(), s.getLibelle(), s.getDateDebut(), s.getDateFin(), s.getDateLimiteDossiers(), s.getCentre(), List.copyOf(s.getClasses()), candidats, s.getPublieeLe(), s.getAnonymatLeveLe());
    }

    /** La liste des candidats se fait tout de suite, et ce qui manque aux dossiers est signalé (automatisme 16). */
    public SessionDto creer(SessionSaisieDto dto) {
        AnneeScolaire annee = annee(dto.anneeScolaireId());
        if (!ouvert(etablissementRepository.findById(TenantContext.get()).orElseThrow(), dto.type())) {
            throw new RegleGestionException("L'examen « " + dto.type().libelle() + " » n'existe pas dans cette école.");
        }
        SessionExamen s = SessionExamen.builder().anneeScolaire(annee).type(dto.type()).build();
        remplir(s, dto);
        repository.saveAndFlush(s);
        int candidats = actualiser(s).ajoutes();
        auteur.tracer("EXAMEN_OUVERT", "SessionExamen", s.getId(), null, s.getLibelle() + " : " + candidats + " candidat(s)");
        if (s.getType().examen() != null) {
            signaler(s);
        }
        return presenter(s, candidats);
    }

    public SessionDto modifier(UUID id, SessionSaisieDto dto) {
        SessionExamen s = trouver(id);
        if (s.getType() != dto.type() || !s.getAnneeScolaire().getId().equals(dto.anneeScolaireId())) {
            throw new RegleGestionException("L'examen et l'année ne changent pas : supprimez cette session et créez-en une autre.");
        }
        remplir(s, dto);
        actualiser(s);
        return presenter(s, candidatureRepository.deLaSession(id).size());
    }

    private void remplir(SessionExamen s, SessionSaisieDto dto) {
        if (dto.dateDebut() != null && dto.dateFin() != null && dto.dateFin().isBefore(dto.dateDebut())) {
            throw new RegleGestionException("La fin de l'examen vient avant son début.");
        }
        if (dto.dateLimiteDossiers() != null && dto.dateDebut() != null && dto.dateLimiteDossiers().isAfter(dto.dateDebut())) {
            throw new RegleGestionException("La date limite des dossiers doit venir avant l'examen.");
        }
        Set<UUID> classes = new LinkedHashSet<>(dto.classes());
        Set<UUID> connues = classeRepository.findByAnneeScolaireIdAndEtablissementId(s.getAnneeScolaire().getId(), TenantContext.get()).stream().map(Classe::getId).collect(Collectors.toSet());
        if (!connues.containsAll(classes)) {
            throw new RegleGestionException("Une de ces classes n'est pas de cette année scolaire.");
        }
        if (s.getType().examen() != null && repository.findByAnneeScolaireIdAndEtablissementId(s.getAnneeScolaire().getId(), TenantContext.get()).stream()
                .anyMatch(a -> a.getType() == s.getType() && !a.getId().equals(s.getId()) && !Collections.disjoint(a.getClasses(), classes))) {
            throw new RegleGestionException("Une de ces classes est déjà dans une autre session : " + s.getType().libelle() + ".");
        }
        if (!Objects.equals(s.getDateLimiteDossiers(), dto.dateLimiteDossiers())) {
            s.setDernierRappel(null);
        }
        s.setLibelle(dto.libelle().trim());
        s.setDateDebut(dto.dateDebut());
        s.setDateFin(dto.dateFin() == null ? dto.dateDebut() : dto.dateFin());
        s.setDateLimiteDossiers(dto.dateLimiteDossiers());
        s.setCentre(DossiersExamen.net(dto.centre()));
        s.getClasses().retainAll(classes);
        s.getClasses().addAll(classes);
    }

    public void supprimer(UUID id) {
        SessionExamen s = trouver(id);
        List<CandidatureExamen> candidats = candidatureRepository.deLaSession(id);
        if (noteRepository.existsByEpreuveSessionId(id) || candidats.stream().anyMatch(c -> c.getTransmisLe() != null) || !dossiers.resultats(s).isEmpty()) {
            throw new RegleGestionException("Cette session a déjà des notes, des résultats ou des dossiers transmis : elle ne se supprime plus.");
        }
        repository.delete(s);
        auteur.tracer("EXAMEN_SUPPRIME", "SessionExamen", id, s.getLibelle(), null);
    }

    public ActualisationDto actualiser(UUID id) {
        return actualiser(trouver(id));
    }

    /** Ajoute les élèves arrivés, retire ceux qui ne sont plus dans ces classes. Un dossier transmis, un résultat ou une note gardent le candidat. */
    ActualisationDto actualiser(SessionExamen s) {
        Map<UUID, CandidatureExamen> presents = candidatureRepository.deLaSession(s.getId()).stream().collect(Collectors.toMap(c -> c.getEleve().getId(), c -> c));
        Map<UUID, Inscription> attendus = attendus(s);
        int ajoutes = 0, retires = 0;
        for (Inscription i : attendus.values()) {
            CandidatureExamen c = presents.get(i.getEleve().getId());
            if (c == null) {
                candidatureRepository.save(CandidatureExamen.builder().session(s).eleve(i.getEleve()).classe(i.getClasse()).filiere(i.getClasse().getFiliere()).build());
                ajoutes++;
            } else if (!c.getClasse().getId().equals(i.getClasse().getId())) {
                c.setClasse(i.getClasse());
                c.setFiliere(i.getClasse().getFiliere());
            }
        }
        Set<UUID> notes = noteRepository.findByEpreuveSessionId(s.getId()).stream().map(n -> n.getCandidature().getId()).collect(Collectors.toSet());
        Set<UUID> resultats = dossiers.resultats(s).keySet();
        for (CandidatureExamen c : presents.values()) {
            if (!attendus.containsKey(c.getEleve().getId()) && c.getTransmisLe() == null && !notes.contains(c.getId()) && !resultats.contains(c.getEleve().getId())) {
                candidatureRepository.delete(c);
                retires++;
            }
        }
        return new ActualisationDto(ajoutes, retires);
    }

    private Map<UUID, Inscription> attendus(SessionExamen s) {
        return s.getClasses().isEmpty() ? Map.of() : inscriptionRepository.findComptes(s.getAnneeScolaire().getId(), TenantContext.get()).stream()
                .filter(i -> s.getClasses().contains(i.getClasse().getId()) && i.getEleve().getStatutScolarite() != StatutScolarite.SORTI).collect(Collectors.toMap(i -> i.getEleve().getId(), i -> i, (a, b) -> a, LinkedHashMap::new));
    }

    @Transactional(readOnly = true)
    public CandidatsDto candidats(UUID id) {
        SessionExamen s = trouver(id);
        List<CandidatDto> candidats = dossiers.lister(s);
        Set<UUID> presents = candidats.stream().map(CandidatDto::eleveId).collect(Collectors.toSet());
        return new CandidatsDto(presenter(s, candidats.size()), candidats, (int) attendus(s).keySet().stream().filter(e -> !presents.contains(e)).count());
    }

    /** Chaque matin : les nouveaux élèves rejoignent la liste, et les anomalies sont rappelées 30, 15, 7 et 3 jours avant la date limite (EXA-02). */
    public void suivre() {
        AnneeScolaire annee = etablissementRepository.findById(TenantContext.get()).map(Etablissement::getAnneeScolaireActive).orElse(null);
        if (annee == null) {
            return;
        }
        LocalDate jour = LocalDate.now();
        for (SessionExamen s : repository.findByAnneeScolaireIdAndEtablissementId(annee.getId(), TenantContext.get())) {
            LocalDate limite = s.getType().examen() != null ? s.getDateLimiteDossiers() : s.getDateDebut();
            if (limite == null || jour.isAfter(limite)) {
                continue;
            }
            actualiser(s);
            long reste = ChronoUnit.DAYS.between(jour, limite);
            int palier = Arrays.stream(RAPPELS).filter(r -> reste <= r).findFirst().orElse(0);
            if (s.getType().examen() != null && palier > 0 && (s.getDernierRappel() == null || palier < s.getDernierRappel())) {
                s.setDernierRappel(palier);
                signaler(s);
            }
        }
    }

    private void signaler(SessionExamen s) {
        List<CandidatDto> candidats = dossiers.lister(s);
        long anomalies = candidats.stream().filter(c -> c.statut() == StatutDossierExamen.ANOMALIE).count(), aComparer = candidats.stream().filter(c -> c.statut() == StatutDossierExamen.A_VERIFIER).count();
        if (anomalies + aComparer > 0) {
            personnel.prevenir(DroitEcole.EXAMENS, "Dossiers à corriger : " + s.getLibelle(), candidats.size() + " candidat(s). " + (anomalies == 0 ? "" : anomalies + " dossier(s) avec une anomalie. ")
                    + (aComparer == 0 ? "" : aComparer + " identité(s) à comparer à l'acte de naissance. ") + (s.getDateLimiteDossiers() == null ? "" : "À envoyer avant le " + Francs.DATE.format(s.getDateLimiteDossiers()) + "."),
                    "/ecole/examens/" + s.getId());
        }
    }

    SessionExamen trouver(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Examen", id));
    }

    private AnneeScolaire annee(UUID id) {
        return anneeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
    }
}
