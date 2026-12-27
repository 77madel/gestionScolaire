import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { ReglageEnqueteDto, questions } from './avis.model';
import { AvisService } from './avis.service';

/** Questionnaire posé aux étudiants : chaque université écrit le sien. */
@Component({
  selector: 'app-reglage-enquetes',
  imports: [FormsModule, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Questionnaire</h5></li>
        <li class="breadcrumb-item"><a routerLink="/universite/avis">Avis des étudiants</a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (reglage; as r) {
          <form #f="ngForm" class="carte-arrondie" (ngSubmit)="enregistrer()">
            <fieldset [disabled]="!scolarite.estDirection">
              <label class="form-label mb-0" for="questions">Phrases à noter, une par ligne *</label>
              <textarea id="questions" name="questions" class="form-control" style="min-height: 220px" [(ngModel)]="texte" required></textarea>
              <p class="text-muted">L'étudiant répond à chaque phrase, de « Pas du tout d'accord » à « Tout à fait d'accord ». Au plus 20 phrases de 200 caractères.</p>
              @if (probleme) { <p class="text-danger">{{ probleme }}</p> }
              <label class="form-label mb-0" for="minimum">Réponses nécessaires pour afficher un résultat *</label>
              <input id="minimum" name="minimum" type="number" class="form-control" style="max-width: 160px" [(ngModel)]="r.minimum" required min="3" max="50" step="1">
              <p class="text-muted">En dessous, un résultat pourrait laisser deviner qui a répondu quoi. 3 au minimum.</p>
              <label class="d-block mb-3"><input type="checkbox" class="form-check-input me-1" name="commentaires" [(ngModel)]="r.commentaires"> L'étudiant peut ajouter un commentaire</label>
            </fieldset>
            @if (scolarite.estDirection) { <button type="submit" class="btn btn-primary" [disabled]="f.invalid || !!probleme || envoi">Enregistrer</button>
              <p class="text-muted mt-2 mb-0">Les enquêtes déjà créées gardent leur questionnaire.</p> }
            @else { <p class="text-muted mb-0">Seule la direction change le questionnaire.</p> }
          </form>
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class ReglageEnquetesComponent implements OnInit {
  reglage: ReglageEnqueteDto | null = null;
  texte = '';
  envoi = false;
  erreur = '';

  constructor(private service: AvisService, readonly scolarite: ScolariteService) {}

  get probleme(): string {
    const liste = questions(this.texte);
    if (!liste.length) return 'Écrivez au moins une phrase.';
    if (liste.length > 20) return `Il y a ${liste.length} phrases : gardez-en 20 au plus.`;
    return liste.some((q) => q.length > 200) ? 'Une phrase dépasse 200 caractères.' : '';
  }

  ngOnInit(): void {
    this.service.reglage().subscribe({ next: (r) => this.montrer(r), error: (e: Error) => (this.erreur = e.message) });
  }

  enregistrer(): void {
    this.envoi = true;
    executer(this.service.regler({ ...this.reglage!, questions: questions(this.texte) }).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.montrer(r);
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }

  private montrer(reglage: ReglageEnqueteDto): void {
    this.reglage = reglage;
    this.texte = reglage.questions.join('\n');
  }
}
