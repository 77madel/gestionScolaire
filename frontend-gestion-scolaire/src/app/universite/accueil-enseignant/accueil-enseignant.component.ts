import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { environment } from '../../../environments/environment';
import { SeanceDto } from '../planning/planning.model';
import { AccueilEnseignantDto, Tache, heures, taches } from './accueil-enseignant.model';

/** Tableau de bord de l'enseignant d'une université : ses cours, ses groupes, ses chiffres et ce qui l'attend. */
@Component({
  selector: 'app-accueil-enseignant',
  imports: [DatePipe, DecimalPipe, RouterLink, FeatherModule],
  templateUrl: './accueil-enseignant.component.html',
  styleUrls: ['../universite.scss'],
})
export class AccueilEnseignantComponent implements OnInit {
  accueil: AccueilEnseignantDto | null = null;
  cartes: { titre: string; valeur: string | number; icone: string; couleur: string; fond: string; lien: string }[] = [];
  taches: Tache[] = [];
  erreur = '';
  readonly heures = heures;

  constructor(private http: HttpClient) {}

  ngOnInit(): void {
    this.http.get<AccueilEnseignantDto>(`${environment.apiUrl}/universite/mon-accueil`).subscribe({
      next: (a) => {
        this.accueil = a;
        this.taches = taches(a);
        this.cartes = [
          { titre: 'Cours', valeur: a.cours.length, icone: 'book-open', couleur: '#2e7d32', fond: '#e6f4ea', lien: '/universite/cours' },
          { titre: 'Groupes', valeur: a.groupes, icone: 'grid', couleur: '#2c5aa0', fond: '#e8f1ff', lien: '/universite/cours' },
          { titre: 'Étudiants', valeur: a.etudiants, icone: 'users', couleur: '#6a1b9a', fond: '#f3e8fb', lien: '/ecole/evaluations' },
          { titre: 'Cette semaine', valeur: heures(a.minutesSemaine), icone: 'clock', couleur: '#b26a00', fond: '#fff4e5', lien: '/espace-enseignant/emploi-du-temps' },
        ];
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  groupes(s: SeanceDto): string {
    return s.groupes.map((g) => g.code).join(', ');
  }
}
