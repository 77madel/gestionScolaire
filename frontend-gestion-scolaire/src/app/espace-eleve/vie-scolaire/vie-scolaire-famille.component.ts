import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin, map } from 'rxjs';
import { AuthService, EleveService, LeconDto, Role, TYPES_BILLET, TYPES_FAIT, TYPES_SANCTION, TuteurService, VieScolaireFamilleDto, VieScolaireService, aujourdhui } from '@core';

/** Devoirs et leçons de la classe, décisions de l'école, billets et manuels d'un élève. */
@Component({
  selector: 'app-vie-scolaire-famille',
  imports: [DatePipe, FormsModule, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Vie scolaire</h5></li></ul>
      <div class="section-body">
        @if (enfants.length > 1) {
          <select class="form-select champ-arrondi w-auto mb-3" [(ngModel)]="eleveId" (ngModelChange)="charger()" aria-label="Enfant">@for (e of enfants; track e.id) { <option [value]="e.id">{{ e.nom }}</option> }</select>
        }
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (v; as v) {
          <div class="carte-arrondie mb-3">
            <h6>Devoirs à rendre</h6>
            @for (l of aRendre; track l.id) { <div class="border-top py-2"><strong>{{ l.matiere }}</strong>, pour le {{ l.devoirsPourLe | date: 'EEEE d MMMM' }}<p class="mb-0 texte">{{ l.devoirs }}</p></div> }
            @empty { <p class="text-muted mb-0">Aucun devoir noté pour les prochains jours.</p> }
          </div>
          <div class="carte-arrondie mb-3">
            <h6>Leçons du mois</h6>
            @for (l of lecons.slice(0, nombre); track l.id) { <div class="border-top py-2"><strong>{{ l.date | date: 'EEEE d MMMM' }}, {{ l.matiere }}</strong><small class="text-muted">, {{ l.enseignant }}</small><p class="mb-0 texte">{{ l.contenu }}</p>@if (l.devoirs) { <small class="text-muted texte">Devoirs : {{ l.devoirs }}</small> }</div> }
            @empty { <p class="text-muted mb-0">Aucune leçon écrite ce mois.</p> }
            @if (lecons.length > nombre) { <button type="button" class="btn-pill btn-pill--contour mt-2" (click)="nombre = lecons.length">Voir tout</button> }
          </div>
          <div class="carte-arrondie mb-3">
            <h6>Comportement</h6>
            @for (f of v.faits; track f.id) {
              <div class="border-top py-2"><div class="d-flex flex-wrap align-items-center gap-2"><span class="me-auto"><strong>{{ f.date | date: 'dd/MM/yyyy' }}</strong>, {{ f.motif }}</span><span class="badge-statut badge-statut--{{ types[f.type].couleur }}">{{ types[f.type].libelle }}</span></div>
                @for (s of f.sanctions; track s.id) { <small class="d-block">{{ sanctions[s.type] }} {{ s.dateFin && s.dateFin !== s.dateDebut ? 'du' : 'le' }} {{ s.dateDebut | date: 'dd/MM/yyyy' }}@if (s.dateFin && s.dateFin !== s.dateDebut) { au {{ s.dateFin | date: 'dd/MM/yyyy' }}}{{ s.detail ? '. ' + s.detail : '' }}</small> }</div>
            } @empty { <p class="text-muted mb-0">Rien à signaler.</p> }
          </div>
          @if (v.manuels.length) {
            <div class="carte-arrondie mb-3">
              <h6>Manuels prêtés par l'école</h6>
              @for (m of v.manuels; track m.id) {
                <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2"><span class="me-auto">{{ m.titre }}, n° {{ m.numero }}@if (!m.dateRetour && m.retourPrevu) { <small class="d-block text-muted">À rendre le {{ m.retourPrevu | date: 'dd/MM/yyyy' }}</small> }</span>
                  <span class="badge-statut" [class.badge-statut--vert]="m.dateRetour" [class.badge-statut--rouge]="m.enRetard" [class.badge-statut--bleu]="!m.dateRetour && !m.enRetard">{{ m.dateRetour ? 'Rendu' : m.enRetard ? 'En retard' : 'En cours' }}</span></div>
              }
            </div>
          }
          @if (v.billets.length) {
            <div class="carte-arrondie mb-3"><h6>Billets</h6>@for (b of v.billets; track b.id) { <div class="border-top py-2"><strong>{{ billets[b.type] }}</strong>, {{ b.dateHeure | date: "dd/MM/yyyy 'à' HH:mm" }}{{ b.motif ? '. ' + b.motif : '' }}</div> }</div>
          }
          <p class="text-muted">Un harcèlement ou une violence ? <a routerLink="/signalements">Écrire à la personne de confiance</a>, avec ou sans votre nom.</p>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; }'],
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class VieScolaireFamilleComponent implements OnInit {
  readonly types = TYPES_FAIT;
  readonly sanctions = TYPES_SANCTION;
  readonly billets = TYPES_BILLET;
  private readonly parent: boolean;
  enfants: { id: string; nom: string }[] = [];
  eleveId = '';
  v: VieScolaireFamilleDto | null = null;
  lecons: LeconDto[] = [];
  aRendre: LeconDto[] = [];
  nombre = 5;
  erreur = '';

  constructor(private service: VieScolaireService, private tuteurs: TuteurService, private eleves: EleveService, auth: AuthService) {
    this.parent = auth.sessionValue?.role === Role.PARENT;
  }

  ngOnInit(): void {
    const miens = this.parent
      ? this.tuteurs.moi().pipe(map((t) => t.map((e) => ({ id: e.eleveId, nom: e.eleveNomComplet ?? '' }))))
      : this.eleves.moi().pipe(map((e) => [{ id: e.id, nom: `${e.prenom} ${e.nom}` }]));
    miens.subscribe({
      next: (e) => {
        this.enfants = e;
        this.eleveId = e[0]?.id ?? '';
        if (this.eleveId) this.charger();
        else this.erreur = "Aucun élève n'est rattaché à ce compte.";
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  charger(): void {
    const demande = this.eleveId, jour = aujourdhui();
    this.v = null;
    this.nombre = 5;
    this.erreur = '';
    forkJoin([this.service.pourLaFamille(demande), this.service.leconsDeLEleve(demande)]).subscribe({
      next: ([v, lecons]) => {
        if (demande !== this.eleveId) return;
        this.v = v;
        this.lecons = lecons;
        this.aRendre = lecons.filter((l) => l.devoirs && l.devoirsPourLe && l.devoirsPourLe >= jour).sort((a, b) => a.devoirsPourLe!.localeCompare(b.devoirsPourLe!));
      },
      error: (e: Error) => { if (demande === this.eleveId) this.erreur = e.message; },
    });
  }
}
