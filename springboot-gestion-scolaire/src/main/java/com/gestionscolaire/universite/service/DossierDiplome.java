package com.gestionscolaire.universite.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.universite.model.DecisionJury;
import com.gestionscolaire.universite.model.EtatDocument;
import com.gestionscolaire.universite.model.Formation;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.Jury;
import com.gestionscolaire.universite.model.LigneProcesVerbal;
import com.gestionscolaire.universite.model.MoyenneSur;
import com.gestionscolaire.universite.model.NatureEquivalence;
import com.gestionscolaire.universite.model.ProcesVerbal;
import com.gestionscolaire.universite.model.Quitus;
import com.gestionscolaire.universite.model.SemestreReconnu;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutInscription;
import com.gestionscolaire.universite.repository.DocumentOfficielRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.JuryRepository;
import com.gestionscolaire.universite.repository.LigneProcesVerbalRepository;
import com.gestionscolaire.universite.repository.MaquetteRepository;
import com.gestionscolaire.universite.repository.ProcesVerbalRepository;
import com.gestionscolaire.universite.repository.QuitusRepository;
import com.gestionscolaire.universite.repository.SemestreReconnuRepository;
import com.gestionscolaire.universite.web.DiplomeDtos.CandidatDto;
import com.gestionscolaire.universite.web.DiplomeDtos.DocumentCourtDto;
import com.gestionscolaire.universite.web.DiplomeDtos.QuitusDto;
import com.gestionscolaire.universite.web.DiplomeDtos.ReglageDiplomeDto;
import com.gestionscolaire.universite.web.DiplomeDtos.SemestreDiplomeDto;
import com.gestionscolaire.universite.web.DiplomeDtos.UeDiplomeDto;
import com.gestionscolaire.universite.web.EvaluationDtos.ResultatUeDto;
import com.gestionscolaire.universite.web.JuryDtos.LignePvDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Crédits, dossier et quitus d'un étudiant en fin de formation : ce qui permet un diplôme, et ce qui l'empêche (EF-DIP-06). */
@Component
@RequiredArgsConstructor
class DossierDiplome {

    private final LigneProcesVerbalRepository ligneRepository;
    private final ProcesVerbalRepository pvRepository;
    private final JuryRepository juryRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final MaquetteRepository maquetteRepository;
    private final CompteEtudiant compteEtudiant;
    private final QuitusRepository quitusRepository;
    private final SemestreReconnuRepository reconnuRepository;
    private final DocumentOfficielRepository documentRepository;
    private final ReferentielNotes referentielNotes;
    private final SituationService situationService;
    private final UeReconnues ueReconnues;
    private final AnneeUniversitaireService anneeService;
    private final ContexteUniversite contexte;
    private final ObjectMapper json;

    /** obtenuLe, annee : signature du dernier procès-verbal utile ; à défaut, l'année d'inscription. parcours : toutes les inscriptions validées dans la formation. */
    record Dossier(InscriptionUniversitaire inscription, Eleve eleve, CandidatDto dto, LocalDate obtenuLe, String annee, List<InscriptionUniversitaire> parcours) {
    }

    /** Résultat d'un semestre dans un procès-verbal publié. */
    private record Jugement(Jury jury, ProcesVerbal pv, AnneeScolaire annee, LignePvDto ligne) {
    }

