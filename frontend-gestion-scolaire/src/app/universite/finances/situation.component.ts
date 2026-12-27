import { DatePipe, DecimalPipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto, SITUATIONS } from '../scolarite.model';
import { LigneSituationDto, SituationFinanciereDto } from './finances.model';
import { FinancesService } from './finances.service';
import { SiDroitDirective } from '../droits/si-droit.directive';

type Filtre = 'TOUS' | 'RETARD' | 'RESTE' | 'AVANCE';

/** Limite du serveur pour un envoi. */
const RELANCES_MAX = 200;

/** Qui a payé, qui doit encore, et relances des retards (EF-FIN-11). */
@Component({
  selector: 'app-situation-financiere',
  imports: [SiDroitDirective, DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './situation.component.html',
  styleUrls: ['../universite.scss'],
})
export class SituationComponent {
  annee: AnneeDto | null = null;
  donnees: SituationFinanciereDto | null = null;
  filtre: Filtre = 'TOUS';
  formation = '';
  recherche = '';
  coches = new Set<string>();
  chargement = false;
  envoi = false;
  erreur = '';
  readonly situations = SITUATIONS;
  readonly relancesMax = RELANCES_MAX;

  constructor(readonly finances: FinancesService) {}

  charger(annee: AnneeDto): void {
    this.annee = annee;
    this.donnees = null;
    this.erreur = '';
    this.formation = '';
    this.coches.clear();
    this.chargement = true;
    this.finances.situation(annee.id).pipe(finalize(() => (this.chargement = false))).subscribe({
      next: (d) => (this.donnees = d),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get formations(): string[] {
    return [...new Set((this.donnees?.lignes ?? []).map((l) => l.formation))].sort((a, b) => a.localeCompare(b));
  }

  get lignes(): LigneSituationDto[] {
    const mot = this.recherche.trim().toLowerCase();
    const garde: Record<Filtre, (l: LigneSituationDto) => boolean> = {
      TOUS: () => true,
      RETARD: (l) => l.compte.retard > 0,
      RESTE: (l) => l.compte.reste > 0,
      AVANCE: (l) => l.compte.avance > 0,
    };
    return (this.donnees?.lignes ?? []).filter(
      (l) => garde[this.filtre](l) && (!this.formation || l.formation === this.formation) && `${l.nom} ${l.prenom} ${l.nom} ${l.matricule}`.toLowerCase().includes(mot)
    );
  }

  /** Un étudiant sorti ne reçoit pas de relance : il a pu abandonner, ou être décédé. */
  relancable(l: LigneSituationDto): boolean {
    return l.compte.retard > 0 && l.situation !== 'SORTI';
  }

  /** Seulement ce qui est affiché : un filtre changé ne laisse pas partir une relance invisible. */
  get choisies(): string[] {
    return this.lignes.filter((l) => this.relancable(l) && this.coches.has(l.inscriptionId)).map((l) => l.inscriptionId);
  }

  cocher(id: string): void {
    if (!this.coches.delete(id)) this.coches.add(id);
  }

  cocherTous(): void {
    const ids = this.lignes.filter((l) => this.relancable(l)).slice(0, RELANCES_MAX).map((l) => l.inscriptionId);
    this.coches = new Set(ids.every((id) => this.coches.has(id)) ? [] : ids);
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
