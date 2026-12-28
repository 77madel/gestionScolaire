import { DatePipe, DecimalPipe } from '@angular/common';
import { Component } from '@angular/core';
import { Observable, finalize, forkJoin } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { executer } from '../confirmation';
import { PlanningService } from '../planning/planning.service';
import { AnneeDto } from '../scolarite.model';
import { LignesHeuresComponent } from './lignes-heures.component';
import { LignesServiceComponent } from './lignes-service.component';
import { ListeEtatsComponent } from './liste-etats.component';
import { CODES_ETAPE, ETAPES, EtapeHeure, FicheEnseignantDto, HeuresDto, etatContrat, manque } from './vacations.model';
import { VacationsService } from './vacations.service';

/** L'enseignant déclare ses heures et suit leur validation, ses contrats et ses paiements. */
@Component({
  selector: 'app-mes-heures',
  imports: [DatePipe, DecimalPipe, ChoixAnneeComponent, LignesHeuresComponent, LignesServiceComponent, ListeEtatsComponent],
  templateUrl: './mes-heures.component.html',
  styleUrls: ['../universite.scss'],
})
export class MesHeuresComponent {
  annee: AnneeDto | null = null;
  fiche: FicheEnseignantDto | null = null;
  seances: HeuresDto | null = null;
  etape: EtapeHeure = 'NON_DECLAREE';
  choix = new Set<string>();
  envoi = false;
  erreur = '';
  readonly etapes = ETAPES;
  readonly codes = CODES_ETAPE;
  readonly etat = etatContrat;
  readonly manque = manque;

  constructor(readonly service: VacationsService, private planning: PlanningService) {}

  /** L'enseignant déclare une séance passée, et se corrige tant qu'elle n'est pas validée. */
  get peutAgir(): boolean {
    return this.annee?.etat !== 'CLOTUREE' && (this.etape === 'NON_DECLAREE' || this.etape === 'A_VALIDER');
  }

  charger(annee: AnneeDto): void {
    this.annee = annee;
    this.fiche = null;
    this.erreur = '';
    this.service.maFiche(annee.id).subscribe({ next: (f) => (this.fiche = f), error: (e: Error) => (this.erreur = e.message) });
    this.lister();
  }

  choisir(etape: EtapeHeure): void {
    this.etape = etape;
    this.lister();
  }

  lister(): void {
    this.seances = null;
    this.choix = new Set();
    const etape = this.etape;
    this.service.mesSeances(this.annee!.id, etape).subscribe({
      next: (s) => {
        if (etape === this.etape) this.seances = s;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  declarer(faite: boolean): void {
    const annee = this.annee!;
    const demandes: Observable<unknown>[] = [...this.choix].map((id) => this.planning.declarer(id, faite));
    this.envoi = true;
    executer(forkJoin(demandes).pipe(finalize(() => (this.envoi = false))), () => this.charger(annee), () => this.charger(annee));
  }
}
