package com.gestionscolaire.classes;

import com.gestionscolaire.dto.ClassesDtos.CopieDto;
import com.gestionscolaire.dto.ClassesDtos.CopieResultatDto;
import com.gestionscolaire.dto.ClassesDtos.StructureDto;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.DisponibiliteEnseignant;
import com.gestionscolaire.model.EcheanceScolarite;
import com.gestionscolaire.model.Enseignant;
import com.gestionscolaire.model.GrilleTarifaire;
import com.gestionscolaire.model.enums.StatutCompte;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.DisponibiliteEnseignantRepository;
import com.gestionscolaire.repository.EcheanceScolariteRepository;
import com.gestionscolaire.repository.GrilleTarifaireRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AuteurCourant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/** Reprend les classes, les affectations et les frais d'une année dans une autre. Refaite, la copie n'ajoute que ce qui manque (CLS-09). */
@Service
@RequiredArgsConstructor
@Transactional
public class CopieAnneeService {

    private final AnneeScolaireRepository anneeRepository;
    private final ClasseRepository classeRepository;
    private final AffectationEnseignantRepository affectationRepository;
    private final GrilleTarifaireRepository tarifRepository;
    private final EcheanceScolariteRepository echeanceRepository;
    private final DisponibiliteEnseignantRepository disponibiliteRepository;
    private final AuteurCourant auteur;

