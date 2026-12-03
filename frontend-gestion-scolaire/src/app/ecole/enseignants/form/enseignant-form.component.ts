import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EnseignantService } from '@core';
import Swal from 'sweetalert2';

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
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.enseignantId = id;
      this.form.get('login')?.clearValidators();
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
      // L'e-mail est le seul canal d'envoi des identifiants générés automatiquement - obligatoire à la création.
      this.form.get('email')?.setValidators([Validators.required, Validators.email]);
    }
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const { login, ...champsEnseignant } = this.form.value;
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
