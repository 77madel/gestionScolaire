import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { Observable, map, of, switchMap } from 'rxjs';
import { ContratEcoleDto, ContratEcoleSaisiDto, DossierPersonnelDto, FORMULAIRE, PersonnelEcoleService, PiecePersonnelDto, PiecePersonnelSaisieDto, TYPES_CONTRAT_ECOLE, TypeContratEcole, aujourdhui, confirmer, executer, montrerDocument } from '@core';
import { ChoixFichierComponent } from '../partage/choix-fichier.component';

/** Contrats et pièces d'un enseignant ; sans enseignant, ceux du compte connecté, en lecture seule. */
@Component({
  selector: 'app-dossier-personnel',
  imports: [DatePipe, FORMULAIRE, ChoixFichierComponent],
  template: `
    @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
    @if (d; as d) {
      <h6>Contrats</h6>
      @for (c of d.contrats; track c.id) {
        <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2">
          <div class="me-auto"><strong>{{ types[c.type] }}</strong><small class="d-block text-muted">Depuis le {{ c.dateDebut | date: 'dd/MM/yyyy' }}{{ c.dateFin ? '' : ', sans date de fin' }}@if (c.dateFin) {, jusqu'au {{ c.dateFin | date: 'dd/MM/yyyy' }}}</small></div>
          @if (c.dateFin && c.dateFin < jour) { <span class="badge-statut badge-statut--gris">Terminé</span> }
          @if (c.nomFichier) { <button type="button" class="btn-pill btn-pill--contour" (click)="voir(c)">Voir le papier</button> }
          @if (enseignantId) {
            <button type="button" class="btn-pill btn-pill--contour" (click)="ouvrirContrat(c)">Modifier</button>
            <button type="button" class="btn-icone btn-icone--rouge" title="Supprimer" aria-label="Supprimer le contrat" (click)="supprimer('contrats', c.id)"><i class="fas fa-trash"></i></button>
          }
        </div>
      } @empty { <p class="text-muted">Aucun contrat enregistré.</p> }
      @if (contrat; as c) {
        <form class="d-flex flex-wrap align-items-end gap-2 border-top py-3" (ngSubmit)="enregistrerContrat(c)">
          <div><label class="form-label" for="type">Type *</label><select id="type" name="type" class="form-select champ-arrondi" required [(ngModel)]="c.type">@for (t of listeTypes; track t) { <option [value]="t">{{ types[t] }}</option> }</select></div>
          <div><label class="form-label" for="debut">Début *</label><input id="debut" name="debut" type="date" class="form-control champ-arrondi" required [(ngModel)]="c.dateDebut"></div>
          <div><label class="form-label" for="fin">Fin {{ c.type === 'CDD' ? '*' : '' }}</label><input id="fin" name="fin" type="date" class="form-control champ-arrondi" [required]="c.type === 'CDD'" [min]="c.dateDebut" [(ngModel)]="c.dateFin"></div>
          <div><span class="form-label d-block">Papier signé</span><app-choix-fichier nom="contrat" (fichier)="papier = $event" />@if (papier) { <small class="d-block text-muted">{{ papier.name }}</small> }</div>
          <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour" (click)="fermer()">Annuler</button>
        </form>
      } @else if (enseignantId && !piece) { <button type="button" class="btn-pill btn-pill--contour mt-2" (click)="ouvrirContrat(null)">Ajouter un contrat</button> }

      <h6 class="mt-4">Pièces</h6>
      @for (p of d.pieces; track p.id) {
        <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2">
          <div class="me-auto"><strong>{{ p.libelle }}</strong>@if (p.expireLe) { <small class="d-block text-muted">Valable jusqu'au {{ p.expireLe | date: 'dd/MM/yyyy' }}</small> }</div>
          @if (p.expireLe && p.expireLe < jour) { <span class="badge-statut badge-statut--rouge">Expirée</span> }
          @if (p.nomFichier) { <button type="button" class="btn-pill btn-pill--contour" (click)="voir(p)">Voir le papier</button> }
          @if (enseignantId) {
            <button type="button" class="btn-pill btn-pill--contour" (click)="ouvrirPiece(p)">Modifier</button>
            <button type="button" class="btn-icone btn-icone--rouge" title="Supprimer" aria-label="Supprimer la pièce" (click)="supprimer('pieces', p.id)"><i class="fas fa-trash"></i></button>
          }
        </div>
      } @empty { <p class="text-muted mb-0">Aucune pièce enregistrée.</p> }
      @if (piece; as p) {
        <form class="d-flex flex-wrap align-items-end gap-2 border-top py-3" (ngSubmit)="enregistrerPiece(p)">
          <div class="flex-grow-1"><label class="form-label" for="libelle">Pièce *</label><input id="libelle" name="libelle" class="form-control champ-arrondi" required maxlength="100" placeholder="Ex. carte d'identité, diplôme" [(ngModel)]="p.libelle"></div>
          <div><label class="form-label" for="expire">Expire le</label><input id="expire" name="expire" type="date" class="form-control champ-arrondi" [(ngModel)]="p.expireLe"></div>
          <div><span class="form-label d-block">Papier</span><app-choix-fichier nom="pièce" (fichier)="papier = $event" />@if (papier) { <small class="d-block text-muted">{{ papier.name }}</small> }</div>
          <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour" (click)="fermer()">Annuler</button>
        </form>
      } @else if (enseignantId && !contrat) { <button type="button" class="btn-pill btn-pill--contour mt-2" (click)="ouvrirPiece(null)">Ajouter une pièce</button> }
    } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class DossierPersonnelComponent implements OnChanges {
  @Input() enseignantId = '';
  readonly types = TYPES_CONTRAT_ECOLE;
  readonly listeTypes = Object.keys(TYPES_CONTRAT_ECOLE) as TypeContratEcole[];
  readonly jour = aujourdhui();
  d: DossierPersonnelDto | null = null;
  contrat: ContratEcoleSaisiDto | null = null;
  piece: PiecePersonnelSaisieDto | null = null;
  papier: File | null = null;
  occupe = false;
  erreur = '';
  private id = '';

  constructor(private service: PersonnelEcoleService) {}

  ngOnChanges(): void {
    this.fermer();
    this.charger();
  }

  private charger(): void {
    this.service.dossier(this.enseignantId).subscribe({ next: (d) => (this.d = d), error: (e: Error) => (this.erreur = e.message) });
  }

  fermer(): void {
    this.contrat = this.piece = this.papier = null;
    this.id = '';
    this.occupe = false;
  }

  ouvrirContrat(c: ContratEcoleDto | null): void {
    this.fermer();
    this.id = c?.id ?? '';
    this.contrat = { type: c?.type ?? 'CDD', dateDebut: c?.dateDebut ?? '', dateFin: c?.dateFin ?? null };
  }

  ouvrirPiece(p: PiecePersonnelDto | null): void {
    this.fermer();
    this.id = p?.id ?? '';
    this.piece = { libelle: p?.libelle ?? '', expireLe: p?.expireLe ?? null };
  }

  enregistrerContrat(c: ContratEcoleSaisiDto): void {
    this.envoyer('contrats', this.service.enregistrerContrat(this.enseignantId, this.id, { ...c, dateFin: c.dateFin || null }));
  }

  enregistrerPiece(p: PiecePersonnelSaisieDto): void {
    this.envoyer('pieces', this.service.enregistrerPiece(this.enseignantId, this.id, { ...p, expireLe: p.expireLe || null }));
  }

  /** La fiche d'abord ; si le papier est refusé ensuite, un nouvel essai ne la crée pas une deuxième fois. */
  private envoyer(quoi: 'contrats' | 'pieces', action: Observable<string>): void {
    const papier = this.papier;
    this.occupe = true;
    executer(action.pipe(map((id) => (this.id = this.id || id)), switchMap((id) => (papier ? this.service.joindre(quoi, id, papier) : of(undefined)))), () => {
      this.fermer();
      this.charger();
    }, () => {
      this.occupe = false;
      this.charger();
    });
  }

  voir(p: { id: string; nomFichier: string | null }): void {
    executer(this.service.papier(p.id, !this.enseignantId), (b) => montrerDocument(b, p.nomFichier ?? 'document'));
  }

  supprimer(quoi: 'contrats' | 'pieces', id: string): void {
    executer(confirmer(quoi === 'contrats' ? 'Supprimer ce contrat ?' : 'Supprimer cette pièce ?', 'Supprimer').pipe(switchMap(() => this.service.supprimerPapier(quoi, id))), () => this.charger());
  }
}
