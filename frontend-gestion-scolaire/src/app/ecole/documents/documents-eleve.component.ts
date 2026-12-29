import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { switchMap } from 'rxjs';
import { AnneeScolaireDto, AnneeScolaireService, AuthService, DOCUMENTS_ECOLE, DocumentEcoleDto, DocumentsEcoleService, Role, StatutAnneeScolaire, TypeDocumentEcole, demanderTexte, executer } from '@core';

/** Délivrer un document à un élève, réimprimer les anciens, et sortir son dossier complet. */
@Component({
  selector: 'app-documents-eleve',
  imports: [DatePipe, FormsModule],
  template: `
    <div class="d-flex flex-wrap align-items-end gap-2 mb-3">
      <div>
        <label class="form-label" for="type">Document</label>
        <select id="type" class="form-select champ-arrondi" [(ngModel)]="type">@for (t of types; track t) { <option [value]="t">{{ libelles[t] }}</option> }</select>
      </div>
      <div>
        <label class="form-label" for="annee">Année</label>
        <select id="annee" class="form-select champ-arrondi" [(ngModel)]="anneeId">@for (a of annees; track a.id) { <option [value]="a.id">{{ a.libelle }}</option> }</select>
      </div>
      <button type="button" class="btn-pill btn-pill--plein" [disabled]="occupe || !anneeId" (click)="delivrer()">Délivrer</button>
      <button type="button" class="btn-pill btn-pill--contour ms-auto" [disabled]="occupe" (click)="exporter()" title="Fiche, bulletins, documents et pièces, dans un seul fichier">Télécharger tout le dossier</button>
    </div>
    <div class="table-responsive"><table class="table table-generique align-middle mb-0">
      <thead><tr><th>Document</th><th>Numéro</th><th>Délivré</th><th></th></tr></thead>
      <tbody>
        @for (d of documents; track d.id) {
          <tr>
            <td>{{ d.libelle }} @if (d.annuleLe) { <span class="badge-statut badge-statut--rouge" [title]="d.annuleMotif ?? ''">Annulé</span> }</td>
            <td>{{ d.numero }}</td>
            <td>le {{ d.emisLe | date: 'dd/MM/yyyy' }}<small class="d-block text-muted">par {{ d.emisPar ?? '-' }}</small></td>
            <td class="text-end text-nowrap">
              <button type="button" class="btn-pill btn-pill--contour" (click)="voir(d)">{{ d.impressions ? 'Duplicata' : 'Imprimer' }}</button>
              @if (direction && !d.annuleLe) { <button type="button" class="btn-pill btn-pill--contour ms-1" (click)="annuler(d)">Annuler</button> }
            </td>
          </tr>
        } @empty { <tr><td colspan="4" class="text-center text-muted py-4">Aucun document délivré.</td></tr> }
      </tbody>
    </table></div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class DocumentsEleveComponent implements OnChanges {
  @Input({ required: true }) eleve!: { id: string; matricule: string };
  readonly libelles = DOCUMENTS_ECOLE;
  readonly types = (Object.keys(DOCUMENTS_ECOLE) as TypeDocumentEcole[]).filter((t) => t !== 'LISTE_CLASSE');
  type: TypeDocumentEcole = 'CERTIFICAT_SCOLARITE';
  annees: AnneeScolaireDto[] = [];
  anneeId = '';
  documents: DocumentEcoleDto[] = [];
  occupe = false;
  readonly direction: boolean;

  constructor(private service: DocumentsEcoleService, private anneesService: AnneeScolaireService, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnChanges(): void {
    if (!this.annees.length) {
      executer(this.anneesService.findAll(), (a) => {
        this.annees = a.sort((x, y) => y.dateDebut.localeCompare(x.dateDebut));
        this.anneeId = (a.find((x) => x.statut === StatutAnneeScolaire.ACTIVE) ?? a[0])?.id ?? '';
      });
    }
    this.charger();
  }

  delivrer(): void {
    this.occupe = true;
    executer(this.service.delivrer({ type: this.type, eleveId: this.eleve.id, anneeScolaireId: this.anneeId }), (d) => {
      this.occupe = false;
      this.voir(d);
    }, () => (this.occupe = false));
  }

  voir(d: DocumentEcoleDto): void {
    this.service.montrer(d, () => this.charger());
  }

  annuler(d: DocumentEcoleDto): void {
    executer(demanderTexte(`Annuler ${d.numero} ?`, 'Annuler le document', 255, 'Motif').pipe(switchMap((motif) => this.service.annuler(d.id, motif))), () => this.charger());
  }

  exporter(): void {
    this.occupe = true;
    executer(this.service.dossier(this.eleve.id), (b) => {
      this.occupe = false;
      const lien = document.createElement('a');
      lien.href = URL.createObjectURL(b);
      lien.download = `dossier-${this.eleve.matricule}.zip`;
      lien.click();
      setTimeout(() => URL.revokeObjectURL(lien.href), 1000);
    }, () => (this.occupe = false));
  }

  private charger(): void {
    executer(this.service.deLEleve(this.eleve.id), (d) => (this.documents = d));
  }
}
