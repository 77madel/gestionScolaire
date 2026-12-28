import { Component, OnInit } from '@angular/core';
import { ComptesEtudiantComponent } from '../finances/comptes-etudiant.component';
import { MonCompteDto } from '../finances/finances.model';
import { MonResultatDto } from '../jurys/jurys.model';
import { ResultatsPubliesComponent } from '../jurys/resultats-publies.component';
import { BilanAbsencesComponent } from '../presences/bilan-absences.component';
import { MesAbsencesDto } from '../presences/presences.model';
import { EtudiantSuiviDto, PARTS, PartGarant } from './garants.model';
import { GarantsService } from './garants.service';

/** Espace du garant : seulement ses étudiants, et ce qu'ils acceptent de lui montrer (EF-POR-03). */
@Component({
  selector: 'app-espace-garant',
  imports: [ComptesEtudiantComponent, ResultatsPubliesComponent, BilanAbsencesComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Suivi des études</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (etudiants && etudiants.length > 1) {
          <div class="d-flex flex-wrap gap-2 mb-3">
            @for (e of etudiants; track e.id) {
              <button type="button" [class]="'btn-pill ' + (e === etudiant ? 'btn-pill--plein' : 'btn-pill--contour')" [attr.aria-pressed]="e === etudiant" (click)="suivre(e)">{{ e.prenom }} {{ e.nom }}</button>
            }
          </div>
        }
        @if (etudiant; as e) {
          <div class="carte-arrondie mb-3">
            <h6 class="mb-1">{{ e.prenom }} {{ e.nom }}</h6>
            <div>{{ e.formation ? e.formation + ', année ' + e.niveau + ', ' + e.annee : 'Aucune inscription' }}</div>
            <small class="text-muted">Matricule {{ e.matricule }}</small>
          </div>
          @if (parts.length) {
            <div class="d-flex flex-wrap gap-2 mb-3">
              @for (p of parts; track p.code) {
                <button type="button" [class]="'btn-pill ' + (p.code === part ? 'btn-pill--plein' : 'btn-pill--contour')" [attr.aria-pressed]="p.code === part" (click)="ouvrir(p.code)">{{ p.libelle }}</button>
              }
            </div>
          } @else { <div class="alert alert-info">{{ e.prenom }} ne vous a pas encore autorisé à voir ses résultats, ses paiements ou ses absences. Cet accord se donne depuis l'espace de l'étudiant, ou par écrit à la scolarité.</div> }
          @if (comptes) { <app-comptes-etudiant [comptes]="comptes" (recu)="service.telechargerRecu(e.id, $event.inscriptionId, $event.operation.id, $event.operation.numero)"></app-comptes-etudiant> }
          @if (resultats) {
            <app-resultats-publies [resultats]="resultats"></app-resultats-publies>
            @if (!resultats.length) { <div class="carte-arrondie text-muted">Les résultats seront affichés ici après la décision du jury.</div> }
          }
          @if (absences) { <app-bilan-absences [donnees]="absences"></app-bilan-absences> }
          @if (charge) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        } @else if (etudiants) { <div class="carte-arrondie">Votre compte n'est relié à aucun étudiant. Adressez-vous à la scolarité.</div> }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class EspaceGarantComponent implements OnInit {
  etudiants: EtudiantSuiviDto[] | null = null;
  etudiant: EtudiantSuiviDto | null = null;
  part: PartGarant | null = null;
  comptes: MonCompteDto[] | null = null;
  resultats: MonResultatDto[] | null = null;
  absences: MesAbsencesDto | null = null;
  charge = false;
  erreur = '';

  constructor(readonly service: GarantsService) {}

  /** Une partie qui n'est pas autorisée n'est pas montrée. */
  get parts(): typeof PARTS {
    return PARTS.filter((p) => this.etudiant?.visible[p.code]);
  }

  ngOnInit(): void {
    this.service.suivis().subscribe({
      next: (e) => {
        this.etudiants = e;
        if (e.length) this.suivre(e[0]);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  suivre(etudiant: EtudiantSuiviDto): void {
    this.etudiant = etudiant;
    this.vider();
    const garde = this.parts.find((p) => p.code === this.part) ?? this.parts[0];
    this.part = null;
    if (garde) this.ouvrir(garde.code);
  }

  ouvrir(part: PartGarant): void {
    const etudiant = this.etudiant!;
    this.vider();
    this.part = part;
    this.charge = true;
    // Une réponse arrivée après un changement d'étudiant ou de partie est ignorée.
    const recevoir = (garder: () => void) => {
      if (this.etudiant === etudiant && this.part === part) {
        this.charge = false;
        garder();
      }
    };
    const error = (e: Error) => recevoir(() => (this.erreur = e.message));
    if (part === 'paiements') this.service.paiements(etudiant.id).subscribe({ next: (c) => recevoir(() => (this.comptes = c)), error });
    else if (part === 'resultats') this.service.resultats(etudiant.id).subscribe({ next: (r) => recevoir(() => (this.resultats = r)), error });
    else this.service.absences(etudiant.id).subscribe({ next: (a) => recevoir(() => (this.absences = a)), error });
  }

  private vider(): void {
    this.comptes = null;
    this.resultats = null;
    this.absences = null;
    this.charge = false;
    this.erreur = '';
  }
}
