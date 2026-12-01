import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { SauvegardeDto, SauvegardeService } from '@core';
import Swal from 'sweetalert2';

/** Administration des sauvegardes de la base de données - cf. "Sauvegarde & reprise". */
@Component({
  selector: 'app-sauvegarde-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './sauvegarde-list.component.html',
  styleUrls: ['./sauvegarde-list.component.scss'],
})
export class SauvegardeListComponent implements OnInit {
  sauvegardes: SauvegardeDto[] = [];
  chargement = true;
  erreur = '';
  declenchementEnCours = false;

  constructor(private sauvegardeService: SauvegardeService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.sauvegardeService.lister().subscribe({
      next: (sauvegardes) => {
        this.sauvegardes = sauvegardes;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les sauvegardes.';
        this.chargement = false;
      },
    });
  }

  declencher(): void {
    this.declenchementEnCours = true;
    this.sauvegardeService.declencher().subscribe({
      next: () => {
        this.declenchementEnCours = false;
        Swal.fire({ icon: 'success', title: 'Sauvegarde créée avec succès', timer: 1500, showConfirmButton: false });
        this.charger();
      },
      error: (err) => {
        this.declenchementEnCours = false;
        Swal.fire({
          icon: 'error',
          title: 'Erreur',
          text: err?.message || 'La sauvegarde a échoué.',
        });
      },
    });
  }

  telecharger(sauvegarde: SauvegardeDto): void {
    this.sauvegardeService.telecharger(sauvegarde);
  }

  formatTaille(octets: number): string {
    if (octets < 1024) return `${octets} o`;
    if (octets < 1024 * 1024) return `${(octets / 1024).toFixed(1)} Ko`;
    return `${(octets / (1024 * 1024)).toFixed(1)} Mo`;
  }
}
