import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { MatiereService, MatiereDto } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-matiere-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './matiere-list.component.html',
  styleUrls: ['./matiere-list.component.scss'],
})
export class MatiereListComponent implements OnInit {
  matieres: MatiereDto[] = [];
  chargement = true;
  erreur = '';

  constructor(private matiereService: MatiereService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.matiereService.findAll().subscribe({
      next: (m) => {
        this.matieres = m;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les matières.';
        this.chargement = false;
      },
    });
  }

  supprimer(matiere: MatiereDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer la matière ${matiere.libelle} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.matiereService.delete(matiere.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué (des cours/évaluations utilisent peut-être cette matière).' }),
      });
    });
  }
}
