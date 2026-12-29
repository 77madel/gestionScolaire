package com.gestionscolaire.classes;

import com.gestionscolaire.dto.ClassesDtos.ChangementEnseignantDto;
import com.gestionscolaire.dto.ClassesDtos.MaitreUniqueDto;
import com.gestionscolaire.dto.ClassesDtos.MaitreUniqueResultatDto;
import com.gestionscolaire.edt.EmploiDuTempsService;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.MatiereNiveau;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.regles.ChargeHoraire;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.EnseignantRepository;
import com.gestionscolaire.repository.MatiereNiveauRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Affectations en un geste : maître de la classe, classes réunies, changement d'enseignant (CLS-05, règle 5). */
@Service
@RequiredArgsConstructor
@Transactional
public class AffectationsService {

    private final AffectationEnseignantRepository repository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final MatiereNiveauRepository matiereNiveauRepository;
    private final EmploiDuTempsService emplois;
    private final AuteurCourant auteur;

    /** Un maître prend toutes les matières libres de sa classe ; de plusieurs classes, il les fait ensemble (classe jumelée). */
    public MaitreUniqueResultatDto confierLaClasse(MaitreUniqueDto dto) {
        Enseignant maitre = actif(dto.enseignantId());
        List<Classe> classes = dto.classeIds().stream().distinct().map(id -> classeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Classe", id))).toList();
        UUID anneeId = classes.get(0).getAnneeScolaire().getId();
        if (classes.stream().anyMatch(c -> !c.getAnneeScolaire().getId().equals(anneeId))) {
            throw new RegleGestionException("Ces classes ne sont pas de la même année scolaire.");
        }
        Map<UUID, List<AffectationEnseignant>> existantes = repository.findByAnneeScolaireIdAndEtablissementId(anneeId, TenantContext.get()).stream().collect(Collectors.groupingBy(a -> a.getClasse().getId()));
        String code = classes.size() < 2 ? null : UUID.randomUUID().toString();
        List<AffectationEnseignant> nouvelles = new ArrayList<>();
        List<String> prises = new ArrayList<>();
        for (Classe classe : classes) {
            List<MatiereNiveau> programme = matiereNiveauRepository.findByNiveauIdAndEtablissementId(classe.getNiveau().getId(), TenantContext.get()).stream()
                    .filter(m -> m.getFiliere() == null || classe.getFiliere() != null && m.getFiliere().getId().equals(classe.getFiliere().getId())).toList();
            if (programme.isEmpty()) {
                throw new RegleGestionException("Aucune matière n'est prévue pour la classe " + classe.getNom() + ". Ajoutez-les d'abord dans « Matières ».");
            }
            Map<UUID, MatiereNiveau> matieres = programme.stream().collect(Collectors.toMap(m -> m.getMatiere().getId(), m -> m, (a, b) -> a.getFiliere() != null ? a : b));
            for (MatiereNiveau m : matieres.values()) {
                List<AffectationEnseignant> siennes = existantes.getOrDefault(classe.getId(), List.of()).stream().filter(a -> a.getMatiere().getId().equals(m.getMatiere().getId())).toList();
                if (siennes.isEmpty()) {
                    nouvelles.add(AffectationEnseignant.builder().enseignant(maitre).classe(classe).matiere(m.getMatiere()).anneeScolaire(classe.getAnneeScolaire()).volumeHoraire(m.getVolumeHoraireHebdo())
                            .codeRegroupement(code).build());
                }
                siennes.stream().filter(a -> !a.getEnseignant().getId().equals(maitre.getId()))
                        .forEach(a -> prises.add(classe.getNom() + ", " + m.getMatiere().getLibelle() + " : " + a.getEnseignant().getPrenom() + " " + a.getEnseignant().getNom()));
            }
        }
        separerLesSeules(nouvelles);
        verifierCharge(maitre, anneeId, nouvelles, List.of());
        repository.saveAll(nouvelles);
        auteur.tracer("MAITRE_DE_CLASSE", "Enseignant", maitre.getId(), null, classes.stream().map(Classe::getNom).collect(Collectors.joining(" + ")) + " : " + nouvelles.size() + " matières");
        return new MaitreUniqueResultatDto(nouvelles.size(), prises.stream().sorted().toList());
    }

    /** Une matière donnée à une seule des classes n'est pas un cours commun. */
    private static void separerLesSeules(List<AffectationEnseignant> affectations) {
        affectations.stream().collect(Collectors.groupingBy(a -> a.getMatiere().getId())).values().stream().filter(l -> l.size() < 2).forEach(l -> l.get(0).setCodeRegroupement(null));
    }

    /** Déclare que ces classes suivent le cours ensemble : même enseignant, même matière. */
    public void reunir(List<UUID> ids) {
        List<AffectationEnseignant> affectations = ids.stream().distinct().map(this::trouver).toList();
        AffectationEnseignant premiere = affectations.get(0);
        if (affectations.size() < 2 || affectations.stream().anyMatch(a -> !a.getEnseignant().getId().equals(premiere.getEnseignant().getId()) || !a.getMatiere().getId().equals(premiere.getMatiere().getId())
                || !a.getAnneeScolaire().getId().equals(premiere.getAnneeScolaire().getId()))) {
            throw new RegleGestionException("Pour réunir des classes, il faut le même enseignant et la même matière.");
        }
        String code = UUID.randomUUID().toString();
        List<AffectationEnseignant> anciennes = affectations.stream().flatMap(a -> groupe(a).stream()).toList();
        affectations.forEach(a -> a.setCodeRegroupement(code));
        // Un ancien groupe réduit à une classe n'en est plus un.
        anciennes.stream().filter(a -> a.getCodeRegroupement() != null && groupe(a).size() < 2).forEach(a -> a.setCodeRegroupement(null));
        auteur.tracer("CLASSES_REUNIES", "AffectationEnseignant", premiere.getId(), null, affectations.stream().map(a -> a.getClasse().getNom()).collect(Collectors.joining(" + ")) + ", " + premiere.getMatiere().getLibelle());
    }

    public void separer(UUID id) {
        AffectationEnseignant a = trouver(id);
        List<AffectationEnseignant> groupe = groupe(a);
        verifierCharge(a.getEnseignant(), a.getAnneeScolaire().getId(), groupe.stream().map(g -> AffectationEnseignant.builder().matiere(g.getMatiere()).volumeHoraire(g.getVolumeHoraire()).build()).toList(), groupe);
        groupe.forEach(g -> g.setCodeRegroupement(null));
        auteur.tracer("CLASSES_SEPAREES", "AffectationEnseignant", id, groupe.stream().map(g -> g.getClasse().getNom()).collect(Collectors.joining(" + ")), null);
    }

    /** Un autre enseignant reprend cette matière ; l'emploi du temps suit. */
    public ChangementEnseignantDto remplacer(UUID id, UUID enseignantId) {
        AffectationEnseignant a = trouver(id);
        Enseignant nouveau = actif(enseignantId), ancien = a.getEnseignant();
        if (nouveau.getId().equals(ancien.getId())) {
            throw new RegleGestionException("C'est déjà l'enseignant de cette matière.");
        }
        List<AffectationEnseignant> groupe = groupe(a);
        for (AffectationEnseignant g : groupe) {
            if (!repository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(nouveau.getId(), g.getClasse().getId(), g.getMatiere().getId(), g.getAnneeScolaire().getId()).isEmpty()) {
                throw new RegleGestionException(nouveau.getPrenom() + " " + nouveau.getNom() + " fait déjà une partie de cette matière en " + g.getClasse().getNom() + ".");
            }
        }
        verifierCharge(nouveau, a.getAnneeScolaire().getId(), groupe, List.of());
        groupe.forEach(g -> g.setEnseignant(nouveau));
        repository.flush();
        boolean publie = emplois.changerEnseignant(groupe, ancien.getId(), nouveau);
        auteur.tracer("ENSEIGNANT_CHANGE", "AffectationEnseignant", id, ancien.getPrenom() + " " + ancien.getNom(),
                nouveau.getPrenom() + " " + nouveau.getNom() + ", " + a.getClasse().getNom() + ", " + a.getMatiere().getLibelle());
        return new ChangementEnseignantDto(publie);
    }

    /** L'affectation et celles des classes réunies avec elle. */
    private List<AffectationEnseignant> groupe(AffectationEnseignant a) {
        return a.getCodeRegroupement() == null ? List.of(a) : repository.findByAnneeScolaireIdAndEtablissementId(a.getAnneeScolaire().getId(), TenantContext.get()).stream()
                .filter(g -> a.getCodeRegroupement().equals(g.getCodeRegroupement()) && g.getMatiere().getId().equals(a.getMatiere().getId()) && g.getEnseignant().getId().equals(a.getEnseignant().getId())).toList();
    }

    private void verifierCharge(Enseignant e, UUID anneeId, List<AffectationEnseignant> enPlus, List<AffectationEnseignant> enMoins) {
        if (e.getVolumeHoraireMax() == null) {
            return;
        }
        List<AffectationEnseignant> toutes = new ArrayList<>(repository.findByEnseignantIdAndAnneeScolaireId(e.getId(), anneeId));
        toutes.removeAll(enMoins);
        toutes.addAll(enPlus);
        BigDecimal charge = ChargeHoraire.total(toutes);
        if (charge.compareTo(e.getVolumeHoraireMax()) > 0) {
            throw new RegleGestionException(e.getPrenom() + " " + e.getNom() + " aurait " + charge.stripTrailingZeros().toPlainString() + " h par semaine, au-delà de ses "
                    + e.getVolumeHoraireMax().stripTrailingZeros().toPlainString() + " h.");
        }
    }

    private Enseignant actif(UUID id) {
        Enseignant e = enseignantRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Enseignant", id));
        if (e.getStatut() != StatutCompte.ACTIF) {
            throw new RegleGestionException(e.getPrenom() + " " + e.getNom() + " n'est plus en activité.");
        }
        return e;
    }

    private AffectationEnseignant trouver(UUID id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Affectation", id));
    }
}
