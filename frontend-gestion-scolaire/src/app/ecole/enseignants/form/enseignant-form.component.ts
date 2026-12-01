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
      // Requis en création uniquement ; conservé (non affiché) en édition.
      matriculeEnseignant: ['', Validators.required],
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
            matriculeEnseignant: enseignant.matriculeEnseignant,
          });
        },
        error: () => (this.erreur = "Impossible de charger le dossier de l'enseignant."),
      });
    }
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const payload = {
      ...this.form.value,
      volumeHoraireMax: this.form.value.volumeHoraireMax || null,
      utilisateurId: null,
    };

    const operation = this.modeEdition
      ? this.enseignantService.update(this.enseignantId as string, payload)
      : this.enseignantService.create(payload);

    operation.subscribe({
      next: () => this.router.navigate(['/ecole/enseignants']),
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
