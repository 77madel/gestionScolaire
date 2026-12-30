import { Component, OnInit } from '@angular/core';
import { switchMap } from 'rxjs';
import {
  AnneeScolaireService, FORMULAIRE, LigneResultats, PeriodeDto, PeriodeService, PilotageEcoleService, ResultatsPeriodeDto, aujourdhui, enNote, executer, lignesResultats, montrerDocument, telecharger, trancheDeNotes,
} from '@core';
import { OngletsStatistiquesComponent } from './onglets-statistiques.component';

/** Moyenne, réussite et répartition des notes, par classe et par matière. */
@Component({
  selector: 'app-resultats',
  imports: [FORMULAIRE, OngletsStatistiquesComponent],
  template: `
    <section class="main-content">
      <app-onglets-statistiques />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="d-flex flex-wrap align-items-end gap-3 mb-3">
          <div><label class="form-label" for="periode">Période</label><select id="periode" class="form-select champ-arrondi" [(ngModel)]="periodeId" (ngModelChange)="charger()">@for (p of periodes; track p.id) { <option [value]="p.id">{{ p.libelle }}</option> }</select></div>
          <div><label class="form-label" for="classe">Classe</label><select id="classe" class="form-select champ-arrondi" [(ngModel)]="classeId" (ngModelChange)="trier()"><option value="">Toutes</option>@for (c of r?.classes; track c.classeId) { <option [value]="c.classeId">{{ c.classe }}</option> }</select></div>
          <div><label class="form-label" for="matiere">Matière</label><select id="matiere" class="form-select champ-arrondi" [(ngModel)]="matiereId" (ngModelChange)="trier()"><option value="">Toutes</option>@for (m of matieres; track m.id) { <option [value]="m.id">{{ m.nom }}</option> }</select></div>
          @if (r?.classes?.length) {
            <div class="ms-auto d-flex gap-2">
              <button type="button" class="btn-pill btn-pill--contour" (click)="fichier('pdf')">PDF</button>
              <button type="button" class="btn-pill btn-pill--contour" (click)="fichier('excel')">Excel</button>
            </div>
          }
        </div>
        @if (r) {
          <div class="carte-arrondie">
            @if (lignes.length) {
              <div class="table-responsive"><table class="table table-generique align-middle mb-3">
                <thead><tr><th>{{ classeId ? 'Matière' : 'Classe' }}</th><th>{{ classeId || matiereId ? 'Élèves notés' : 'Bulletins' }}</th><th>Moyenne</th><th>La plus basse</th><th>La plus haute</th><th>Ont la moyenne</th><th>Répartition des notes</th></tr></thead>
                <tbody>@for (l of lignes; track l.cle) {
                  <tr>
                    <td><strong>{{ l.titre }}</strong><small class="d-block text-muted">{{ l.detail }}</small></td>
                    @if (l.chiffres.notes) {
                      <td>{{ l.chiffres.notes }}</td><td><strong>{{ enNote(l.chiffres.moyenne) }}</strong> <small class="text-muted">/ {{ l.bareme }}</small></td><td>{{ enNote(l.chiffres.min) }}</td><td>{{ enNote(l.chiffres.max) }}</td>
                      <td>{{ l.chiffres.reussite }} %<span class="jauge"><span [style.width.%]="l.chiffres.reussite"></span></span></td>
                      <td><div class="colonnes repartition" role="img" [attr.aria-label]="lire(l)">@for (n of l.chiffres.repartition; track $index) { <div class="colonnes__colonne" [title]="'Notes ' + tranche($index, l.bareme) + ' : ' + n + (n > 1 ? ' élèves' : ' élève')"><div class="colonnes__barre" [class.sous-moyenne]="$index < 5" [style.height.%]="hauteur(n, l)"></div></div> }</div></td>
                    } @else { <td colspan="6" class="text-muted">{{ classeId || matiereId ? 'Aucune note pour le moment.' : 'Les bulletins ne sont pas encore calculés. Choisissez cette classe pour voir ses matières.' }}</td> }
                  </tr>
                }</tbody>
              </table></div>
              <p class="text-muted small mb-0"><span class="pastille sous-moyenne"></span> Sous la moyenne <span class="pastille ms-3"></span> Au-dessus. Chaque colonne compte les élèves d'un dixième du barème, de la note la plus basse à la plus haute.</p>
            } @else { <p class="text-muted mb-0">Aucune classe à montrer pour cette période.</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss', './statistiques-ecole.scss'],
})
export class ResultatsComponent implements OnInit {
  readonly enNote = enNote;
  readonly tranche = trancheDeNotes;
  periodes: PeriodeDto[] = [];
  periodeId = '';
  classeId = '';
  matiereId = '';
  r: ResultatsPeriodeDto | null = null;
  matieres: { id: string; nom: string }[] = [];
  lignes: LigneResultats[] = [];
  erreur = '';

  constructor(private service: PilotageEcoleService, private annees: AnneeScolaireService, private listePeriodes: PeriodeService) {}

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => this.listePeriodes.findByAnneeScolaire(a.id))).subscribe({
      next: (periodes) => {
        this.periodes = [...periodes].sort((a, b) => a.dateDebut.localeCompare(b.dateDebut));
        const commencees = this.periodes.filter((p) => p.dateDebut <= aujourdhui());
        this.periodeId = (commencees[commencees.length - 1] ?? this.periodes[0])?.id ?? '';
        if (this.periodeId) this.charger();
        else this.erreur = "L'année en cours n'a pas encore de période.";
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  charger(): void {
    this.r = null;
    this.erreur = '';
    this.service.resultats(this.periodeId).subscribe({
      next: (r) => {
        this.r = r;
        this.matieres = [...new Map(r.classes.flatMap((c) => c.matieres).map((m) => [m.matiereId, m.matiere]))].map(([id, nom]) => ({ id, nom })).sort((a, b) => a.nom.localeCompare(b.nom));
        this.trier();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  trier(): void {
    this.lignes = lignesResultats(this.r?.classes ?? [], this.classeId, this.matiereId);
  }

  hauteur(n: number, l: LigneResultats): number {
    return (100 * n) / Math.max(...l.chiffres.repartition);
  }

  lire(l: LigneResultats): string {
    return l.chiffres.repartition.map((n, i) => (n ? `${n} ${trancheDeNotes(i, l.bareme)}` : '')).filter(Boolean).join(', ');
  }

  fichier(format: 'pdf' | 'excel'): void {
    executer(this.service.resultatsFichier(this.periodeId, format), (b) => (format === 'pdf' ? montrerDocument(b, 'resultats.pdf') : telecharger(b, 'resultats.xlsx')));
  }
}
