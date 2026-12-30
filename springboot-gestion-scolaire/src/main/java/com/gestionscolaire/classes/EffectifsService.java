package com.gestionscolaire.classes;

import com.gestionscolaire.dto.ClassesDtos.DedoublementDto;
import com.gestionscolaire.dto.ClassesDtos.EffectifDto;
import com.gestionscolaire.dto.ClassesDtos.EtatEffectif;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Salle;
import com.gestionscolaire.model.enums.Role;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.repository.InscriptionRepository;
import com.gestionscolaire.repository.SalleRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import com.gestionscolaire.service.NotificationInterneService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Places prises et places libres de chaque classe, et dédoublement (CLS-10). */
@Service
@RequiredArgsConstructor
@Transactional
public class EffectifsService {

    private static final double PRESQUE = 0.9;

    private final ClasseRepository classeRepository;
    private final InscriptionRepository inscriptionRepository;
    private final SalleRepository salleRepository;
    private final EtablissementRepository etablissementRepository;
    private final NotificationInterneService notifications;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public List<EffectifDto> effectifs(UUID anneeId) {
        Map<UUID, int[]> comptes = new HashMap<>();
        for (Object[] l : inscriptionRepository.compterEffectifs(anneeId, TenantContext.get())) {
            comptes.put((UUID) l[0], new int[]{((Number) l[1]).intValue(), ((Number) l[2]).intValue(), ((Number) l[3]).intValue()});
        }
        return classeRepository.findCompletes(anneeId, TenantContext.get()).stream().map(c -> {
            int[] n = comptes.getOrDefault(c.getId(), new int[3]);
            return new EffectifDto(c.getId(), n[0], n[1], c.getEffectifMax(), n[2], etat(n[0], c.getEffectifMax()));
        }).toList();
    }

    static EtatEffectif etat(int effectif, int maximum) {
        return effectif >= maximum ? EtatEffectif.COMPLETE : effectif >= Math.ceil(maximum * PRESQUE) ? EtatEffectif.PRESQUE : EtatEffectif.LIBRE;
    }

    /** Refuse de dépasser le maximum, sauf si la direction l'accepte en le sachant (règle 6). */
    void verifierPlace(Classe classe, int apres, boolean depasser) {
        if (apres <= classe.getEffectifMax()) {
            return;
        }
        if (!depasser) {
            throw new RegleGestionException("La classe " + classe.getNom() + " aurait " + apres + " élèves pour " + classe.getEffectifMax() + " places. La direction peut accepter ce dépassement.");
        }
        var qui = auteur.utilisateur();
        if (qui == null || qui.getRole() != Role.ADMINISTRATEUR) {
            throw new AccessDeniedException("Seule la direction peut dépasser le nombre de places d'une classe.");
        }
    }

    /** Une classe de plus, sur le modèle de celle-ci. Ses élèves se choisissent ensuite dans la répartition. */
    public UUID dedoubler(UUID classeId, DedoublementDto dto) {
        Classe modele = classeRepository.findById(classeId).orElseThrow(() -> new ResourceNotFoundException("Classe", classeId));
        String nom = dto.nom().trim();
        if (classeRepository.findByAnneeScolaireIdAndEtablissementId(modele.getAnneeScolaire().getId(), TenantContext.get()).stream().anyMatch(c -> c.getNom().equalsIgnoreCase(nom))) {
            throw new RegleGestionException("Une classe porte déjà le nom « " + nom + " » cette année.");
        }
        Salle salle = dto.salleId() == null ? null : salleRepository.findById(dto.salleId()).orElseThrow(() -> new ResourceNotFoundException("Salle", dto.salleId()));
        Classe nouvelle = classeRepository.save(Classe.builder().niveau(modele.getNiveau()).filiere(modele.getFiliere()).anneeScolaire(modele.getAnneeScolaire()).nom(nom)
                .effectifMax(dto.effectifMax()).vacation(modele.getVacation()).salle(salle).build());
        auteur.tracer("CLASSE_DEDOUBLEE", "Classe", nouvelle.getId(), modele.getNom(), nom);
        return nouvelle.getId();
    }

    /** Prévient la direction des classes pleines ou presque où des élèves sont arrivés depuis hier. */
    public void alerter() {
        var annee = etablissementRepository.findById(TenantContext.get()).map(e -> e.getAnneeScolaireActive()).orElse(null);
        if (annee == null) {
            return;
        }
        Set<UUID> remuees = Set.copyOf(inscriptionRepository.classesAvecArrivees(annee.getId(), LocalDateTime.now().minusDays(1)));
        Map<UUID, String> noms = classeRepository.findCompletes(annee.getId(), TenantContext.get()).stream().collect(Collectors.toMap(Classe::getId, Classe::getNom));
        List<String> serrees = effectifs(annee.getId()).stream().filter(e -> e.etat() != EtatEffectif.LIBRE && remuees.contains(e.classeId()))
                .map(e -> noms.get(e.classeId()) + " (" + e.effectif() + " sur " + e.maximum() + ")").toList();
        if (!serrees.isEmpty()) {
            notifications.signalerALaDirection("Classes presque pleines", String.join(", ", serrees) + ". Vous pouvez dédoubler une classe ou répartir les élèves.", "/ecole/classes");
        }
    }
}
