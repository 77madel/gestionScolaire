import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AVIS, AnneeScolaireService, AvisOrientation, ClasseOrientationDto, EleveOrientationDto, FORMULAIRE, PassageEcoleService, executer } from '@core';
import Swal from 'sweetalert2';
import { OngletsPassageComponent } from './onglets-passage.component';

/** Résultats, vœux et places, pour aider le conseil à orienter chaque élève. */
@Component({
  selector: 'app-orientation',
  imports: [DecimalPipe, FORMULAIRE, RouterLink, OngletsPassageComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Passage et orientation</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Orientation</li>
      </ul>
      <div class="section-body">
        <app-onglets-passage />
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (classes; as cs) {
          @if (cs.length) {
            <label class="form-label d-block" for="classe">Classe</label>
            <select id="classe" class="form-select champ-arrondi w-auto mb-3" [ngModel]="classeId" (ngModelChange)="choisir($event)">@for (c of cs; track c.id) { <option [value]="c.id">{{ c.nom }}</option> }</select>
          } @else { <div class="carte-arrondie"><p class="text-muted mb-0">L'orientation sert quand la classe suivante a plusieurs séries. Donnez une filière à ces classes dans « Classes », cette année ou l'année prochaine.</p></div> }
        }
        @if (d; as x) {
          <div class="carte-arrondie mb-3">
            <h6>Places en {{ x.niveauSuivant }}{{ x.anneeDesPlaces ? ', année ' + x.anneeDesPlaces : '' }}</h6>
            <div class="table-responsive"><table class="table table-generique mb-0">
              <thead><tr><th>Série</th><th>Places</th><th>Élèves déjà validés</th><th>Restent</th><th>Premiers vœux</th></tr></thead>
              <tbody>@for (f of x.filieres; track f.filiereId) { <tr><td><strong>{{ f.filiere }}</strong></td><td>{{ f.places }}</td><td>{{ f.valides }}</td><td [class.text-danger]="f.valides >= f.places">{{ f.places - f.valides }}</td><td>{{ f.premiersVoeux }}@if (f.premiersVoeux > f.places) { <span class="badge-statut badge-statut--orange ms-1">Plus que les places</span> }</td></tr> }</tbody>
            </table></div>
          </div>
          <div class="carte-arrondie">
            @for (e of x.eleves; track e.inscriptionId) {
              <div class="border-top py-3">
                <div class="d-flex flex-wrap gap-2 align-items-start">
                  <div class="me-auto"><strong>{{ e.eleve }}</strong><span class="text-muted ms-2">{{ e.matricule }}</span>
                    <span class="d-block">@if (e.moyenneAnnuelle !== null) { Moyenne : <strong>{{ e.moyenneAnnuelle | number: '1.2-2' }}</strong> sur {{ x.bareme }}. } @else { Pas encore de moyenne. }@if (e.matieres.length) { <span class="text-muted">@for (m of e.matieres.slice(0, 4); track m.matiere) { {{ $first ? 'Meilleures matières : ' : ', ' }}{{ m.matiere }} {{ m.moyenne | number: '1.1-1' }} }</span> }</span>
                    <span class="d-block">@for (v of e.voeux; track v.filiereId) { <span class="badge-statut me-1 badge-statut--{{ couleur[v.avis ?? 'EN_ATTENTE'] }}">{{ $index + 1 }}. {{ v.filiere }}, {{ avis[v.avis ?? 'EN_ATTENTE'].toLowerCase() }}</span> } @empty { <span class="text-muted">Aucun vœu.</span> }</span></div>
                  @if (e.serieValidee) { <span class="badge-statut badge-statut--vert">Orienté en {{ e.serieValidee }}</span> }
                  <button type="button" class="btn-pill btn-pill--contour" (click)="ecrire(e)">Vœux et avis</button>
                </div>
                @if (ouvert === e.inscriptionId) {
                  <form class="mt-3" (ngSubmit)="enregistrer(e)">
                    @for (s of saisie; track $index; let i = $index) {
                      <div class="row g-2 mb-2">
                        <div class="col-md-4"><select class="form-select champ-arrondi" [name]="'f' + i" [attr.aria-label]="'Vœu ' + (i + 1)" [(ngModel)]="s.filiereId"><option value="">Vœu {{ i + 1 }} : aucun</option>@for (f of x.filieres; track f.filiereId) { <option [value]="f.filiereId" [disabled]="s.filiereId !== f.filiereId && pris(f.filiereId)">{{ f.filiere }}</option> }</select></div>
                        <div class="col-md-4"><select class="form-select champ-arrondi" [name]="'a' + i" [attr.aria-label]="'Avis sur le vœu ' + (i + 1)" [disabled]="!s.filiereId" [(ngModel)]="s.avis">@for (a of tousAvis; track a) { <option [value]="a">Avis : {{ avis[a].toLowerCase() }}</option> }</select></div>
                      </div>
                    }
                    <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="occupe">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour" (click)="ouvert = ''">Annuler</button>
                  </form>
                }
              </div>
            } @empty { <p class="text-muted mb-0">Aucun élève dans cette classe.</p> }
          </div>
        } @else if (!erreur && (!classes || classes.length)) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OrientationComponent implements OnInit {
  readonly avis = AVIS;
  readonly tousAvis = Object.keys(AVIS) as AvisOrientation[];
  readonly couleur: Record<AvisOrientation, string> = { EN_ATTENTE: 'gris', FAVORABLE: 'vert', RESERVE: 'orange', DEFAVORABLE: 'rouge' };
  classes: { id: string; nom: string }[] | null = null;
  classeId = '';
  d: ClasseOrientationDto | null = null;
  ouvert = '';
  saisie: { filiereId: string; avis: AvisOrientation }[] = [];
  occupe = false;
  erreur = '';

  constructor(private service: PassageEcoleService, private annees: AnneeScolaireService) {}

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => this.service.classesOrientation(a.id))).subscribe({
      next: (c) => {
        this.classes = c;
        if (c[0]) this.choisir(c[0].id);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  choisir(id: string): void {
    this.classeId = id;
    this.d = null;
    this.charger();
  }

  private charger(): void {
    const id = this.classeId;
    this.service.orientation(id).subscribe({ next: (d) => { if (id === this.classeId) this.d = d; }, error: (e: Error) => (this.erreur = e.message) });
  }

  ecrire(e: EleveOrientationDto): void {
    this.ouvert = this.ouvert === e.inscriptionId ? '' : e.inscriptionId;
    const d = this.d as ClasseOrientationDto;
    this.saisie = Array.from({ length: Math.min(d.voeuxMax, d.filieres.length) }, (_, i) => ({ filiereId: e.voeux[i]?.filiereId ?? '', avis: e.voeux[i]?.avis ?? 'EN_ATTENTE' }));
  }

  pris(filiereId: string): boolean {
    return this.saisie.some((s) => s.filiereId === filiereId);
  }

  enregistrer(e: EleveOrientationDto): void {
    this.occupe = true;
    executer(this.service.ecrireVoeux(e.inscriptionId, this.saisie.filter((s) => s.filiereId).map((s) => ({ ...s, filiere: null }))), () => {
      this.occupe = false;
      this.ouvert = '';
      Swal.fire({ icon: 'success', title: 'Vœux enregistrés', timer: 1300, showConfirmButton: false });
      this.charger();
    }, () => (this.occupe = false));
  }
}
