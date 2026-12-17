package com.gestionscolaire.service.impl;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.AnneeScolaire;
import com.gestionscolaire.model.enums.StatutAnneeScolaire;
import com.gestionscolaire.repository.AnneeScolaireRepository;
import com.gestionscolaire.repository.EtablissementRepository;
import com.gestionscolaire.security.SecurityService;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.AnneeScolaireService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Transactional
public class AnneeScolaireServiceImpl implements AnneeScolaireService {

    /** Format attendu du libellé : deux années civiles consécutives, ex. "2025-2026". */
    private static final Pattern LIBELLE_PATTERN = Pattern.compile("^(\\d{4})-(\\d{4})$");

    /** Une "année scolaire" ne peut pas durer quelques jours - cf. carte élève dont la validité est calée sur dateFin. */
    private static final long DUREE_MINIMALE_JOURS = 180;

    private final AnneeScolaireRepository anneeScolaireRepository;
    private final EtablissementRepository etablissementRepository;
    private final SecurityService securityService;

    @Override
    public AnneeScolaire create(AnneeScolaire anneeScolaire) {
        validerCoherence(anneeScolaire);
        return anneeScolaireRepository.save(anneeScolaire);
    }

    @Override
    public AnneeScolaire update(UUID id, AnneeScolaire anneeScolaire) {
        findById(id);
        validerCoherence(anneeScolaire);
        anneeScolaire.setId(id);
        return anneeScolaireRepository.save(anneeScolaire);
    }

    /**
     * Le libellé ("2025-2026") doit correspondre aux années civiles des dates de début/fin, et la
     * durée doit être celle d'une vraie année scolaire - sans ce contrôle, une année mal saisie
     * (ex. 12/12/2026 au 14/12/2026 sous le libellé "2025-2026") fausse silencieusement la date de
     * validité des cartes élèves, calée sur dateFin (cf. CarteEleveServiceImpl.genererPourInscription).
     */
    private void validerCoherence(AnneeScolaire anneeScolaire) {
        if (anneeScolaire.getDateDebut() == null || anneeScolaire.getDateFin() == null) {
            return; // @NotNull côté AnneeScolaireDto couvre déjà ce cas.
        }
        if (ChronoUnit.DAYS.between(anneeScolaire.getDateDebut(), anneeScolaire.getDateFin()) < DUREE_MINIMALE_JOURS) {
            throw new RegleGestionException("Une année scolaire doit durer au moins " + DUREE_MINIMALE_JOURS
                    + " jours (du " + anneeScolaire.getDateDebut() + " au " + anneeScolaire.getDateFin() + ").");
        }

        String libelle = anneeScolaire.getLibelle() == null ? "" : anneeScolaire.getLibelle().trim();
        Matcher m = LIBELLE_PATTERN.matcher(libelle);
        if (!m.matches()) {
            throw new RegleGestionException(
                    "Le libellé doit suivre le format \"AAAA-AAAA\" (ex. 2025-2026), reçu : \"" + libelle + "\".");
        }
        int premiereAnnee = Integer.parseInt(m.group(1));
        int deuxiemeAnnee = Integer.parseInt(m.group(2));
        if (deuxiemeAnnee != premiereAnnee + 1
                || anneeScolaire.getDateDebut().getYear() != premiereAnnee
                || anneeScolaire.getDateFin().getYear() != deuxiemeAnnee) {
            throw new RegleGestionException("Le libellé \"" + libelle + "\" ne correspond pas aux dates saisies (du "
                    + anneeScolaire.getDateDebut() + " au " + anneeScolaire.getDateFin() + ").");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AnneeScolaire findById(UUID id) {
        AnneeScolaire anneeScolaire = anneeScolaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Année scolaire", id));
        securityService.verifierMemeEtablissement(anneeScolaire.getEtablissementId());
        return anneeScolaire;
    }

    @Override
    @Transactional(readOnly = true)
    public AnneeScolaire findActive() {
        return anneeScolaireRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Aucune année scolaire active n'est définie"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnneeScolaire> findAll() {
        return anneeScolaireRepository.findByEtablissementId(TenantContext.get());
    }

    @Override
    public AnneeScolaire activer(UUID id) {
        AnneeScolaire nouvelle = findById(id);

        // Une seule année active à la fois PAR ÉTABLISSEMENT : l'ancienne année active du même
        // établissement (si différente) est automatiquement archivée.
        anneeScolaireRepository.findByStatutAndEtablissementId(StatutAnneeScolaire.ACTIVE, nouvelle.getEtablissementId())
                .filter(actuelle -> !actuelle.getId().equals(id))
                .ifPresent(actuelle -> {
                    actuelle.setStatut(StatutAnneeScolaire.ARCHIVEE);
                    anneeScolaireRepository.save(actuelle);
                });

        nouvelle.setStatut(StatutAnneeScolaire.ACTIVE);
        AnneeScolaire activee = anneeScolaireRepository.save(nouvelle);

        // Etablissement.anneeScolaireActive est une deuxième source de vérité, lue par les
        // statistiques, la génération planifiée des bulletins et la vérification d'affectation
        // enseignant/matière (cf. StatistiqueServiceImpl, BulletinSchedulerJob, SecurityService) -
        // sans cette synchronisation elle restait désynchronisée du statut ACTIVE ci-dessus.
        etablissementRepository.findById(activee.getEtablissementId())
                .ifPresent(etablissement -> {
                    etablissement.setAnneeScolaireActive(activee);
                    etablissementRepository.save(etablissement);
                });

        return activee;
    }

    @Override
    public void deleteById(UUID id) {
        findById(id);
        anneeScolaireRepository.deleteById(id);
    }
}
