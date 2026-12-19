import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CYCLES, Cycle, EtablissementService, LIBELLES_CYCLE, NiveauService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-niveau-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './niveau-form.component.html',
})
export class NiveauFormComponent implements OnInit {
  form!: UntypedFormGroup;
  modeEdition = false;
  niveauId: string | null = null;
  enregistrement = false;
  erreur = '';
  /** Cycles proposés : uniquement ceux du profil de l'établissement. */
  cyclesAutorises: Cycle[] = [];
  readonly libellesCycle = LIBELLES_CYCLE;

  constructor(
    private fb: UntypedFormBuilder,
    private niveauService: NiveauService,
    private etablissementService: EtablissementService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      libelle: ['', Validators.required],
      ordre: [1, [Validators.required, Validators.min(1)]],
      cycle: [null, Validators.required],
    });

    this.etablissementService.profil().subscribe({
      next: (profil) => {
        this.cyclesAutorises = CYCLES.filter((c) => profil.cyclesAutorises.includes(c));
        // Un seul cycle possible (ex. lycée) : présélectionné.
        if (this.cyclesAutorises.length === 1 && !this.form.value.cycle) {
          this.form.patchValue({ cycle: this.cyclesAutorises[0] });
        }
      },
      error: () => (this.erreur = "Impossible de charger le profil de l'établissement."),
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.niveauId = id;
      this.niveauService.findById(id).subscribe({
        next: (niveau) => this.form.patchValue(niveau),
        error: () => (this.erreur = 'Impossible de charger le niveau.'),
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
      ? this.niveauService.update(this.niveauId as string, this.form.value)
      : this.niveauService.create(this.form.value);

    operation.subscribe({
      next: () => {
        Swal.fire({ icon: 'success', title: 'Niveau enregistré', timer: 1500, showConfirmButton: false });
        this.router.navigate(['/ecole/niveaux']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
