package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.storage.StorageService;
import com.gestionscolaire.universite.model.Candidature;
import com.gestionscolaire.universite.model.Equivalence;
import com.gestionscolaire.universite.model.EquivalenceUe;
import com.gestionscolaire.universite.model.EtatDocument;
import com.gestionscolaire.universite.model.InscriptionUe;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.NatureEquivalence;
import com.gestionscolaire.universite.model.NatureUe;
import com.gestionscolaire.universite.model.SemestreReconnu;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.model.TypeInscriptionUniversitaire;
import com.gestionscolaire.universite.model.Ue;
import com.gestionscolaire.universite.repository.CandidatureRepository;
import com.gestionscolaire.universite.repository.DocumentOfficielRepository;
import com.gestionscolaire.universite.repository.EquivalenceRepository;
import com.gestionscolaire.universite.repository.EquivalenceUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUeRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.SemestreReconnuRepository;
import com.gestionscolaire.universite.repository.UeRepository;
import com.gestionscolaire.universite.web.ProgrammeDtos.EquivalenceDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.EquivalenceSaisieDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.EquivalencesDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.UePossibleDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.UeReconnueDto;
import com.gestionscolaire.universite.web.ProgrammeDtos.UeSaisieDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Décisions qui reconnaissent des UE : équivalences d'un étudiant venu d'ailleurs, et UE gardées par un redoublant (EF-ADM-10, RG-EVA-05). */
@Service
@RequiredArgsConstructor
@Transactional
public class EquivalenceService {

    private static final String DOSSIER = "universite-equivalences";

    private final EquivalenceRepository equivalenceRepository;
    private final EquivalenceUeRepository equivalenceUeRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final InscriptionUeRepository inscriptionUeRepository;
    private final CandidatureRepository candidatureRepository;
    private final SemestreReconnuRepository reconnuRepository;
    private final DocumentOfficielRepository documentRepository;
    private final UeRepository ueRepository;
    private final UeReconnues ueReconnues;
    private final UeJugees ueJugees;
    private final EffetsJury effetsJury;
    private final AnneeUniversitaireService anneeService;
    private final PieceDeposee pieceDeposee;
    private final StorageService storageService;
    private final SecurityService securityService;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public EquivalencesDto lister(UUID inscriptionId) {
        return presenter(inscription(inscriptionId));
    }

    private EquivalencesDto presenter(InscriptionUniversitaire i) {
        List<UUID> valables = ueReconnues.de(i).values().stream().map(r -> r.decision().getId()).distinct().toList();
        List<Equivalence> decisions = equivalenceRepository.findAllById(valables);
        Map<UUID, List<EquivalenceUe>> ues = equivalenceUeRepository.findByEquivalenceIdInOrderBySemestreAscCodeAsc(valables).stream().collect(Collectors.groupingBy(EquivalenceUe::getEquivalenceId));
        List<EquivalenceDto> dtos = decisions.stream().sorted(Comparator.comparing(Equivalence::getDecideeLe).thenComparing(Equivalence::getSaisieLe)).map(d -> new EquivalenceDto(d.getId(), d.getNature(),
                d.getOrigine(), d.getReference(), d.getDecideeLe(), d.getCommentaire(), d.getNomFichier(), d.getSaisieLe(), contexte.nomComplet(d.getSaisieParId()),
                ues.get(d.getId()).stream().mapToInt(EquivalenceUe::getCredits).sum(),
                ues.get(d.getId()).stream().map(u -> new UeReconnueDto(u.getId(), u.getCode(), u.getIntitule(), u.getSemestre(), u.getCredits(), u.getMoyenne())).toList())).toList();
        Candidature candidature = i.getCandidatureId() == null ? null : candidatureRepository.findById(i.getCandidatureId()).orElse(null);
        return new EquivalencesDto(candidature != null && candidature.getEquivalence() != null ? candidature.getEquivalence()
                : i.getType() == TypeInscriptionUniversitaire.EQUIVALENCE ? i.getJustification() : null, candidature == null ? null : candidature.getCreditsReconnus(),
                dtos.stream().filter(d -> d.nature() == NatureEquivalence.EQUIVALENCE).mapToInt(EquivalenceDto::credits).sum(), dtos,
                possibles(i).stream().map(ue -> new UePossibleDto(ue.getId(), ue.getCode(), ue.getIntitule(), ue.getSemestre(), ue.getCredits())).toList());
    }

