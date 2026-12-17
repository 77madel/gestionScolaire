import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { SalleService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-salle-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './salle-form.component.html',
})
export class SalleFormComponent implements OnInit {
  form!: UntypedFormGroup;
  modeEdition = false;
  salleId: string | null = null;
  enregistrement = false;
  erreur = '';

  constructor(
    private fb: UntypedFormBuilder,
    private salleService: SalleService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      capacite: [30, [Validators.required, Validators.min(1)]],
      typeEquipement: [''],
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.salleId = id;
      this.salleService.findById(id).subscribe({
        next: (salle) => this.form.patchValue(salle),
        error: () => (this.erreur = 'Impossible de charger la salle.'),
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
      ? this.salleService.update(this.salleId as string, this.form.value)
      : this.salleService.create(this.form.value);

    operation.subscribe({
      next: () => {
        Swal.fire({ icon: 'success', title: 'Salle enregistrée', timer: 1500, showConfirmButton: false });
        this.router.navigate(['/ecole/salles']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
