import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { SecondeFeuilleDto, lireNote, virgule } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Feuille du second correcteur : la première note n'y apparaît jamais (EF-EVA-10). */
@Component({
  selector: 'app-seconde-feuille',
  imports: [DatePipe, FormsModule, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Seconde correction</h5></li>
        <li class="breadcrumb-item"><a routerLink="/ecole/evaluations">Mes cours</a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (feuille; as f) {
          <div class="carte-arrondie">
            <h6 class="mb-1">{{ f.epreuve.cours }}, {{ f.epreuve.epreuve }}</h6>
            <p class="text-muted">Le {{ f.epreuve.date | date: 'dd/MM/yyyy' }}, sur {{ virgule(f.epreuve.bareme) }}. Notez sans connaître la première note.
              Laissez vide une copie absente ou non remise.</p>
            @if (f.raison) { <div class="alert alert-info">{{ f.raison }}</div> }
            <form (ngSubmit)="enregistrer()">
              <div class="table-responsive"><table class="table table-universite align-middle">
                <thead><tr><th>Copie</th><th>Note</th></tr></thead>
                <tbody>
                  @for (c of f.copies; track c.reference) {
                    <tr><td>{{ c.nom }}</td>
                      <td>
                        @if (f.raison || c.harmonisee) { {{ virgule(c.valeur) }}@if (c.harmonisee) { <small class="text-muted ms-1">Harmonisée</small> } }
                        @else {
                          <input class="form-control" style="width: 7rem" inputmode="decimal" autocomplete="off" [name]="c.reference" [attr.aria-label]="'Note, ' + c.nom"
                            [class.is-invalid]="lire(textes[c.reference]).erreur" [(ngModel)]="textes[c.reference]">
                          @if (lire(textes[c.reference]).erreur; as e) { <small class="text-danger">{{ e }}</small> }
                        }</td></tr>
                  } @empty { <tr><td colspan="2" class="text-center text-muted py-4">Aucune copie.</td></tr> }
                </tbody>
              </table></div>
              @if (!f.raison) { <button type="submit" class="btn btn-primary" [disabled]="envoi || !modifiees.length || invalide">Enregistrer</button> }
            </form>
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class SecondeFeuilleComponent implements OnInit {
  feuille: SecondeFeuilleDto | null = null;
  textes: Record<string, string> = {};
  envoi = false;
  erreur = '';
  readonly virgule = virgule;
  private readonly id: string;

  constructor(private service: EvaluationsService, route: ActivatedRoute) {
    this.id = route.snapshot.paramMap.get('id') ?? '';
  }

  ngOnInit(): void {
    this.service.secondeFeuille(this.id).subscribe({ next: (f) => this.montrer(f), error: (e: Error) => (this.erreur = e.message) });
  }

  lire(texte: string | undefined): { valeur: number | null; erreur: string } {
    return lireNote(texte ?? '', this.feuille?.epreuve.bareme ?? 20);
  }

  get modifiees(): { reference: string; valeur: number | null }[] {
    return (this.feuille?.copies ?? [])
      .filter((c) => !c.harmonisee && this.lire(this.textes[c.reference]).valeur !== c.valeur)
      .map((c) => ({ reference: c.reference, valeur: this.lire(this.textes[c.reference]).valeur }));
  }

  get invalide(): boolean {
    return Object.values(this.textes).some((t) => !!this.lire(t).erreur);
  }

  enregistrer(): void {
    this.envoi = true;
    this.service.noterSecondeFeuille(this.id, this.modifiees).pipe(finalize(() => (this.envoi = false))).subscribe({
      next: (f) => {
        this.montrer(f);
        Swal.fire({ icon: 'success', title: 'Notes enregistrées', timer: 1500, showConfirmButton: false });
      },
      error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
    });
  }

  private montrer(f: SecondeFeuilleDto): void {
    this.feuille = f;
    this.textes = Object.fromEntries(f.copies.map((c) => [c.reference, virgule(c.valeur)]));
  }
}
