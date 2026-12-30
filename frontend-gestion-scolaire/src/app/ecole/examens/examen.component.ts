import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AnneeScolaireDto, AnneeScolaireService, CandidatsDto, ChoixSessionDto, EXAMENS, ExamensEcoleService, SessionExamenDto, confirmer, estNational, executer } from '@core';
import { CandidatsExamenComponent } from './candidats-examen.component';
import { ListeBlancComponent } from './liste-blanc.component';
import { ModeleExamenComponent } from './modele-examen.component';
import { ProgrammeExamenComponent } from './programme-examen.component';
import { ResultatsBlancComponent } from './resultats-blanc.component';
import { SessionFormulaireComponent } from './session-formulaire.component';

type Onglet = 'candidats' | 'modele' | 'programme' | 'resultats';

/** Un examen : ses candidats et leurs dossiers, ou ses épreuves, ses salles et ses résultats. */
@Component({
  selector: 'app-examen-ecole',
  imports: [DatePipe, RouterLink, CandidatsExamenComponent, ListeBlancComponent, ModeleExamenComponent, ProgrammeExamenComponent, ResultatsBlancComponent, SessionFormulaireComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">{{ donnees?.session?.libelle ?? 'Examen' }}</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item"><a routerLink="/ecole/examens">Examens</a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (donnees && annee && choix) {
          @let s = donnees.session;
          @if (modifie) { <app-session-formulaire class="d-block mb-3" [annee]="annee" [choix]="choix" [session]="s" (ferme)="modifie = false" (enregistre)="modifie = false; charger()" /> }
          @else {
            <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
              <span class="me-auto">{{ libelles[s.type] }}@if (s.dateDebut) {, du {{ s.dateDebut | date: 'dd/MM/yyyy' }} au {{ s.dateFin | date: 'dd/MM/yyyy' }}}@if (s.dateLimiteDossiers) {. Dossiers à envoyer avant le <strong>{{ s.dateLimiteDossiers | date: 'dd/MM/yyyy' }}</strong>}</span>
              @if (!s.anonymatLeveLe) { <button type="button" class="btn-pill btn-pill--contour" (click)="modifie = true">Modifier</button> }
              <button type="button" class="btn-pill btn-pill--contour" (click)="supprimer(s)">Supprimer</button>
            </div>
          }
          <div class="onglet-segmente flex-wrap mb-3">
            @for (o of onglets; track o.cle) { <button type="button" class="onglet-segmente__bouton" [class.onglet-segmente__bouton--actif]="onglet === o.cle" (click)="ouvrir(o.cle)">{{ o.libelle }}</button> }
          </div>
          @switch (onglet) {
            @case ('modele') { <app-modele-examen [type]="s.type" (ecrit)="charger()" /> }
            @case ('programme') { <app-programme-examen [session]="s" [choix]="choix" (annonce)="charger()" /> }
            @case ('resultats') { <app-resultats-blanc [session]="s" (leve)="charger()" /> }
            @default {
              @if (national) { <app-candidats-examen [donnees]="donnees" (ecrit)="charger()" /> } @else { <app-liste-blanc [donnees]="donnees" (actualise)="charger()" /> }
            }
          }
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ExamenComponent implements OnInit {
  readonly libelles = EXAMENS;
  private id = '';
  annee: AnneeScolaireDto | null = null;
  choix: ChoixSessionDto | null = null;
  donnees: CandidatsDto | null = null;
  onglet: Onglet = 'candidats';
  onglets: { cle: Onglet; libelle: string }[] = [];
  modifie = false;
  erreur = '';

  constructor(private service: ExamensEcoleService, private annees: AnneeScolaireService, private route: ActivatedRoute, private router: Router) {}

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id') as string;
    this.annees.findActive().pipe(switchMap((a) => {
      this.annee = a;
      return this.service.choix(a.id);
    })).subscribe({ next: (c) => (this.choix = c), error: (e: Error) => (this.erreur = e.message) });
    this.charger(true);
  }

  get national(): boolean {
    return !!this.donnees && estNational(this.donnees.session.type);
  }

  charger(premier = false): void {
    this.service.candidats(this.id).subscribe({
      next: (d) => {
        this.donnees = d;
        const type = d.session.type;
        this.onglets = estNational(type)
          ? [{ cle: 'candidats', libelle: 'Candidats' }, { cle: 'modele', libelle: 'Modèle de la liste' }]
          : [{ cle: 'programme', libelle: 'Épreuves et salles' }, { cle: 'candidats', libelle: 'Élèves' }, ...(type === 'BLANC' ? [{ cle: 'resultats' as const, libelle: 'Copies et résultats' }] : [])];
        if (premier) this.onglet = this.onglets[0].cle;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  ouvrir(onglet: Onglet): void {
    this.onglet = onglet;
    if (onglet === 'candidats') this.charger();
  }

  supprimer(s: SessionExamenDto): void {
    confirmer(`Supprimer « ${s.libelle} » ?`, 'Supprimer', 'Les épreuves, les salles et la liste des candidats seront perdues.').subscribe(() => executer(this.service.supprimer(s.id), () => this.router.navigate(['/ecole/examens'])));
  }
}
