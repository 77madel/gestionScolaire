// Enums alignés sur com.gestionscolaire.model.enums côté backend (mêmes valeurs exactes).

export enum Role {
  ADMINISTRATEUR = 'ADMINISTRATEUR',
  SECRETARIAT = 'SECRETARIAT',
  RESPONSABLE_PEDAGOGIQUE = 'RESPONSABLE_PEDAGOGIQUE',
  /** Écoles : absences, retards et discipline. */
  SURVEILLANCE = 'SURVEILLANCE',
  /** Écoles : frais, encaissements et dépenses. */
  ECONOME = 'ECONOME',
  ENSEIGNANT = 'ENSEIGNANT',
  PARENT = 'PARENT',
  ELEVE = 'ELEVE',
  /** Tient la bibliothèque d'une université, et rien d'autre. */
  BIBLIOTHECAIRE = 'BIBLIOTHECAIRE',
  /** Rôle plateforme (au-dessus des établissements) : uniquement les sauvegardes de la base partagée. */
  SUPER_ADMIN = 'SUPER_ADMIN',
}

export enum StatutScolarite {
  ACTIF = 'ACTIF',
  EN_ATTENTE_DECISION = 'EN_ATTENTE_DECISION',
  /** Décision de passage/redoublement validée, mais réinscription pas encore validée. */
  EN_ATTENTE_PASSAGE = 'EN_ATTENTE_PASSAGE',
  REDOUBLANT = 'REDOUBLANT',
  SORTI = 'SORTI',
}

export enum StatutDossier {
  EN_ATTENTE = 'EN_ATTENTE',
  INCOMPLET = 'INCOMPLET',
  PROVISOIRE = 'PROVISOIRE',
  A_CORRIGER = 'A_CORRIGER',
  VALIDE = 'VALIDE',
  REJETE = 'REJETE',
  /** Sur la fiche de l'élève seulement, après sa sortie. */
  TRANSFERE = 'TRANSFERE',
  ABANDON = 'ABANDON',
}

export enum TypeDecision {
  PASSAGE = 'PASSAGE',
  REDOUBLEMENT = 'REDOUBLEMENT',
  SORTIE = 'SORTIE',
}

export enum StatutDecision {
  EN_ATTENTE = 'EN_ATTENTE',
  VALIDEE = 'VALIDEE',
}

export enum StatutAnneeScolaire {
  ACTIVE = 'ACTIVE',
  ARCHIVEE = 'ARCHIVEE',
}

export enum TypeInscription {
  NOUVELLE = 'NOUVELLE',
  REINSCRIPTION = 'REINSCRIPTION',
  REDOUBLEMENT = 'REDOUBLEMENT',
}

export enum StatutCarte {
  ACTIVE = 'ACTIVE',
  EXPIREE = 'EXPIREE',
  ANNULEE = 'ANNULEE',
}

export enum TypeAbsence {
  ABSENCE = 'ABSENCE',
  RETARD = 'RETARD',
  ABSENCE_ENSEIGNANT = 'ABSENCE_ENSEIGNANT',
  REMPLACEMENT = 'REMPLACEMENT',
  DEPLACEMENT = 'DEPLACEMENT',
}

export enum TypeNotification {
  ABSENCE = 'ABSENCE',
  RETARD = 'RETARD',
  BULLETIN_PUBLIE = 'BULLETIN_PUBLIE',
  ANNONCE_GENERALE = 'ANNONCE_GENERALE',
  MODIFICATION_EDT = 'MODIFICATION_EDT',
}

export enum CanalNotification {
  SMS = 'SMS',
  EMAIL = 'EMAIL',
}

export enum StatutJustification {
  NON_JUSTIFIE = 'NON_JUSTIFIE',
  JUSTIFIE = 'JUSTIFIE',
  EN_ATTENTE = 'EN_ATTENTE',
}

/** Catégorie de motif d'une absence/retard élève - cf. ABS-04. */
export enum TypeMotifAbsence {
  MALADIE = 'MALADIE',
  AUTORISATION = 'AUTORISATION',
  SANS_MOTIF = 'SANS_MOTIF',
}

export enum TypeEvaluation {
  DEVOIR = 'DEVOIR',
  COMPOSITION = 'COMPOSITION',
  EXAMEN = 'EXAMEN',
}

export enum StatutBulletin {
  BROUILLON = 'BROUILLON',
  PUBLIE = 'PUBLIE',
}

export enum TypePieceJustificative {
  EXTRAIT_NAISSANCE = 'EXTRAIT_NAISSANCE',
  JUGEMENT_SUPPLETIF = 'JUGEMENT_SUPPLETIF',
  BULLETIN_ANTERIEUR = 'BULLETIN_ANTERIEUR',
  CERTIFICAT_SCOLARITE = 'CERTIFICAT_SCOLARITE',
  CERTIFICAT_TRANSFERT = 'CERTIFICAT_TRANSFERT',
  ATTESTATION_DEF = 'ATTESTATION_DEF',
  AUTRE = 'AUTRE',
}

export enum StatutDemandeTransfert {
  EN_ATTENTE = 'EN_ATTENTE',
  ACCEPTEE = 'ACCEPTEE',
  REFUSEE = 'REFUSEE',
  ANNULEE = 'ANNULEE',
}

export enum TypePaiement {
  FRAIS_INSCRIPTION = 'FRAIS_INSCRIPTION',
  TRANCHE_SCOLARITE = 'TRANCHE_SCOLARITE',
}

export enum StatutPaiement {
  PAYE = 'PAYE',
  IMPAYE = 'IMPAYE',
  PARTIEL = 'PARTIEL',
}

export enum JourSemaine {
  LUNDI = 'LUNDI',
  MARDI = 'MARDI',
  MERCREDI = 'MERCREDI',
  JEUDI = 'JEUDI',
  VENDREDI = 'VENDREDI',
  SAMEDI = 'SAMEDI',
}
