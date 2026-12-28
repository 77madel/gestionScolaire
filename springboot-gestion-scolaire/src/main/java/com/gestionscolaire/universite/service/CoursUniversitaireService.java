package com.gestionscolaire.universite.service;

import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.universite.model.CahierTexte;
import com.gestionscolaire.universite.model.ContenuCours;
import com.gestionscolaire.universite.model.DepotDevoir;
import com.gestionscolaire.universite.model.DevoirCours;
import com.gestionscolaire.universite.model.InscriptionUniversitaire;
import com.gestionscolaire.universite.model.ReglageCours;
import com.gestionscolaire.universite.model.Seance;
import com.gestionscolaire.universite.model.SupportCours;
import com.gestionscolaire.universite.repository.CahierTexteRepository;
import com.gestionscolaire.universite.repository.DepotDevoirRepository;
import com.gestionscolaire.universite.repository.DevoirCoursRepository;
import com.gestionscolaire.universite.repository.InscriptionUniversitaireRepository;
import com.gestionscolaire.universite.repository.ReglageCoursRepository;
import com.gestionscolaire.universite.repository.SupportCoursRepository;
import com.gestionscolaire.universite.service.EspaceCours.Acces;
import com.gestionscolaire.universite.service.ReferentielNotes.Cours;
import com.gestionscolaire.universite.service.ReferentielNotes.Etudiant;
import com.gestionscolaire.universite.web.CoursDtos.AbsentDto;
import com.gestionscolaire.universite.web.CoursDtos.CahierDto;
import com.gestionscolaire.universite.web.CoursDtos.CoursDto;
import com.gestionscolaire.universite.web.CoursDtos.DepotDto;
import com.gestionscolaire.universite.web.CoursDtos.DevoirDetailDto;
import com.gestionscolaire.universite.web.CoursDtos.DevoirDto;
import com.gestionscolaire.universite.web.CoursDtos.EspaceCoursDto;
import com.gestionscolaire.universite.web.CoursDtos.GroupeCoursDto;
import com.gestionscolaire.universite.web.CoursDtos.ReglageCoursDto;
import com.gestionscolaire.universite.web.CoursDtos.SeanceCoursDto;
import com.gestionscolaire.universite.web.CoursDtos.SupportDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Cours vus par ceux qui les donnent, les suivent ou les contrôlent : documents, cahier de textes et devoirs (EF-CRS). */
@Service
@RequiredArgsConstructor
@Transactional
public class CoursUniversitaireService {

    private final EspaceCours espace;
    private final ReferentielNotes referentielNotes;
    private final SupportCoursRepository supportRepository;
    private final CahierTexteRepository cahierRepository;
    private final DevoirCoursRepository devoirRepository;
    private final DepotDevoirRepository depotRepository;
    private final ReglageCoursRepository reglageRepository;
    private final InscriptionUniversitaireRepository inscriptionRepository;
    private final AnneeUniversitaireService anneeService;
    private final ContexteUniversite contexte;

    /** Contenu d'un cours que la personne connectée peut voir. */
    private record Contenu(List<SupportCours> supports, List<CahierTexte> cahier, List<DevoirCours> devoirs, Map<UUID, List<DepotDevoir>> depots) {
    }

    // --- Listes ---

    @Transactional(readOnly = true)
    public List<CoursDto> miens() {
        return referentielNotes.miens().stream().map(c -> resumer(new Acces(c, null, Set.of()))).toList();
    }

    @Transactional(readOnly = true)
    public List<CoursDto> semestre(UUID anneeId, UUID formationId, int semestre) {
        return referentielNotes.semestre(anneeId, formationId, semestre).stream().map(c -> resumer(new Acces(c, null, Set.of()))).toList();
    }

    @Transactional(readOnly = true)
    public List<CoursDto> suivis() {
        return espace.suivis().stream().map(this::resumer).toList();
    }

