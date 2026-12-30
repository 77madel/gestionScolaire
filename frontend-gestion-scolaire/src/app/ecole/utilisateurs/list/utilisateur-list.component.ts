import { Component, OnInit } from '@angular/core';

import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { ProfilService, UtilisateurService, UtilisateurDto, Role, SiModuleDirective, executer } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-utilisateur-list',
  standalone: true,
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, SiModuleDirective],
  templateUrl: './utilisateur-list.component.html',
  styleUrls: ['./utilisateur-list.component.scss'],
})
export class UtilisateurListComponent implements OnInit {
  utilisateurs: UtilisateurDto[] = [];
  chargement = true;
  erreur = '';
  roleFiltre: Role | '' = '';
  readonly Role = Role;

  page = 0;
  taille = 10;
  totalPages = 0;
  totalElements = 0;

  constructor(private utilisateurService: UtilisateurService, readonly profilService: ProfilService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.utilisateurService
      .findAll({ page: this.page, size: this.taille, role: (this.roleFiltre || undefined) as Role | undefined })
      .subscribe({
        next: (page) => {
          this.utilisateurs = page.content;
          this.totalPages = page.totalPages;
          this.totalElements = page.totalElements;
          this.chargement = false;
        },
        error: () => {
          this.erreur = 'Impossible de charger la liste des utilisateurs.';
          this.chargement = false;
        },
      });
  }

  filtrer(): void {
    this.page = 0;
    this.charger();
  }

  pagePrecedente(): void {
    if (this.page > 0) {
      this.page--;
      this.charger();
    }
  }

  pageSuivante(): void {
    if (this.page + 1 < this.totalPages) {
      this.page++;
      this.charger();
    }
  }

  initiales(utilisateur: UtilisateurDto): string {
    return `${utilisateur.prenom?.[0] ?? ''}${utilisateur.nom?.[0] ?? ''}`.toUpperCase();
  }

  /** N'a jamais choisi son mot de passe : le lien ou le code a pu se perdre ou expirer. */
  enAttente(utilisateur: UtilisateurDto): boolean {
    return utilisateur.statutActif && utilisateur.motDePasseAChanger;
  }

  renvoyer(utilisateur: UtilisateurDto): void {
    executer(this.utilisateurService.renvoyerIdentifiants(utilisateur.id), () => {
      Swal.fire({ icon: 'success', title: 'Envoyé', text: utilisateur.email ? `Un nouveau lien est parti à ${utilisateur.email}.` : `Un nouveau code est parti au ${utilisateur.telephone}.` });
      this.charger();
    });
  }

  basculerActivation(utilisateur: UtilisateurDto): void {
    // Désactiver coupe immédiatement l'accès du titulaire (session en cours comprise) :
    // une confirmation est nécessaire avant une action aussi impactante.
    if (!utilisateur.statutActif) {
      this.appliquerBasculeActivation(utilisateur);
      return;
    }
    Swal.fire({
      icon: 'warning',
      title: `Désactiver le compte de ${utilisateur.prenom} ${utilisateur.nom} ?`,
      text: 'Son accès sera coupé immédiatement, y compris si une session est en cours.',
      showCancelButton: true,
      confirmButtonText: 'Désactiver',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (result.isConfirmed) {
        this.appliquerBasculeActivation(utilisateur);
      }
    });
  }

  private appliquerBasculeActivation(utilisateur: UtilisateurDto): void {
    const operation = utilisateur.statutActif
      ? this.utilisateurService.desactiver(utilisateur.id)
      : this.utilisateurService.activer(utilisateur.id);
    operation.subscribe({
      next: () => this.charger(),
      error: (e: Error) => Swal.fire({ icon: 'error', title: 'Erreur', text: e.message || 'Échec de la mise à jour du statut du compte.' }),
    });
  }
}
