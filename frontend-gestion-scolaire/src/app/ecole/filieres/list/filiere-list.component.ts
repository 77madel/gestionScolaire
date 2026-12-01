import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { FiliereService, FiliereDto } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-filiere-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './filiere-list.component.html',
  styleUrls: ['./filiere-list.component.scss'],
})
export class FiliereListComponent implements OnInit {
  filieres: FiliereDto[] = [];
  chargement = true;
  erreur = '';

  constructor(private filiereService: FiliereService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.filiereService.findAll().subscribe({
      next: (f) => {
        this.filieres = f;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les filières.';
        this.chargement = false;
      },
    });
  }

  supprimer(filiere: FiliereDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer la filière ${filiere.libelle} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.filiereService.delete(filiere.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué (des classes ou matières utilisent peut-être cette filière).' }),
      });
    });
  }
}
