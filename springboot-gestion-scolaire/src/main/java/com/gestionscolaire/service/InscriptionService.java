package com.gestionscolaire.service;

import org.springframework.data.domain.Pageable;

import org.springframework.data.domain.Page;

import com.gestionscolaire.model.Classe;
import com.gestionscolaire.model.Eleve;
import com.gestionscolaire.model.Inscription;
import com.gestionscolaire.model.enums.TypeInscription;

import java.util.List;
import java.util.UUID;

public interface InscriptionService {

    /**
     * Inscrit un élève dans une classe pour une année scolaire.
     * Refuse l'opération si l'élève a déjà une inscription active pour cette année
     * (règle de gestion : un élève = une seule classe active par année).
     */
    Inscription inscrire(Eleve eleve, Classe classe, TypeInscription type);

    Inscription inscrire(Eleve eleve, Classe classe, TypeInscription type, Provenance provenance);

    /** D'où vient l'élève, et comment l'inscription est entrée dans l'application. */
    record Provenance(com.gestionscolaire.model.enums.OrigineInscription origine, String etablissementOrigine,
                      com.gestionscolaire.model.enums.CanalSaisie canal) {
    }

    Inscription update(UUID id, Inscription inscription);

    /**
     * Transfère l'élève vers une autre classe de la même année scolaire (en cours d'année) et
     * trace l'ancienne/nouvelle classe dans le journal d'audit - cf. CLS-03.
     */
    Inscription transfererClasse(UUID inscriptionId, UUID nouvelleClasseId, UUID utilisateurId, String motif);

    Inscription findById(UUID id);

    /** Valide le dossier (passage de statut à VALIDÉ) - déclenche la génération de la carte. */
    Inscription validerInscription(UUID id);

    /** Accueille l'élève pour une durée limitée, en attendant une pièce. Peut être prolongé. */
    Inscription accepterProvisoirement(UUID id, java.time.LocalDate jusquAu, String motif);

    /** Renvoie le dossier au secrétariat, avec un motif. */
    Inscription demanderCorrection(UUID id, String motif);

    /** Le dossier complété ou corrigé revient dans la file « Inscriptions à valider ». */
    Inscription soumettreDeNouveau(UUID id);

    /** Marque le dossier comme incomplet (pièces manquantes...) avec motif - cf. INS-06. */
    Inscription marquerIncomplet(UUID id, String motif);

    /** Rejette le dossier avec motif - cf. INS-06. */
    Inscription rejeter(UUID id, String motif);

    List<Inscription> findByClasse(UUID classeId);

    List<Inscription> historiqueEleve(UUID eleveId);
    Page<Inscription> historiqueEleve(UUID eleveId, Pageable pageable);
    Page<Inscription> findByClasse(UUID classeId, Pageable pageable);

    /** Comme findByClasse, mais exclut les élèves marqués sortis - sert à l'appel et aux cartes élèves. */
    Page<Inscription> findActifsByClasse(UUID classeId, Pageable pageable);

    void deleteById(UUID id);
}
