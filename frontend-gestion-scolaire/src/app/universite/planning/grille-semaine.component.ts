import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';
import { aujourdHui, decaler } from '../bornes-dates';
import { Blocage, JOURS_SEMAINE, JourFerieDto, PeriodeCoursDto, SeanceDto, groupesDe, heure } from './planning.model';
import { SeancePlacee, minutes, placer } from './semaine';

interface Jour {
  date: string;
  nom: string;
  seances: SeancePlacee[];
  /** Raison pour laquelle il n'y a pas cours de la journée. */
  ferme: string | null;
  blocages: { haut: number; hauteur: number; libelle: string }[];
}

/** Semaine en colonnes ; sur un téléphone, les jours se suivent en liste. */
@Component({
  selector: 'app-grille-semaine',
  imports: [DatePipe],
  templateUrl: './grille-semaine.component.html',
  styleUrls: ['./grille-semaine.component.scss'],
})
export class GrilleSemaineComponent implements OnChanges {
  @Input({ required: true }) lundi = '';
  @Input() seances: SeanceDto[] = [];
  @Input() joursFeries: JourFerieDto[] = [];
  @Input() periode: PeriodeCoursDto | null = null;
  @Input() blocages: Blocage[] = [];
  /** Un clic sur une case vide propose d'y placer une séance. */
  @Input() modifiable = false;
  @Input() choisie: string | null = null;
  @Output() readonly choisir = new EventEmitter<SeanceDto>();
  @Output() readonly placer = new EventEmitter<{ date: string; heure: string }>();

  jours: Jour[] = [];
  heures: number[] = [];
  readonly aujourdHui = aujourdHui();
  readonly hauteurHeure = 56;
  readonly heure = heure;
  readonly groupes = groupesDe;

  ngOnChanges(): void {
    const dates = Array.from({ length: 7 }, (_, i) => decaler(this.lundi, { jours: i }));
    const semaine = this.seances.filter((s) => s.debut.slice(0, 10) >= dates[0] && s.debut.slice(0, 10) <= dates[6]);
    const debut = Math.min(8, ...semaine.map((s) => Math.floor(minutes(heure(s.debut)) / 60)));
    const fin = Math.max(18, ...semaine.map((s) => Math.ceil(minutes(heure(s.fin)) / 60)));
    this.heures = Array.from({ length: fin - debut }, (_, i) => debut + i);
    this.jours = dates
      .map((date, i) => ({
        date,
        nom: JOURS_SEMAINE[i],
        seances: placer(semaine.filter((s) => s.debut.startsWith(date))),
        ferme: this.raison(date),
        blocages: this.blocages.filter((b) => b.date === date).map((b) => {
          const de = Math.max(debut * 60, b.heureDebut ? minutes(b.heureDebut) : 0);
          const a = Math.min(fin * 60, b.heureFin ? minutes(b.heureFin) : 24 * 60);
          return { haut: this.haut(de), hauteur: Math.max(0, this.hauteur(a - de)), libelle: b.libelle };
        }),
      }))
      // Le dimanche n'apparaît que s'il a des séances.
      .filter((jour, i) => i < 6 || jour.seances.length);
  }

  haut(minute: number): number {
    return this.hauteur(minute - (this.heures[0] ?? 0) * 60);
  }

  hauteur(duree: number): number {
    return (duree / 60) * this.hauteurHeure;
  }

  cliquer(jour: Jour, evenement: MouseEvent): void {
    if (!this.modifiable || jour.ferme || evenement.target !== evenement.currentTarget) return;
    const rang = Math.floor(evenement.offsetY / this.hauteurHeure);
    this.placer.emit({ date: jour.date, heure: `${String(this.heures[0] + rang).padStart(2, '0')}:00` });
  }

  private raison(date: string): string | null {
    const ferie = this.joursFeries.find((j) => date >= j.debut && date <= j.fin);
    if (ferie) return ferie.libelle;
    return this.periode && (date < this.periode.debut || date > this.periode.fin) ? 'Pas de cours' : null;
  }
}