    List<Dossier> dossiers(Formation formation, Collection<InscriptionUniversitaire> inscriptions, ReglageDiplomeDto reglage) {
        if (inscriptions.isEmpty()) {
            return List.of();
        }
        Map<UUID, Eleve> eleves = referentielNotes.eleves(List.copyOf(inscriptions));
        List<UUID> ids = List.copyOf(eleves.keySet());
        Map<UUID, List<Jugement>> jugements = jugements(formation.getId(), ids);
        Map<UUID, List<SemestreReconnu>> reconnus = reconnuRepository.findByFormationIdAndEleveIdIn(formation.getId(), ids).stream().collect(Collectors.groupingBy(SemestreReconnu::getEleveId));
        Map<UUID, Map<String, UeReconnues.UeReconnue>> equivalences = ueReconnues.de(inscriptions);
        Map<UUID, List<Quitus>> quitus = quitusRepository.findByFormationIdAndEleveIdIn(formation.getId(), ids).stream().collect(Collectors.groupingBy(Quitus::getEleveId));
        Map<UUID, List<DocumentCourtDto>> documents = documentRepository.findByEleveIdInAndEtat(ids, EtatDocument.VALIDE).stream().filter(d -> d.getFormationId().equals(formation.getId()))
                .collect(Collectors.groupingBy(d -> d.getEleveId(), Collectors.mapping(d -> new DocumentCourtDto(d.getId(), d.getType(), d.getNumero()), Collectors.toList())));
        Map<UUID, List<InscriptionUniversitaire>> toutes = inscriptionRepository.findByEleveIdIn(ids).stream().filter(i -> i.getStatut() == StatutInscription.VALIDEE)
                .collect(Collectors.groupingBy(InscriptionUniversitaire::getEleveId));
        Map<UUID, CompteEtudiant.Etat> comptes = compteEtudiant.etats(toutes.values().stream().flatMap(List::stream).toList());
        Map<UUID, Situation> situations = situationService.situations(eleves.values());
        Map<UUID, Integer> requis = maquetteRepository.findAllById(inscriptions.stream().map(InscriptionUniversitaire::getMaquetteId).distinct().toList()).stream()
                .collect(Collectors.toMap(m -> m.getId(), m -> m.getRegles().getCreditsParSemestre()));

        return inscriptions.stream().filter(i -> eleves.containsKey(i.getEleveId())).map(i -> {
            Eleve e = eleves.get(i.getEleveId());
            List<Jugement> juges = jugements.getOrDefault(e.getId(), List.of());
            Map<Integer, SemestreReconnu> siens = reconnus.getOrDefault(e.getId(), List.of()).stream().collect(Collectors.toMap(SemestreReconnu::getSemestre, Function.identity()));
            List<SemestreDiplomeDto> semestres = IntStream.rangeClosed(1, formation.getNombreSemestres())
                    .mapToObj(s -> semestre(s, requis.get(i.getMaquetteId()), juges.stream().filter(j -> j.jury().getSemestre() == s).toList(), siens.get(s), equivalences.getOrDefault(i.getId(), Map.of()).values())).toList();
            BigDecimal moyenne = moyenne(semestres, reglage.moyenneSur());
            List<QuitusDto> accords = reglage.quitus().stream().map(service -> quitus.getOrDefault(e.getId(), List.of()).stream().filter(q -> q.getService().equals(service)).findFirst()
                    .map(q -> new QuitusDto(service, q.getDonneLe(), contexte.nomComplet(q.getEnregistreParId()))).orElseGet(() -> new QuitusDto(service, null, null))).toList();
            List<InscriptionUniversitaire> parcours = toutes.getOrDefault(e.getId(), List.of());

            List<String> bloquants = new ArrayList<>(semestres.stream().map(SemestreDiplomeDto::blocage).filter(Objects::nonNull).toList());
            if (juges.stream().anyMatch(j -> j.ligne().decision() == DecisionJury.EXCLUSION)) {
                bloquants.add("Un jury a décidé l'exclusion de cet étudiant.");
            }
            if (e.getDateNaissance() == null || AdmissionService.vide(e.getLieuNaissance()) == null) {
                bloquants.add("La date ou le lieu de naissance manque dans le dossier.");
            }
            if (situations.get(e.getId()) == Situation.SUSPENDU) {
                bloquants.add("L'étudiant est suspendu.");
            }
            if (reglage.soldeExige()) {
                long reste = parcours.stream().mapToLong(p -> comptes.get(p.getId()).compte().reste()).sum();
                if (reste > 0) {
                    bloquants.add("Il reste " + VueFinance.montant(reste) + " à payer.");
                }
            }
            accords.stream().filter(q -> q.donneLe() == null).forEach(q -> bloquants.add("Quitus à recevoir : " + q.service() + "."));

            Jugement dernier = juges.stream().max(Comparator.comparing(j -> j.pv().getSigneLe())).orElse(null);
            return new Dossier(i, e, new CandidatDto(i.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), semestres.stream().mapToInt(SemestreDiplomeDto::credits).sum(),
                    semestres.stream().mapToInt(SemestreDiplomeDto::requis).sum(), moyenne, ModelesDiplome.mention(moyenne, reglage.mentions()), semestres, accords, bloquants,
                    documents.getOrDefault(e.getId(), List.of()).stream().sorted(Comparator.comparing(DocumentCourtDto::type)).toList()),
                    dernier == null ? null : dernier.pv().getSigneLe().toLocalDate(), (dernier == null ? anneeService.annee(i.getAnneeId()) : dernier.annee()).getLibelle(),
                    parcours.stream().filter(p -> p.getFormationId().equals(formation.getId())).sorted(Comparator.comparing(InscriptionUniversitaire::getNiveau)
                            .thenComparing(InscriptionUniversitaire::getDateInscription)).toList());
        }).sorted(Comparator.comparing((Dossier d) -> d.eleve().getNom(), String.CASE_INSENSITIVE_ORDER).thenComparing(d -> d.eleve().getPrenom(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(d -> d.eleve().getMatricule())).toList();
    }

    /** Résultats publiés, UE et semestres reconnus d'un étudiant, du premier semestre à celui indiqué. */
    List<SemestreDiplomeDto> semestres(InscriptionUniversitaire i, int jusqua) {
        List<UUID> ids = List.of(i.getEleveId());
        List<Jugement> juges = jugements(i.getFormationId(), ids).getOrDefault(i.getEleveId(), List.of());
        Map<Integer, SemestreReconnu> reconnus = reconnuRepository.findByFormationIdAndEleveIdIn(i.getFormationId(), ids).stream()
                .collect(Collectors.toMap(SemestreReconnu::getSemestre, Function.identity()));
        int requis = maquetteRepository.findById(i.getMaquetteId()).orElseThrow().getRegles().getCreditsParSemestre();
        Collection<UeReconnues.UeReconnue> equivalences = ueReconnues.de(i).values();
        return IntStream.rangeClosed(1, jusqua).mapToObj(s -> semestre(s, requis, juges.stream().filter(j -> j.jury().getSemestre() == s).toList(), reconnus.get(s), equivalences)).toList();
    }

    /** Du plus ancien au plus récent. */
    private Map<UUID, List<Jugement>> jugements(UUID formationId, List<UUID> eleveIds) {
        List<LigneProcesVerbal> lignes = ligneRepository.enVigueur(eleveIds);
        Map<UUID, ProcesVerbal> pvs = pvRepository.findAllById(lignes.stream().map(LigneProcesVerbal::getPvId).distinct().toList()).stream().filter(ProcesVerbal::estPublie)
                .collect(Collectors.toMap(ProcesVerbal::getId, Function.identity()));
        Map<UUID, Jury> jurys = juryRepository.findAllById(pvs.values().stream().map(ProcesVerbal::getJuryId).toList()).stream().filter(j -> j.getFormationId().equals(formationId))
                .collect(Collectors.toMap(Jury::getId, Function.identity()));
        Map<UUID, AnneeScolaire> annees = jurys.values().stream().map(Jury::getAnneeId).distinct().collect(Collectors.toMap(Function.identity(), anneeService::annee));
        return lignes.stream().filter(l -> pvs.containsKey(l.getPvId()) && jurys.containsKey(pvs.get(l.getPvId()).getJuryId())).collect(Collectors.groupingBy(LigneProcesVerbal::getEleveId,
                Collectors.collectingAndThen(Collectors.toList(), siennes -> siennes.stream().map(l -> {
                    ProcesVerbal pv = pvs.get(l.getPvId());
                    Jury jury = jurys.get(pv.getJuryId());
                    return new Jugement(jury, pv, annees.get(jury.getAnneeId()), lire(l.getDetail()));
                }).sorted(Comparator.comparing((Jugement j) -> j.annee().getDateDebut()).thenComparing(j -> j.jury().getSession())).toList())));
    }

    /** Une UE acquise un jour l'est pour de bon (RG-EVA-05). */
    static SemestreDiplomeDto semestre(int numero, int requis, List<UeJugee> ues, BigDecimal moyenneSeule, DecisionJury derniere, String source, SemestreReconnu reconnu) {
        Map<String, UeDiplomeDto> acquises = new TreeMap<>();
        Map<String, Integer> manquantes = new TreeMap<>();
        for (UeJugee ue : ues) {
            if (ue.acquise()) {
                acquises.put(ue.ue().code(), ue.ue());
                manquantes.remove(ue.ue().code());
            } else if (!acquises.containsKey(ue.ue().code())) {
                manquantes.put(ue.ue().code(), ue.ue().credits());
            }
        }
        int credits = acquises.values().stream().mapToInt(UeDiplomeDto::credits).sum();
        String debut = "Semestre " + numero + " : ";
        if (derniere == DecisionJury.AJOURNE) {
            return new SemestreDiplomeDto(numero, credits, requis, null, source, null, false, debut + "le jury a décidé « " + derniere.getLibelle() + " ».", List.copyOf(acquises.values()));
        }
        if (credits >= requis) {
            return new SemestreDiplomeDto(numero, credits, requis, moyenneSeule != null ? moyenneSeule : ponderer(acquises.values()), source, null, false, null, List.copyOf(acquises.values()));
        }
        if (reconnu != null && manquantes.isEmpty()) {
            return new SemestreDiplomeDto(numero, requis, requis, reconnu.getMoyenne(), "Reconnu : " + reconnu.getReference(), reconnu.getId(), false, null, List.copyOf(acquises.values()));
        }
        String blocage = ues.isEmpty() ? "aucun résultat publié." : (requis - credits) + " crédits manquent" + (manquantes.isEmpty() ? "." : " (" + String.join(", ", manquantes.keySet()) + ").");
        return new SemestreDiplomeDto(numero, credits, requis, null, source, reconnu == null ? null : reconnu.getId(), manquantes.isEmpty(), debut + blocage, List.copyOf(acquises.values()));
    }

    record UeJugee(UeDiplomeDto ue, boolean acquise) {
    }

    private static SemestreDiplomeDto semestre(int numero, int requis, List<Jugement> juges, SemestreReconnu reconnu, Collection<UeReconnues.UeReconnue> equivalences) {
        List<UeReconnues.UeReconnue> siennes = equivalences.stream().filter(r -> r.ue().getSemestre() == numero).toList();
        List<UeJugee> ues = Stream.concat(siennes.stream().map(r -> new UeJugee(new UeDiplomeDto(r.ue().getCode(), r.ue().getIntitule(), r.ue().getCredits(), r.ue().getMoyenne()), true)),
                juges.stream().flatMap(j -> j.ligne().resultat().ues().stream()).map(DossierDiplome::jugee)).toList();
        String sources = Stream.concat(juges.stream().map(j -> j.pv().getNumero()), siennes.stream().map(UeReconnues.UeReconnue::decision).filter(d -> d.getNature() == NatureEquivalence.EQUIVALENCE)
                .map(d -> "Équivalence : " + d.getReference())).distinct().collect(Collectors.joining(", "));
        Jugement dernier = juges.isEmpty() ? null : juges.get(juges.size() - 1);
        // Le dernier jury a jugé tout le semestre : sa moyenne est celle du relevé.
        boolean entier = dernier != null && dernier.ligne().resultat().creditsAcquis() >= requis;
        return semestre(numero, requis, ues, entier ? dernier.ligne().resultat().moyenne() : null, dernier == null ? null : dernier.ligne().decision(),
                sources.isEmpty() ? null : sources, reconnu);
    }

    private static UeJugee jugee(ResultatUeDto ue) {
        return new UeJugee(new UeDiplomeDto(ue.code(), ue.intitule(), ue.credits(), ue.moyenne()), CalculNotes.EtatUe.valueOf(ue.etat()).acquise());
    }

    /** Une UE reconnue sans note ne compte pas dans la moyenne. */
    private static BigDecimal ponderer(Collection<UeDiplomeDto> ues) {
        List<UeDiplomeDto> notees = ues.stream().filter(ue -> ue.moyenne() != null).toList();
        int credits = notees.stream().mapToInt(UeDiplomeDto::credits).sum();
        return credits == 0 ? null : notees.stream().map(ue -> ue.moyenne().multiply(BigDecimal.valueOf(ue.credits())))
                .reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(credits), 2, RoundingMode.HALF_UP);
    }

    /** Moyenne des semestres qui comptent pour la mention ; absente s'il en manque une. */
    static BigDecimal moyenne(List<SemestreDiplomeDto> semestres, MoyenneSur sur) {
        List<SemestreDiplomeDto> comptes = sur == MoyenneSur.FORMATION ? semestres : semestres.subList(Math.max(0, (semestres.size() - 1) / 2 * 2), semestres.size());
        return comptes.isEmpty() || comptes.stream().anyMatch(s -> s.moyenne() == null) ? null
                : comptes.stream().map(SemestreDiplomeDto::moyenne).reduce(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal.valueOf(comptes.size()), 2, RoundingMode.HALF_UP);
    }

    private LignePvDto lire(String detail) {
        try {
            return json.readValue(detail, LignePvDto.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
