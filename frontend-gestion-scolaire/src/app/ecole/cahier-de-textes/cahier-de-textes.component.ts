import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FORMULAIRE, LeconDto, ProgressionDto, SuiviCahierDto, VieScolaireService, aujourdhui, decalerJour, executer } from '@core';

/** Écart, en points, à partir duquel un cours est montré en retard sur le programme. */
const ECART = 10;

/** Suivi du cahier de textes : avancement de chaque cours comparé au programme prévu, et leçons d'une classe. */
@Component({
  selector: 'app-cahier-de-textes',
  imports: [DatePipe, FORMULAIRE, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Cahier de textes</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (suivi) {
          <div class="d-flex flex-wrap align-items-end gap-2 mb-3">
            <div><label class="form-label" for="classe">Classe</label><select id="classe" class="form-select champ-arrondi" [(ngModel)]="classeId" (ngModelChange)="chargerLecons()"><option value="">Toutes</option>@for (c of classes; track c.id) { <option [value]="c.id">{{ c.nom }}</option> }</select></div>
            <div class="form-check mb-2"><input id="retards" type="checkbox" class="form-check-input" [(ngModel)]="retards"><label class="form-check-label" for="retards">En retard ou jamais rempli</label></div>
          </div>
          @if (reglage; as g) {
            <form class="carte-arrondie mb-3" (ngSubmit)="regler(g)">
              <h6>Programme prévu : {{ g.ligne.matiere }}, classes du même niveau que {{ g.ligne.classe }}</h6>
              <p class="text-muted small">Part du programme à avoir finie à la fin de chaque période. Tout vide : le programme avance avec le calendrier.</p>
              <div class="d-flex flex-wrap gap-3 mb-3">@for (p of g.periodes; track p.periodeId) { <div><label class="form-label" [for]="'p' + $index">{{ p.periode }} (%)</label><input [id]="'p' + $index" [name]="'p' + $index" type="number" min="0" max="100" step="1" class="form-control champ-arrondi" style="width: 110px" [(ngModel)]="p.pourcentage"></div> }</div>
              <button type="submit" class="btn-pill btn-pill--plein me-2">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour" (click)="reglage = null">Annuler</button>
            </form>
          }
          <div class="carte-arrondie mb-3">
            @if (lignes.length) {
              <div class="table-responsive"><table class="table table-generique align-middle mb-0">
                <thead><tr><th>Cours</th><th>Leçons</th><th>Dernière</th><th>Programme fait</th><th>Prévu</th><th></th></tr></thead>
                <tbody>@for (s of lignes; track s.classeId + s.matiereId) {
                  <tr>
                    <td><strong>{{ s.classe }}, {{ s.matiere }}</strong><small class="d-block text-muted">{{ s.enseignant }}</small></td>
                    <td>{{ s.lecons }}</td><td>{{ s.derniere ? (s.derniere | date: 'dd/MM/yyyy') : 'Jamais rempli' }}</td>
                    <td>@if (s.avancement !== null) { <span class="badge-statut" [class.badge-statut--rouge]="enRetard(s)" [class.badge-statut--vert]="!enRetard(s)">{{ s.avancement }} %</span> } @else { <span class="text-muted">Non noté</span> }</td>
                    <td>{{ s.prevu }} %</td>
                    <td class="text-end"><button type="button" class="btn-pill btn-pill--contour" (click)="ouvrir(s)">Programme</button></td>
                  </tr>
                }</tbody>
              </table></div>
            } @else { <p class="text-muted mb-0">{{ suivi.length ? 'Aucun cours ne correspond.' : "Aucun enseignant n'est encore affecté à une classe cette année." }}</p> }
          </div>
          @if (classeId) {
            <div class="carte-arrondie">
              <h6>Leçons des 30 derniers jours</h6>
              @for (l of lecons; track l.id) {
                <div class="border-top py-2"><strong>{{ l.date | date: 'dd/MM/yyyy' }}, {{ l.matiere }}</strong><small class="text-muted">, {{ l.enseignant }}</small><p class="mb-1 texte">{{ l.contenu }}</p>@if (l.devoirs) { <small class="text-muted texte">Devoirs{{ l.devoirsPourLe ? ' pour le ' : '' }}{{ l.devoirsPourLe | date: 'dd/MM/yyyy' }} : {{ l.devoirs }}</small> }</div>
              } @empty { <p class="text-muted mb-0">Aucune leçon écrite.</p> }
            </div>
          }
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class CahierDeTextesComponent implements OnInit {
  suivi: SuiviCahierDto[] | null = null;
  lecons: LeconDto[] = [];
  classeId = '';
  retards = false;
  reglage: { ligne: SuiviCahierDto; periodes: ProgressionDto[] } | null = null;
  erreur = '';

  constructor(private service: VieScolaireService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.suivi().subscribe({ next: (s) => (this.suivi = s), error: (e: Error) => (this.erreur = e.message) });
  }

  get classes(): { id: string; nom: string }[] {
    return [...new Map((this.suivi ?? []).map((s) => [s.classeId, s.classe]))].map(([id, nom]) => ({ id, nom }));
  }

  get lignes(): SuiviCahierDto[] {
    return (this.suivi ?? []).filter((s) => (!this.classeId || s.classeId === this.classeId) && (!this.retards || !s.lecons || this.enRetard(s)));
  }

  enRetard(s: SuiviCahierDto): boolean {
    return s.avancement !== null && s.avancement < s.prevu - ECART;
  }

  chargerLecons(): void {
    const demande = this.classeId, jour = aujourdhui();
    this.lecons = [];
    if (demande) executer(this.service.lecons(demande, decalerJour(jour, -30), jour), (l) => { if (demande === this.classeId) this.lecons = l; });
  }

  ouvrir(ligne: SuiviCahierDto): void {
    executer(this.service.progression(ligne.niveauId, ligne.matiereId), (periodes) => {
      this.reglage = { ligne, periodes };
      window.scrollTo({ top: 0, behavior: 'smooth' });
    });
  }

  regler(g: { ligne: SuiviCahierDto; periodes: ProgressionDto[] }): void {
    executer(this.service.reglerProgression(g.ligne.niveauId, g.ligne.matiereId, g.periodes), () => {
      this.reglage = null;
      this.charger();
    });
  }
}
