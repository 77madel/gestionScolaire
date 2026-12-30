import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PilotageEcoleService, SemaineDto, SiDroitEcoleDirective, TableauDirectionDto, executer, montrerDocument } from '@core';

const LIGNES = 6;

/** L'école en un coup d'œil : chiffres clés, ce qui attend une réponse, appels et notes qui manquent. */
@Component({
  selector: 'app-tableau-direction',
  imports: [DatePipe, DecimalPipe, RouterLink, SiDroitEcoleDirective],
  templateUrl: './tableau-direction.component.html',
  styleUrls: ['../../ecole/_ui-ecole.scss', '../../ecole/statistiques/statistiques-ecole.scss'],
})
export class TableauDirectionComponent implements OnInit {
  readonly lignes = LIGNES;
  t: TableauDirectionDto | null = null;
  /** Les matières à compléter, une ligne par enseignant. */
  notes: { enseignant: string; matieres: string }[] = [];
  tousLesAppels = false;
  toutesLesNotes = false;
  occupe = false;
  erreur = '';
  private maximum = 1;

  constructor(private service: PilotageEcoleService) {}

  ngOnInit(): void {
    this.service.tableau().subscribe({
      next: (t) => {
        this.t = t;
        const parEnseignant = new Map<string, string[]>();
        for (const n of t.notesManquantes) parEnseignant.set(n.enseignant, [...(parEnseignant.get(n.enseignant) ?? []), `${n.matiere} en ${n.classe} (${n.manque})`]);
        this.notes = [...parEnseignant].map(([enseignant, matieres]) => ({ enseignant, matieres: matieres.join(', ') }));
        this.maximum = Math.max(1, ...t.semaines.map((s) => s.taux ?? 0));
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  hauteur(s: SemaineDto): number {
    return (80 * (s.taux ?? 0)) / this.maximum;
  }

  /** La semaine en cours, ou null avant le premier appel. */
  semaine(recul: number): SemaineDto | null {
    const s = this.t?.semaines;
    return s?.[s.length - 1 - recul] ?? null;
  }

  synthese(): void {
    this.occupe = true;
    executer(this.service.synthese(), (b) => {
      this.occupe = false;
      montrerDocument(b, 'synthese-semaine.pdf');
    }, () => (this.occupe = false));
  }
}
