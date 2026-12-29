import { DecimalPipe } from '@angular/common';
import { Component, Input, OnInit } from '@angular/core';
import { finalize } from 'rxjs';
import { AppreciationBulletinDto, BulletinsEcoleService, FORMULAIRE, MatiereChoixDto, appreciationProposee, confirmer, executer } from '@core';
import Swal from 'sweetalert2';

interface Ligne extends AppreciationBulletinDto { nouveau: string }

/** L'enseignant écrit une phrase par élève, ou part de celle qui est proposée selon la moyenne. */
@Component({
  selector: 'app-appreciations-bulletins',
  imports: [FORMULAIRE, DecimalPipe],
  template: `
    <form class="carte-arrondie" (ngSubmit)="enregistrer()">
      <div class="row g-3 align-items-end mb-3">
        <div class="col-md-5"><label class="form-label" for="matiere">Matière</label>
          <select id="matiere" class="form-select champ-arrondi" name="matiere" [ngModel]="matiereId" (ngModelChange)="changer($event)">@for (m of matieres; track m.id) { <option [value]="m.id">{{ m.libelle }}</option> }</select></div>
        @if (modifiables.length) {
          <div class="col-md-7"><button type="button" class="btn-pill btn-pill--contour" [disabled]="!aProposer.length" (click)="proposer()">Proposer une phrase pour les cases vides</button></div>
        }
      </div>
      @if (lignes; as ls) {
        @if (ls.length && !modifiables.length) { <div class="alert alert-info">Ces bulletins sont contrôlés ou publiés : les appréciations ne changent plus.</div> }
        @for (l of ls; track l.ligneId) {
          <div class="row g-2 align-items-center py-2 border-top">
            <label class="col-md-4 mb-0" [for]="l.ligneId"><strong class="d-block">{{ l.eleve }}</strong><span class="text-muted">{{ l.moyenne === null ? 'pas de note' : (l.moyenne | number: '1.2-2') + ' sur ' + bareme }}</span></label>
            <div class="col-md-8"><input [id]="l.ligneId" [name]="l.ligneId" class="form-control champ-arrondi" maxlength="255" [disabled]="!l.modifiable" [(ngModel)]="l.nouveau"></div>
          </div>
        } @empty { <p class="text-muted mb-0">Cette matière n'est pas encore sur les bulletins. Il faut refaire le calcul.</p> }
        @if (modifiables.length) { <button type="submit" class="btn-pill btn-pill--plein mt-3" [disabled]="occupe || !changees.length">Enregistrer les appréciations</button> }
      } @else { <span class="spinner-border spinner-border-sm" role="status"></span> }
    </form>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class AppreciationsBulletinsComponent implements OnInit {
  @Input({ required: true }) classeId!: string;
  @Input({ required: true }) periodeId!: string;
  @Input({ required: true }) matieres!: MatiereChoixDto[];
  @Input({ required: true }) bareme!: number;
  matiereId = '';
  lignes: Ligne[] | null = null;
  occupe = false;

  constructor(private service: BulletinsEcoleService) {}

  ngOnInit(): void {
    this.ouvrir(this.matieres[0].id);
  }

  changer(id: string): void {
    if (!this.changees.length) {
      this.ouvrir(id);
      return;
    }
    // La liste revient sur la matière en cours si la personne reste.
    const avant = this.matiereId;
    this.matiereId = id;
    setTimeout(() => (this.matiereId = avant));
    confirmer('Quitter sans enregistrer ?', 'Quitter', 'Les phrases que vous venez d’écrire seront perdues.').subscribe(() => this.ouvrir(id));
  }

  private ouvrir(id: string): void {
    this.matiereId = id;
    this.lignes = null;
    executer(this.service.appreciations(this.classeId, this.periodeId, id), (l) => {
      if (this.matiereId === id) this.lignes = l.map((x) => ({ ...x, nouveau: x.texte ?? '' }));
    }, () => (this.lignes = []));
  }

  get modifiables(): Ligne[] {
    return this.lignes?.filter((l) => l.modifiable) ?? [];
  }

  get aProposer(): Ligne[] {
    return this.modifiables.filter((l) => l.moyenne !== null && !l.nouveau.trim());
  }

  get changees(): Ligne[] {
    return this.modifiables.filter((l) => l.nouveau.trim() !== (l.texte ?? ''));
  }

  proposer(): void {
    this.aProposer.forEach((l) => (l.nouveau = appreciationProposee(l.moyenne as number, this.bareme)));
  }

  enregistrer(): void {
    const id = this.matiereId;
    this.occupe = true;
    executer(this.service.ecrireAppreciations(this.changees.map((l) => ({ ligneId: l.ligneId, texte: l.nouveau }))).pipe(finalize(() => (this.occupe = false))), () => {
      Swal.fire({ icon: 'success', title: 'Appréciations enregistrées', timer: 1500, showConfirmButton: false });
      this.ouvrir(id);
    });
  }
}