    /** UE de la maquette, jusqu'à l'année d'études de l'inscription, ni jugées ici ni déjà reconnues. Une option de l'année doit d'abord être choisie. */
    private List<Ue> possibles(InscriptionUniversitaire i) {
        Set<String> ecartees = new HashSet<>(ueJugees.de(i).keySet());
        ecartees.addAll(ueReconnues.de(i).keySet());
        Set<Integer> semestres = reconnuRepository.findByFormationIdAndEleveIdIn(i.getFormationId(), List.of(i.getEleveId())).stream().map(SemestreReconnu::getSemestre).collect(Collectors.toSet());
        Set<UUID> suivies = inscriptionUeRepository.findByInscriptionId(i.getId()).stream().map(InscriptionUe::getUeId).collect(Collectors.toSet());
        return ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(i.getMaquetteId()).stream()
                .filter(ue -> ue.getSemestre() <= 2 * i.getNiveau() && !semestres.contains(ue.getSemestre()) && !ecartees.contains(UeReconnues.cle(ue.getCode())))
                .filter(ue -> ue.getNature() != NatureUe.OPTIONNELLE || (ue.getSemestre() + 1) / 2 < i.getNiveau() || suivies.contains(ue.getId())).toList();
    }

    public EquivalencesDto enregistrer(EquivalenceSaisieDto dto, MultipartFile fichier) {
        InscriptionUniversitaire i = modifiable(dto.inscriptionId());
        Map<UUID, Ue> possibles = possibles(i).stream().collect(Collectors.toMap(Ue::getId, Function.identity()));
        Map<UUID, UeSaisieDto> demandees = dto.ues().stream().collect(Collectors.toMap(UeSaisieDto::ueId, Function.identity(), (a, b) -> {
            throw new RegleGestionException("Une UE figure deux fois dans cette décision.");
        }));
        if (!possibles.keySet().containsAll(demandees.keySet())) {
            throw new RegleGestionException("Une de ces UE ne peut pas être reconnue : elle est déjà acquise, déjà jugée ici, ou n'est pas suivie. Rechargez la page.");
        }
        List<Ue> ues = demandees.keySet().stream().map(possibles::get).toList();
        exigerSansEffet(i, ues.stream().map(Ue::getSemestre).collect(Collectors.toSet()));
        boolean jointe = fichier != null && !fichier.isEmpty();
        Equivalence decision = equivalenceRepository.saveAndFlush(Equivalence.builder().inscriptionId(i.getId()).nature(NatureEquivalence.EQUIVALENCE).origine(dto.origine().trim())
                .reference(dto.reference().trim()).decideeLe(dto.decideeLe()).commentaire(AdmissionService.vide(dto.commentaire())).fichier(jointe ? pieceDeposee.ranger(DOSSIER, fichier) : null)
                .nomFichier(jointe ? PieceDeposee.nomAffichable(fichier.getOriginalFilename(), "decision") : null).saisieLe(LocalDateTime.now()).saisieParId(contexte.utilisateurId()).build());
        List<EquivalenceUe> lignes = equivalenceUeRepository.saveAllAndFlush(ues.stream().map(ue -> EquivalenceUe.builder().equivalenceId(decision.getId()).code(ue.getCode()).intitule(ue.getIntitule())
                .semestre(ue.getSemestre()).credits(ue.getCredits()).moyenne(demandees.get(ue.getId()).moyenne()).build()).toList());
        contexte.tracer("EQUIVALENCE", "InscriptionUniversitaire", i.getId(), null, decrire(decision, lignes));
        return presenter(i);
    }

