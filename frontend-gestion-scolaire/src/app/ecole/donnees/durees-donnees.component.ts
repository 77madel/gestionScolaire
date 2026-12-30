import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { of, switchMap } from 'rxjs';
import { DONNEES_CONSERVEES, DonneesEcoleService, DureeDto, FORMULAIRE, confirmer, duree } from '@core';
import { OngletsDonneesComponent } from './onglets-donnees.component';

/** Combien de temps l'école garde chaque sorte de données. Le nombre concerné se voit avant de choisir. */
@Component({
  selector: 'app-durees-donnees',
  imports: [RouterLink, FORMULAIRE, OngletsDonneesComponent],
  template: `
    <section class="main-content">
      <app-onglets-donnees />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie">
          <h6>Effacer ce qui ne sert plus</h6>
          <p class="text-muted">Après la durée choisie, l'application efface ces données chaque nuit, pour toujours. Les notes, les bulletins, les paiements et le journal des actions ne s'effacent jamais.</p>
          @for (d of durees; track d.type) {
            <div class="d-flex flex-wrap align-items-center gap-2 border-top py-3">
              <div class="me-auto texte"><strong>{{ donnees[d.type].libelle }}</strong><small class="d-block text-muted">{{ donnees[d.type].detail }}</small>
                @if (d.aEffacer) { <small class="d-block fw-bold">La nuit prochaine : {{ d.aEffacer }} à effacer.</small> }</div>
              <select class="form-select champ-arrondi choix" [name]="d.type" [attr.aria-label]="'Durée : ' + donnees[d.type].libelle" [ngModel]="d.mois" (ngModelChange)="choisir(d, $event)" [ngModelOptions]="{ standalone: true }">
                <option [ngValue]="null">Garder sans limite</option>
                @for (m of choix(d); track m) { <option [ngValue]="m">{{ duree(m) }}{{ m === d.moisProposes ? ' (proposé)' : '' }}</option> }
              </select>
            </div>
          }
          <p class="text-muted small border-top pt-3 mb-0">Les familles lisent ces durées sur <a routerLink="/ecole/donnees/information">leur page</a>.</p>
        </div>
      </div>
    </section>
  `,
  styles: ['.texte { flex: 1 1 260px; } .choix { width: 220px; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class DureesDonneesComponent implements OnInit {
  readonly donnees = DONNEES_CONSERVEES;
  readonly duree = duree;
  durees: DureeDto[] = [];
  erreur = '';

  constructor(private service: DonneesEcoleService) {}

  ngOnInit(): void {
    this.charger();
  }

  private charger(): void {
    this.service.durees().subscribe({ next: (d) => (this.durees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  choix(d: DureeDto): number[] {
    return [...new Set([6, 12, 24, 36, 60, 120, ...(d.mois ? [d.mois] : [])])].sort((a, b) => a - b);
  }

  choisir(d: DureeDto, mois: number | null): void {
    const nom = this.donnees[d.type].libelle;
    const accord = mois === null ? of(undefined) : this.service.compter(d.type, mois).pipe(
      switchMap((n) => confirmer(`Effacer après ${duree(mois)} ?`, 'Oui, effacer après ce délai', `${nom} : ${n ? `${n} à effacer dès la nuit prochaine. On ne pourra pas revenir en arrière.` : "rien à effacer aujourd'hui, puis au fil du temps. On ne peut pas revenir en arrière sur ce qui est effacé."}`))
    );
    const suite = accord.pipe(switchMap(() => this.service.reglerDuree(d.type, mois)));
    // Refus ou abandon : la liste revient au choix en place.
    suite.subscribe({ next: () => undefined, error: (e: Error) => { this.erreur = e.message; this.remettre(); }, complete: () => this.remettre() });
  }

  private remettre(): void {
    this.durees = [];
    this.charger();
  }
}
