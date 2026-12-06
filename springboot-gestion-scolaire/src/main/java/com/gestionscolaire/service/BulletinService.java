package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.dto.BulletinGenerationNiveauResultatDto;
import com.gestionscolaire.model.Bulletin;

import java.util.List;
import java.util.UUID;

public interface BulletinService {

    /**
     * Génère (ou régénère) le bulletin d'un élève pour une période : calcule la moyenne
     * générale pondérée, le rang, le taux d'assiduité, à partir des Notes et Absences
     * existantes - cf. NOT-06 et NOT-07. Le bulletin est créé en statut BROUILLON.
     */
    Bulletin genererBulletin(UUID eleveId, UUID classeId, UUID periodeId);

    /**
     * Génère en une seule action le bulletin de chaque élève inscrit et validé dans la classe,
     * pour cette période - évite de devoir générer élève par élève. Les élèves qui ont déjà un
     * bulletin pour cette période sont ignorés (pas de doublon ; utiliser regenererNouvelleVersion
     * pour corriger un bulletin existant).
     */
    List<Bulletin> genererPourClasse(UUID classeId, UUID periodeId);

    /**
     * Génère en lot les bulletins de toutes les classes d'un niveau pour une période - cf. NOT-08.
     * Contrairement à genererPourClasse, une classe en échec n'interrompt pas les autres : le
     * résultat détaille, classe par classe, le nombre de bulletins générés ou le message d'erreur.
     */
    List<BulletinGenerationNiveauResultatDto> genererPourNiveau(UUID niveauId, UUID periodeId);

    /**
     * Publie le bulletin (BROUILLON -> PUBLIÉ). Un bulletin publié n'est plus modifié
     * directement : toute correction ultérieure doit passer par regenererNouvelleVersion().
     */
    Bulletin publier(UUID id);

    /** Crée une nouvelle version corrigée d'un bulletin déjà publié - cf. règles de gestion. */
    Bulletin regenererNouvelleVersion(UUID bulletinExistantId);

    /**
     * Saisit l'appréciation générale du conseil de classe ; réservée au professeur principal
     * de la classe (ou à l'administration/la pédagogie) - cf. NOT-04.
     */
    Bulletin saisirAppreciationGenerale(UUID id, String appreciation);

    Bulletin findById(UUID id);

    List<Bulletin> findByEleve(UUID eleveId);
    Page<Bulletin> findByEleve(UUID eleveId, Pageable pageable);

    /** Vue élève/parent (self-service) : seuls les bulletins déjà publiés sont visibles - cf. COM-03. */
    Page<Bulletin> findByElevePublies(UUID eleveId, Pageable pageable);

    List<Bulletin> classementClasse(UUID classeId, UUID periodeId);

    void deleteById(UUID id);

    /** Bulletins soft-supprimés de l'établissement courant - cf. plan "Soft-delete". */
    List<Bulletin> findSupprimes();

    /** Annule une suppression : le bulletin redevient visible normalement. */
    Bulletin restaurer(UUID id);
}
