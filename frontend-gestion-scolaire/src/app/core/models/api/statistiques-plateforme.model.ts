import { Role } from './enums';
import { JournalAuditDto } from './journal-audit.model';

/** Nombre de comptes d'un rôle donné, tous établissements confondus. */
export interface ComptageRoleDto {
  role: Role;
  total: number;
}

/**
 * Agrégats tous établissements confondus, réservés au rôle plateforme SUPER_ADMIN - cf.
 * StatistiquesPlateformeDto côté backend. Uniquement des totaux, jamais de détail par
 * établissement ou par élève.
 */
export interface StatistiquesPlateformeDto {
  nombreEtablissements: number;
  nombreEtablissementsActifs: number;
  comptesParRole: ComptageRoleDto[];
  nombreEleves: number;
  nombrePaiements: number;
  montantTotalPaiements: number;
  connexionsEchoueesDernieres24h: number;
  dernieresActions: JournalAuditDto[];
}

/** Une université vue par le SUPER_ADMIN : des totaux, jamais un étudiant ni une note. */
export interface FicheUniversiteDto {
  id: string;
  nom: string;
  active: boolean;
  /** Années ouvertes, dont viennent les étudiants et les versements ; null s'il n'y en a pas. */
  annees: string | null;
  etudiants: number;
  inscriptionsEnAttente: number;
  facultes: number;
  departements: number;
  formations: number;
  enseignants: number;
  comptes: number;
  verse: number;
  derniereConnexion: string | null;
}
