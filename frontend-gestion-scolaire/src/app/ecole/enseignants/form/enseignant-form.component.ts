import { Component, OnInit } from '@angular/core';

import { AbstractControl, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EnseignantService, TYPES_PERSONNEL, TypePersonnel } from '@core';
import Swal from 'sweetalert2';

/** Accepte un numéro vide ou composé de chiffres (espaces/points/tirets tolérés, "+" initial autorisé) - rejette "abc". */
const PATTERN_TELEPHONE = /^$|^\+?[0-9 .-]{8,20}$/;

/** Une date d'embauche future n'a pas de sens : l'enseignant n'est pas encore en poste. */
function dateEmbaucheNonFuture(control: AbstractControl): ValidationErrors | null {
  if (!control.value) return null;
  const saisie = new Date(control.value);
  const aujourdHui = new Date();
  aujourdHui.setHours(23, 59, 59, 999);
  return saisie > aujourdHui ? { dateFuture: true } : null;
}

@Component({
  selector: 'app-enseignant-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './enseignant-form.component.html',
})
export class EnseignantFormComponent implements OnInit {
  readonly libelles = TYPES_PERSONNEL;
  readonly types = Object.keys(TYPES_PERSONNEL) as TypePersonnel[];
  form!: UntypedFormGroup;
  modeEdition = false;
  enseignantId: string | null = null;
  matriculeEnseignant = '';
  enregistrement = false;
  erreur = '';

  constructor(
    private fb: UntypedFormBuilder,
    private enseignantService: EnseignantService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      prenom: ['', Validators.required],
      specialite: [''],
      telephone: ['', Validators.pattern(PATTERN_TELEPHONE)],
      email: [''],
      dateEmbauche: ['', dateEmbaucheNonFuture],
      statut: ['ACTIF', Validators.required],
      volumeHoraireMax: [''],
      diplome: [''],
      typePersonnel: ['PERMANENT'],
      sexe: [null],
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.enseignantId = id;
      this.enseignantService.findById(id).subscribe({
        next: (enseignant) => {
          this.matriculeEnseignant = enseignant.matriculeEnseignant;
          this.form.patchValue({
            nom: enseignant.nom,
            prenom: enseignant.prenom,
            specialite: enseignant.specialite,
            telephone: enseignant.telephone,
            email: enseignant.email,
            dateEmbauche: enseignant.dateEmbauche,
            statut: enseignant.statut,
            volumeHoraireMax: enseignant.volumeHoraireMax ?? '',
            diplome: enseignant.diplome,
            typePersonnel: enseignant.typePersonnel,
            sexe: enseignant.sexe,
          });
        },
        error: () => (this.erreur = "Impossible de charger le dossier de l'enseignant."),
      });
    } else {
      // L'e-mail est le seul canal d'envoi des identifiants générés automatiquement - obligatoire à la création.
      this.form.get('email')?.setValidators([Validators.required, Validators.email]);
    }
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const champsCommuns = {
      ...this.form.value,
      volumeHoraireMax: this.form.value.volumeHoraireMax || null,
      utilisateurId: null,
    };

    const operation = this.modeEdition
      ? this.enseignantService.update(this.enseignantId as string, {
          ...champsCommuns,
          // Généré à la création, non modifiable ici : préservé tel quel.
          matriculeEnseignant: this.matriculeEnseignant,
        })
      : this.enseignantService.creerAvecCompte({
          enseignant: { ...champsCommuns, matriculeEnseignant: '' },
        });

    operation.subscribe({
      next: () => {
        if (!this.modeEdition) {
          Swal.fire({
            icon: 'success',
            title: 'Compte créé',
            text: `Un e-mail contenant les identifiants de connexion a été envoyé à ${champsCommuns.email}.`,
            timer: 4000,
          });
        }
        this.router.navigate(['/ecole/enseignants']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
