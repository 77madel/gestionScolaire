import { Role } from '../models/api/enums';

/** Nom de chaque rôle dans une école. `ProfilService.nomRole` l'adapte à l'établissement. */
export const LIBELLES_ROLE: Record<Role, string> = {
  [Role.ADMINISTRATEUR]: 'Administrateur',
  [Role.SECRETARIAT]: 'Secrétariat',
  [Role.RESPONSABLE_PEDAGOGIQUE]: 'Responsable pédagogique',
  [Role.SURVEILLANCE]: 'Surveillance',
  [Role.ECONOME]: 'Économe',
  [Role.ENSEIGNANT]: 'Enseignant',
  [Role.ELEVE]: 'Élève',
  [Role.PARENT]: 'Parent',
  [Role.BIBLIOTHECAIRE]: 'Bibliothécaire',
  [Role.SUPER_ADMIN]: 'Super administrateur',
};
