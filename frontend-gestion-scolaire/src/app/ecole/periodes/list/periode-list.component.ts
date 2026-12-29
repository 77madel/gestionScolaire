import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, FormsModule, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AnneeScolaireDto, AnneeScolaireService, PeriodeDto, PeriodeService, StatutAnneeScolaire } from '@core';
import Swal from 'sweetalert2';
import { JoursSansCoursComponent } from './jours-sans-cours.component';

/** La date de fin doit être postérieure à la date de début, par cohérence avec les années scolaires. */
function datesCoherentesValidator(group: AbstractControl): ValidationErrors | null {
  const dateDebut = group.get('dateDebut')?.value;
  const dateFin = group.get('dateFin')?.value;
  if (dateDebut && dateFin && dateFin <= dateDebut) {
    return { datesIncoherentes: true };
  }
  return null;
}

/**
 * La date limite de saisie des notes ne peut pas précéder le début de la période. Elle peut
 * dépasser la fin de la période (le temps de corriger les copies) ; la borne haute, la fin de
 * l'année scolaire, est contrôlée par le champ (max) et par le serveur.
 */
function dateLimiteDansPeriodeValidator(group: AbstractControl): ValidationErrors | null {
  const dateDebut = group.get('dateDebut')?.value;
  const dateLimite = group.get('dateLimiteSaisieNotes')?.value;
  if (!dateDebut || !dateLimite) return null;
  return dateLimite < dateDebut ? { dateLimiteHorsPeriode: true } : null;
}

/** Gestion des périodes (trimestres/semestres) d'une année scolaire : création, modification et période finale. */
@Component({
  selector: 'app-periode-list',
  standalone: true,
  imports: [JoursSansCoursComponent, CommonModule, FormsModule, ReactiveFormsModule, RouterLink, FeatherModule],
  templateUrl: './periode-list.component.html',
  styleUrls: ['./periode-list.component.scss'],
})
export class PeriodeListComponent implements OnInit {
  annees: AnneeScolaireDto[] = [];
  anneeScolaireId = '';

  periodes: PeriodeDto[] = [];
  chargement = true;
  erreur = '';

  form!: UntypedFormGroup;
  periodeEnEdition: PeriodeDto | null = null;
  enregistrement = false;
  formErreur = '';

  marquageEnCours: string | null = null;
  suppressionEnCours: string | null = null;

  /** Paramétrage de l'établissement : chevauchement des périodes autorisé ou non (refusé par défaut). */
  chevauchementAutorise = false;
  parametrageEnCours = false;

  constructor(
    private fb: UntypedFormBuilder,
    private anneeScolaireService: AnneeScolaireService,
    private periodeService: PeriodeService,
  ) {}

  get anneeSelectionnee(): AnneeScolaireDto | null {
    return this.annees.find((a) => a.id === this.anneeScolaireId) ?? null;
  }

  /** Une période ne peut être créée/modifiée que pour l'année scolaire active - les années archivées sont closes. */
  get anneeEstActive(): boolean {
    return this.anneeSelectionnee?.statut === StatutAnneeScolaire.ACTIVE;
  }

  /** Les dates de la période doivent rester comprises dans celles de l'année scolaire sélectionnée. */
  private datesDansAnneeValidator = (group: AbstractControl): ValidationErrors | null => {
    const annee = this.anneeSelectionnee;
    const dateDebut = group.get('dateDebut')?.value;
    const dateFin = group.get('dateFin')?.value;
    if (!annee || !dateDebut || !dateFin) return null;
    if (dateDebut < annee.dateDebut || dateFin > annee.dateFin) {
      return { datesHorsAnnee: true };
    }
    return null;
  };

  /** Période existante (hors celle en cours de modification) que les dates saisies chevauchent. */
  private chevauchementValidator = (group: AbstractControl): ValidationErrors | null => {
    if (this.chevauchementAutorise) return null;
    const dateDebut = group.get('dateDebut')?.value;
    const dateFin = group.get('dateFin')?.value;
    if (!dateDebut || !dateFin) return null;
    const autre = this.periodes.find(
      (p) => p.id !== this.periodeEnEdition?.id && dateDebut <= p.dateFin && p.dateDebut <= dateFin
    );
    return autre ? { chevauchement: autre.libelle } : null;
  };

