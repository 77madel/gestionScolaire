import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EnseignantService, EnseignantDto } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-enseignant-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './enseignant-list.component.html',
  styleUrls: ['./enseignant-list.component.scss'],
})
export class EnseignantListComponent implements OnInit {
  enseignants: EnseignantDto[] = [];
  chargement = true;
  erreur = '';
  recherche = '';

  page = 0;
  taille = 10;
  totalPages = 0;
  totalElements = 0;

  constructor(private enseignantService: EnseignantService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.enseignantService.findAll({ page: this.page, size: this.taille, q: this.recherche || undefined }).subscribe({
      next: (page) => {
        this.enseignants = page.content;
        this.totalPages = page.totalPages;
        this.totalElements = page.totalElements;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger la liste des enseignants.';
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

  initiales(enseignant: EnseignantDto): string {
    return `${enseignant.prenom?.[0] ?? ''}${enseignant.nom?.[0] ?? ''}`.toUpperCase();
  }

  supprimer(enseignant: EnseignantDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer l'enseignant ${enseignant.prenom} ${enseignant.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.enseignantService.delete(enseignant.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué (des affectations/cours utilisent peut-être cet enseignant).' }),
      });
    });
  }
}
