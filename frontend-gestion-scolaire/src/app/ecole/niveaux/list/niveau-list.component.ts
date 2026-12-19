import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { LIBELLES_CYCLE, NiveauService, NiveauDto } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-niveau-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './niveau-list.component.html',
  styleUrls: ['./niveau-list.component.scss'],
})
export class NiveauListComponent implements OnInit {
  niveaux: NiveauDto[] = [];
  chargement = true;
  erreur = '';
  readonly libellesCycle = LIBELLES_CYCLE;

  constructor(private niveauService: NiveauService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.niveauService.findAll().subscribe({
      next: (n) => {
        this.niveaux = n.sort((a, b) => a.ordre - b.ordre);
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les niveaux.';
        this.chargement = false;
      },
    });
  }

  supprimer(niveau: NiveauDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer le niveau ${niveau.libelle} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.niveauService.delete(niveau.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué (des classes utilisent peut-être ce niveau).' }),
      });
    });
  }
}
