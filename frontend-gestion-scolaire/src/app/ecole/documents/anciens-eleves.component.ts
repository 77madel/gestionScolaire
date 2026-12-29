import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AncienEleveDto, DocumentsEcoleService, MOTIFS_SORTIE, MotifSortie, Page, executer } from '@core';

/** Élèves partis, même il y a longtemps : leurs documents et leur dossier restent disponibles. */
@Component({
  selector: 'app-anciens-eleves',
  imports: [DatePipe, FormsModule, RouterLink],
  template: `
    <div class="carte-arrondie">
      <form class="d-flex flex-wrap gap-2 mb-3" (ngSubmit)="charger(0)">
        <input class="form-control champ-arrondi flex-grow-1 w-auto" name="recherche" [(ngModel)]="recherche" maxlength="60" placeholder="Nom, prénom ou matricule" aria-label="Ancien élève">
        <select class="form-select champ-arrondi w-auto" name="motif" [(ngModel)]="motif" (ngModelChange)="charger(0)" aria-label="Motif du départ"><option value="">Tous les départs</option>@for (m of motifs; track m) { <option [value]="m">{{ libelles[m] }}</option> }</select>
        <button type="submit" class="btn-pill btn-pill--plein">Rechercher</button>
      </form>
      <div class="table-responsive"><table class="table table-generique align-middle mb-0">
        <thead><tr><th>Élève</th><th>Dernière classe</th><th>Départ</th><th></th></tr></thead>
        <tbody>
          @for (e of page?.content; track e.eleveId) {
            <tr>
              <td>{{ e.nom }} {{ e.prenom }}<small class="d-block text-muted">{{ e.matricule }}, né(e) le {{ e.dateNaissance | date: 'dd/MM/yyyy' }}</small></td>
              <td>{{ e.derniereClasse ?? '-' }}<small class="d-block text-muted">{{ e.derniereAnnee }}</small></td>
              <td>{{ libelles[e.motif] }}<small class="d-block text-muted">le {{ e.dateSortie | date: 'dd/MM/yyyy' }}</small></td>
              <td class="text-end"><a class="btn-pill btn-pill--contour" [routerLink]="[]" [queryParams]="{ onglet: 'delivrer', eleve: e.eleveId }">Documents et dossier</a></td>
            </tr>
          } @empty { <tr><td colspan="4" class="text-center text-muted py-4">{{ page ? 'Aucun ancien élève.' : 'Chargement...' }}</td></tr> }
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
export class AnciensElevesComponent implements OnInit {
  readonly libelles = MOTIFS_SORTIE;
  readonly motifs = Object.keys(MOTIFS_SORTIE) as MotifSortie[];
  recherche = '';
  motif: MotifSortie | '' = '';
  page: Page<AncienEleveDto> | null = null;

  constructor(private service: DocumentsEcoleService) {}

  ngOnInit(): void {
    this.charger(0);
  }

  charger(numero: number): void {
    executer(this.service.anciens(this.recherche.trim(), this.motif, numero), (p) => (this.page = p));
  }
}
