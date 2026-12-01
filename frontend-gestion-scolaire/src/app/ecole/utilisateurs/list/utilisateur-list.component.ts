import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { UtilisateurService, UtilisateurDto, Role } from '@core';

@Component({
  selector: 'app-utilisateur-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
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

  constructor(private utilisateurService: UtilisateurService) {}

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

  basculerActivation(utilisateur: UtilisateurDto): void {
    const operation = utilisateur.statutActif
      ? this.utilisateurService.desactiver(utilisateur.id)
      : this.utilisateurService.activer(utilisateur.id);
    operation.subscribe({
      next: () => this.charger(),
      error: () => alert("Échec de la mise à jour du statut du compte."),
    });
  }
}
