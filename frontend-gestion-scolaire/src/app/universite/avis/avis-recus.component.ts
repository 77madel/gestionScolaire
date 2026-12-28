import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ResultatsDto } from './avis.model';
import { AvisService } from './avis.service';
import { ResultatCoursComponent } from './resultat-cours.component';

/** L'enseignant lit ce que ses étudiants pensent de ses cours, sans savoir qui a répondu. */
@Component({
  selector: 'app-avis-recus',
  imports: [DatePipe, DecimalPipe, ResultatCoursComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Avis des étudiants</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @for (r of recus; track r.enquete.id) {
          <h6>{{ r.enquete.titre }}, du {{ r.enquete.debut | date: 'dd/MM/yyyy' }} au {{ r.enquete.fin | date: 'dd/MM/yyyy' }}</h6>
          @for (c of r.cours; track c.ecCode) {
            <div class="carte-arrondie mb-3">
              <div class="d-flex flex-wrap gap-2 mb-2"><strong>{{ c.ecIntitule }}</strong><span class="text-muted">{{ c.reponses }} réponses sur {{ c.attendues }}</span>
                @if (c.moyenne !== null) { <strong class="ms-auto">{{ c.moyenne | number: '1.1-2' }} sur 5</strong> }</div>
              @if (c.questions) { <app-resultat-cours [cours]="c"></app-resultat-cours> }
              @else { <p class="text-muted mb-0">Moins de {{ r.enquete.minimum }} réponses : le résultat reste caché pour protéger les étudiants.</p> }
            </div>
          }
        } @empty {
          @if (recus) { <div class="carte-arrondie text-center text-muted py-4">Aucun avis pour le moment. Les résultats arrivent ici à la fin d'une enquête.</div> }
          @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class AvisRecusComponent implements OnInit {
  recus: ResultatsDto[] | null = null;
  erreur = '';

  constructor(private service: AvisService) {}

  ngOnInit(): void {
    this.service.recus().subscribe({ next: (r) => (this.recus = r), error: (e: Error) => (this.erreur = e.message) });
  }
}