    /** RG-EVA-05 : un redoublant ne repasse pas les UE de l'année qu'il a acquises devant un jury. */
    void garderAcquis(InscriptionUniversitaire i) {
        Map<String, UeJugees.UeJugee> acquises = ueJugees.de(i).entrySet().stream().filter(e -> e.getValue().acquise()).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        Set<String> reconnues = ueReconnues.de(i).keySet();
        List<Ue> ues = ueRepository.findByMaquetteIdOrderBySemestreAscCodeAsc(i.getMaquetteId()).stream().filter(ue -> (ue.getSemestre() + 1) / 2 == i.getNiveau())
                .filter(ue -> acquises.containsKey(UeReconnues.cle(ue.getCode())) && !reconnues.contains(UeReconnues.cle(ue.getCode()))).toList();
        if (ues.isEmpty()) {
            return;
        }
        List<UeJugees.UeJugee> jugements = ues.stream().map(ue -> acquises.get(UeReconnues.cle(ue.getCode()))).toList();
        String numeros = jugements.stream().map(j -> j.pv().getNumero()).distinct().sorted().collect(Collectors.joining(", "));
        LocalDate derniere = jugements.stream().map(j -> j.pv().getSigneLe().toLocalDate()).max(LocalDate::compareTo).orElseThrow();
        Equivalence decision = equivalenceRepository.saveAndFlush(Equivalence.builder().inscriptionId(i.getId()).nature(NatureEquivalence.JURY).origine("UE acquises avant le redoublement")
                .reference(numeros.length() > 200 ? numeros.substring(0, 200) : numeros).decideeLe(derniere).saisieLe(LocalDateTime.now()).saisieParId(contexte.utilisateurId()).build());
        List<EquivalenceUe> lignes = equivalenceUeRepository.saveAllAndFlush(ues.stream().map(ue -> EquivalenceUe.builder().equivalenceId(decision.getId()).code(ue.getCode()).intitule(ue.getIntitule())
                .semestre(ue.getSemestre()).credits(ue.getCredits()).moyenne(acquises.get(UeReconnues.cle(ue.getCode())).ue().moyenne()).build()).toList());
        // L'option acquise reste celle de l'étudiant ; les UE obligatoires sont déjà suivies d'office.
        inscriptionUeRepository.saveAllAndFlush(ues.stream().filter(ue -> ue.getNature() == NatureUe.OPTIONNELLE)
                .map(ue -> InscriptionUe.builder().inscriptionId(i.getId()).ueId(ue.getId()).build()).toList());
        contexte.tracer("UE_CONSERVEES", "InscriptionUniversitaire", i.getId(), null, decrire(decision, lignes));
    }

    public EquivalencesDto retirer(UUID inscriptionId, UUID id) {
        InscriptionUniversitaire i = modifiable(inscriptionId);
        Equivalence decision = decision(i, id);
        retirer(i, decision, equivalenceUeRepository.findByEquivalenceIdInOrderBySemestreAscCodeAsc(List.of(id)));
        return presenter(i);
    }

    /** L'étudiant suivra cette UE. La décision disparaît avec sa dernière UE. */
    public EquivalencesDto retirerUe(UUID inscriptionId, UUID id, UUID ligneId) {
        InscriptionUniversitaire i = modifiable(inscriptionId);
        Equivalence decision = decision(i, id);
        retirer(i, decision, equivalenceUeRepository.findByEquivalenceIdInOrderBySemestreAscCodeAsc(List.of(id)).stream().filter(l -> l.getId().equals(ligneId)).toList());
        return presenter(i);
    }

