import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { switchMap } from 'rxjs';
import { AuthService, DOCUMENTS_ECOLE, DocumentEcoleDto, DocumentsEcoleService, Page, Role, TypeDocumentEcole, demanderTexte, executer } from '@core';

/** Tout ce que l'école a délivré, numéro par numéro. */
@Component({
  selector: 'app-registre-documents',
  imports: [DatePipe, FormsModule],
  template: `
    <div class="carte-arrondie">
      <form class="d-flex flex-wrap gap-2 mb-3" (ngSubmit)="charger(0)">
        <input class="form-control champ-arrondi flex-grow-1 w-auto" name="recherche" [(ngModel)]="recherche" maxlength="60" placeholder="Nom, classe ou numéro" aria-label="Rechercher">
        <select class="form-select champ-arrondi w-auto" name="type" [(ngModel)]="type" (ngModelChange)="charger(0)" aria-label="Type"><option value="">Tous les documents</option>@for (t of types; track t) { <option [value]="t">{{ libelles[t] }}</option> }</select>
        <button type="submit" class="btn-pill btn-pill--contour">Rechercher</button>
      </form>
      <div class="table-responsive"><table class="table table-generique align-middle mb-0">
        <thead><tr><th>Numéro</th><th>Document</th><th>Pour</th><th>Délivré</th><th></th></tr></thead>
        <tbody>
          @for (d of page?.content; track d.id) {
            <tr>
              <td>{{ d.numero }}</td>
              <td>{{ d.libelle }} @if (d.annuleLe) { <span class="badge-statut badge-statut--rouge">Annulé</span> <small class="d-block text-muted">{{ d.annuleMotif }}, par {{ d.annulePar }}</small> }</td>
              <td>{{ d.objet }}</td>
              <td>le {{ d.emisLe | date: 'dd/MM/yyyy' }}<small class="d-block text-muted">par {{ d.emisPar ?? '-' }}</small></td>
              <td class="text-end text-nowrap">
                <button type="button" class="btn-pill btn-pill--contour" (click)="voir(d)">{{ d.impressions ? 'Duplicata' : 'Imprimer' }}</button>
                @if (direction && !d.annuleLe) { <button type="button" class="btn-pill btn-pill--contour ms-1" (click)="annuler(d)">Annuler</button> }
              </td>
            </tr>
          } @empty { <tr><td colspan="5" class="text-center text-muted py-4">{{ page ? 'Aucun document.' : 'Chargement...' }}</td></tr> }
        </tbody>
      </table></div>
      @if (page && page.totalPages > 1) {
        <div class="d-flex align-items-center justify-content-end gap-2 mt-3">
          <button type="button" class="btn-pill btn-pill--contour" [disabled]="page.number === 0" (click)="charger(page.number - 1)">Précédent</button>
          <span class="text-muted small">Page {{ page.number + 1 }} sur {{ page.totalPages }}</span>
          <button type="button" class="btn-pill btn-pill--contour" [disabled]="page.number + 1 >= page.totalPages" (click)="charger(page.number + 1)">Suivant</button>
        </div>
      }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class RegistreDocumentsComponent implements OnInit {
  readonly libelles = DOCUMENTS_ECOLE;
  readonly types = Object.keys(DOCUMENTS_ECOLE) as TypeDocumentEcole[];
  readonly direction: boolean;
  recherche = '';
  type: TypeDocumentEcole | '' = '';
  page: Page<DocumentEcoleDto> | null = null;

  constructor(private service: DocumentsEcoleService, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    this.charger(0);
  }

  charger(numero: number): void {
    executer(this.service.registre(this.recherche.trim(), this.type, numero), (p) => (this.page = p));
  }

  voir(d: DocumentEcoleDto): void {
    this.service.montrer(d, () => this.charger(this.page?.number ?? 0));
  }

  annuler(d: DocumentEcoleDto): void {
    executer(demanderTexte(`Annuler ${d.numero} ?`, 'Annuler le document', 255, 'Motif').pipe(switchMap((motif) => this.service.annuler(d.id, motif))), () => this.charger(this.page?.number ?? 0));
  }
}
