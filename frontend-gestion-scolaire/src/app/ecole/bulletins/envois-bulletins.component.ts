import { DatePipe } from '@angular/common';
import { Component, Input, OnInit } from '@angular/core';
import { finalize } from 'rxjs';
import { BulletinsEcoleService, EnvoiBulletinDto, SUIVIS_BULLETIN, SuiviBulletin, confirmer, executer } from '@core';
import Swal from 'sweetalert2';

const A_REFAIRE: SuiviBulletin[] = ['ECHEC', 'SANS_ADRESSE'];

/** Qui a reçu, ouvert ou confirmé le bulletin ; les autres sont relancés ou viennent le prendre. */
@Component({
  selector: 'app-envois-bulletins',
  imports: [DatePipe],
  template: `
    <div class="carte-arrondie">
      @if (envois; as es) {
        <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
          <span class="me-auto">{{ compter('CONFIRME', 'PAPIER') }} reçu{{ compter('CONFIRME', 'PAPIER') > 1 ? 's' : '' }} avec confirmation, {{ compter('ECHEC', 'SANS_ADRESSE') }} pas arrivé{{ compter('ECHEC', 'SANS_ADRESSE') > 1 ? 's' : '' }}.</span>
          @if (aRelancer) { <button type="button" class="btn-pill btn-pill--plein" [disabled]="occupe" (click)="relancer()">Prévenir ceux qui manquent</button> }
          <button type="button" class="btn-pill btn-pill--contour" (click)="liste()">Liste à signer</button>
        </div>
        <div class="table-responsive">
          <table class="table table-generique align-middle mb-0">
            <thead><tr><th>Élève</th><th>Responsable</th><th>Suivi</th><th class="text-end">Actions</th></tr></thead>
            <tbody>
              @for (e of es; track e.bulletinId + e.tuteurId) {
                <tr>
                  <td><strong>{{ e.eleve }}</strong></td>
                  <td>{{ e.responsable ?? 'Aucun' }}<small class="d-block text-muted">{{ e.telephone }}</small></td>
                  <td><span class="badge-statut badge-statut--{{ suivis[e.suivi].couleur }}">{{ suivis[e.suivi].libelle }}</span>
                    @if (e.le) { <small class="d-block text-muted">le {{ e.le | date: "dd/MM 'à' HH:mm" }}</small> } @if (e.erreur) { <small class="d-block text-muted">{{ e.erreur }}</small> }</td>
                  <td class="text-end">@if (e.tuteurId && !['RETENU', 'PAPIER', 'CONFIRME'].includes(e.suivi)) { <button type="button" class="btn-pill btn-pill--contour" [disabled]="occupe" (click)="papier(e)">Remis sur papier</button> }</td>
                </tr>
              } @empty { <tr><td colspan="4" class="text-center text-muted py-4">Aucun bulletin publié.</td></tr> }
            </tbody>
          </table>
        </div>
      } @else if (erreur) { <div class="alert alert-danger mb-0">{{ erreur }}</div> } @else { <span class="spinner-border spinner-border-sm" role="status"></span> }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class EnvoisBulletinsComponent implements OnInit {
  @Input({ required: true }) classeId!: string;
  @Input({ required: true }) periodeId!: string;
  @Input({ required: true }) classe!: string;
  readonly suivis = SUIVIS_BULLETIN;
  envois: EnvoiBulletinDto[] | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: BulletinsEcoleService) {}

  ngOnInit(): void {
    // Ceux dont il faut s'occuper d'abord.
    const rang = (e: EnvoiBulletinDto): number => (A_REFAIRE.includes(e.suivi) ? 0 : 1);
    this.service.envois(this.classeId, this.periodeId).subscribe({ next: (e) => (this.envois = [...e].sort((a, b) => rang(a) - rang(b))), error: (e: Error) => (this.erreur = e.message) });
  }

  compter(...suivis: SuiviBulletin[]): number {
    return this.envois?.filter((e) => suivis.includes(e.suivi)).length ?? 0;
  }

  get aRelancer(): boolean {
    return !!this.envois?.some((e) => e.tuteurId && A_REFAIRE.includes(e.suivi));
  }

  relancer(): void {
    this.occupe = true;
    executer(this.service.relancer(this.classeId, this.periodeId).pipe(finalize(() => (this.occupe = false))), (r) => {
      Swal.fire({ icon: 'success', title: `${r.nombre} message${r.nombre > 1 ? 's partent' : ' part'}`, timer: 1500, showConfirmButton: false });
      this.ngOnInit();
    });
  }

  liste(): void {
    this.service.emargement(this.classeId, this.periodeId, this.classe);
  }

  papier(e: EnvoiBulletinDto): void {
    confirmer(`${e.responsable} a pris le bulletin de ${e.eleve} ?`, 'Oui').subscribe(() => {
      this.occupe = true;
      executer(this.service.remisSurPapier([e.bulletinId]).pipe(finalize(() => (this.occupe = false))), () => this.ngOnInit());
    });
  }
}