    @Transactional(readOnly = true)
    public StructureDto structure(UUID anneeId) {
        UUID ecole = TenantContext.get();
        return new StructureDto(classeRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, ecole).size(), affectationRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, ecole).size(),
                tarifRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, ecole).size(),
                (int) disponibiliteRepository.findByAnneeScolaireIdAndEtablissementId(anneeId, ecole).stream().map(d -> d.getEnseignant().getId()).distinct().count());
    }

    public CopieResultatDto copier(UUID cibleId, CopieDto dto) {
        AnneeScolaire source = annee(dto.sourceId()), cible = annee(cibleId);
        if (source.getId().equals(cible.getId())) {
            throw new RegleGestionException("Choisissez une autre année à copier.");
        }
        UUID ecole = TenantContext.get();
        Set<String> partis = new TreeSet<>();
        Map<UUID, Classe> copies = new HashMap<>();
        Map<String, Classe> presentes = classeRepository.findByAnneeScolaireIdAndEtablissementId(cible.getId(), ecole).stream().collect(Collectors.toMap(CopieAnneeService::cle, c -> c, (a, b) -> a));
        int classes = 0;
        for (Classe c : classeRepository.findCompletes(source.getId(), ecole)) {
            Classe copie = presentes.get(cle(c));
            if (copie == null) {
                Enseignant principal = c.getProfesseurPrincipal();
                copie = classeRepository.save(Classe.builder().niveau(c.getNiveau()).filiere(c.getFiliere()).anneeScolaire(cible).nom(c.getNom()).effectifMax(c.getEffectifMax()).vacation(c.getVacation())
                        .salle(c.getSalle()).professeurPrincipal(dto.affectations() && present(principal, partis) ? principal : null).build());
                classes++;
            }
            copies.put(c.getId(), copie);
        }
        int affectations = dto.affectations() ? copierAffectations(source, cible, copies, partis) : 0;
        int tarifs = dto.tarifs() ? copierTarifs(source, cible, copies) : 0;
        int disponibilites = dto.disponibilites() ? copierDisponibilites(source, cible, partis) : 0;
        auteur.tracer("ANNEE_COPIEE", "AnneeScolaire", cible.getId(), source.getLibelle(), classes + " classes, " + affectations + " affectations, " + tarifs + " tarifs");
        return new CopieResultatDto(new StructureDto(classes, affectations, tarifs, disponibilites),
                partis.isEmpty() ? List.of() : List.of("Ne sont plus en activité, leurs cours sont à confier à quelqu'un d'autre : " + String.join(", ", partis) + "."));
    }

    private int copierAffectations(AnneeScolaire source, AnneeScolaire cible, Map<UUID, Classe> copies, Set<String> partis) {
        Set<String> prises = affectationRepository.findByAnneeScolaireIdAndEtablissementId(cible.getId(), TenantContext.get()).stream()
                .map(a -> a.getClasse().getId() + "/" + a.getMatiere().getId()).collect(Collectors.toCollection(HashSet::new));
        List<AffectationEnseignant> nouvelles = affectationRepository.findByAnneeScolaireIdAndEtablissementId(source.getId(), TenantContext.get()).stream()
                .filter(a -> copies.containsKey(a.getClasse().getId()) && !prises.contains(copies.get(a.getClasse().getId()).getId() + "/" + a.getMatiere().getId()))
                .filter(a -> present(a.getEnseignant(), partis))
                .map(a -> AffectationEnseignant.builder().enseignant(a.getEnseignant()).classe(copies.get(a.getClasse().getId())).matiere(a.getMatiere()).anneeScolaire(cible).volumeHoraire(a.getVolumeHoraire())
                        .codeRegroupement(a.getCodeRegroupement()).build()).toList();
        affectationRepository.saveAll(nouvelles);
        return nouvelles.size();
    }

    /** Les échéances gardent leur jour et leur mois, l'année suit. */
    private int copierTarifs(AnneeScolaire source, AnneeScolaire cible, Map<UUID, Classe> copies) {
        UUID ecole = TenantContext.get();
        long ecart = ChronoUnit.YEARS.between(source.getDateDebut().withDayOfMonth(1), cible.getDateDebut().withDayOfMonth(1).plusMonths(6));
        Set<String> presents = tarifRepository.findByAnneeScolaireIdAndEtablissementId(cible.getId(), ecole).stream().map(t -> portee(t.getNiveau().getId(), t.getFiliere(), t.getClasse())).collect(Collectors.toSet());
        int copiesFaites = 0;
        Set<String> aCopier = new HashSet<>();
        for (GrilleTarifaire t : tarifRepository.findByAnneeScolaireIdAndEtablissementId(source.getId(), ecole)) {
            Classe classe = t.getClasse() == null ? null : copies.get(t.getClasse().getId());
            if (presents.contains(portee(t.getNiveau().getId(), t.getFiliere(), classe))) {
                continue;
            }
            tarifRepository.save(GrilleTarifaire.builder().niveau(t.getNiveau()).filiere(t.getFiliere()).classe(classe).anneeScolaire(cible).montantFraisInscription(t.getMontantFraisInscription())
                    .montantScolariteAnnuelle(t.getMontantScolariteAnnuelle()).build());
            aCopier.add(portee(t.getNiveau().getId(), t.getFiliere(), t.getClasse()));
            copiesFaites++;
        }
        for (EcheanceScolarite e : echeanceRepository.findByAnneeScolaireIdAndEtablissementId(source.getId(), ecole)) {
            if (aCopier.contains(portee(e.getNiveau().getId(), e.getFiliere(), e.getClasse()))) {
                LocalDate date = e.getDateEcheance().plusYears(ecart);
                echeanceRepository.save(EcheanceScolarite.builder().niveau(e.getNiveau()).filiere(e.getFiliere()).classe(e.getClasse() == null ? null : copies.get(e.getClasse().getId())).anneeScolaire(cible)
                        .libelle(e.getLibelle()).dateEcheance(date.isBefore(cible.getDateDebut()) ? cible.getDateDebut() : date.isAfter(cible.getDateFin()) ? cible.getDateFin() : date).montant(e.getMontant()).build());
            }
        }
        return copiesFaites;
    }

    private int copierDisponibilites(AnneeScolaire source, AnneeScolaire cible, Set<String> partis) {
        UUID ecole = TenantContext.get();
        Set<UUID> deja = disponibiliteRepository.findByAnneeScolaireIdAndEtablissementId(cible.getId(), ecole).stream().map(d -> d.getEnseignant().getId()).collect(Collectors.toSet());
        List<DisponibiliteEnseignant> nouvelles = disponibiliteRepository.findByAnneeScolaireIdAndEtablissementId(source.getId(), ecole).stream()
                .filter(d -> !deja.contains(d.getEnseignant().getId()) && present(d.getEnseignant(), partis))
                .map(d -> DisponibiliteEnseignant.builder().enseignant(d.getEnseignant()).anneeScolaire(cible).plage(d.getPlage()).disponible(d.isDisponible()).build()).toList();
        disponibiliteRepository.saveAll(nouvelles);
        return (int) nouvelles.stream().map(d -> d.getEnseignant().getId()).distinct().count();
    }

    private static boolean present(Enseignant e, Set<String> partis) {
        if (e != null && e.getStatut() != StatutCompte.ACTIF) {
            partis.add(e.getPrenom() + " " + e.getNom());
        }
        return e != null && e.getStatut() == StatutCompte.ACTIF;
    }

    private static String cle(Classe c) {
        return c.getNiveau().getId() + "/" + c.getNom().trim().toLowerCase();
    }

    private static String portee(UUID niveau, com.gestionscolaire.model.Filiere filiere, Classe classe) {
        return niveau + "/" + (filiere == null ? "" : filiere.getId()) + "/" + (classe == null ? "" : classe.getId());
    }

    private AnneeScolaire annee(UUID id) {
        return anneeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
    }
}
