import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { aujourdHui } from '../bornes-dates';
import { ExamensService } from '../examens/examens.service';
import { DECISIONS, MonResultatDto, UES_JUGEES, nomSession } from '../jurys/jurys.model';
import { JurysService } from '../jurys/jurys.service';
import { MonDocumentDto, TYPES_DOCUMENT } from '../diplomes/diplomes.model';
import { DiplomesService } from '../diplomes/diplomes.service';
import { MonEpreuveDto, TYPES_EPREUVE } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Épreuves et résultats de l'étudiant connecté. Aucune note avant la publication du procès-verbal (RG-EVA-11). */
@Component({
  selector: 'app-mes-epreuves',
  imports: [DatePipe, DecimalPipe, RouterLink, FeatherModule],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Évaluations et résultats</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (documents.length) {
          <div class="carte-arrondie mb-3">
            <h6 class="mb-0">Attestations et diplômes</h6>
            <ul class="liste-taches">
              @for (d of documents; track d.numero) {
                <li><span><strong>{{ typesDocument[d.type] }}</strong><br><small class="text-muted">{{ d.diplome }}, {{ d.annee }}, n° {{ d.numero }}</small></span>
                  <span>{{ d.remisLe ? 'Remis le ' + (d.remisLe | date: 'dd/MM/yyyy') : 'Pas encore remis' }}</span></li>
              }
            </ul>
          </div>
        }
        @for (r of resultats; track $index) {
          <div class="carte-arrondie mb-3">
            <div class="d-flex flex-wrap align-items-center gap-2"><h6 class="mb-0">Semestre {{ r.semestre }}, {{ nomSession(r.session).toLowerCase() }} <small class="text-muted">{{ r.annee }}</small></h6>
              <span [class]="decisions[r.decision].badge + ' ms-auto'">{{ decisions[r.decision].libelle }}</span></div>
            <p class="my-2">Moyenne <strong>{{ r.resultat.moyenne | number: '1.2-2' }}</strong>, {{ r.resultat.creditsAcquis }} crédits sur {{ r.resultat.credits }}.</p>
            <ul class="liste-taches">
              @for (ue of r.resultat.ues; track ue.ueId) {
                <li><span><strong>{{ ue.intitule }}</strong>&ngsp;<small class="text-muted">{{ ue.code }}, {{ ue.credits }} crédits, {{ jugees[ue.etat] }}</small>
                  @for (ec of ue.ecs; track ec.ecId) { <br><small>{{ ec.intitule }} : {{ ec.moyenne | number: '1.2-2' }}</small> }</span>
                  <strong>{{ ue.moyenne | number: '1.2-2' }}</strong></li>
              }
            </ul>
          </div>
        }
        @if (resultats?.length) { <p><a routerLink="/espace-eleve/demandes" [queryParams]="{ contester: 1 }">Contester une note</a></p> }
        @if (resultats?.length === 0) { <div class="alert alert-info">Tes résultats seront affichés ici après la décision du jury.</div> }
        @for (bloc of blocs; track bloc.titre) {
          <div class="carte-arrondie mb-3">
            <div class="d-flex flex-wrap align-items-center gap-2"><h6 class="mb-0">{{ bloc.titre }}</h6>
              @if (bloc.convocation) { <button type="button" class="btn-pill btn-pill--contour ms-auto" (click)="examens.telechargerMaConvocation()"><i-feather name="download" class="icon-16"></i-feather> Ma convocation</button> }</div>
            <ul class="liste-taches">
              @for (e of bloc.epreuves; track $index) {
                <li><span><strong>{{ e.cours }}</strong><br><small class="text-muted">{{ e.intitule }}@if (e.intitule !== types[e.type]) { ({{ types[e.type] }})}@if (e.part) {, {{ e.part }} % de la note du cours}</small>
                  @if (e.salle) { <br>{{ e.salle }}, place {{ e.place }} }</span>
                  <span class="text-nowrap">{{ e.date | date: 'EEE d MMMM' }}@if (e.debut) { <br>de {{ e.debut | date: 'HH:mm' }} à {{ e.fin | date: 'HH:mm' }} }</span></li>
              } @empty { <li class="text-muted">{{ epreuves ? bloc.vide : 'Chargement…' }}</li> }
            </ul>
          </div>
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class MesEpreuvesComponent implements OnInit {
  epreuves: MonEpreuveDto[] | null = null;
  erreur = '';
  resultats: MonResultatDto[] | null = null;
  documents: MonDocumentDto[] = [];
  readonly types = TYPES_EPREUVE;
  readonly typesDocument = TYPES_DOCUMENT;
  readonly decisions = DECISIONS;
  readonly jugees = UES_JUGEES;
  readonly nomSession = nomSession;

  constructor(private service: EvaluationsService, readonly examens: ExamensService, private jurys: JurysService, private diplomes: DiplomesService) {}

  get blocs(): { titre: string; vide: string; convocation: boolean; epreuves: MonEpreuveDto[] }[] {
    const jour = aujourdHui();
    const toutes = this.epreuves ?? [];
    const aVenir = toutes.filter((e) => e.date >= jour);
    return [
      { titre: 'À venir', vide: "Aucune épreuve annoncée pour l'instant.", convocation: aVenir.some((e) => e.salle), epreuves: aVenir },
      { titre: 'Passées', vide: 'Aucune épreuve passée.', convocation: false, epreuves: toutes.filter((e) => e.date < jour).reverse() },
    ];
  }

  ngOnInit(): void {
    this.diplomes.miens().subscribe({ next: (d) => (this.documents = d), error: (e: Error) => (this.erreur = e.message) });
    this.jurys.mesResultats().subscribe({ next: (r) => (this.resultats = r), error: (e: Error) => (this.erreur = e.message) });
    this.service.mesEpreuves().subscribe({ next: (e) => (this.epreuves = e), error: (e: Error) => (this.erreur = e.message) });
  }
}
