package com.gestionscolaire.passage;

import com.gestionscolaire.dto.PassageDtos.*;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.*;
import com.gestionscolaire.model.enums.StatutDecision;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeSessionExamen;
import com.gestionscolaire.regles.ExamensFinDeCycle;
import com.gestionscolaire.regles.ReglesCycleResolver;
import com.gestionscolaire.repository.*;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/** Ce que le conseil a sous les yeux pour décider : notes, assiduité, conduite, résultat d'examen et vœux (EXA-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class ConseilDeClasse {

    private final DecisionFinAnneeRepository repository;
    private final InscriptionRepository inscriptionRepository;
    private final ClasseRepository classeRepository;
    private final BulletinRepository bulletinRepository;
    private final IncidentDisciplineRepository incidentRepository;
    private final CandidatureExamenRepository candidatureRepository;
    private final ResultatExamenNationalRepository resultatRepository;
    private final VoeuOrientationRepository voeuRepository;
    private final EtablissementRepository etablissementRepository;
    private final ReglagePassageRepository reglageRepository;
    private final ExamensFinDeCycle examens;
    private final ReglesCycleResolver regles;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<ClasseDecisionsDto> classes(UUID annee) {
        Map<UUID, StatutDecision> decisions = repository.deLAnnee(annee, TenantContext.get()).stream().collect(Collectors.toMap(d -> d.getEleve().getId(), DecisionFinAnnee::getStatut, (a, b) -> b == StatutDecision.VALIDEE ? b : a));
        Map<UUID, List<Inscription>> parClasse = inscriptionRepository.findComptes(annee, TenantContext.get()).stream().collect(Collectors.groupingBy(i -> i.getClasse().getId()));
        return classeRepository.findCompletes(annee, TenantContext.get()).stream().map(c -> {
            List<Inscription> eleves = parClasse.getOrDefault(c.getId(), List.of());
            int enAttente = compter(eleves, decisions, StatutDecision.EN_ATTENTE), validees = compter(eleves, decisions, StatutDecision.VALIDEE);
            return new ClasseDecisionsDto(c.getId(), c.getNom(), eleves.size(), enAttente, validees,
                    (int) eleves.stream().filter(i -> i.getEleve().getStatutScolarite() != StatutScolarite.SORTI && !decisions.containsKey(i.getEleve().getId())).count());
        }).filter(c -> c.eleves() > 0).toList();
    }

    private static int compter(List<Inscription> eleves, Map<UUID, StatutDecision> decisions, StatutDecision statut) {
        return (int) eleves.stream().filter(i -> decisions.get(i.getEleve().getId()) == statut).count();
    }

    @Transactional(readOnly = true)
    public List<DecisionLigneDto> classe(UUID classeId) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        UUID annee = classe.getAnneeScolaire().getId();
        Map<UUID, Inscription> eleves = inscriptionRepository.findAdmis(classeId, TenantContext.get()).stream().collect(Collectors.toMap(i -> i.getEleve().getId(), i -> i, (a, b) -> a));
        List<DecisionFinAnnee> decisions = repository.deLAnnee(annee, TenantContext.get()).stream().filter(d -> eleves.containsKey(d.getEleve().getId()))
                .filter(d -> d.getStatut() == StatutDecision.VALIDEE || d.getEleve().getStatutScolarite() != StatutScolarite.SORTI).toList();
        if (decisions.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = decisions.stream().map(d -> d.getEleve().getId()).toList();
        Map<UUID, List<Bulletin>> bulletins = bulletinRepository.dernieresDeLAnnee(ids, annee).stream().sorted(Comparator.comparing(b -> b.getPeriode().getDateDebut())).collect(Collectors.groupingBy(b -> b.getEleve().getId()));
        Map<UUID, Long> incidents = incidentRepository.compter(ids, classe.getAnneeScolaire().getDateDebut(), classe.getAnneeScolaire().getDateFin()).stream().collect(Collectors.toMap(l -> (UUID) l[0], l -> (Long) l[1]));
        Map<UUID, List<String>> voeux = voeuRepository.findByInscriptionIdInOrderByRang(eleves.values().stream().map(Inscription::getId).toList()).stream()
                .collect(Collectors.groupingBy(v -> v.getInscription().getEleve().getId(), Collectors.mapping(v -> v.getFiliere().getLibelle(), Collectors.toList())));
        int bareme = regles.pour(classe).bareme().echelleMoyenne().intValue();
        return decisions.stream().map(d -> presenter(d, classe, bareme, bulletins.getOrDefault(d.getEleve().getId(), List.of()), incidents.getOrDefault(d.getEleve().getId(), 0L), voeux.getOrDefault(d.getEleve().getId(), List.of()))).toList();
    }

    private DecisionLigneDto presenter(DecisionFinAnnee d, Classe classe, int bareme, List<Bulletin> bulletins, long incidents, List<String> voeux) {
        Eleve e = d.getEleve();
        TypeSessionExamen technique = candidatureRepository.examensNationaux(e.getId(), classe.getAnneeScolaire().getId()).stream().filter(t -> t == TypeSessionExamen.CAP || t == TypeSessionExamen.BT).findFirst().orElse(null);
        var examen = technique != null ? technique.examen() : examens.examenPour(classe.getNiveau(), TenantContext.get()).orElse(null);
        var resultat = examen == null ? null : resultatRepository.findByEleveIdAndAnneeScolaireIdAndExamen(e.getId(), classe.getAnneeScolaire().getId(), examen).map(ResultatExamenNational::getResultat).orElse(null);
        Niveau niveau = d.getNiveauValide() != null ? d.getNiveauValide() : d.getNiveauPropose();
        List<BigDecimal> heures = bulletins.stream().map(Bulletin::getHeuresAbsence).filter(Objects::nonNull).toList();
        List<Integer> retards = bulletins.stream().map(Bulletin::getNombreRetards).filter(Objects::nonNull).toList();
        return new DecisionLigneDto(d.getId(), e.getId(), e.getMatricule(), e.getPrenom() + " " + e.getNom(), classe.getId(), classe.getNom(), bareme, d.getMoyenneAnnuelle(), bulletins.stream().map(Bulletin::getMoyenneGenerale).toList(),
                heures.isEmpty() ? null : heures.stream().reduce(BigDecimal.ZERO, BigDecimal::add), retards.isEmpty() ? null : retards.stream().mapToInt(Integer::intValue).sum(),
                bulletins.stream().map(Bulletin::getNoteConduite).filter(Objects::nonNull).reduce((a, b) -> b).orElse(null), incidents, e.getNombreRedoublements() == null ? 0 : e.getNombreRedoublements(), d.isAlerteRedoublements(),
                examen == null ? null : examen.libelle(), resultat, d.getProposition(), d.getTypeDecision(), d.getMotifSortie(), niveau == null ? null : niveau.getId(), niveau == null ? null : niveau.getLibelle(),
                d.getFiliereValidee() == null ? null : d.getFiliereValidee().getId(), d.getFiliereValidee() == null ? null : d.getFiliereValidee().getLibelle(), d.getMotif(), d.getFamilleEntendueLe(), d.getStatut(), d.getDateValidation(),
                d.getValidePar() == null ? null : d.getValidePar().getPrenom() + " " + d.getValidePar().getNom(), voeux);
    }

    // --- Réglages ---

    @Transactional(readOnly = true)
    public ReglagePassageDto reglages() {
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        ReglagePassage r = reglageRepository.de(TenantContext.get());
        return new ReglagePassageDto(ecole.getSeuilPassage(), ecole.getSeuilExamenConseil(), r.getRedoublementsMax(), r.getVoeuxMax(), r.getVoeuxJusquAu());
    }

    public ReglagePassageDto regler(ReglagePassageDto dto) {
        if (dto.seuilConseil().compareTo(dto.seuilPassage()) > 0) {
            throw new RegleGestionException("Le seuil des cas à examiner ne dépasse pas le seuil de passage.");
        }
        ReglagePassageDto avant = reglages();
        Etablissement ecole = etablissementRepository.findById(TenantContext.get()).orElseThrow();
        ecole.setSeuilPassage(dto.seuilPassage());
        ecole.setSeuilExamenConseil(dto.seuilConseil());
        reglageRepository.save(ReglagePassage.builder().etablissementId(TenantContext.get()).redoublementsMax(dto.redoublementsMax()).voeuxMax(dto.voeuxMax()).voeuxJusquAu(dto.voeuxJusquAu()).build());
        auteur.tracer("REGLAGE_PASSAGE", "Etablissement", TenantContext.get(), resume(avant), resume(dto));
        return reglages();
    }

    private static String resume(ReglagePassageDto r) {
        return "Passage à " + r.seuilPassage() + ", conseil à " + r.seuilConseil() + ", alerte à " + r.redoublementsMax() + " redoublements, vœux " + (r.voeuxJusquAu() == null ? "fermés" : "jusqu'au " + r.voeuxJusquAu());
    }
}
