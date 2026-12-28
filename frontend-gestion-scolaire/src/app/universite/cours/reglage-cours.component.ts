import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { ReglageCoursDto } from './cours.model';
import { CoursService } from './cours.service';

/** Tailles des fichiers acceptées par l'université (EF-CRS-01). */
@Component({
  selector: 'app-reglage-cours',
  imports: [FormsModule, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Réglages des cours</h5></li>
        <li class="breadcrumb-item"><a routerLink="/universite/cours">Cours</a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (reglage; as r) {
          <form #f="ngForm" id="form-reglage" class="carte-arrondie" (ngSubmit)="enregistrer()">
            <div class="row">
              <div class="col-md-6 mb-3"><label class="form-label mb-0" for="supportMo">Document d'un enseignant, au plus (Mo) *</label>
                <input id="supportMo" name="supportMo" type="number" class="form-control" [(ngModel)]="r.supportMo" required min="1" max="20" step="1"></div>
              <div class="col-md-6 mb-3"><label class="form-label mb-0" for="depotMo">Travail d'un étudiant, au plus (Mo) *</label>
                <input id="depotMo" name="depotMo" type="number" class="form-control" [(ngModel)]="r.depotMo" required min="1" max="20" step="1"></div>
            </div>
            <p class="text-muted small">20 Mo au plus. Pour une vidéo, l'enseignant met un lien.</p>
            <button type="submit" class="btn btn-primary" [disabled]="f.invalid || envoi">Enregistrer</button>
          </form>
        }
      </div>
    </section>`,
  styleUrls: ['../universite.scss'],
})
export class ReglageCoursComponent implements OnInit {
  reglage: ReglageCoursDto | null = null;
  envoi = false;
  erreur = '';

  constructor(private service: CoursService) {}

  ngOnInit(): void {
    this.service.reglage().subscribe({ next: (r) => (this.reglage = r), error: (e: Error) => (this.erreur = e.message) });
  }

  enregistrer(): void {
    this.envoi = true;
    executer(this.service.regler(this.reglage!).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }
}
