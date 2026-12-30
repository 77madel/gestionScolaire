import { Component, Input, OnInit, output } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { CHAMPS_EXAMEN, ChampExamen, ColonneExamenDto, ExamensEcoleService, FORMULAIRE, ModeleExamenDto, PIECES, TypePieceJustificative, TypeSessionExamen, executer } from '@core';
import Swal from 'sweetalert2';

/** La liste à envoyer change d'une année à l'autre : l'école choisit les colonnes, et ce qu'un dossier doit contenir. */
@Component({
  selector: 'app-modele-examen',
  imports: [FORMULAIRE, FeatherModule],
  template: `
    @if (modele; as m) {
      <form class="carte-arrondie" (ngSubmit)="enregistrer(m)" [manque]="!m.colonnes.length && 'Gardez au moins une colonne.'">
        <div class="mb-3"><label class="form-label" for="titre">Titre de la liste *</label><input id="titre" name="titre" class="form-control champ-arrondi" required maxlength="200" [(ngModel)]="m.titre"></div>
        <h6>Ce qu'un dossier doit contenir</h6>
        <div class="d-flex flex-wrap gap-3 mb-3">
          @for (p of pieces; track p) { <div class="form-check"><input type="checkbox" class="form-check-input" [id]="p" [name]="p" [ngModel]="m.pieces.includes(p)" (ngModelChange)="exiger(m, p, $event)"><label class="form-check-label" [for]="p">{{ libellesPiece[p] }}</label></div> }
          <div class="form-check"><input type="checkbox" class="form-check-input" id="photo" name="photo" [(ngModel)]="m.photo"><label class="form-check-label" for="photo">Photo</label></div>
          <div class="form-check"><input type="checkbox" class="form-check-input" id="parents" name="parents" [(ngModel)]="m.parents"><label class="form-check-label" for="parents">Noms du père et de la mère</label></div>
          <div class="form-check"><input type="checkbox" class="form-check-input" id="officiel" name="officiel" [(ngModel)]="m.matriculeOfficiel"><label class="form-check-label" for="officiel">Matricule officiel</label></div>
        </div>
        <h6>Colonnes, dans l'ordre</h6>
        @for (c of m.colonnes; track c; let i = $index, premier = $first, dernier = $last) {
          <div class="row g-2 align-items-center mb-2">
            <div class="col-md-4"><select class="form-select champ-arrondi" [name]="'champ' + i" [attr.aria-label]="'Contenu de la colonne ' + (i + 1)" [ngModel]="c.champ" (ngModelChange)="changer(c, $event)">@for (x of champs; track x) { <option [value]="x">{{ libellesChamp[x] }}</option> }</select></div>
            <div class="col-md-3"><input class="form-control champ-arrondi" required maxlength="60" [name]="'titre' + i" [attr.aria-label]="'Titre de la colonne ' + (i + 1)" [(ngModel)]="c.titre"></div>
            <div class="col-md-3">@if (c.champ === 'TEXTE') { <input class="form-control champ-arrondi" maxlength="100" placeholder="Laisser vide pour écrire à la main" [name]="'texte' + i" [attr.aria-label]="'Texte de la colonne ' + (i + 1)" [(ngModel)]="c.texte"> }</div>
            <div class="col-md-2 text-nowrap">
              <button type="button" class="btn-icone" title="Monter" [disabled]="premier" (click)="deplacer(m, i, -1)"><i-feather name="arrow-up" class="icon-16"></i-feather></button>
              <button type="button" class="btn-icone" title="Descendre" [disabled]="dernier" (click)="deplacer(m, i, 1)"><i-feather name="arrow-down" class="icon-16"></i-feather></button>
              <button type="button" class="btn-icone btn-icone--rouge" title="Retirer" (click)="m.colonnes.splice(i, 1)"><i-feather name="trash-2" class="icon-16"></i-feather></button>
            </div>
          </div>
        }
        <div class="d-flex flex-wrap gap-2 mt-3">
          <button type="button" class="btn-pill btn-pill--contour" [disabled]="m.colonnes.length >= 25" (click)="ajouter(m)">Ajouter une colonne</button>
          <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
        </div>
      </form>
    } @else { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ModeleExamenComponent implements OnInit {
  @Input({ required: true }) type!: TypeSessionExamen;
  readonly ecrit = output<void>();
  readonly libellesChamp = CHAMPS_EXAMEN;
  readonly champs = Object.keys(CHAMPS_EXAMEN) as ChampExamen[];
  readonly libellesPiece = PIECES;
  /** Le jugement supplétif tient lieu d'extrait : il ne se demande pas à part. */
  readonly pieces = (Object.keys(PIECES) as TypePieceJustificative[]).filter((p) => p !== TypePieceJustificative.JUGEMENT_SUPPLETIF && p !== TypePieceJustificative.AUTRE);
  modele: ModeleExamenDto | null = null;
  occupe = false;

  constructor(private service: ExamensEcoleService) {}

  ngOnInit(): void {
    executer(this.service.modele(this.type), (m) => (this.modele = m));
  }

  exiger(m: ModeleExamenDto, p: TypePieceJustificative, oui: boolean): void {
    m.pieces = oui ? [...m.pieces, p] : m.pieces.filter((x) => x !== p);
  }

  changer(c: ColonneExamenDto, champ: ChampExamen): void {
    if (!c.titre || c.titre === CHAMPS_EXAMEN[c.champ]) c.titre = champ === 'TEXTE' ? '' : CHAMPS_EXAMEN[champ];
    c.champ = champ;
    c.texte = null;
  }

  ajouter(m: ModeleExamenDto): void {
    const champ = this.champs.find((x) => !m.colonnes.some((c) => c.champ === x)) ?? 'TEXTE';
    m.colonnes.push({ champ, titre: champ === 'TEXTE' ? '' : CHAMPS_EXAMEN[champ], texte: null });
  }

  deplacer(m: ModeleExamenDto, i: number, sens: number): void {
    [m.colonnes[i], m.colonnes[i + sens]] = [m.colonnes[i + sens], m.colonnes[i]];
  }

  enregistrer(m: ModeleExamenDto): void {
    this.occupe = true;
    executer(this.service.ecrireModele(this.type, m), (r) => {
      this.occupe = false;
      this.modele = r;
      Swal.fire({ icon: 'success', title: 'Modèle enregistré', timer: 1500, showConfirmButton: false });
      this.ecrit.emit();
    }, () => (this.occupe = false));
  }
}
