import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { map } from 'rxjs';
import { AuthService, DocumentEcoleDto, DocumentsEcoleService, EleveService, Role, TuteurService } from '@core';

/** Documents délivrés par l'école, à télécharger par la famille ou l'élève. */
@Component({
  selector: 'app-documents-famille',
  imports: [DatePipe, FormsModule],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Documents</h5></li></ul>
      <div class="section-body">
        @if (enfants.length > 1) {
          <select class="form-select champ-arrondi w-auto mb-3" [(ngModel)]="eleveId" (ngModelChange)="charger()" aria-label="Enfant">@for (e of enfants; track e.id) { <option [value]="e.id">{{ e.nom }}</option> }</select>
        }
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (documents) {
          <div class="carte-arrondie">
            @for (d of documents; track d.id) {
              <div class="d-flex flex-wrap align-items-center gap-2 py-2 border-bottom">
                <span class="flex-grow-1"><strong>{{ d.libelle }}</strong><small class="text-muted d-block">{{ d.numero }}, délivré le {{ d.emisLe | date: 'dd/MM/yyyy' }}</small></span>
                <button type="button" class="btn-pill btn-pill--contour" (click)="voir(d)">Voir</button>
              </div>
            } @empty { <p class="text-muted mb-0">Aucun document. Demandez un certificat ou une attestation au secrétariat de l'école.</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class DocumentsFamilleComponent implements OnInit {
  enfants: { id: string; nom: string }[] = [];
  eleveId = '';
  documents: DocumentEcoleDto[] | null = null;
  erreur = '';

  constructor(private service: DocumentsEcoleService, private auth: AuthService, private tuteurs: TuteurService, private eleves: EleveService) {}

  ngOnInit(): void {
    const miens = this.auth.sessionValue?.role === Role.PARENT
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
    this.documents = null;
    const demande = this.eleveId;
    this.service.pourLaFamille(demande).subscribe({ next: (d) => { if (demande === this.eleveId) this.documents = d; }, error: (e: Error) => (this.erreur = e.message) });
  }

  voir(d: DocumentEcoleDto): void {
    this.service.montrerALaFamille(this.eleveId, d);
  }
}
