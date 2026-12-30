import { DatePipe } from '@angular/common';
import { Component, Input, OnInit, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AnneeScolaireDto, BilanDto, PassageEcoleService, RentreeDto, confirmer, executer } from '@core';
import Swal from 'sweetalert2';

/** La nouvelle année pas à pas : classes, décisions, dossiers, puis message aux familles. */
@Component({
  selector: 'app-rentree',
  imports: [DatePipe, RouterLink],
  template: `
    <div class="carte-arrondie">
      <h6>Préparer la rentrée {{ annee.libelle }}</h6>
      @if (r; as x) {
        @if (!x.precedente) { <p class="text-muted">Il n'y a pas d'année avant celle-ci : inscrivez les élèves dans « Inscriptions ».</p> }
        @else {
          <ol class="ps-3">
            <li class="mb-3"><strong>Les classes</strong><span class="d-block">{{ x.classes ? x.classes + ' classe(s) prêtes.' : 'Aucune classe encore.' }}</span>
              @if (!x.classes) { <button type="button" class="btn-pill btn-pill--plein mt-1" (click)="copier.emit()">Copier celles de {{ x.precedente }}</button> }</li>
            <li class="mb-3"><strong>Les décisions du conseil</strong>
              <span class="d-block">@if (x.decisionsEnAttente || x.sansDecision) { Année {{ x.precedente }} : {{ x.decisionsEnAttente }} décision(s) à valider, {{ x.sansDecision }} élève(s) sans proposition. } @else { Tout est décidé pour {{ x.precedente }}. }</span>
              @if (x.decisionsEnAttente || x.sansDecision) { <a class="btn-pill btn-pill--contour mt-1" routerLink="/ecole/decisions-fin-annee">Voir les décisions</a> }</li>
            <li class="mb-3"><strong>Les dossiers de réinscription</strong>
              <span class="d-block">{{ x.dossiers }} dossier(s), dont {{ x.valides }} validé(s). {{ x.aPreparer }} élève(s) à placer dans leur nouvelle classe.</span>
              @if (x.aPreparer) { <button type="button" class="btn-pill btn-pill--plein mt-1" [disabled]="occupe || !x.classes" (click)="preparer()">Préparer les dossiers</button> }
              @for (x of refus; track x[0]) { <p class="small mt-2 mb-0"><strong>{{ x[0] }}</strong> {{ x[1].join(', ') }}</p> }</li>
            <li><strong>Le message aux familles</strong>
              <span class="d-block">@if (x.annonceeLe) { Dernier envoi le {{ x.annonceeLe | date: 'dd/MM/yyyy' }}. }{{ x.aAnnoncer ? x.aAnnoncer + ' famille(s) à prévenir.' : 'Personne à prévenir pour le moment.' }}</span>
              @if (x.aAnnoncer) { <button type="button" class="btn-pill btn-pill--plein mt-1" [disabled]="occupe" (click)="annoncer()">Lancer les réinscriptions</button> }</li>
          </ol>
        }
      } @else { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
      <button type="button" class="btn-pill btn-pill--contour" (click)="ferme.emit()">Fermer</button>
    </div>
  `,
  styleUrls: ['../../_ui-ecole.scss'],
})
export class RentreeComponent implements OnInit {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  readonly ferme = output<void>();
  readonly copier = output<void>();
  r: RentreeDto | null = null;
  /** Les élèves à inscrire à la main, rassemblés par raison. */
  refus: [string, string[]][] = [];
  occupe = false;

  constructor(private service: PassageEcoleService) {}

  ngOnInit(): void {
    executer(this.service.rentree(this.annee.id), (r) => (this.r = r), () => this.ferme.emit());
  }

  preparer(): void {
    this.occupe = true;
    executer(this.service.preparerRentree(this.annee.id), (b) => {
      this.occupe = false;
      this.refus = this.parRaison(b);
      Swal.fire({ icon: b.refus.length ? 'info' : 'success', title: `${b.faits} dossier${b.faits > 1 ? 's préparés' : ' préparé'}`, text: b.refus.length ? `${b.refus.length} élève(s) à inscrire à la main : voyez la liste.` : 'Ils attendent la validation dans « Inscriptions à valider ».' });
      this.ngOnInit();
    }, () => (this.occupe = false));
  }

  private parRaison(b: BilanDto): [string, string[]][] {
    const m = new Map<string, string[]>();
    b.refus.forEach((x) => m.set(x.raison, [...(m.get(x.raison) ?? []), x.eleve]));
    return [...m];
  }

  annoncer(): void {
    this.occupe = true;
    executer(this.service.annoncerRentree(this.annee.id, false), (a) => {
      this.occupe = false;
      confirmer(`Prévenir ${a.familles} famille(s) ?`, 'Envoyer', `Chaque famille apprend la classe de son enfant et vient confirmer. Coût des messages : ${a.cout.toLocaleString('fr-FR')} F CFA environ.`).subscribe(() => {
        this.occupe = true;
        executer(this.service.annoncerRentree(this.annee.id, true), (f) => {
          this.occupe = false;
          Swal.fire({ icon: 'success', title: `${f.familles} famille(s) prévenue(s)`, timer: 1800, showConfirmButton: false });
          this.ngOnInit();
        }, () => (this.occupe = false));
      });
    }, () => (this.occupe = false));
  }
}