    // --- Un cours ---

    @Transactional(readOnly = true)
    public EspaceCoursDto pourEnseignant(UUID anneeId, UUID ecId) {
        return detail(espace.enseignement(anneeId, ecId));
    }

    @Transactional(readOnly = true)
    public EspaceCoursDto pourEtudiant(UUID anneeId, UUID ecId) {
        return detail(espace.suivi(anneeId, ecId));
    }

    EspaceCoursDto detail(Cours cours) {
        return detail(new Acces(cours, null, Set.of()));
    }

    EspaceCoursDto detail(Acces a) {
        Cours cours = a.cours();
        Contenu contenu = contenu(a);
        boolean cloture = anneeService.estCloturee(cours.annee().getId());
        boolean redacteur = !a.etudiant() && !cloture && referentielNotes.estEnseignant();
        Function<ContenuCours, String> cibles = espace.cibles(cours, Stream.of(contenu.supports(), contenu.cahier(), contenu.devoirs()).flatMap(List::stream).toList());
        Presentation p = new Presentation(a, cibles, contexte.utilisateur(), new HashMap<>());
        List<Etudiant> etudiants = a.etudiant() ? List.of() : referentielNotes.etudiants(cours);
        return new EspaceCoursDto(resumer(a, contenu), cloture, redacteur,
                redacteur ? espace.siens(cours).stream().map(g -> new GroupeCoursDto(g.getId(), EspaceCours.nommer(cours, Set.of(g.getId())))).toList() : List.of(),
                redacteur ? seances(cours, contenu.cahier()) : List.of(),
                contenu.supports().stream().map(s -> presenter(p, s)).toList(), contenu.cahier().stream().map(c -> presenter(p, c)).toList(),
                contenu.devoirs().stream().map(d -> presenter(p, d, contenu.depots().getOrDefault(d.getId(), List.of()), etudiants)).toList(), reglage());
    }

    private List<SeanceCoursDto> seances(Cours cours, List<CahierTexte> cahier) {
        List<Seance> seances = espace.sesSeances(cours);
        Map<UUID, Set<UUID>> groupes = espace.groupesDe(seances.stream().map(Seance::getId).toList());
        Set<UUID> remplies = remplies(cahier);
        LocalDateTime maintenant = LocalDateTime.now();
        return seances.stream().map(s -> new SeanceCoursDto(s.getId(), s.getDebut(), s.getFin(), EspaceCours.nommer(cours, groupes.getOrDefault(s.getId(), Set.of())),
                !s.getDebut().isAfter(maintenant), remplies.contains(s.getId()))).toList();
    }

