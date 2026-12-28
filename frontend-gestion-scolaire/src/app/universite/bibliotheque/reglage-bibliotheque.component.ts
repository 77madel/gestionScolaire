import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { ReglageBibliothequeDto } from './bibliotheque.model';
import { BibliothequeService } from './bibliotheque.service';

/** Chaque université fixe ses règles de prêt (EF-BIB-03). */
@Component({
  selector: 'app-reglage-bibliotheque',
  imports: [FormsModule, RouterLink],
  templateUrl: './reglage-bibliotheque.component.html',
  styleUrls: ['../universite.scss'],
})
export class ReglageBibliothequeComponent implements OnInit {
  reglage: ReglageBibliothequeDto | null = null;
  envoi = false;
  erreur = '';

  constructor(private service: BibliothequeService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.service.reglage().subscribe({ next: (r) => (this.reglage = r), error: (e: Error) => (this.erreur = e.message) });
  }

  enregistrer(): void {
    if (!this.reglage) return;
    this.envoi = true;
    executer(this.service.reglerRegles(this.reglage).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }
}
