import { Injectable } from '@angular/core';
import { Router, ActivatedRouteSnapshot } from '@angular/router';
import { AuthService } from '../service/auth.service';
import { Role } from '../models/api/enums';
import { destinationParDefautPourRole } from '../utils/role-redirect.util';

/**
 * Empêche un compte de naviguer directement (par URL) vers un espace qui n'est pas le sien
 * (élève/parent, enseignant, plateforme SUPER_ADMIN, administration) - jusqu'ici seul AuthGuard
 * vérifiait la connexion, pas le rôle : un lien direct suffisait à atteindre n'importe quel écran,
 * avec un 403 brut du backend plutôt qu'une redirection propre. Une route sans `data.roles` n'est
 * pas restreinte par ce garde (ex. /mon-compte, ouvert à tous les rôles).
 */
@Injectable({
  providedIn: 'root',
})
export class RoleGuard {
  constructor(private authService: AuthService, private router: Router) {}

  canActivate(route: ActivatedRouteSnapshot): boolean {
    const rolesAutorises = route.data['roles'] as Role[] | undefined;
    if (!rolesAutorises || rolesAutorises.length === 0) {
      return true;
    }

    const role = this.authService.sessionValue?.role;
    if (role && rolesAutorises.includes(role)) {
      return true;
    }

    this.router.navigate([role ? destinationParDefautPourRole(role) : '/authentication/signin']);
    return false;
  }
}
