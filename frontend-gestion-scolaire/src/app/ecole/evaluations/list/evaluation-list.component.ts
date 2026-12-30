import { Component, OnInit } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AnneeScolaireService,
  AuthService,
  ClasseDto,
  ClasseService,
  DroitsEcoleService,
  EvaluationDto,
  EvaluationService,
  MatiereDto,
  MatiereService,
  PeriodeDto,
  PeriodeService,
  Role,
  SiDroitEcoleDirective,
  TypeEvaluation,
} from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-evaluation-list',
  standalone: true,
  imports: [SiDroitEcoleDirective, FormsModule, RouterLink, FeatherModule],
  templateUrl: './evaluation-list.component.html',
  styleUrls: ['./evaluation-list.component.scss'],
})
export class EvaluationListComponent implements OnInit {
  classes: ClasseDto[] = [];
  periodes: PeriodeDto[] = [];
  matieres: MatiereDto[] = [];
  evaluations: EvaluationDto[] = [];

  classeId = '';
  periodeId = '';
  chargementFiltres = true;
  chargementEvaluations = false;
  erreur = '';

  /** Dérogation de date limite : réservée à la direction - cf. NOT-05. */
  estDirection = false;

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private periodeService: PeriodeService,
    private matiereService: MatiereService,
    private evaluationService: EvaluationService,
    private authService: AuthService,
    private droits: DroitsEcoleService
  ) {}

  ngOnInit(): void {
    const session = this.authService.sessionValue;
    this.estDirection = session?.role !== Role.ENSEIGNANT && this.droits.peut('NOTES_GERER');

    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
          next: (page) => (this.classes = page.content),
        });
        this.periodeService.findByAnneeScolaire(annee.id).subscribe({
          next: (p) => {
            this.periodes = p;
            this.chargementFiltres = false;
          },
        });
      },
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargementFiltres = false;
      },
    });
  }

  charger(): void {
    if (!this.classeId || !this.periodeId) {
      this.evaluations = [];
      return;
    }
    this.chargementEvaluations = true;
    this.evaluationService.findByClasseEtPeriode(this.classeId, this.periodeId).subscribe({
      next: (e) => {
        this.evaluations = e;
        this.chargementEvaluations = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les évaluations.';
        this.chargementEvaluations = false;
      },
    });
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '-';
  }

  libelleType(type: TypeEvaluation): string {
    switch (type) {
      case TypeEvaluation.DEVOIR: return 'Devoir';
      case TypeEvaluation.INTERROGATION: return 'Interrogation';
      case TypeEvaluation.COMPOSITION: return 'Composition';
      case TypeEvaluation.EXAMEN: return 'Examen';
      default: return type;
    }
  }

  /** Dérogation exceptionnelle de date limite de saisie pour cette évaluation précise - cf. NOT-05. */
  accorderDerogation(evaluation: EvaluationDto): void {
    const saisiParId = this.authService.sessionValue?.userId;
    if (!saisiParId) {
      Swal.fire({ icon: 'error', title: 'Erreur', text: 'Session expirée, veuillez vous reconnecter.' });
      return;
    }
    Swal.fire({
      title: 'Déverrouillage exceptionnel de la saisie',
      html:
        '<label class="form-label d-block text-start">Nouvelle date limite</label>' +
        `<input id="swal-derogation-date" type="date" class="swal2-input" value="${evaluation.dateLimiteDerogation ?? ''}">` +
        '<label class="form-label d-block text-start mt-2">Motif (facultatif)</label>' +
        '<input id="swal-derogation-motif" class="swal2-input" placeholder="Ex. panne électrique le jour du devoir...">',
      showCancelButton: true,
      confirmButtonText: 'Déverrouiller',
      cancelButtonText: 'Annuler',
      preConfirm: () => {
        const date = (document.getElementById('swal-derogation-date') as HTMLInputElement).value;
        if (!date) {
          Swal.showValidationMessage('La nouvelle date limite est requise.');
          return false;
        }
        return {
          date,
          motif: (document.getElementById('swal-derogation-motif') as HTMLInputElement).value,
        };
      },
    }).then((result) => {
      if (!result.isConfirmed || !result.value) return;
      this.evaluationService.accorderDerogation(evaluation.id, result.value.date, saisiParId, result.value.motif || undefined).subscribe({
        next: () => {
          Swal.fire({ icon: 'success', title: 'Dérogation accordée', timer: 1500, showConfirmButton: false });
          this.charger();
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "Échec de l'octroi de la dérogation." }),
      });
    });
  }

  supprimer(evaluation: EvaluationDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer cette évaluation ?',
      text: 'Les notes associées seront également supprimées.',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.evaluationService.delete(evaluation.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
