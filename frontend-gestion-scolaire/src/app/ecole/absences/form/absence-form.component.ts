import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AbsenceService, AuthService, EleveService, EleveDto, TypeAbsence, TypeMotifAbsence } from '@core';

@Component({
  selector: 'app-absence-form',
  standalone: true,
  imports: [CommonModule, FormsModule, ReactiveFormsModule, RouterLink],
  templateUrl: './absence-form.component.html',
})
export class AbsenceFormComponent implements OnInit {
  form!: UntypedFormGroup;
  enregistrement = false;
  erreur = '';
  readonly TypeAbsence = TypeAbsence;
  readonly TypeMotifAbsence = TypeMotifAbsence;

  absenceId: string | null = null;
  get modeEdition(): boolean {
    return !!this.absenceId;
  }

  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  eleveSelectionne: EleveDto | null = null;
  rechercheEnCours = false;
  chargement = false;

  constructor(
    private fb: UntypedFormBuilder,
    private eleveService: EleveService,
    private absenceService: AbsenceService,
    private authService: AuthService,
    private router: Router,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      date: [new Date().toISOString().substring(0, 10), Validators.required],
      type: [TypeAbsence.ABSENCE, Validators.required],
      typeMotif: [''],
      motif: [''],
    });

    this.absenceId = this.route.snapshot.paramMap.get('id');
    if (this.absenceId) {
      this.chargement = true;
      this.absenceService.findById(this.absenceId).subscribe({
        next: (absence) => {
          this.form.patchValue({ date: absence.date, type: absence.type, typeMotif: absence.typeMotif || '', motif: absence.motif || '' });
          if (absence.eleveId) {
            this.eleveService.findById(absence.eleveId).subscribe({
              next: (eleve) => {
                this.eleveSelectionne = eleve;
                this.chargement = false;
              },
              error: () => (this.chargement = false),
            });
          } else {
            this.chargement = false;
          }
        },
        error: () => {
          this.erreur = "Impossible de charger l'absence à corriger.";
          this.chargement = false;
        },
      });
    }
  }

  rechercherEleve(): void {
    if (!this.rechercheEleve.trim()) {
      this.resultatsEleves = [];
      return;
    }
    this.rechercheEnCours = true;
    this.eleveService.findAll({ q: this.rechercheEleve, size: 10 }).subscribe({
      next: (page) => {
        this.resultatsEleves = page.content;
        this.rechercheEnCours = false;
      },
      error: () => (this.rechercheEnCours = false),
    });
  }

  selectionnerEleve(eleve: EleveDto): void {
    this.eleveSelectionne = eleve;
    this.resultatsEleves = [];
    this.rechercheEleve = '';
  }

  changerEleve(): void {
    this.eleveSelectionne = null;
  }

  enregistrer(): void {
    if (!this.eleveSelectionne) {
      this.erreur = 'Veuillez sélectionner un élève.';
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    if (this.modeEdition) {
      this.corriger();
      return;
    }

    const saisiParId = this.authService.sessionValue?.userId;
    if (!saisiParId) {
      this.erreur = 'Session expirée, veuillez vous reconnecter.';
      return;
    }

    this.enregistrement = true;
    this.erreur = '';

    this.absenceService
      .enregistrer({
        eleveId: this.eleveSelectionne.id,
        date: this.form.value.date,
        type: this.form.value.type,
        motif: this.form.value.motif || undefined,
        saisiParId,
      })
      .subscribe({
        next: () => this.router.navigate(['/ecole/absences']),
        error: (err) => {
          this.enregistrement = false;
          this.erreur = err?.message || "Échec de l'enregistrement.";
        },
      });
  }

  private corriger(): void {
    if (!this.absenceId) return;
    this.enregistrement = true;
    this.erreur = '';

    this.absenceService
      .modifier(this.absenceId, {
        date: this.form.value.date,
        type: this.form.value.type,
        typeMotif: this.form.value.typeMotif || undefined,
        motif: this.form.value.motif || undefined,
      })
      .subscribe({
        next: () => this.router.navigate(['/ecole/absences']),
        error: (err) => {
          this.enregistrement = false;
          this.erreur = err?.message || 'Échec de la correction.';
        },
      });
  }
}
