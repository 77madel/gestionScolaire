package com.gestionscolaire.classes;

import com.gestionscolaire.dto.ClassesDtos.Etendue;
import com.gestionscolaire.dto.ClassesDtos.Fratries;
import com.gestionscolaire.dto.ClassesDtos.MouvementDto;
import com.gestionscolaire.dto.ClassesDtos.MouvementsDto;
import com.gestionscolaire.dto.ClassesDtos.RepartitionClasseDto;
import com.gestionscolaire.dto.ClassesDtos.RepartitionDto;
import com.gestionscolaire.dto.ClassesDtos.RepartitionEleveDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.EleveTuteur;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.model.enums.Sexe;
import com.gestionscolaire.model.enums.StatutScolarite;
import com.gestionscolaire.model.enums.TypeInscription;
import com.gestionscolaire.repository.BulletinRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EleveTuteurRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Propose une répartition équilibrée des élèves d'un niveau, que le responsable ajuste puis applique (CLS-02, AUT-03). */
@Service
@RequiredArgsConstructor
@Transactional
public class RepartitionService {

    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final EleveTuteurRepository eleveTuteurRepository;
    private final BulletinRepository bulletinRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ChangementClasseService changements;
    private final EffectifsService effectifs;
    private final NotificationInterneService notifications;

    @Transactional(readOnly = true)
    public RepartitionDto proposer(UUID anneeId, UUID niveauId, UUID filiereId, Etendue etendue, Fratries fratries) {
        List<Classe> classes = classeRepository.findByNiveauIdAndAnneeScolaireIdAndEtablissementId(niveauId, anneeId, TenantContext.get()).stream()
                .filter(c -> Objects.equals(c.getFiliere() == null ? null : c.getFiliere().getId(), filiereId)).sorted(Comparator.comparing(Classe::getNom)).toList();
        if (classes.size() < 2) {
            throw new RegleGestionException("Il faut au moins deux classes de ce niveau pour répartir les élèves.");
        }
        List<Inscription> inscriptions = new ArrayList<>();
        classes.forEach(c -> inscriptions.addAll(presents(c.getId())));
        inscriptions.sort(Comparator.comparing((Inscription i) -> i.getEleve().getNom()).thenComparing(i -> i.getEleve().getPrenom()));
        List<UUID> ids = inscriptions.stream().map(i -> i.getEleve().getId()).toList();
        Map<UUID, BigDecimal> moyennes = new HashMap<>();
        Map<UUID, Integer> familles = new HashMap<>();
        if (!ids.isEmpty()) {
            bulletinRepository.dernieresMoyennes(ids).forEach(l -> moyennes.put((UUID) l[0], (BigDecimal) l[1]));
            familles.putAll(familles(eleveTuteurRepository.findByEleveIdIn(ids)));
        }
        Map<UUID, Integer> rangs = new HashMap<>();
        for (int i = 0; i < classes.size(); i++) {
            rangs.put(classes.get(i).getId(), i);
        }
        List<Repartiteur.Candidat> candidats = inscriptions.stream().map(i -> new Repartiteur.Candidat(i.getEleve().getSexe() == Sexe.F, redoublant(i),
                moyennes.containsKey(i.getEleve().getId()) ? moyennes.get(i.getEleve().getId()).doubleValue() : null, familles.getOrDefault(i.getEleve().getId(), 0), rangs.get(i.getClasse().getId()))).toList();
        int[] choix = new Repartiteur(candidats, classes.stream().mapToInt(Classe::getEffectifMax).toArray(), etendue, fratries).repartir();
        List<RepartitionEleveDto> eleves = new ArrayList<>();
        int bouges = 0;
        for (int i = 0; i < choix.length; i++) {
            Inscription ins = inscriptions.get(i);
            Eleve e = ins.getEleve();
            UUID proposee = classes.get(choix[i]).getId();
            bouges += proposee.equals(ins.getClasse().getId()) ? 0 : 1;
            eleves.add(new RepartitionEleveDto(ins.getId(), e.getId(), e.getNom(), e.getPrenom(), e.getMatricule(), e.getSexe() == Sexe.F, redoublant(ins), moyennes.get(e.getId()),
                    familles.getOrDefault(e.getId(), 0), ins.getClasse().getId(), proposee));
        }
        return new RepartitionDto(classes.stream().map(c -> new RepartitionClasseDto(c.getId(), c.getNom(), c.getEffectifMax())).toList(), eleves, bouges);
    }

