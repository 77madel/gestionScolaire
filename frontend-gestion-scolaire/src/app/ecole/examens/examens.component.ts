import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin, switchMap } from 'rxjs';
import { AnneeScolaireDto, AnneeScolaireService, ChoixSessionDto, EXAMENS, ExamensEcoleService, SessionExamenDto, aujourdhui, estNational } from '@core';
import { SessionFormulaireComponent } from './session-formulaire.component';

/** Examens nationaux, examens blancs et compositions de l'année. */
@Component({
  selector: 'app-examens-ecole',
  imports: [DatePipe, RouterLink, SessionFormulaireComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Examens</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        @if (annee) { <li class="breadcrumb-item">Année {{ annee.libelle }}</li> }
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (annee && choix && sessions; as ss) {
          @if (nouveau) { <app-session-formulaire class="d-block mb-3" [annee]="annee" [choix]="choix" (ferme)="nouveau = false" (enregistre)="ouvrir($event)" /> }
          @else { <button type="button" class="btn-pill btn-pill--plein mb-3" (click)="nouveau = true">Nouvel examen</button> }
          <div class="carte-arrondie">
            <div class="table-responsive">
              <table class="table table-generique align-middle mb-0">
                <thead><tr><th>Examen</th><th>Dates</th><th>Candidats</th><th>Où en est-on</th><th class="text-end">Actions</th></tr></thead>
                <tbody>
                  @for (s of sessions; track s.id) {
                    <tr>
                      <td><strong>{{ s.libelle }}</strong><small class="d-block text-muted">{{ libelles[s.type] }}</small></td>
                      <td>@if (s.dateDebut) { {{ s.dateDebut | date: 'dd/MM/yyyy' }}@if (s.dateFin !== s.dateDebut) { au {{ s.dateFin | date: 'dd/MM/yyyy' }} } } @else { <span class="text-muted">Pas encore fixées</span> }</td>
                      <td>{{ s.candidats }}</td>
                      <td><span class="badge-statut badge-statut--{{ etat(s).couleur }}">{{ etat(s).libelle }}</span></td>
                      <td class="text-end"><a class="btn-pill btn-pill--contour" [routerLink]="['/ecole/examens', s.id]">Ouvrir</a></td>
                    </tr>
                  } @empty { <tr><td colspan="5" class="text-center text-muted py-4">Aucun examen cette année. Créez le premier : la liste des candidats se fera toute seule.</td></tr> }
                </tbody>
              </table>
            </div>
          </div>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ExamensComponent implements OnInit {
  readonly libelles = EXAMENS;
  annee: AnneeScolaireDto | null = null;
  choix: ChoixSessionDto | null = null;
  sessions: SessionExamenDto[] | null = null;
  nouveau = false;
  erreur = '';

  constructor(private service: ExamensEcoleService, private annees: AnneeScolaireService, private router: Router) {}

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => {
      this.annee = a;
      return forkJoin([this.service.choix(a.id), this.service.lister(a.id)]);
    })).subscribe({
      next: ([choix, sessions]) => {
        this.choix = choix;
        this.sessions = sessions;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  ouvrir(s: SessionExamenDto): void {
    this.router.navigate(['/ecole/examens', s.id]);
  }

  etat(s: SessionExamenDto): { libelle: string; couleur: string } {
    const jour = aujourdhui();
    if (s.anonymatLeveLe) return { libelle: 'Résultats connus', couleur: 'vert' };
    if (estNational(s.type)) {
      if (s.dateFin && s.dateFin < jour) return { libelle: 'Passé, résultats à saisir', couleur: 'orange' };
      if (s.dateLimiteDossiers && s.dateLimiteDossiers >= jour) return { libelle: `Dossiers avant le ${s.dateLimiteDossiers.split('-').reverse().join('/')}`, couleur: 'orange' };
      return { libelle: 'En préparation', couleur: 'gris' };
    }
    if (!s.publieeLe) return { libelle: 'En préparation', couleur: 'gris' };
    return s.dateFin && s.dateFin < jour ? { libelle: 'Passé', couleur: 'bleu' } : { libelle: 'Annoncé', couleur: 'bleu' };
  }
}
