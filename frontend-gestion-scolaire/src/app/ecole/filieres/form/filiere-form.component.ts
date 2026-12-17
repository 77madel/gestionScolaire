import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FiliereService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-filiere-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './filiere-form.component.html',
})
export class FiliereFormComponent implements OnInit {
  form!: UntypedFormGroup;
  modeEdition = false;
  filiereId: string | null = null;
  enregistrement = false;
  erreur = '';

  constructor(
    private fb: UntypedFormBuilder,
    private filiereService: FiliereService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      libelle: ['', Validators.required],
      code: [''],
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.filiereId = id;
      this.filiereService.findById(id).subscribe({
        next: (filiere) => this.form.patchValue(filiere),
        error: () => (this.erreur = 'Impossible de charger la filière.'),
      });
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

    const operation = this.modeEdition
      ? this.filiereService.update(this.filiereId as string, this.form.value)
      : this.filiereService.create(this.form.value);

    operation.subscribe({
      next: () => {
        Swal.fire({ icon: 'success', title: 'Filière enregistrée', timer: 1500, showConfirmButton: false });
        this.router.navigate(['/ecole/filieres']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
