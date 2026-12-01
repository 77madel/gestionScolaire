import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { TuteurDto, TuteurService } from '@core';

@Component({
  selector: 'app-tuteur-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './tuteur-list.component.html',
  styleUrls: ['./tuteur-list.component.scss'],
})
export class TuteurListComponent implements OnInit {
  tuteurs: TuteurDto[] = [];
  chargement = true;
  erreur = '';
  recherche = '';

  page = 0;
  taille = 15;
  totalPages = 0;
  totalElements = 0;

  constructor(private tuteurService: TuteurService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.tuteurService
      .findAll({ page: this.page, size: this.taille, q: this.recherche || undefined })
      .subscribe({
        next: (page) => {
          this.tuteurs = page.content;
          this.totalPages = page.totalPages;
          this.totalElements = page.totalElements;
          this.chargement = false;
        },
        error: () => {
          this.erreur = 'Impossible de charger les tuteurs.';
          this.chargement = false;
        },
      });
  }

  rechercher(): void {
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

  initiales(tuteur: TuteurDto): string {
    return `${tuteur.prenom?.[0] ?? ''}${tuteur.nom?.[0] ?? ''}`.toUpperCase();
  }
}
