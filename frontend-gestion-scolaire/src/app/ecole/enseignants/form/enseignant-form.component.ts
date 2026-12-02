import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EnseignantService } from '@core';

@Component({
  selector: 'app-enseignant-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './enseignant-form.component.html',
})
export class EnseignantFormComponent implements OnInit {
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
      telephone: [''],
      email: [''],
      dateEmbauche: [''],
      statut: ['ACTIF', Validators.required],
      volumeHoraireMax: [''],
      // Compte de connexion : saisi uniquement à la création (cf. creerAvecCompte), jamais modifiable ici.
      login: [''],
      motDePasse: [''],
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.enseignantId = id;
      this.form.get('login')?.clearValidators();
      this.form.get('motDePasse')?.clearValidators();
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
          });
        },
        error: () => (this.erreur = "Impossible de charger le dossier de l'enseignant."),
      });
    } else {
      this.form.get('login')?.setValidators([Validators.required]);
      this.form.get('motDePasse')?.setValidators([
        Validators.required,
        Validators.pattern(/^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,}$/),
      ]);
    }
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const { login, motDePasse, ...champsEnseignant } = this.form.value;
    const champsCommuns = {
      ...champsEnseignant,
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
          login,
          motDePasse,
        });

    operation.subscribe({
      next: () => this.router.navigate(['/ecole/enseignants']),
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
