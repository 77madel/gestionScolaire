import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Observable, switchMap } from 'rxjs';
import {
  AuthService, DroitsEcoleService, FORMULAIRE, FaitDto, FaitSaisiDto, Role, STATUTS_FAIT, SanctionDto, SanctionSaisieDto, TYPES_FAIT, TYPES_SANCTION, TypeSanction, VieScolaireService, aujourdhui, confirmer, decalerJour,
  executer,
} from '@core';
import { ChoixEleveComponent, EleveChoisi } from '../partage/choix-eleve.component';
import { OngletsVieScolaireComponent } from './onglets-vie-scolaire.component';

/**
 * Incidents et félicitations. L'enseignant signale et suit ce qu'il a signalé ; la surveillance examine et sanctionne ; la direction valide les
 * mesures les plus lourdes. La famille n'est prévenue qu'une fois la décision prise.
 */
@Component({
  selector: 'app-faits',
  imports: [DatePipe, FORMULAIRE, RouterLink, OngletsVieScolaireComponent, ChoixEleveComponent],
  template: `
    <section class="main-content">
      @if (enseignant) {
        <ul class="breadcrumb breadcrumb-style">
          <li class="breadcrumb-item"><h5 class="page-title m-b-0">Incidents et félicitations</h5></li>
          <li class="breadcrumb-item bcrumb-1"><a routerLink="/espace-enseignant/tableau-de-bord"><i class="fas fa-home font-17"></i></a></li>
        </ul>
      } @else { <app-onglets-vie-scolaire /> }
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="d-flex flex-wrap align-items-end gap-2 mb-3">
          <div><label class="form-label" for="depuis">Depuis</label><select id="depuis" class="form-select champ-arrondi" [(ngModel)]="jours" (ngModelChange)="charger()"><option [ngValue]="30">30 jours</option><option [ngValue]="90">3 mois</option><option [ngValue]="365">Un an</option></select></div>
          <div><label class="form-label" for="montrer">Montrer</label><select id="montrer" class="form-select champ-arrondi" [(ngModel)]="filtre"><option value="">Tout</option><option value="attente">Ce qui attend une décision</option></select></div>
          @if (!f && (gere || enseignant)) { <button type="button" class="btn-pill btn-pill--plein ms-auto" (click)="nouveau()">{{ gere ? 'Noter un fait' : 'Signaler un fait' }}</button> }
        </div>
        @if (f; as f) {
          <form class="carte-arrondie mb-3" (ngSubmit)="noter(f)">
            <div class="row">
              <div class="col-md-5 mb-3"><app-choix-eleve (eleve)="eleve = $event" /></div>
              <div class="col-md-3 mb-3"><label class="form-label" for="type">Type *</label><select id="type" name="type" class="form-select champ-arrondi" required [(ngModel)]="f.type"><option value="INCIDENT">Incident</option><option value="FELICITATION">Félicitation</option></select></div>
              <div class="col-md-4 mb-3"><label class="form-label" for="date">Jour *</label><input id="date" name="date" type="date" class="form-control champ-arrondi" required [max]="jour" [(ngModel)]="f.date"></div>
              <div class="col-12 mb-3"><label class="form-label" for="motif">En une phrase *</label><input id="motif" name="motif" class="form-control champ-arrondi" required maxlength="255" [placeholder]="f.type === 'INCIDENT' ? 'Ex. bagarre dans la cour' : 'Ex. a aidé ses camarades en maths'" [(ngModel)]="f.motif"><small class="text-muted">La famille lira cette phrase si le fait est confirmé.</small></div>
              <div class="col-12 mb-3"><label class="form-label" for="description">Détails pour l'école seulement</label><textarea id="description" name="description" class="form-control champ-arrondi" rows="3" maxlength="2000" [(ngModel)]="f.description"></textarea></div>
            </div>
            @if (gere) { <div class="form-check mb-3"><input id="informer" name="informer" type="checkbox" class="form-check-input" [(ngModel)]="f.informer"><label class="form-check-label" for="informer">Prévenir la famille maintenant</label></div> }
            @else { <p class="text-muted small">La surveillance l'examine avant d'en parler à la famille.</p> }
            <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="!eleve || occupe">{{ gere ? 'Enregistrer' : 'Envoyer' }}</button><button type="button" class="btn-pill btn-pill--contour" (click)="f_fermer()">Annuler</button>
          </form>
        }
        @if (faits) {
          @for (x of visibles; track x.id) {
            <div class="carte-arrondie mb-3">
              <div class="d-flex flex-wrap align-items-center gap-2">
                <div class="me-auto"><strong>{{ x.eleve }}</strong>{{ x.classe ? ', ' + x.classe : '' }}<small class="d-block text-muted">{{ x.date | date: 'dd/MM/yyyy' }}, signalé par {{ x.auteur }}</small></div>
                <span class="badge-statut badge-statut--{{ types[x.type].couleur }}">{{ types[x.type].libelle }}</span>
                <span class="badge-statut badge-statut--{{ statuts[x.statut].couleur }}">{{ statuts[x.statut].libelle }}</span>
              </div>
              <p class="mt-2 mb-1">{{ x.motif }}</p>
              @if (x.description) { <p class="text-muted small mb-1">{{ x.description }}</p> }
              @if (x.familleInformeeLe) { <small class="text-muted">Famille prévenue le {{ x.familleInformeeLe | date: "dd/MM/yyyy 'à' HH:mm" }}.</small> }
              @for (s of x.sanctions; track s.id) {
                <div class="d-flex flex-wrap align-items-center gap-2 border-top mt-2 pt-2">
                  <div class="me-auto"><strong>{{ sanctions[s.type] }}</strong> {{ s.dateFin && s.dateFin !== s.dateDebut ? 'du' : 'le' }} {{ s.dateDebut | date: 'dd/MM/yyyy' }}@if (s.dateFin && s.dateFin !== s.dateDebut) { au {{ s.dateFin | date: 'dd/MM/yyyy' }}}
                    <small class="d-block text-muted">{{ s.detail }}{{ s.detail ? '. ' : '' }}{{ s.decideeLe ? 'Décidée par ' + s.decideePar : 'La direction doit la valider' }}</small></div>
                  @if (!s.decideeLe && direction) {
                    <button type="button" class="btn-pill btn-pill--plein" (click)="repondre(x, s, true)">Valider</button><button type="button" class="btn-pill btn-pill--contour" (click)="repondre(x, s, false)">Refuser</button>
                  } @else if (gere && (direction || !s.decideeLe || (s.type !== 'EXCLUSION_TEMPORAIRE' && s.type !== 'CONSEIL_DISCIPLINE'))) {
                    <button type="button" class="btn-icone btn-icone--rouge" title="Retirer" aria-label="Retirer la sanction" (click)="retirer(s)"><i class="fas fa-trash"></i></button>
                  }
                </div>
              }
              @if (gere) {
                @if (sanctionPour === x.id) {
                  <form class="d-flex flex-wrap align-items-end gap-2 border-top mt-3 pt-3" (ngSubmit)="sanctionner(x)">
                    <div><label class="form-label" for="mesure">Sanction *</label><select id="mesure" name="mesure" class="form-select champ-arrondi" required [(ngModel)]="s.type">@for (t of listeSanctions; track t) { <option [value]="t">{{ sanctions[t] }}</option> }</select></div>
                    <div><label class="form-label" for="debut">{{ s.type === 'EXCLUSION_TEMPORAIRE' ? 'Du *' : 'Le *' }}</label><input id="debut" name="debut" type="date" class="form-control champ-arrondi" required [min]="x.date" [(ngModel)]="s.dateDebut"></div>
                    @if (s.type === 'EXCLUSION_TEMPORAIRE') { <div><label class="form-label" for="fin">Au *</label><input id="fin" name="fin" type="date" class="form-control champ-arrondi" required [min]="s.dateDebut" [(ngModel)]="s.dateFin"></div> }
                    <div class="flex-grow-1"><label class="form-label" for="detail">Précision</label><input id="detail" name="detail" class="form-control champ-arrondi" maxlength="255" [(ngModel)]="s.detail"></div>
                    <div class="form-check w-100"><input id="prevenir" name="prevenir" type="checkbox" class="form-check-input" [(ngModel)]="s.informer"><label class="form-check-label" for="prevenir">Prévenir la famille une fois la sanction décidée</label></div>
                    <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour" (click)="sanctionPour = ''">Annuler</button>
                  </form>
                } @else {
                  <div class="d-flex flex-wrap gap-2 mt-3">
                    @if (x.statut !== 'TRAITE') { <button type="button" class="btn-pill btn-pill--plein" (click)="confirmerFait(x)">Confirmer</button> }
                    @else if (!x.familleInformeeLe) { <button type="button" class="btn-pill btn-pill--contour" (click)="confirmerFait(x)">Prévenir la famille</button> }
                    @if (x.type === 'INCIDENT' && x.statut !== 'CLASSE') { <button type="button" class="btn-pill btn-pill--contour" (click)="ouvrirSanction(x)">Sanctionner</button> }
                    @if (x.statut === 'A_EXAMINER') { <button type="button" class="btn-pill btn-pill--contour" (click)="classer(x)">Sans suite</button> }
                    <button type="button" class="btn-icone btn-icone--rouge ms-auto" title="Supprimer" aria-label="Supprimer" (click)="supprimer(x)"><i class="fas fa-trash"></i></button>
                  </div>
                }
              }
            </div>
          } @empty { <div class="carte-arrondie"><p class="text-muted mb-0">Rien à montrer sur cette période.</p></div> }
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class FaitsComponent implements OnInit {
  readonly types = TYPES_FAIT;
  readonly statuts = STATUTS_FAIT;
  readonly sanctions = TYPES_SANCTION;
  readonly listeSanctions = Object.keys(TYPES_SANCTION) as TypeSanction[];
  readonly jour = aujourdhui();
  /** Page de l'enseignant : seulement ce qu'il a signalé. */
  readonly enseignant: boolean;
  readonly direction: boolean;
  readonly gere: boolean;
  jours = 30;
  filtre: '' | 'attente' = '';
  faits: FaitDto[] | null = null;
  f: FaitSaisiDto | null = null;
  eleve: EleveChoisi | null = null;
  sanctionPour = '';
  s: SanctionSaisieDto = this.sanctionVide(aujourdhui());
  occupe = false;
  erreur = '';

  constructor(private service: VieScolaireService, droits: DroitsEcoleService, auth: AuthService, route: ActivatedRoute) {
    this.enseignant = !!route.snapshot.data['enseignant'];
    this.gere = !this.enseignant && droits.peut('DISCIPLINE_GERER');
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.erreur = '';
    this.service.faits(decalerJour(this.jour, -this.jours), this.jour).subscribe({ next: (f) => (this.faits = f), error: (e: Error) => (this.erreur = e.message) });
  }

  get visibles(): FaitDto[] {
    return (this.faits ?? []).filter((f) => !this.filtre || f.statut === 'A_EXAMINER' || f.sanctions.some((s) => !s.decideeLe));
  }

  nouveau(): void {
    this.eleve = null;
    this.f = { eleveId: '', date: this.jour, type: 'INCIDENT', motif: '', description: null, informer: false };
  }

  f_fermer(): void {
    this.f = null;
    this.occupe = false;
  }

  noter(f: FaitSaisiDto): void {
    if (!this.eleve) return;
    this.occupe = true;
    executer(this.service.noterFait({ ...f, eleveId: this.eleve.id }), () => {
      this.f_fermer();
      this.charger();
    }, () => (this.occupe = false));
  }

  confirmerFait(x: FaitDto): void {
    this.faire(confirmer(x.type === 'INCIDENT' ? 'Confirmer cet incident ?' : 'Confirmer cette félicitation ?', 'Confirmer et prévenir la famille', `La famille recevra : « ${x.motif} ».`).pipe(switchMap(() => this.service.examiner(x.id, 'TRAITE', true))));
  }

  classer(x: FaitDto): void {
    this.faire(confirmer('Classer sans suite ?', 'Classer', "La famille n'est pas prévenue et le fait ne compte pas.").pipe(switchMap(() => this.service.examiner(x.id, 'CLASSE', false))));
  }

  supprimer(x: FaitDto): void {
    this.faire(confirmer('Supprimer ce fait ?', 'Supprimer', `${x.eleve} : ${x.motif}`).pipe(switchMap(() => this.service.supprimerFait(x.id))));
  }

  ouvrirSanction(x: FaitDto): void {
    this.sanctionPour = x.id;
    this.s = this.sanctionVide(this.jour);
  }

  sanctionner(x: FaitDto): void {
    const s = { ...this.s, dateFin: this.s.type === 'EXCLUSION_TEMPORAIRE' ? this.s.dateFin : null, detail: this.s.detail?.trim() || null };
    this.occupe = true;
    executer(this.service.sanctionner(x.id, s), () => {
      this.occupe = false;
      this.sanctionPour = '';
      this.charger();
    }, () => (this.occupe = false));
  }

  repondre(x: FaitDto, s: SanctionDto, accepter: boolean): void {
    this.faire(confirmer(`${accepter ? 'Valider' : 'Refuser'} : ${TYPES_SANCTION[s.type].toLowerCase()} pour ${x.eleve} ?`, accepter ? 'Valider et prévenir la famille' : 'Refuser').pipe(switchMap(() => this.service.repondreSanction(s.id, accepter, accepter))));
  }

  retirer(s: SanctionDto): void {
    this.faire(confirmer('Retirer cette sanction ?', 'Retirer', 'Si la famille a été prévenue, pensez à la rappeler.').pipe(switchMap(() => this.service.retirerSanction(s.id))));
  }

  private sanctionVide(jour: string): SanctionSaisieDto {
    return { type: 'AVERTISSEMENT', dateDebut: jour, dateFin: null, detail: null, informer: true };
  }

  private faire(action: Observable<void>): void {
    executer(action, () => this.charger());
  }
}