  ngOnInit(): void {
    this.periodeService.getParametrage().subscribe({
      next: (p) => {
        this.chevauchementAutorise = p.chevauchementAutorise;
        this.form.updateValueAndValidity();
      },
    });

    this.form = this.fb.group(
      {
        libelle: ['', [Validators.required, Validators.maxLength(30)]],
        dateDebut: ['', Validators.required],
        dateFin: ['', Validators.required],
        dateLimiteSaisieNotes: ['', Validators.required],
      },
      { validators: [datesCoherentesValidator, dateLimiteDansPeriodeValidator, this.datesDansAnneeValidator, this.chevauchementValidator] }
    );

    this.anneeScolaireService.findAll().subscribe({
      next: (annees) => {
        this.annees = annees.sort((a, b) => b.dateDebut.localeCompare(a.dateDebut));
        const active = this.annees.find((a) => a.statut === StatutAnneeScolaire.ACTIVE);
        this.anneeScolaireId = active?.id ?? this.annees[0]?.id ?? '';
        if (this.anneeScolaireId) {
          this.charger();
        } else {
          this.chargement = false;
        }
      },
      error: () => {
        this.erreur = 'Impossible de charger les années scolaires.';
        this.chargement = false;
      },
    });
  }

  changerAnnee(): void {
    this.annulerEdition();
    this.charger();
  }

  charger(): void {
    if (!this.anneeScolaireId) return;
    this.chargement = true;
    this.erreur = '';
    this.periodeService.findByAnneeScolaire(this.anneeScolaireId).subscribe({
      next: (periodes) => {
        this.periodes = periodes.sort((a, b) => a.dateDebut.localeCompare(b.dateDebut));
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les périodes.';
        this.chargement = false;
      },
    });
  }

  modifier(periode: PeriodeDto): void {
    this.periodeEnEdition = periode;
    this.formErreur = '';
    this.form.patchValue(periode);
  }

  annulerEdition(): void {
    this.periodeEnEdition = null;
    this.formErreur = '';
    this.form.reset();
  }

  enregistrer(): void {
    if (!this.periodeEnEdition && !this.anneeEstActive) {
      this.formErreur = 'Une période ne peut être créée que pour l\'année scolaire active.';
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.formErreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.formErreur = '';

    const payload = {
      ...this.form.value,
      anneeScolaireId: this.anneeScolaireId,
      periodeFinale: this.periodeEnEdition?.periodeFinale ?? false,
    };
    const operation = this.periodeEnEdition
      ? this.periodeService.update(this.periodeEnEdition.id, payload)
      : this.periodeService.create(payload);

    operation.subscribe({
      next: () => {
        this.enregistrement = false;
        this.periodeEnEdition = null;
        this.form.reset();
        this.charger();
      },
      error: (err) => {
        this.enregistrement = false;
        this.formErreur = err?.message || "Erreur lors de l'enregistrement.";
      },
    });
  }

  basculerChevauchement(): void {
    const valeur = !this.chevauchementAutorise;
    this.parametrageEnCours = true;
    this.periodeService.modifierParametrage({ chevauchementAutorise: valeur }).subscribe({
      next: (p) => {
        this.chevauchementAutorise = p.chevauchementAutorise;
        this.parametrageEnCours = false;
        this.form.updateValueAndValidity();
      },
      error: (err) => {
        this.parametrageEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "Impossible d'enregistrer le paramétrage." });
      },
    });
  }

  marquerFinale(periode: PeriodeDto): void {
    if (periode.periodeFinale) return;

    Swal.fire({
      icon: 'warning',
      title: `Marquer "${periode.libelle}" comme période finale ?`,
      text: "Son bulletin servira de base à la proposition automatique de décision de fin d'année. L'ancienne période finale sera démarquée.",
      showCancelButton: true,
      confirmButtonText: 'Marquer finale',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.marquageEnCours = periode.id;
      this.periodeService.marquerFinale(periode.id).subscribe({
        next: () => {
          this.marquageEnCours = null;
          this.charger();
        },
        error: (err) => {
          this.marquageEnCours = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'Impossible de marquer cette période comme finale.' });
        },
      });
    });
  }

  supprimer(periode: PeriodeDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer "${periode.libelle}" ?`,
      text: 'Cette action est irréversible.',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#dc3545',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.suppressionEnCours = periode.id;
      this.periodeService.delete(periode.id).subscribe({
        next: () => {
          this.suppressionEnCours = null;
          if (this.periodeEnEdition?.id === periode.id) {
            this.annulerEdition();
          }
          this.charger();
        },
        error: (err) => {
          this.suppressionEnCours = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'Impossible de supprimer cette période.' });
        },
      });
    });
  }
}
