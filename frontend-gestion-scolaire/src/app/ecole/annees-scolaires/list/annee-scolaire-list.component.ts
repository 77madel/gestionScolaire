import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AnneeScolaireDto, AnneeScolaireService, StatutAnneeScolaire } from '@core';
import Swal from 'sweetalert2';

/** La date de fin doit être postérieure à la date de début - cf. contrainte SQL ck_annee_scolaire_dates. */
function datesCoherentesValidator(group: AbstractControl): ValidationErrors | null {
  const dateDebut = group.get('dateDebut')?.value;
  const dateFin = group.get('dateFin')?.value;
  if (dateDebut && dateFin && dateFin <= dateDebut) {
    return { datesIncoherentes: true };
  }
  return null;
}

/** Gestion des années scolaires : création et bascule de l'année active (une seule à la fois). */
@Component({
  selector: 'app-annee-scolaire-list',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, FeatherModule],
  templateUrl: './annee-scolaire-list.component.html',
  styleUrls: ['./annee-scolaire-list.component.scss'],
})
export class AnneeScolaireListComponent implements OnInit {
  readonly StatutAnneeScolaire = StatutAnneeScolaire;

  annees: AnneeScolaireDto[] = [];
  chargement = true;
  erreur = '';

  form!: UntypedFormGroup;
  anneeEnEdition: AnneeScolaireDto | null = null;
  enregistrement = false;
  formErreur = '';

  activationEnCours: string | null = null;

  constructor(
    private fb: UntypedFormBuilder,
    private anneeScolaireService: AnneeScolaireService,
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group(
      {
        libelle: ['', [Validators.required, Validators.maxLength(20)]],
        dateDebut: ['', Validators.required],
        dateFin: ['', Validators.required],
      },
      { validators: datesCoherentesValidator }
    );
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.anneeScolaireService.findAll().subscribe({
      next: (annees) => {
        this.annees = annees.sort((a, b) => b.dateDebut.localeCompare(a.dateDebut));
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les années scolaires.';
        this.chargement = false;
      },
    });
  }

  modifier(annee: AnneeScolaireDto): void {
    this.anneeEnEdition = annee;
    this.formErreur = '';
    this.form.patchValue(annee);
  }

  annulerEdition(): void {
    this.anneeEnEdition = null;
    this.formErreur = '';
    this.form.reset();
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enregistrement = true;
    this.formErreur = '';

    const payload = {
      ...this.form.value,
      statut: this.anneeEnEdition?.statut ?? StatutAnneeScolaire.ARCHIVEE,
    };
    const operation = this.anneeEnEdition
      ? this.anneeScolaireService.update(this.anneeEnEdition.id, payload)
      : this.anneeScolaireService.create(payload);

    operation.subscribe({
      next: () => {
        this.enregistrement = false;
        this.anneeEnEdition = null;
        this.form.reset();
        this.charger();
      },
      error: (err) => {
        this.enregistrement = false;
        this.formErreur = err?.message || "Erreur lors de l'enregistrement.";
      },
    });
  }

  activer(annee: AnneeScolaireDto): void {
    if (annee.statut === StatutAnneeScolaire.ACTIVE) return;

    Swal.fire({
      icon: 'warning',
      title: `Activer "${annee.libelle}" ?`,
      text: "Cette année deviendra l'année active de l'établissement.",
      showCancelButton: true,
      confirmButtonText: 'Activer',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.activationEnCours = annee.id;
      this.anneeScolaireService.activer(annee.id).subscribe({
        next: () => {
          this.activationEnCours = null;
          this.charger();
        },
        error: (err) => {
          this.activationEnCours = null;
          Swal.fire({
            icon: 'error',
            title: 'Erreur',
            text: err?.message || "Impossible d'activer cette année scolaire.",
          });
        },
      });
    });
  }
}
