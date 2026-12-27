import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import { aujourdHui } from '../bornes-dates';
import { confirmer, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { ChoixSemestre, EquivalenceDto, EquivalencesDto, UeReconnueDto, creditsChoisis, parSemestre } from './programmes.model';
import { ProgrammesService } from './programmes.service';

/** UE reconnues à un étudiant : études faites ailleurs, ou UE gardées par un redoublant (EF-ADM-10, RG-EVA-05). */
@Component({
  selector: 'app-equivalences',
  imports: [DatePipe, DecimalPipe, FormsModule, FeatherModule],
  templateUrl: './equivalences.component.html',
  styleUrls: ['../universite.scss'],
})
export class EquivalencesComponent implements OnChanges {
  @Input({ required: true }) inscriptionId!: string;
  /** Les UE à suivre ont changé. */
  @Output() modifiees = new EventEmitter<void>();
  donnees: EquivalencesDto | null = null;
  saisie: { origine: string; reference: string; decideeLe: string; commentaire: string; choix: ChoixSemestre[] } | null = null;
  fichier: File | null = null;
  envoi = false;
  erreur = '';
  readonly jour = aujourdHui();
  readonly credits = creditsChoisis;

  constructor(readonly service: ProgrammesService, private scolarite: ScolariteService) {}

  ngOnChanges(): void {
    this.donnees = null;
    this.saisie = null;
    this.erreur = '';
    this.service.equivalences(this.inscriptionId).subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  get peutReconnaitre(): boolean {
    return this.scolarite.peut('SEMESTRES_RECONNAITRE');
  }

  ouvrir(d: EquivalencesDto): void {
    this.fichier = null;
    this.saisie = { origine: '', reference: '', decideeLe: '', commentaire: '', choix: parSemestre(d.possibles) };
  }

  /** Coche tout le semestre, ou décoche tout s'il l'est déjà. */
  basculer(s: ChoixSemestre): void {
    const choisie = !s.ues.every((l) => l.choisie);
    s.ues.forEach((l) => (l.choisie = choisie));
  }

  enregistrer(): void {
    const s = this.saisie!;
    const ues = s.choix.flatMap((c) => c.ues).filter((l) => l.choisie).map((l) => ({ ueId: l.ue.ueId, moyenne: l.moyenne }));
    this.lancer(this.service.reconnaitre({ inscriptionId: this.inscriptionId, origine: s.origine, reference: s.reference, decideeLe: s.decideeLe, commentaire: s.commentaire || null, ues }, this.fichier));
  }

  retirer(e: EquivalenceDto): void {
    confirmer('Retirer cette décision ?', 'Retirer', "L'étudiant devra suivre toutes ces UE.").subscribe(() => this.lancer(this.service.retirer(this.inscriptionId, e)));
  }

  retirerUe(e: EquivalenceDto, ue: UeReconnueDto): void {
    confirmer(`Ne plus reconnaître « ${ue.intitule} » ?`, 'Retirer', "L'étudiant devra suivre cette UE.").subscribe(() => this.lancer(this.service.retirer(this.inscriptionId, e, ue.id)));
  }

  private lancer(action: Observable<EquivalencesDto>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (d) => {
      this.donnees = d;
      this.saisie = null;
      this.modifiees.emit();
    });
  }
}
