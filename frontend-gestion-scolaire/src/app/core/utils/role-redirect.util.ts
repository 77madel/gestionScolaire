import { Role } from '../models/api/enums';

/**
 * Destination par défaut après connexion, et destination de repli quand RoleGuard refuse l'accès
 * à une route - cf. COM-03 (un compte ÉLÈVE/PARENT/ENSEIGNANT n'a pas accès au tableau de bord
 * d'administration) et le rôle plateforme SUPER_ADMIN (hors établissement, son propre tableau de
 * bord agrège tous les établissements - cf. plateforme/dashboard).
 */
export function destinationParDefautPourRole(role: Role): string {
  switch (role) {
    case Role.ELEVE:
    case Role.PARENT:
      return '/espace-eleve/emploi-du-temps';
    case Role.ENSEIGNANT:
      return '/espace-enseignant/tableau-de-bord';
    case Role.BIBLIOTHECAIRE:
      return '/universite/bibliotheque';
    case Role.SUPER_ADMIN:
      return '/plateforme/dashboard';
    default:
      return '/dashboard/main';
  }
}
