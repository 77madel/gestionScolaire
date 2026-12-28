import { DatePipe, DecimalPipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EMPTY, Subject, catchError, debounceTime, finalize, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import Swal from 'sweetalert2';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto, SITUATIONS } from '../scolarite.model';
import { LigneSituationDto, SituationFinanciereDto } from './finances.model';
import { FinancesService } from './finances.service';
import { SiDroitDirective } from '../droits/si-droit.directive';
import { PagesComponent } from '../pages.component';

type Filtre = 'TOUS' | 'RETARD' | 'RESTE' | 'AVANCE';

/** Limite du serveur pour un envoi. */
const RELANCES_MAX = 200;

/** Qui a payé, qui doit encore, et relances des retards (EF-FIN-11). */
@Component({
  selector: 'app-situation-financiere',
  imports: [SiDroitDirective, DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, PagesComponent],
  templateUrl: './situation.component.html',
  styleUrls: ['../universite.scss'],
})
export class SituationComponent {
  annee: AnneeDto | null = null;
  donnees: SituationFinanciereDto | null = null;
  filtre: Filtre = 'TOUS';
  formation = '';
  recherche = '';
  page = 0;
  formations: [string, string][] = [];
  coches = new Set<string>();
  chargement = false;
  envoi = false;
  erreur = '';
  readonly situations = SITUATIONS;
  readonly relancesMax = RELANCES_MAX;

  /** Une réponse dépassée par une nouvelle recherche est ignorée. */
  private readonly demandes = new Subject<void>();

  constructor(readonly finances: FinancesService) {
    this.demandes
      .pipe(
        debounceTime(250),
        switchMap(() => {
          this.chargement = true;
          return this.finances.situation(this.annee!.id, { recherche: this.recherche.trim(), formation: this.formation, filtre: this.filtre, page: this.page }).pipe(
            catchError((e: Error) => {
              this.erreur = e.message;
              return EMPTY;
            }),
            finalize(() => (this.chargement = false))
          );
        }),
        takeUntilDestroyed()
      )
      .subscribe((d) => {
        this.donnees = d;
        this.formations = Object.entries(d.formations);
      });
  }

  charger(annee: AnneeDto): void {
    this.annee = annee;
    this.donnees = null;
    this.erreur = '';
    this.formation = '';
    this.filtrer();
  }

  /** Un filtre changé vide la sélection : une relance ne part pas vers quelqu'un qu'on ne voit plus. */
  filtrer(): void {
    this.coches.clear();
    this.aller(0);
  }

  aller(page: number): void {
    this.page = page;
    this.demandes.next();
  }

  get lignes(): LigneSituationDto[] {
    return this.donnees?.lignes ?? [];
  }

  /** Un étudiant sorti ne reçoit pas de relance : il a pu abandonner, ou être décédé. */
  relancable(l: LigneSituationDto): boolean {
    return l.compte.retard > 0 && l.situation !== 'SORTI';
  }

  /** La sélection se garde d'une page à l'autre. */
  get choisies(): string[] {
    return [...this.coches];
  }

  cocher(id: string): void {
    if (!this.coches.delete(id)) this.coches.add(id);
  }

  private get relancables(): string[] {
    return this.lignes.filter((l) => this.relancable(l)).map((l) => l.inscriptionId);
  }

  get pageCochee(): boolean {
    return this.relancables.length > 0 && this.relancables.every((id) => this.coches.has(id));
  }

  /** Tous les retards de la page affichée. */
  cocherTous(): void {
    const cochee = this.pageCochee;
    this.relancables.forEach((id) => (cochee ? this.coches.delete(id) : this.coches.add(id)));
  }

  relancer(): void {
    const annee = this.annee;
    const ids = this.choisies;
    if (!annee) return;
    this.envoi = true;
    executer(
      confirmer(`Relancer ${ids.length} étudiant(s) ?`, 'Envoyer', 'Le message part dans leur espace DoniSo et par e-mail, si leur adresse est connue.').pipe(
        switchMap(() => this.finances.relancer(ids)),
        finalize(() => (this.envoi = false))
      ),
      (r) => {
        const details = [
          r.sansContact ? `${r.sansContact} sans compte ni adresse e-mail : à joindre par téléphone.` : '',
          r.ignores ? `${r.ignores} n'ont plus de retard.` : '',
        ].filter(Boolean);
        Swal.fire({ icon: r.envoyees ? 'success' : 'info', title: `${r.envoyees} relance(s) envoyée(s)`, text: details.join(' ') });
        this.charger(annee);
      }
    );
  }
}
