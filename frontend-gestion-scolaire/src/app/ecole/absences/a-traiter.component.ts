import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AbsenceService, AbsencesATraiterDto, AbsencesEcoleService, JustificatifDto, MOTIFS_ABSENCE, SiDroitEcoleDirective, confirmer, demanderTexte, executer, montrerDocument } from '@core';
import { OngletsAbsencesComponent } from './onglets-absences.component';

/** Ce qui attend une décision de la surveillance : justificatifs, messages, lettres, élèves à suivre. */
@Component({
  selector: 'app-absences-a-traiter',
  imports: [DatePipe, RouterLink, OngletsAbsencesComponent, SiDroitEcoleDirective],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Absences</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">À traiter</li>
      </ul>
      <div class="section-body">
        <app-onglets-absences />
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (liste; as l) {
          <div class="carte-arrondie mb-3">
            <h6>Justificatifs reçus des familles <span class="pastille-compte">{{ l.justificatifs.length }}</span></h6>
            @for (j of l.justificatifs; track j.absenceId) {
              <div class="py-2 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-2">
                <div><strong>{{ j.eleve }}</strong>, {{ j.date | date: 'dd/MM/yyyy' }}@if (j.cours > 1) {, {{ j.cours }} appels}
                  <span class="d-block">{{ j.typeMotif ? motifs[j.typeMotif] : 'Motif non précisé' }}{{ j.motif ? ' : ' + j.motif : '' }}</span></div>
                <div class="d-flex flex-wrap gap-2">
                  @if (j.fichier) { <button type="button" class="btn-pill btn-pill--contour" (click)="voir(j)">Voir la pièce</button> }
                  <ng-container *siDroitEcole="'ABSENCES_GERER'">
                    <button type="button" class="btn-action btn-action--vert" (click)="accepter(j)">Accepter</button>
                    <button type="button" class="btn-action btn-action--orange" (click)="refuser(j)">Refuser</button>
                  </ng-container>
                </div>
              </div>
            } @empty { <p class="text-muted mb-0">Aucun justificatif en attente.</p> }
          </div>

          @if (l.messages.length) {
            <div class="carte-arrondie mb-3">
              <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                <h6 class="mb-0">Messages à valider <span class="pastille-compte">{{ l.messages.length }}</span></h6>
                <div *siDroitEcole="'ABSENCES_GERER'" class="d-flex flex-wrap gap-2">
                  <button type="button" class="btn-pill btn-pill--plein" (click)="toutEnvoyer(l)">Tout envoyer</button>
                  <button type="button" class="btn-pill btn-pill--contour" (click)="messages(ids(l), false)">Ne rien envoyer</button>
                </div>
              </div>
              <p class="text-muted small">Ces absences datent d'un autre jour. Les familles ne reçoivent rien sans votre accord.</p>
              @for (m of l.messages; track m.id) {
                <div class="py-2 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-2">
                  <div class="flex-grow-1" style="flex-basis: 260px"><strong>{{ m.eleve }}</strong>, à {{ m.responsable }}<small class="d-block text-muted">{{ m.contenu }}</small></div>
                  <div *siDroitEcole="'ABSENCES_GERER'" class="d-flex gap-2">
                    <button type="button" class="btn-action btn-action--vert" (click)="messages([m.id], true)">Envoyer</button>
                    <button type="button" class="btn-action btn-action--orange" (click)="messages([m.id], false)">Écarter</button>
                  </div>
                </div>
              }
            </div>
          }

          <div class="row">
            <div class="col-lg-6 mb-3"><div class="carte-arrondie">
              <h6>Seuil d'absences dépassé <span class="pastille-compte">{{ l.seuils.length }}</span></h6>
              @if (l.debutPeriode) { <p class="text-muted small">Du {{ l.debutPeriode | date: 'dd/MM/yyyy' }} au {{ l.finPeriode | date: 'dd/MM/yyyy' }}, sans lettre envoyée.</p> }
              @for (s of l.seuils; track s.eleveId) {
                <div class="py-2 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-2">
                  <div><strong>{{ s.eleve }}</strong> {{ s.classe }}<small class="d-block text-muted">Non justifiés : {{ s.absences }} absence{{ s.absences > 1 ? 's' : '' }}, {{ s.retards }} retard{{ s.retards > 1 ? 's' : '' }}</small></div>
                  <a *siDroitEcole="'ABSENCES_GERER'" class="btn-pill btn-pill--contour" routerLink="/ecole/absences/eleve" [queryParams]="{ eleve: s.eleveId, onglet: 'lettres', debut: l.debutPeriode }">Préparer la lettre</a>
                </div>
              } @empty { <p class="text-muted mb-0">Aucun élève.</p> }
            </div></div>
            <div class="col-lg-6 mb-3"><div class="carte-arrondie">
              <h6>Risque de décrochage <span class="pastille-compte">{{ l.risques.length }}</span></h6>
              @for (r of l.risques; track r.eleveId) {
                <div class="py-2 border-bottom"><a routerLink="/ecole/absences/eleve" [queryParams]="{ eleve: r.eleveId }"><strong>{{ r.eleve }}</strong></a> {{ r.classe }}<small class="d-block text-muted">{{ r.raison }}</small></div>
              } @empty { <p class="text-muted mb-0">Aucun élève.</p> }
            </div></div>
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class AbsencesATraiterComponent implements OnInit {
  readonly motifs = MOTIFS_ABSENCE;
  liste: AbsencesATraiterDto | null = null;
  erreur = '';

  constructor(private service: AbsencesEcoleService, private absences: AbsenceService) {}

  ngOnInit(): void {
    this.charger();
  }

  private charger(): void {
    this.service.aTraiter().subscribe({ next: (l) => (this.liste = l), error: (e: Error) => (this.erreur = e.message) });
  }

  voir(j: JustificatifDto): void {
    executer(this.absences.previsualiserJustificatif(j.absenceId), (fichier) => montrerDocument(fichier, `Justificatif de ${j.eleve}`));
  }

  accepter(j: JustificatifDto): void {
    executer(this.service.deciderJustificatif(j.absenceId, true), () => this.charger());
  }

  refuser(j: JustificatifDto): void {
    demanderTexte(`Refuser le justificatif de ${j.eleve}`, 'Refuser', 255, 'Raison, envoyée à la famille').subscribe((motif) => executer(this.service.deciderJustificatif(j.absenceId, false, motif), () => this.charger()));
  }

  ids(l: AbsencesATraiterDto): string[] {
    return l.messages.map((m) => m.id);
  }

  toutEnvoyer(l: AbsencesATraiterDto): void {
    const n = l.messages.length;
    confirmer(n > 1 ? `Envoyer ${n} messages ?` : 'Envoyer 1 message ?', 'Envoyer', 'Les familles les reçoivent tout de suite.').subscribe(() => this.messages(this.ids(l), true));
  }

  messages(ids: string[], envoyer: boolean): void {
    executer(this.service.deciderMessages(ids, envoyer), () => this.charger());
  }
}
