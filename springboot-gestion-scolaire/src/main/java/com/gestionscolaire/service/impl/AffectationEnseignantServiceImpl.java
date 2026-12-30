package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.model.AffectationEnseignant;
import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.MatiereNiveau;
import com.gestionscolaire.repository.AffectationEnseignantRepository;
import com.gestionscolaire.repository.ClasseRepository;
import com.gestionscolaire.repository.MatiereNiveauRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AffectationEnseignantService;
import com.gestionscolaire.edt.EmploiDuTempsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AffectationEnseignantServiceImpl implements AffectationEnseignantService {

    private final AffectationEnseignantRepository affectationEnseignantRepository;
    private final ClasseRepository classeRepository;
    private final MatiereNiveauRepository matiereNiveauRepository;
    private final SecurityService securityService;
    private final EmploiDuTempsService emplois;

    /**
     * Vérifie automatiquement la charge horaire totale de l'enseignant avant d'ajouter
     * l'affectation, si une charge maximale contractuelle est renseignée sur sa fiche - cf. CLS-06.
     */
    @Override
    public AffectationEnseignant affecter(AffectationEnseignant affectation) {
        // Chacune de ces quatre références pourrait, via le payload, pointer vers une entité d'un
        // autre établissement - vérifiées individuellement, pas seulement l'une d'entre elles.
        securityService.verifierMemeEtablissement(affectation.getEnseignant().getEtablissementId());
        securityService.verifierMemeEtablissement(affectation.getClasse().getEtablissementId());
        securityService.verifierMemeEtablissement(affectation.getMatiere().getEtablissementId());
        securityService.verifierMemeEtablissement(affectation.getAnneeScolaire().getEtablissementId());

        if (!affectationEnseignantRepository.findByEnseignantIdAndClasseIdAndMatiereIdAndAnneeScolaireId(
                affectation.getEnseignant().getId(), affectation.getClasse().getId(),
                affectation.getMatiere().getId(), affectation.getAnneeScolaire().getId()).isEmpty()) {
            throw new RegleGestionException(
                    "Cet enseignant est déjà affecté à cette classe pour cette matière sur cette année scolaire.");
        }

        verifierVolumeHoraireClasseMatiere(affectation);

        BigDecimal volumeHoraireMaxEnseignant = affectation.getEnseignant().getVolumeHoraireMax();

        if (volumeHoraireMaxEnseignant != null) {
            List<AffectationEnseignant> existantes = affectationEnseignantRepository
                    .findByEnseignantIdAndAnneeScolaireId(
                            affectation.getEnseignant().getId(), affectation.getAnneeScolaire().getId());

            BigDecimal chargeApres = com.gestionscolaire.regles.ChargeHoraire.total(existantes).add(affectation.getVolumeHoraire());
            if (chargeApres.compareTo(volumeHoraireMaxEnseignant) > 0) {
                throw new RegleGestionException(
                        "Cette affectation porterait la charge horaire de l'enseignant à " + chargeApres
                                + " h/semaine, au-delà du maximum autorisé (" + volumeHoraireMaxEnseignant + " h).");
            }
        }

        return affectationEnseignantRepository.save(affectation);
    }

    @Override
    @Transactional(readOnly = true)
    public AffectationEnseignant findById(UUID id) {
        AffectationEnseignant affectation = affectationEnseignantRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Affectation enseignant", id));
        securityService.verifierMemeEtablissement(affectation.getEtablissementId());
        return affectation;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AffectationEnseignant> findByEnseignant(UUID enseignantId, UUID anneeScolaireId) {
        return affectationEnseignantRepository.findByEnseignantIdAndAnneeScolaireIdAndEtablissementId(
                enseignantId, anneeScolaireId, TenantContext.get());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AffectationEnseignant> findByClasse(UUID classeId, UUID anneeScolaireId) {
        return affectationEnseignantRepository.findByClasseIdAndAnneeScolaireIdAndEtablissementId(
                classeId, anneeScolaireId, TenantContext.get());
    }

    @Override
    public void deleteById(UUID id) {
        AffectationEnseignant affectation = findById(id);
        if (emplois.aDesCours(affectation)) {
            throw new RegleGestionException("Cet enseignant a des cours dans l'emploi du temps publié. Choisissez plutôt « Changer d'enseignant ».");
        }
        affectationEnseignantRepository.deleteById(id);
    }

    /**
     * Deux enseignants différents peuvent chacun être affectés à la même classe/matière sans que
     * le contrôle "déjà affecté" (par enseignant) ne s'en aperçoive - plafonne donc le volume
     * horaire total, tous enseignants confondus, au volume prévu pour cette matière (MatiereNiveau).
     */
    private void verifierVolumeHoraireClasseMatiere(AffectationEnseignant affectation) {
        Classe classe = classeRepository.findById(affectation.getClasse().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Classe", affectation.getClasse().getId()));

        resoudreMatiereNiveau(affectation.getMatiere().getId(), classe).ifPresent(matiereNiveau -> {
            List<AffectationEnseignant> existantes = affectationEnseignantRepository
                    .findByClasseIdAndMatiereIdAndAnneeScolaireId(
                            affectation.getClasse().getId(), affectation.getMatiere().getId(),
                            affectation.getAnneeScolaire().getId());

            BigDecimal volumeDejaAffecte = existantes.stream()
                    .map(AffectationEnseignant::getVolumeHoraire)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal volumeApres = volumeDejaAffecte.add(affectation.getVolumeHoraire());
            if (volumeApres.compareTo(matiereNiveau.getVolumeHoraireHebdo()) > 0) {
                throw new RegleGestionException(
                        "Cette affectation porterait le volume horaire total de cette matière pour cette classe à "
                                + volumeApres + " h/semaine, au-delà des " + matiereNiveau.getVolumeHoraireHebdo()
                                + " h prévues.");
            }
        });
    }

    /** Ligne spécifique à la filière de la classe si elle existe, sinon la ligne générique du niveau - cf. CLS-04. */
    private Optional<MatiereNiveau> resoudreMatiereNiveau(UUID matiereId, Classe classe) {
        if (classe.getFiliere() != null) {
            Optional<MatiereNiveau> specifique = matiereNiveauRepository.findByMatiereIdAndNiveauIdAndFiliereId(
                    matiereId, classe.getNiveau().getId(), classe.getFiliere().getId());
            if (specifique.isPresent()) {
                return specifique;
            }
        }
        return matiereNiveauRepository.findByMatiereIdAndNiveauIdAndFiliereId(matiereId, classe.getNiveau().getId(), null);
    }
}
