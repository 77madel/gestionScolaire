import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import { executer } from '../confirmation';
import { DIFFUSIONS, Diffusion, FONCTIONS, GENRES, GenreMemoire, MonMemoireDto, STATUTS_MEMOIRE, ThemeSaisie, etatStage } from './stages.model';
import { StagesService } from './stages.service';

/** Stage et mémoire de l'étudiant connecté. */
@Component({
  selector: 'app-mon-memoire',
  imports: [DatePipe, DecimalPipe, FormsModule, FeatherModule],
  templateUrl: './mon-memoire.component.html',
  styleUrls: ['../universite.scss'],
})
export class MonMemoireComponent implements OnInit {
  donnees: MonMemoireDto | null = null;
  theme: ThemeSaisie | null = null;
  fichier: File | null = null;
  commentaire = '';
  diffusion: Diffusion | null = null;
  envoi = false;
  erreur = '';
  readonly genres = Object.entries(GENRES) as [GenreMemoire, string][];
  readonly nomGenre = GENRES;
  readonly statuts = STATUTS_MEMOIRE;
  readonly fonctions = FONCTIONS;
  readonly diffusions = Object.entries(DIFFUSIONS) as [Diffusion, string][];
  readonly nomDiffusion = DIFFUSIONS;
  readonly etatStage = etatStage;

  constructor(readonly service: StagesService) {}

  ngOnInit(): void {
    this.service.monMemoire().subscribe({ next: (d) => this.montrer(d), error: (e: Error) => (this.erreur = e.message) });
  }

  private montrer(d: MonMemoireDto): void {
    this.donnees = d;
    this.theme = null;
    this.fichier = null;
    this.commentaire = '';
    this.diffusion = d.dossier?.memoire.diffusion ?? null;
  }

  saisir(): void {
    const m = this.donnees?.peutProposer ? this.donnees.dossier?.memoire : undefined;
    const reprise = m && (m.statut === 'PROPOSE' || m.statut === 'REFUSE') ? m : undefined;
    this.theme = { genre: reprise?.genre ?? 'MEMOIRE', theme: reprise?.theme ?? '', resume: reprise?.resume ?? '', directeurSouhaiteId: reprise?.directeurSouhaiteId ?? null };
  }

  /** Le manuscrit se dépose pendant la préparation, puis une fois corrigé après la soutenance. */
  get peutDeposer(): boolean {
    const m = this.donnees?.dossier?.memoire;
    return !!m && (m.statut === 'VALIDE' || (m.statut === 'SOUTENU' && !m.transmisLe));
  }

  proposer(): void {
    if (this.theme) this.agir(this.service.proposer(this.theme));
  }

  deposer(champ: HTMLInputElement): void {
    if (this.fichier) this.agir(this.service.deposer(this.fichier, this.commentaire), () => (champ.value = ''));
  }

  accorder(): void {
    if (this.diffusion) this.agir(this.service.accorder(this.diffusion));
  }

  private agir(action: Observable<MonMemoireDto>, ensuite: () => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (d) => {
      this.montrer(d);
      ensuite();
    });
  }
}
