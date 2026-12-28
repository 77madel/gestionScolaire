import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ETATS_VALIDITE, PieceARenouvelerDto } from './dossiers.model';
import { DossiersService } from './dossiers.service';

/** Pièces expirées ou sur le point de l'être (EF-DOS-07). */
@Component({
  selector: 'app-pieces-a-renouveler',
  imports: [DatePipe, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Pièces à renouveler</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Étudiants</li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie">
          <p class="text-muted">L'étudiant reçoit un rappel, une seule fois par pièce, avant qu'elle expire.</p>
          <div class="table-responsive">
            <table class="table table-universite align-middle mb-0">
              <thead><tr><th>Étudiant</th><th>Pièce</th><th>Valable jusqu'au</th><th>Rappel</th><th class="text-end">Actions</th></tr></thead>
              <tbody>
                @for (p of pieces; track p.id) {
                  <tr>
                    <td>{{ p.etudiant }}<br><small class="text-muted">{{ p.matricule }}{{ p.telephone ? ', ' + p.telephone : '' }}</small></td>
                    <td>{{ p.libelle }}</td>
                    <td>{{ p.valableJusquAu | date: 'dd/MM/yyyy' }} <span [class]="etats[p.etat].badge">{{ etats[p.etat].libelle }}</span></td>
                    <td>{{ p.rappeleeLe ? 'Le ' + (p.rappeleeLe | date: 'dd/MM/yyyy') : 'Pas encore' }}</td>
                    <td class="text-end"><a class="btn-pill btn-pill--contour" [routerLink]="['/universite/etudiants', p.eleveId]" [queryParams]="{ partie: 'pieces' }">Voir ses pièces</a></td>
                  </tr>
                } @empty { <tr><td colspan="5" class="text-center text-muted py-4">@if (pieces) { Aucune pièce à renouveler. } @else if (!erreur) { <span class="spinner-border spinner-border-sm"></span> }</td></tr> }
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class PiecesARenouvelerComponent implements OnInit {
  pieces: PieceARenouvelerDto[] | null = null;
  erreur = '';
  readonly etats = ETATS_VALIDITE;

  constructor(private service: DossiersService) {}

  ngOnInit(): void {
    this.service.aRenouveler().subscribe({ next: (p) => (this.pieces = p), error: (e: Error) => (this.erreur = e.message) });
  }
}