    public int appliquer(MouvementsDto dto) {
        Map<UUID, Integer> arrivees = new HashMap<>(), departs = new HashMap<>();
        Map<UUID, Classe> classes = new HashMap<>();
        Map<Inscription, Classe> mouvements = new java.util.LinkedHashMap<>();
        Set<UUID> vus = new HashSet<>();
        for (MouvementDto m : dto.mouvements()) {
            Inscription i = inscriptionRepository.findById(m.inscriptionId()).orElseThrow(() -> new ResourceNotFoundException("Inscription", m.inscriptionId()));
            Classe vers = classes.computeIfAbsent(m.classeId(), id -> classeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Classe", id)));
            Classe de = i.getClasse();
            if (!vus.add(i.getId())) {
                throw new RegleGestionException("Un élève est cité deux fois.");
            }
            if (!i.getStatut().estAdmis() || i.getEleve().getStatutScolarite() == StatutScolarite.SORTI) {
                throw new RegleGestionException(i.getEleve().getPrenom() + " " + i.getEleve().getNom() + " n'est plus dans l'école. Refaites la proposition.");
            }
            if (vers.getId().equals(de.getId())) {
                continue;
            }
            if (!vers.getNiveau().getId().equals(de.getNiveau().getId()) || !vers.getAnneeScolaire().getId().equals(de.getAnneeScolaire().getId())) {
                throw new RegleGestionException("La répartition se fait entre les classes d'un même niveau.");
            }
            arrivees.merge(vers.getId(), 1, Integer::sum);
            departs.merge(de.getId(), 1, Integer::sum);
            mouvements.put(i, vers);
        }
        arrivees.forEach((id, n) -> effectifs.verifierPlace(classes.get(id), (int) inscriptionRepository.countAdmis(id) + n - departs.getOrDefault(id, 0), dto.depasser()));
        mouvements.forEach((i, vers) -> changements.passer(i, vers, "Répartition des classes"));
        return mouvements.size();
    }

    /** À la fermeture des inscriptions, le responsable pédagogique est invité à voir la proposition (AUT-03). */
    public void annoncerLaFermeture() {
        utilisateurRepository.findByEtablissementIdAndRoleIn(TenantContext.get(), List.of(Role.RESPONSABLE_PEDAGOGIQUE, Role.ADMINISTRATEUR)).stream().filter(u -> Boolean.TRUE.equals(u.getStatutActif()))
                .forEach(u -> notifications.signaler(u, "Répartition des classes", "Les inscriptions sont fermées. Une répartition équilibrée des élèves est prête à vérifier.", "/ecole/classes/repartition", null));
    }

    private List<Inscription> presents(UUID classeId) {
        return inscriptionRepository.findAdmis(classeId, TenantContext.get()).stream().filter(i -> i.getEleve().getStatutScolarite() != StatutScolarite.SORTI).toList();
    }

    private static boolean redoublant(Inscription i) {
        return i.getType() == TypeInscription.REDOUBLEMENT || i.getEleve().getStatutScolarite() == StatutScolarite.REDOUBLANT;
    }

    /** Même numéro pour les élèves qui ont un responsable en commun. */
    private static Map<UUID, Integer> familles(List<EleveTuteur> liens) {
        Map<UUID, UUID> chef = new HashMap<>();
        Map<UUID, List<UUID>> enfants = liens.stream().collect(Collectors.groupingBy(l -> l.getTuteur().getId(), Collectors.mapping(l -> l.getEleve().getId(), Collectors.toList())));
        enfants.values().forEach(fratrie -> fratrie.forEach(e -> chef.put(trouver(chef, e), trouver(chef, fratrie.get(0)))));
        Map<UUID, Long> tailles = chef.keySet().stream().collect(Collectors.groupingBy(e -> trouver(chef, e), Collectors.counting()));
        Map<UUID, Integer> numeros = new HashMap<>(), familles = new HashMap<>();
        chef.keySet().stream().sorted().filter(e -> tailles.get(trouver(chef, e)) > 1).forEach(e -> familles.put(e, numeros.computeIfAbsent(trouver(chef, e), k -> numeros.size() + 1)));
        return familles;
    }

    private static UUID trouver(Map<UUID, UUID> chef, UUID eleve) {
        UUID c = eleve;
        while (chef.containsKey(c) && !chef.get(c).equals(c)) {
            c = chef.get(c);
        }
        return c;
    }
}
