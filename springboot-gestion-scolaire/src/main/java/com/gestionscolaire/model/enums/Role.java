package com.gestionscolaire.model.enums;

/** Rôle du compte utilisateur (Utilisateur.role). */
public enum Role {
    ADMINISTRATEUR,
    SECRETARIAT,
    RESPONSABLE_PEDAGOGIQUE,
    /** Surveillance générale d'une école : absences, discipline, remplacements. */
    SURVEILLANCE,
    /** Tient la caisse, les frais et les dépenses d'une école. */
    ECONOME,
    ENSEIGNANT,
    PARENT,
    ELEVE,
    /** Tient la bibliothèque d'une université, et n'accède à rien d'autre. N'existe pas dans une école. */
    BIBLIOTHECAIRE,
    /**
     * Rôle plateforme, au-dessus des établissements (pas un rôle d'établissement) - seul rôle
     * habilité à déclencher/lister/télécharger les sauvegardes de la base partagée
     * (cf. SecurityConfig, BackupService). Ne peut jamais être attribué via
     * UtilisateurController/UtilisateurServiceImpl (seul un script de déploiement crée ce compte) -
     * cf. docs/MULTI_ETABLISSEMENT.md.
     */
    SUPER_ADMIN
}