    private void retirer(InscriptionUniversitaire i, Equivalence decision, List<EquivalenceUe> lignes) {
        if (lignes.isEmpty()) {
            throw new ResourceNotFoundException("Cette UE n'est plus reconnue : rechargez la page.");
        }
        exigerSansEffet(i, lignes.stream().map(EquivalenceUe::getSemestre).collect(Collectors.toSet()));
        Set<String> comptees = ueJugees.de(i).entrySet().stream().filter(e -> CalculNotes.EtatUe.RECONNUE.name().equals(e.getValue().ue().etat())).map(Map.Entry::getKey).collect(Collectors.toSet());
        lignes.stream().filter(l -> comptees.contains(UeReconnues.cle(l.getCode()))).findFirst().ifPresent(l -> {
            throw new RegleGestionException("Un procès-verbal signé compte « " + l.getCode() + " » comme reconnue : la direction doit d'abord rouvrir la délibération.");
        });
        String avant = decrire(decision, lignes);
        equivalenceUeRepository.deleteAllInBatch(lignes);
        if (equivalenceUeRepository.findByEquivalenceIdInOrderBySemestreAscCodeAsc(List.of(decision.getId())).isEmpty()) {
            equivalenceRepository.delete(decision);
            equivalenceRepository.flush();
            if (decision.getFichier() != null) {
                pieceDeposee.effacer(decision.getFichier());
            }
        }
        contexte.tracer("RETRAIT_EQUIVALENCE", "InscriptionUniversitaire", i.getId(), avant, null);
    }

    @Transactional(readOnly = true)
    public PieceEtudiantService.Fichier fichier(UUID inscriptionId, UUID id) {
        Equivalence decision = decision(inscription(inscriptionId), id);
        if (decision.getFichier() == null) {
            throw new ResourceNotFoundException("Aucun document n'est joint à cette décision.");
        }
        return new PieceEtudiantService.Fichier(decision.getNomFichier(), decision.getFichier(), storageService.lire(decision.getFichier()));
    }

    // --- Contrôles ---

    private Equivalence decision(InscriptionUniversitaire i, UUID id) {
        return ueReconnues.de(i).values().stream().map(UeReconnues.UeReconnue::decision).filter(d -> d.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Équivalence", id));
    }

    private InscriptionUniversitaire inscription(UUID id) {
        InscriptionUniversitaire i = inscriptionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Inscription", id));
        securityService.verifierMemeEtablissement(i.getEtablissementId());
        return i;
    }

    private InscriptionUniversitaire modifiable(UUID id) {
        inscription(id);
        InscriptionUniversitaire i = inscriptionRepository.verrouiller(id).orElseThrow();
        anneeService.nonCloturee(i.getAnneeId());
        if (i.getStatut() == StatutInscription.ANNULEE) {
            throw new RegleGestionException("Cette inscription est annulée.");
        }
        return i;
    }

    /** Ni un jury ouvert ou signé, ni un document officiel ne s'appuie sur ces semestres. */
    private void exigerSansEffet(InscriptionUniversitaire i, Collection<Integer> semestres) {
        documentRepository.findByEleveIdInAndEtat(List.of(i.getEleveId()), EtatDocument.VALIDE).stream().filter(d -> d.getFormationId().equals(i.getFormationId())).findFirst().ifPresent(d -> {
            throw new RegleGestionException("Le document " + d.getNumero() + " s'appuie sur les résultats de cet étudiant : annulez-le d'abord.");
        });
        LocalDate debut = anneeService.annee(i.getAnneeId()).getDateDebut();
        List<InscriptionUniversitaire> concernees = inscriptionRepository.findByEleveId(i.getEleveId()).stream()
                .filter(x -> x.getFormationId().equals(i.getFormationId()) && x.getStatut() != StatutInscription.ANNULEE && !anneeService.annee(x.getAnneeId()).getDateDebut().isBefore(debut)).toList();
        for (InscriptionUniversitaire x : concernees) {
            semestres.stream().filter(s -> (s + 1) / 2 == x.getNiveau()).forEach(s -> effetsJury.exigerNotesLibres(x.getAnneeId(), x.getFormationId(), s));
        }
    }

    private static String decrire(Equivalence d, List<EquivalenceUe> ues) {
        return d.getOrigine() + ", " + d.getReference() + " : " + ues.stream().map(u -> u.getCode() + (u.getMoyenne() == null ? "" : " (" + u.getMoyenne().toPlainString() + ")")).collect(Collectors.joining(", "));
    }
}
