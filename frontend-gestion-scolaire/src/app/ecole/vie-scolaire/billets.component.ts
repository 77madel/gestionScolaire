import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { map, switchMap, tap } from 'rxjs';
import { BilletDto, FORMULAIRE, TYPES_BILLET, TypeBillet, VieScolaireService, aujourdhui, executer, montrerDocument } from '@core';
import { ChoixEleveComponent, EleveChoisi } from '../partage/choix-eleve.component';
import { OngletsVieScolaireComponent } from './onglets-vie-scolaire.component';

/** Billets d'entrée, de sortie et de retard, à imprimer pour l'élève. */
@Component({
  selector: 'app-billets',
  imports: [DatePipe, FORMULAIRE, OngletsVieScolaireComponent, ChoixEleveComponent],
  template: `
    <section class="main-content">
      <app-onglets-vie-scolaire />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (saisie) {
          <form class="carte-arrondie mb-3" (ngSubmit)="remettre()">
            <div class="row">
              <div class="col-md-5 mb-3"><app-choix-eleve (eleve)="eleve = $event" /></div>
              <div class="col-md-3 mb-3"><label class="form-label" for="type">Billet *</label><select id="type" name="type" class="form-select champ-arrondi" required [(ngModel)]="type"><option value="RETARD">Retard</option><option value="ENTREE">Entrée</option><option value="SORTIE">Sortie</option></select></div>
              <div class="col-md-4 mb-3"><label class="form-label" for="motif">Motif {{ type === 'SORTIE' ? '*' : '' }}</label><input id="motif" name="motif" class="form-control champ-arrondi" maxlength="255" [required]="type === 'SORTIE'" [placeholder]="type === 'SORTIE' ? 'Ex. rendez-vous médical, part avec sa mère' : ''" [(ngModel)]="motif"></div>
            </div>
            <button type="submit" class="btn-pill btn-pill--plein" [disabled]="!eleve || occupe">Remettre et imprimer</button>
          </form>
        }
        <div class="carte-arrondie">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-2"><h6 class="me-auto mb-0">Billets remis</h6><input type="date" class="form-control champ-arrondi w-auto" aria-label="Jour" [max]="max" [(ngModel)]="jour" (ngModelChange)="charger()"></div>
          @for (b of billets; track b.id) {
            <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2">
              <div class="me-auto"><strong>{{ b.eleve }}</strong>{{ b.classe ? ', ' + b.classe : '' }}<small class="d-block text-muted">{{ b.dateHeure | date: 'HH:mm' }}, par {{ b.emisPar }}{{ b.motif ? '. ' + b.motif : '' }}</small></div>
              <span class="badge-statut" [class.badge-statut--orange]="b.type === 'RETARD'" [class.badge-statut--bleu]="b.type !== 'RETARD'">{{ types[b.type] }}</span>
              <button type="button" class="btn-pill btn-pill--contour" (click)="imprimer(b.id)">Imprimer</button>
            </div>
          } @empty { <p class="text-muted mb-0">Aucun billet ce jour.</p> }
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class BilletsComponent implements OnInit {
  readonly types = TYPES_BILLET;
  readonly max = aujourdhui();
  jour = this.max;
  billets: BilletDto[] = [];
  eleve: EleveChoisi | null = null;
  type: TypeBillet = 'RETARD';
  motif = '';
  /** Le formulaire disparaît un instant après chaque billet : le champ de recherche repart à vide. */
  saisie = true;
  occupe = false;
  erreur = '';

  constructor(private service: VieScolaireService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    if (!this.jour) return;
    this.erreur = '';
    this.service.billets(this.jour).subscribe({ next: (b) => (this.billets = b), error: (e: Error) => (this.erreur = e.message) });
  }

  remettre(): void {
    const e = this.eleve;
    if (!e) return;
    this.occupe = true;
    const remis = this.service.remettreBillet(e.id, this.type, this.motif.trim() || null).pipe(tap(() => this.recommencer()), switchMap((id) => this.service.billetPdf(id)), map((b) => montrerDocument(b, 'billet.pdf')));
    executer(remis, () => undefined, () => (this.occupe = false));
  }

  private recommencer(): void {
    this.eleve = null;
    this.motif = '';
    this.occupe = false;
    this.jour = this.max;
    this.saisie = false;
    setTimeout(() => (this.saisie = true));
    this.charger();
  }

  imprimer(id: string): void {
    executer(this.service.billetPdf(id), (b) => montrerDocument(b, 'billet.pdf'));
  }
}
