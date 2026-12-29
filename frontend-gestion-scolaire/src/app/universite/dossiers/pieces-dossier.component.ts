import { DatePipe } from '@angular/common';
import { Component, Input, OnInit } from '@angular/core';
import { NgForm } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import { FORMULAIRE } from '../formulaire';
import { confirmer, executer } from '../confirmation';
import { ETATS_VALIDITE, PieceDossierDto } from './dossiers.model';
import { DossiersService } from './dossiers.service';

/** Pièces d'un étudiant et leur date de validité (EF-DOS-07). */
@Component({
  selector: 'app-pieces-dossier',
  imports: [DatePipe, FORMULAIRE, FeatherModule],
  templateUrl: './pieces-dossier.component.html',
  styleUrls: ['../universite.scss'],
})
export class PiecesDossierComponent implements OnInit {
  @Input({ required: true }) eleveId!: string;
  @Input() modifiable = false;
  pieces: PieceDossierDto[] | null = null;
  libelle = '';
  jusquAu: string | null = null;
  fichier: File | null = null;
  /** Pièce dont la date est en cours de changement. */
  modifiee = '';
  nouvelleDate: string | null = null;
  envoi = false;
  erreur = '';
  readonly etats = ETATS_VALIDITE;

  constructor(readonly service: DossiersService) {}

  ngOnInit(): void {
    this.service.pieces(this.eleveId).subscribe({ next: (p) => (this.pieces = p), error: (e: Error) => (this.erreur = e.message) });
  }

  /** Une pièce du même nom prend la place de l'ancienne, qui reste au dossier. */
  get remplace(): boolean {
    const nom = this.libelle.trim().toLowerCase();
    return !!this.pieces?.some((p) => !p.candidature && p.etat !== 'REMPLACEE' && p.libelle.toLowerCase() === nom);
  }

  deposer(formulaire: NgForm, champ: HTMLInputElement): void {
    this.lancer(this.service.deposer(this.eleveId, this.libelle.trim(), this.jusquAu || null, this.fichier!), (p) => {
      this.pieces = p;
      this.fichier = null;
      champ.value = '';
      formulaire.resetForm({ libelle: '', jusquAu: null });
    });
  }

  modifier(piece: PieceDossierDto): void {
    this.modifiee = piece.id;
    this.nouvelleDate = piece.valableJusquAu;
  }

  enregistrerDate(): void {
    this.lancer(this.service.changerValidite(this.modifiee, this.nouvelleDate || null), (p) => {
      this.pieces = p;
      this.modifiee = '';
    });
  }

  retirer(piece: PieceDossierDto): void {
    confirmer(`Retirer « ${piece.libelle} » ?`, 'Retirer', 'Le fichier est effacé du dossier.').subscribe(() =>
      this.lancer(this.service.retirerPiece(piece.id), () => (this.pieces = this.pieces!.filter((p) => p.id !== piece.id)))
    );
  }

  private lancer<T>(action: Observable<T>, ensuite: (resultat: T) => void): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), ensuite);
  }
}