    private static Set<UUID> remplies(List<CahierTexte> cahier) {
        return cahier.stream().map(CahierTexte::getSeanceId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** L'étudiant ne voit que ce qui lui est destiné et déjà publié (EF-CRS-02 et 03). */
    private Contenu contenu(Acces a) {
        UUID annee = a.cours().annee().getId();
        String code = a.cours().code();
        List<SupportCours> supports = supportRepository.findByAnneeIdAndEcCodeOrderByPublieLeDesc(annee, code);
        List<CahierTexte> cahier = cahierRepository.findByAnneeIdAndEcCodeOrderByJourDescCreeLeDesc(annee, code);
        List<DevoirCours> devoirs = devoirRepository.findByAnneeIdAndEcCodeOrderByLimiteDesc(annee, code);
        if (a.etudiant()) {
            LocalDateTime maintenant = LocalDateTime.now();
            Map<UUID, Set<UUID>> seances = espace.groupesDesSeances(Stream.of(supports, cahier).flatMap(List::stream).toList());
            supports = supports.stream().filter(s -> !s.getPublieLe().isAfter(maintenant) && EspaceCours.concerne(s, a.groupes(), seances)).toList();
            cahier = cahier.stream().filter(c -> EspaceCours.concerne(c, a.groupes(), seances)).toList();
            devoirs = devoirs.stream().filter(d -> !d.getPublieLe().isAfter(maintenant) && EspaceCours.concerne(d, a.groupes(), seances)).toList();
        }
        List<DepotDevoir> depots = depotRepository.findByDevoirIdIn(devoirs.stream().map(DevoirCours::getId).toList());
        return new Contenu(supports, cahier, devoirs, depots.stream().filter(d -> !a.etudiant() || d.getInscriptionId().equals(a.inscription().getId()))
                .collect(Collectors.groupingBy(DepotDevoir::getDevoirId)));
    }

    private CoursDto resumer(Acces a) {
        return resumer(a, contenu(a));
    }

    private CoursDto resumer(Acces a, Contenu contenu) {
        Cours c = a.cours();
        LocalDateTime maintenant = LocalDateTime.now();
        List<Seance> passees = a.etudiant() ? List.of() : (referentielNotes.estEnseignant() ? espace.sesSeances(c) : espace.seances(c)).stream()
                .filter(s -> !s.getDebut().isAfter(maintenant)).toList();
        Set<UUID> remplies = remplies(contenu.cahier());
        return new CoursDto(c.annee().getId(), c.annee().getLibelle(), c.ec().getId(), c.code(), c.ec().getIntitule(), c.formation().getIntitule(), c.ue().getSemestre(),
                ReferentielNotes.noms(a.etudiant() ? c.groupes().stream().filter(g -> a.groupes().contains(g.getId())).toList() : referentielNotes.estEnseignant() ? espace.siens(c) : c.groupes()),
                referentielNotes.enseignants(c).stream().map(ReferentielPlanning::nom).toList(), contenu.supports().size(), passees.size(),
                (int) passees.stream().filter(s -> remplies.contains(s.getId())).count(), contenu.devoirs().size(),
                a.etudiant() ? (int) contenu.devoirs().stream().filter(d -> !contenu.depots().containsKey(d.getId()) && refus(d, null) == null).count() : 0);
    }

    // --- Présentation ---

    private record Presentation(Acces acces, Function<ContenuCours, String> cibles, Utilisateur moi, Map<UUID, String> noms) {
    }

    private String auteur(Presentation p, ContenuCours c) {
        return c.getAuteurId() == null ? null : p.noms().computeIfAbsent(c.getAuteurId(), contexte::nomComplet);
    }

    private boolean modifiable(Presentation p, ContenuCours c) {
        return !p.acces().etudiant() && espace.modifiable(p.acces().cours(), c, p.moi());
    }

    private SupportDto presenter(Presentation p, SupportCours s) {
        return new SupportDto(s.getId(), s.getTitre(), s.getDescription(), s.getLien(), s.getNomFichier(), s.getPoids(), s.getPublieLe(), !s.getPublieLe().isAfter(LocalDateTime.now()),
                s.getGroupeId(), s.getSeanceId(), p.cibles().apply(s), auteur(p, s), modifiable(p, s));
    }

    private CahierDto presenter(Presentation p, CahierTexte c) {
        return new CahierDto(c.getId(), c.getJour(), c.getContenu(), c.getTravail(), c.getTravailPour(), c.getGroupeId(), c.getSeanceId(), p.cibles().apply(c), auteur(p, c), modifiable(p, c));
    }

    private DevoirDto presenter(Presentation p, DevoirCours d, List<DepotDevoir> depots, List<Etudiant> etudiants) {
        DepotDevoir mien = p.acces().etudiant() && !depots.isEmpty() ? depots.get(0) : null;
        int attendus = (int) etudiants.stream().filter(e -> d.getGroupeId() == null || e.groupes().stream().anyMatch(g -> g.getId().equals(d.getGroupeId()))).count();
        return new DevoirDto(d.getId(), d.getTitre(), d.getConsigne(), d.getNomFichier(), d.getPoids(), d.getPublieLe(), !d.getPublieLe().isAfter(LocalDateTime.now()), d.getLimite(),
                d.isRetardAccepte(), d.getGroupeId(), p.cibles().apply(d), auteur(p, d), modifiable(p, d), p.acces().etudiant() ? 0 : depots.size(), attendus,
                mien == null ? null : presenter(mien, null), p.acces().etudiant() ? refus(d, mien) : null);
    }

    private static DepotDto presenter(DepotDevoir d, Eleve e) {
        return new DepotDto(d.getId(), d.getNumero(), e == null ? null : e.getPrenom() + " " + e.getNom(), e == null ? null : e.getMatricule(), d.getNomFichier(), d.getPoids(),
                d.getEmpreinte(), d.getCommentaire(), d.getDeposeLe(), d.isEnRetard(), d.getRetour(), d.getRetourLe());
    }

    /** Pourquoi l'étudiant ne peut pas, ou plus, remettre son travail. */
    static String refus(DevoirCours d, DepotDevoir depot) {
        if (depot != null && depot.getRetour() != null) {
            return "L'enseignant a déjà répondu à votre travail.";
        }
        boolean depasse = LocalDateTime.now().isAfter(d.getLimite());
        if (depasse && !d.isRetardAccepte()) {
            return "La date limite est passée depuis le " + d.getLimite().format(AnnonceCours.INSTANT) + ".";
        }
        return depasse && depot != null ? "La date limite est passée : votre dépôt ne se remplace plus." : null;
    }

    /** Travaux remis pour un devoir, et ceux qui manquent. */
    DevoirDetailDto detail(Cours cours, DevoirCours d) {
        Acces a = new Acces(cours, null, Set.of());
        List<DepotDevoir> depots = depotRepository.findByDevoirIdIn(List.of(d.getId()));
        List<Etudiant> attendus = espace.destinataires(cours, d);
        Set<UUID> remis = depots.stream().map(DepotDevoir::getInscriptionId).collect(Collectors.toSet());
        // Un étudiant parti depuis garde son nom sur son travail.
        List<InscriptionUniversitaire> inscriptions = inscriptionRepository.findAllById(remis);
        Map<UUID, Eleve> eleves = referentielNotes.eleves(inscriptions);
        Map<UUID, Eleve> auteurs = inscriptions.stream().collect(Collectors.toMap(InscriptionUniversitaire::getId, i -> eleves.get(i.getEleveId())));
        Presentation p = new Presentation(a, espace.cibles(cours, List.of(d)), contexte.utilisateur(), new HashMap<>());
        return new DevoirDetailDto(resumer(a), presenter(p, d, depots, attendus),
                depots.stream().map(x -> presenter(x, auteurs.get(x.getInscriptionId()))).sorted(Comparator.comparing(DepotDto::deposeLe)).toList(),
                attendus.stream().filter(e -> !remis.contains(e.id())).map(e -> new AbsentDto(e.eleve().getPrenom() + " " + e.eleve().getNom(), e.eleve().getMatricule())).toList());
    }

    // --- Réglages ---

    ReglageCours tailles() {
        UUID id = TenantContext.get();
        return reglageRepository.findById(id).orElseGet(() -> ReglageCours.builder().etablissementId(id).build());
    }

    @Transactional(readOnly = true)
    public ReglageCoursDto reglage() {
        ReglageCours r = tailles();
        return new ReglageCoursDto(r.getSupportMo(), r.getDepotMo());
    }

    public ReglageCoursDto regler(ReglageCoursDto dto) {
        String avant = reglage().toString();
        reglageRepository.saveAndFlush(ReglageCours.builder().etablissementId(TenantContext.get()).supportMo(dto.supportMo()).depotMo(dto.depotMo()).build());
        contexte.tracer("REGLAGE_COURS", "Etablissement", TenantContext.get(), avant, dto.toString());
        return reglage();
    }
}
