import { Injectable } from '@angular/core';
import { Router, ActivatedRouteSnapshot, UrlTree } from '@angular/router';
import { Observable, map } from 'rxjs';
import { DroitEcole } from '../droits/droits-ecole.model';
import { DroitsEcoleService, ROLES_REGLABLES } from '../droits/droits-ecole.service';
import { AuthService } from '../service/auth.service';
import { ProfilService } from '../service/profil.service';
import { Role } from '../models/api/enums';
import { destinationParDefautPourRole } from '../utils/role-redirect.util';

/**
 * Empêche un compte de naviguer directement (par URL) vers un espace qui n'est pas le sien
 * (élève/parent, enseignant, plateforme SUPER_ADMIN, administration) - AuthGuard vérifie la
 * connexion, pas le rôle. Une route sans `data.roles` n'est pas restreinte (ex. /mon-compte).
 * Avec `data.droits`, le personnel et les enseignants d'une école entrent s'ils ont l'un de ces
 * droits, quel que soit leur rôle ; une liste vide réserve l'écran à la direction. Une université
 * s'en tient aux rôles.
 */
@Injectable({
  providedIn: 'root',
})
export class RoleGuard {
  constructor(private authService: AuthService, private router: Router, private droits: DroitsEcoleService, private profil: ProfilService) {}

  canActivate(route: ActivatedRouteSnapshot): boolean | UrlTree | Observable<boolean | UrlTree> {
    const roles = route.data['roles'] as Role[] | undefined;
    if (!roles?.length) return true;
    const role = this.authService.sessionValue?.role;
    if (!role) return this.router.createUrlTree(['/authentication/signin']);

    const duRole = roles.includes(role);
    const ailleurs = this.router.createUrlTree([destinationParDefautPourRole(role)]);
    const droits = route.data['droits'] as DroitEcole[] | undefined;
    if (!droits || ![...ROLES_REGLABLES, Role.ENSEIGNANT].includes(role)) return duRole || ailleurs;
    return this.droits.charger().pipe(
      map(() => (this.profil.moduleActif('LMD') ? duRole : droits.some((d) => this.droits.peut(d))) || ailleurs)
    );
  }
}
