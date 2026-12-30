import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { FORMULAIRE } from '../formulaire';
import { Role } from '../../core/models/api/enums';
import { confirmer, executer } from '../confirmation';
import { CompteDoubleDto, ExecutionDto, ROLES_DU_PERSONNEL, ROLES_D_ECOLE, SecuriteDto } from './securite.model';
import { SecuriteService } from './securite.service';

/** Double authentification et sauvegardes : ce que la direction règle et surveille. */
@Component({
  selector: 'app-securite',
  imports: [DatePipe, FORMULAIRE, RouterLink],
  templateUrl: './securite.component.html',
  styleUrls: ['../universite.scss'],
})
export class SecuriteComponent implements OnInit {
  readonly rolesDuPersonnel: { role: Role; nom: string }[];
  vue: SecuriteDto | null = null;
  choix = new Set<Role>();
  jurys = false;
  envoi = false;
  erreur = '';

  constructor(readonly service: SecuriteService) {
    this.rolesDuPersonnel = service.ecole ? ROLES_D_ECOLE : ROLES_DU_PERSONNEL;
  }

  ngOnInit(): void {
    this.service.vue().subscribe({ next: (v) => this.montrer(v), error: (e: Error) => (this.erreur = e.message) });
  }

  get actif(): boolean {
    return !!this.vue && (this.vue.reglage.jurys || this.vue.reglage.roles.length > 0);
  }

  get directionChoisie(): boolean {
    return this.choix.has(Role.ADMINISTRATEUR);
  }

  basculer(role: Role): void {
    if (!this.choix.delete(role)) this.choix.add(role);
  }

  enregistrer(): void {
    const roles = [...this.choix];
    const activer = roles.length > 0 || this.jurys;
    confirmer(
      activer ? 'Demander un code à la connexion ?' : 'Arrêter la double authentification ?',
      activer ? 'Activer' : 'Arrêter',
      activer
        ? "À leur prochaine connexion, ces comptes devront relier leur téléphone. Prévenez-les : il leur faut une application d'authentification, comme Google Authenticator."
        : 'Le mot de passe suffira pour se connecter. Un mot de passe volé ouvrira alors le compte.'
    ).subscribe(() => {
      this.envoi = true;
      executer(this.service.regler({ roles, jurys: this.jurys }).pipe(finalize(() => (this.envoi = false))), (v) => {
        this.montrer(v);
        Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
      });
    });
  }

  reinitialiser(compte: CompteDoubleDto): void {
    confirmer(
      `Réinitialiser le téléphone de ${compte.nom} ?`,
      'Réinitialiser',
      "Vérifiez d'abord que la demande vient bien de cette personne. À sa prochaine connexion, elle reliera un nouveau téléphone avec son mot de passe."
    ).subscribe(() => executer(this.service.reinitialiser(compte.id), (v) => this.montrer(v)));
  }

  etat(execution: ExecutionDto, enRetard = false): { texte: string; couleur: string } {
    if (!execution.date) return { texte: 'Pas encore', couleur: 'gris' };
    if (!execution.reussie) return { texte: 'Échec', couleur: 'rouge' };
    return enRetard ? { texte: 'En retard', couleur: 'orange' } : { texte: 'Réussite', couleur: 'vert' };
  }

  private montrer(vue: SecuriteDto): void {
    this.vue = vue;
    this.choix = new Set(vue.reglage.roles);
    this.jurys = vue.reglage.jurys;
  }
}
