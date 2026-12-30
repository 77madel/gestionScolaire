import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { of, switchMap } from 'rxjs';
import { TacheDto, TachesService, confirmer, executer } from '@core';

/** Tout ce que l'application fait seule : l'arrêter, la remettre, et voir si elle a réussi. */
@Component({
  selector: 'app-automatismes',
  imports: [DatePipe, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Tâches automatiques</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (groupes.length) {
          <div class="carte-arrondie mb-3">
            <p class="mb-1"><strong>{{ actives }} {{ actives > 1 ? 'tâches travaillent' : 'tâche travaille' }}</strong>{{ total - actives ? ', ' + (total - actives) + (total - actives > 1 ? ' sont arrêtées' : ' est arrêtée') : '' }}{{ enEchec ? ', ' + enEchec + ' en échec' : '' }}.</p>
            <p class="text-muted mb-0">L'application fait ce travail toute seule. Quand une tâche échoue, elle réessaie deux fois, puis vous prévient. Pour voir les messages sans les envoyer, utilisez le mode essai dans <a routerLink="/ecole/messages/reglages">les réglages des messages</a>.</p>
          </div>
        }
        @for (g of groupes; track g.nom) {
          <div class="carte-arrondie mb-3">
            <h6>{{ g.nom }}</h6>
            @for (t of g.taches; track t.code) {
              <div class="border-top py-3">
                <div class="d-flex align-items-start gap-3">
                  <div class="flex-grow-1"><strong>{{ t.libelle }}</strong><small class="d-block text-muted">{{ t.description }} {{ t.quand }}.</small></div>
                  <div class="form-switch p-0"><input type="checkbox" role="switch" class="form-check-input bascule" [id]="t.code" [checked]="t.active" [disabled]="occupe === t.code" (click)="changer(t, $event)" [attr.aria-label]="t.libelle"></div>
                </div>
                <div class="d-flex flex-wrap align-items-center gap-2 mt-2 small">
                  @if (!t.active) { <span class="badge-statut badge-statut--gris">Arrêtée</span><span class="text-muted">le {{ t.arreteeLe | date: 'dd/MM/yyyy' }}{{ t.arreteePar ? ' par ' + t.arreteePar : '' }}</span> }
                  @else if (t.reussie === null) { <span class="badge-statut badge-statut--gris">Pas encore passée</span> }
                  @else if (t.reussie) { <span class="badge-statut badge-statut--vert">Réussie</span><span class="text-muted">le {{ t.derniereLe | date: "dd/MM/yyyy 'à' HH:mm" }}</span> }
                  @else { <span class="badge-statut badge-statut--rouge">Échec</span><span>le {{ t.derniereLe | date: "dd/MM/yyyy 'à' HH:mm" }}. {{ t.erreur }}</span> }
                  <a class="ms-auto" [routerLink]="t.lien">Ouvrir la page</a>
                </div>
                @if (t.echecs.length) {
                  <details class="small mt-2"><summary>Échecs des 30 derniers jours : {{ t.echecs.length }} {{ t.echecs.length > 1 ? 'jours' : 'jour' }}</summary>
                    @for (e of t.echecs; track e.jour) { <div class="mt-1">{{ e.jour | date: 'dd/MM/yyyy' }} : {{ e.nombre }} {{ e.nombre > 1 ? 'échecs' : 'échec' }}{{ e.repriseReussie ? ', puis réussie' : '' }}. {{ e.erreur }}</div> }
                  </details>
                }
              </div>
            }
          </div>
        } @empty { @if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> } }
      </div>
    </section>
  `,
  // Le thème sort les cases à cocher de la page et les rend sourdes au clic : ici, il n'y a pas d'étiquette à toucher.
  styles: ['.form-switch .bascule { position: static; float: none; margin: 0; width: 2.5rem; height: 1.25rem; pointer-events: auto; cursor: pointer; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class AutomatismesComponent implements OnInit {
  groupes: { nom: string; taches: TacheDto[] }[] = [];
  total = 0;
  actives = 0;
  enEchec = 0;
  occupe = '';
  erreur = '';

  constructor(private service: TachesService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.lister().subscribe({
      next: (taches) => {
        const groupes = new Map<string, TacheDto[]>();
        taches.forEach((t) => groupes.set(t.groupe, [...(groupes.get(t.groupe) ?? []), t]));
        this.groupes = [...groupes].map(([nom, liste]) => ({ nom, taches: liste }));
        this.total = taches.length;
        this.actives = taches.filter((t) => t.active).length;
        this.enEchec = taches.filter((t) => t.active && t.reussie === false).length;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  /** L'interrupteur ne bouge qu'une fois la réponse du serveur arrivée. */
  changer(t: TacheDto, evenement: Event): void {
    evenement.preventDefault();
    const accord = t.active ? confirmer(`Arrêter « ${t.libelle} » ?`, 'Arrêter', `${t.description} Plus rien ne se fera tout seul, jusqu'à ce que vous la remettiez.`) : of(undefined);
    executer(accord.pipe(switchMap(() => {
      this.occupe = t.code;
      return this.service.regler(t.code, !t.active);
    })), () => {
      this.occupe = '';
      this.charger();
    }, () => (this.occupe = ''));
  }
}
