import { Component } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AuthService, FORMULAIRE, ReponseCodeSms } from '@core';
import { destinationParDefautPourRole } from '../../core/utils/role-redirect.util';

/** Un parent entre avec le numéro donné à l'école et un code reçu par SMS, sans identifiant ni mot de passe. */
@Component({
  selector: 'app-connexion-telephone',
  imports: [FORMULAIRE, FeatherModule, RouterLink],
  templateUrl: './connexion-telephone.component.html',
  styleUrls: ['../signin/signin.component.scss'],
})
export class ConnexionTelephoneComponent {
  telephone = '';
  code = '';
  envoye = false;
  comptes: ReponseCodeSms['choix'] = [];
  enCours = false;
  erreur = '';

  constructor(private auth: AuthService, private router: Router) {}

  demander(): void {
    this.commencer();
    this.auth.demanderCodeParSms(this.telephone).subscribe({
      next: () => {
        this.enCours = false;
        this.envoye = true;
        this.code = '';
      },
      error: (e: Error) => this.refuser(e),
    });
  }

  connecter(compte?: string): void {
    this.commencer();
    this.auth.connecterAvecCode(this.telephone, this.code.trim(), compte).subscribe({
      next: (r) => {
        this.enCours = false;
        if (r.session) this.router.navigate([destinationParDefautPourRole(r.session.role)]);
        else this.comptes = r.choix;
      },
      error: (e: Error) => this.refuser(e),
    });
  }

  changerDeNumero(): void {
    this.envoye = false;
    this.comptes = [];
    this.erreur = '';
  }

  private commencer(): void {
    this.enCours = true;
    this.erreur = '';
  }

  private refuser(e: Error): void {
    this.enCours = false;
    this.erreur = e.message;
  }
}
