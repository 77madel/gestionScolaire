package com.gestionscolaire.universite.service;

import com.gestionscolaire.exception.RegleGestionException;
import com.gestionscolaire.exception.ResourceNotFoundException;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Utilisateur;
import com.gestionscolaire.repository.EleveRepository;
import com.gestionscolaire.repository.UtilisateurRepository;
import com.gestionscolaire.security.TenantContext;
import com.gestionscolaire.service.UtilisateurService;
import com.gestionscolaire.universite.model.ArchiveDossier;
import com.gestionscolaire.universite.model.Fusion;
import com.gestionscolaire.universite.model.Garant;
import com.gestionscolaire.universite.model.Situation;
import com.gestionscolaire.universite.model.StatutFusion;
import com.gestionscolaire.universite.repository.ArchiveDossierRepository;
import com.gestionscolaire.universite.repository.DossierRepository;
import com.gestionscolaire.universite.repository.FusionRepository;
import com.gestionscolaire.universite.repository.GarantRepository;
import com.gestionscolaire.universite.web.DossierDtos.ArchivesDto;
import com.gestionscolaire.universite.web.DossierDtos.DossierArchiveDto;
import com.gestionscolaire.universite.web.DossierDtos.DossierEchuDto;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Archivage à l'échéance fixée par l'université (EF-DOS-10, ENF-DCP-05). Restent l'identité, les inscriptions, les paiements, les
 * notes, les procès-verbaux et les diplômes ; s'effacent contacts, photo, pièces, sanctions, justificatifs, messages et comptes.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ArchiveService {

    private static final String EFFACE = "Effacé à l'archivage";

    /** Fichiers à détruire avec le dossier. */
    private static final List<String> FICHIERS = List.of(
            "SELECT photo FROM eleve WHERE id = :id",
            "SELECT fichier FROM univ_piece_etudiant WHERE eleve_id = :id",
            "SELECT p.fichier FROM univ_candidature_piece p JOIN univ_candidature c ON c.id = p.candidature_id WHERE c.eleve_id = :id",
            "SELECT fichier FROM univ_sanction WHERE eleve_id = :id",
            "SELECT q.fichier FROM univ_equivalence q JOIN univ_inscription i ON i.id = q.inscription_id WHERE i.eleve_id = :id",
            "SELECT fichier FROM univ_justificatif WHERE eleve_id = :id",
            "SELECT fichier FROM univ_demande WHERE eleve_id = :id",
            "SELECT reponse_fichier FROM univ_demande WHERE eleve_id = :id");

    private static final List<String> EFFACEMENTS = List.of(
            "UPDATE eleve SET photo = NULL, adresse = NULL WHERE id = :id",
            "DELETE FROM univ_piece_etudiant WHERE eleve_id = :id",
            "DELETE FROM univ_candidature_piece WHERE candidature_id IN (SELECT id FROM univ_candidature WHERE eleve_id = :id)",
            "UPDATE univ_candidature SET telephone = NULL, email = NULL, adresse = NULL, garant_nom = NULL, garant_lien = NULL, garant_telephone = NULL, code_empreinte = NULL WHERE eleve_id = :id",
            "DELETE FROM univ_coordonnees WHERE eleve_id = :id",
            "DELETE FROM univ_modification_identite WHERE eleve_id = :id AND champ IN ('ADRESSE', 'TELEPHONE', 'EMAIL')",
            "DELETE FROM univ_sanction WHERE eleve_id = :id",
            "DELETE FROM univ_message WHERE eleve_id = :id",
            "UPDATE univ_equivalence SET fichier = NULL, nom_fichier = NULL, commentaire = NULL WHERE inscription_id IN (SELECT id FROM univ_inscription WHERE eleve_id = :id)",
            "UPDATE univ_justificatif SET motif = '" + EFFACE.replace("'", "''") + "', fichier = NULL, nom_fichier = NULL, decision_motif = NULL WHERE eleve_id = :id",
            "UPDATE univ_demande_avis SET commentaire = NULL WHERE demande_id IN (SELECT id FROM univ_demande WHERE eleve_id = :id)",
            "UPDATE univ_demande SET message = '" + EFFACE.replace("'", "''") + "', fichier = NULL, nom_fichier = NULL, reponse = NULL, reponse_fichier = NULL, reponse_nom = NULL WHERE eleve_id = :id");

    private final DossierRepository dossierRepository;
    private final ArchiveDossierRepository archiveRepository;
    private final EleveRepository eleveRepository;
    private final GarantRepository garantRepository;
    private final FusionRepository fusionRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final UtilisateurService utilisateurService;
    private final SituationService situationService;
    private final PieceDeposee pieceDeposee;
    private final EntityManager entityManager;
    private final DossierEtudiant dossiers;
    private final ContexteUniversite contexte;

    @Transactional(readOnly = true)
    public ArchivesDto lister() {
        Map<UUID, LocalDate> echus = echus();
        List<Eleve> eleves = eleveRepository.findAllById(echus.keySet());
        Map<UUID, Situation> situations = situationService.situations(eleves);
        List<ArchiveDossier> archives = archiveRepository.findByEtablissementIdOrderByArchiveLeDesc(TenantContext.get());
        Map<UUID, Eleve> archivees = eleveRepository.findAllById(archives.stream().map(ArchiveDossier::getEleveId).toList()).stream().collect(Collectors.toMap(Eleve::getId, Function.identity()));
        return new ArchivesDto(dossiers.reglage().getConservationAnnees(),
                eleves.stream().map(e -> new DossierEchuDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), situations.get(e.getId()), echus.get(e.getId())))
                        .sorted(Comparator.comparing(DossierEchuDto::derniereActivite).thenComparing(DossierEchuDto::nom)).toList(),
                archives.stream().filter(a -> archivees.containsKey(a.getEleveId())).map(a -> {
                    Eleve e = archivees.get(a.getEleveId());
                    return new DossierArchiveDto(e.getId(), e.getMatricule(), e.getNom(), e.getPrenom(), a.getArchiveLe(), contexte.nomComplet(a.getArchiveParId()));
                }).toList());
    }

    private Map<UUID, LocalDate> echus() {
        return dossierRepository.echus(TenantContext.get(), LocalDate.now().minusYears(dossiers.reglage().getConservationAnnees())).stream()
                .collect(Collectors.toMap(DossierRepository.Echu::getId, DossierRepository.Echu::getActivite));
    }

    /** L'effacement ne se défait pas : seuls les dossiers arrivés à l'échéance sont acceptés. */
    public ArchivesDto archiver(Collection<UUID> ids) {
        Map<UUID, LocalDate> echus = echus();
        if (!echus.keySet().containsAll(ids)) {
            throw new RegleGestionException("Un de ces dossiers n'est pas arrivé à l'échéance : rechargez la page.");
        }
        List<UUID> demandes = ids.stream().distinct().toList();
        demandes.forEach(this::effacer);
        return lister();
    }

    private void effacer(UUID id) {
        Eleve eleve = dossiers.lire(id);
        String matricule = eleve.getMatricule();
        if (!entityManager.createNativeQuery("SELECT 1 FROM univ_pret WHERE eleve_id = :id AND rendu_le IS NULL AND perdu_le IS NULL").setParameter("id", id).setMaxResults(1).getResultList().isEmpty()) {
            throw new RegleGestionException("L'étudiant " + matricule + " a encore un livre de la bibliothèque : réglez d'abord ce prêt.");
        }
        if (eleve.getUtilisateur() != null) {
            fermer(eleve.getUtilisateur());
        }
        List<Garant> garants = garantRepository.findByEleveIdIn(List.of(id));
        garantRepository.deleteAll(garants);
        garantRepository.flush();
        garants.stream().map(Garant::getUtilisateurId).distinct().filter(g -> !garantRepository.existsByUtilisateurId(g)).forEach(g -> utilisateurRepository.findById(g).ifPresent(this::fermer));
        archiveRepository.save(ArchiveDossier.builder().eleveId(id).archiveLe(LocalDateTime.now()).archiveParId(contexte.utilisateurId()).build());
        entityManager.flush();
        // Un dossier réuni à celui-ci n'est que masqué : il s'efface avec lui.
        Stream.concat(Stream.of(id), fusionRepository.findByGardeIdAndStatut(id, StatutFusion.FAITE).stream().map(Fusion::getDoubleId)).toList().forEach(this::effacerDonnees);
        entityManager.clear();
        contexte.tracer("ARCHIVAGE_DOSSIER", "Eleve", id, null, matricule);
    }

    private void effacerDonnees(UUID id) {
        for (String requete : FICHIERS) {
            for (Object chemin : entityManager.createNativeQuery(requete).setParameter("id", id).getResultList()) {
                if (chemin != null && !chemin.toString().isBlank()) {
                    pieceDeposee.effacer(chemin.toString());
                }
            }
        }
        EFFACEMENTS.forEach(r -> entityManager.createNativeQuery(r).setParameter("id", id).executeUpdate());
    }

    /** Le compte ne sert plus : fermé, sans adresse ni téléphone, et ses avis effacés. */
    private void fermer(Utilisateur compte) {
        utilisateurService.desactiverCompte(compte.getId());
        compte.setEmail(null);
        compte.setTelephone(null);
        utilisateurRepository.saveAndFlush(compte);
        entityManager.createNativeQuery("DELETE FROM notification_interne WHERE destinataire_utilisateur_id = :id").setParameter("id", compte.getId()).executeUpdate();
    }

    /** Pour un étudiant qui revient : son dossier se complète à nouveau, mais ce qui est effacé ne revient pas. */
    public void rouvrir(UUID eleveId) {
        Eleve eleve = dossiers.lire(eleveId);
        ArchiveDossier archive = archiveRepository.findById(eleveId).orElseThrow(() -> new ResourceNotFoundException("Archive", eleveId));
        archiveRepository.delete(archive);
        contexte.tracer("REOUVERTURE_DOSSIER", "Eleve", eleveId, null, eleve.getMatricule());
    }
}
