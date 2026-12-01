import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { SalleService, SalleDto } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-salle-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './salle-list.component.html',
  styleUrls: ['./salle-list.component.scss'],
})
export class SalleListComponent implements OnInit {
  salles: SalleDto[] = [];
  chargement = true;
  erreur = '';

  constructor(private salleService: SalleService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.salleService.findAll().subscribe({
      next: (s) => {
        this.salles = s;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les salles.';
        this.chargement = false;
      },
    });
  }

  supprimer(salle: SalleDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer la salle ${salle.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.salleService.delete(salle.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: "La suppression a échoué (des créneaux utilisent peut-être cette salle)." }),
      });
    });
  }
}
