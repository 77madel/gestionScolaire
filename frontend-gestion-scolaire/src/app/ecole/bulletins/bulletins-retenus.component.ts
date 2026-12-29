import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BulletinsEcoleService, RetenuDto, demanderTexte, executer } from '@core';
import { OngletsBulletinsComponent } from './onglets-bulletins.component';

/** Bulletins publiés que la famille n'a pas encore reçus, faute de règlement. La direction seule voit cette page. */
@Component({
  selector: 'app-bulletins-retenus',
  imports: [DatePipe, DecimalPipe, RouterLink, OngletsBulletinsComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Bulletins</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Bulletins retenus</li>
      </ul>
      <div class="section-body">
        <app-onglets-bulletins />
        <div class="carte-arrondie">
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          @if (retenus; as rs) {
            <p class="text-muted">Un bulletin est remis à la famille dès que le paiement est enregistré. L'élève ne voit rien de cette retenue.</p>
            <div class="table-responsive">
              <table class="table table-generique align-middle mb-0">
                <thead><tr><th>Élève</th><th>Bulletin</th><th>Reste à payer</th><th>Responsable</th><th class="text-end">Actions</th></tr></thead>
                <tbody>
                  @for (r of rs; track r.bulletinId) {
                    <tr>
                      <td><a [routerLink]="['/ecole/eleves', r.eleveId, 'fiche']">{{ r.eleve }}</a><small class="d-block text-muted">{{ r.classe }}</small></td>
                      <td>{{ r.periode }}<small class="d-block text-muted">publié le {{ r.publieLe | date: 'dd/MM/yyyy' }}</small></td>
                      <td>{{ r.montantDu | number: '1.0-0' }} F CFA</td>
                      <td>{{ r.responsable ?? 'Aucun' }}<small class="d-block text-muted">{{ r.telephone }}</small></td>
                      <td class="text-end"><button type="button" class="btn-pill btn-pill--contour" (click)="liberer(r)">Remettre quand même</button></td>
                    </tr>
                  } @empty { <tr><td colspan="5" class="text-center text-muted py-4">Aucun bulletin retenu.</td></tr> }
                </tbody>
              </table>
            </div>
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class BulletinsRetenusComponent implements OnInit {
  retenus: RetenuDto[] | null = null;
  erreur = '';

  constructor(private service: BulletinsEcoleService) {}

  ngOnInit(): void {
    this.service.retenus().subscribe({ next: (r) => (this.retenus = r), error: (e: Error) => (this.erreur = e.message) });
  }

  liberer(r: RetenuDto): void {
    demanderTexte(`Pourquoi remettre le bulletin de ${r.eleve} avant le paiement ?`, 'Remettre', 255, 'Délai accordé à la famille').subscribe((motif) => executer(this.service.liberer(r.bulletinId, motif), () => this.ngOnInit()));
  }
}
