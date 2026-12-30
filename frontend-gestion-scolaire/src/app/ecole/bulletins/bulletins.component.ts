import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import {
  AnneeScolaireService, AuthService, DroitsEcoleService, AvancementDto, BulletinsEcoleService, CalculNiveauDto, FORMULAIRE, NiveauDto, NiveauService, PeriodeDto, PeriodeService, Role, aujourdhui, confirmer, executer,
} from '@core';
import { OngletsBulletinsComponent } from './onglets-bulletins.component';

/** Où en est chaque classe : notes saisies, bulletins à contrôler, bulletins publiés. */
@Component({
  selector: 'app-bulletins',
  imports: [FORMULAIRE, RouterLink, OngletsBulletinsComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Bulletins</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Classes</li>
      </ul>
      <div class="section-body">
        <app-onglets-bulletins />
        <div class="carte-arrondie">
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          @if (periodes; as ps) {
            @if (ps.length) {
              <div class="row g-3 mb-3">
                <div class="col-md-4"><label class="form-label" for="periode">Période</label>
                  <select id="periode" class="form-select champ-arrondi" [ngModel]="periodeId" (ngModelChange)="changer($event)">@for (p of ps; track p.id) { <option [value]="p.id">{{ p.libelle }}</option> }</select></div>
                @if (pedagogie && niveaux.length) {
                  <div class="col-md-8"><label class="form-label" for="niveau">Calculer toutes les classes d'un niveau</label>
                    <div class="d-flex gap-2"><select id="niveau" class="form-select champ-arrondi" [(ngModel)]="niveauId"><option value="" disabled>Choisir un niveau</option>@for (n of niveaux; track n.id) { <option [value]="n.id">{{ n.libelle }}</option> }</select>
                      <button type="button" class="btn-pill btn-pill--plein flex-shrink-0" [disabled]="!niveauId || occupe" (click)="calculer()">@if (occupe) { <span class="spinner-border spinner-border-sm"></span> } Calculer</button></div></div>
                }
              </div>
              @if (resultats.length) {
                <div class="alert alert-info">@for (r of resultats; track r.classeId) { <span class="d-block"><strong>{{ r.classe }}</strong> : {{ r.erreur ?? r.calcules + (r.calcules > 1 ? ' bulletins calculés' : ' bulletin calculé') }}</span> }</div>
              }
              @if (classes; as cs) {
                <div class="table-responsive">
                  <table class="table table-generique align-middle mb-0">
                    <thead><tr><th>Classe</th><th>Notes saisies</th><th>Bulletins</th><th class="text-end">Actions</th></tr></thead>
                    <tbody>
                      @for (c of cs; track c.classeId) {
                        <tr>
                          <td><strong>{{ c.classe }}</strong><small class="d-block text-muted">{{ c.eleves }} élève{{ c.eleves > 1 ? 's' : '' }}</small></td>
                          <td>@if (c.notesAttendues) {
                              <span class="badge-statut badge-statut--{{ c.notesSaisies >= c.notesAttendues ? 'vert' : 'orange' }}">{{ c.notesSaisies }} sur {{ c.notesAttendues }}</span>
                            } @else { <span class="text-muted">Aucune évaluation</span> }</td>
                          <td><div class="d-flex flex-wrap gap-1">
                            @if (c.brouillons) { <span class="badge-statut badge-statut--gris">{{ c.brouillons }} à contrôler</span> }
                            @if (c.controles) { <span class="badge-statut badge-statut--bleu">{{ c.controles }} contrôlé{{ c.controles > 1 ? 's' : '' }}</span> }
                            @if (c.publies) { <span class="badge-statut badge-statut--vert">{{ c.publies }} publié{{ c.publies > 1 ? 's' : '' }}</span> }
                            @if (c.retenus) { <span class="badge-statut badge-statut--orange">{{ c.retenus }} retenu{{ c.retenus > 1 ? 's' : '' }}</span> }
                            @if (!c.brouillons && !c.controles && !c.publies) { <span class="text-muted">Pas encore calculés</span> }
                          </div></td>
                          <td class="text-end"><a class="btn-pill btn-pill--contour" [routerLink]="['/ecole/bulletins/classe', c.classeId, periodeId]">Ouvrir</a></td>
                        </tr>
                      } @empty { <tr><td colspan="4" class="text-center text-muted py-4">Aucune classe à montrer cette année.</td></tr> }
                    </tbody>
                  </table>
                </div>
              } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
            } @else { <p class="text-muted mb-0">Aucune période n'est définie pour cette année. La direction les crée dans « Périodes ».</p> }
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class BulletinsComponent implements OnInit {
  /** Peut préparer les bulletins : le droit compte, pas le nom du rôle. */
  readonly pedagogie: boolean;
  periodes: PeriodeDto[] | null = null;
  periodeId = '';
  classes: AvancementDto[] | null = null;
  niveaux: NiveauDto[] = [];
  niveauId = '';
  resultats: CalculNiveauDto[] = [];
  occupe = false;
  erreur = '';

  constructor(private service: BulletinsEcoleService, private annees: AnneeScolaireService, private periodesService: PeriodeService, private niveauxService: NiveauService, private route: ActivatedRoute, private router: Router, auth: AuthService, droits: DroitsEcoleService) {
    this.pedagogie = auth.sessionValue?.role === Role.ADMINISTRATEUR || droits.ouvert('NOTES_GERER');
  }

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => this.periodesService.findByAnneeScolaire(a.id))).subscribe({
      next: (p) => {
        this.periodes = p;
        const jour = aujourdhui(), demandee = this.route.snapshot.queryParamMap.get('periode');
        // La période demandée, sinon celle d'aujourd'hui, sinon la dernière commencée.
        const choisie = p.find((x) => x.id === demandee) ?? p.find((x) => x.dateDebut <= jour && jour <= x.dateFin) ?? [...p].reverse().find((x) => x.dateDebut <= jour) ?? p[0];
        if (choisie) this.changer(choisie.id);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
    if (this.pedagogie) this.niveauxService.findAll().subscribe({ next: (n) => (this.niveaux = n), error: () => undefined });
  }

  changer(id: string): void {
    this.periodeId = id;
    this.classes = null;
    this.resultats = [];
    // Le retour d'une classe retrouve la même période.
    this.router.navigate([], { queryParams: { periode: id }, replaceUrl: true });
    this.charger();
  }

  private charger(): void {
    const periode = this.periodeId;
    this.erreur = '';
    this.service.avancement(periode).subscribe({ next: (c) => { if (periode === this.periodeId) this.classes = c; }, error: (e: Error) => (this.erreur = e.message) });
  }

  calculer(): void {
    confirmer('Calculer les bulletins de ce niveau ?', 'Calculer', 'Les bulletins déjà publiés ne changent pas. Ceux qui étaient contrôlés seront à contrôler de nouveau.').subscribe(() => {
      this.occupe = true;
      executer(this.service.calculerLeNiveau(this.niveauId, this.periodeId).pipe(finalize(() => (this.occupe = false))), (r) => {
        this.resultats = r;
        this.charger();
      });
    });
  }
}
