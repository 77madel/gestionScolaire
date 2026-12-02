import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { EtablissementService } from '@core';

/** Inscription d'un nouvel établissement et de son premier compte administrateur (SUPER_ADMIN). */
@Component({
  selector: 'app-etablissement-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './etablissement-form.component.html',
})
export class EtablissementFormComponent {
  form: UntypedFormGroup;
  enregistrement = false;
  erreur = '';

  constructor(
    private fb: UntypedFormBuilder,
    private etablissementService: EtablissementService,
    private router: Router
  ) {
    this.form = this.fb.group({
      nomEtablissement: ['', Validators.required],
      adminNom: ['', Validators.required],
      adminPrenom: ['', Validators.required],
      adminLogin: ['', Validators.required],
      adminMotDePasse: [
        '',
        [
          Validators.required,
          Validators.pattern(/^(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9]).{8,}$/),
        ],
      ],
      adminEmail: ['', [Validators.email]],
      adminTelephone: [''],
    });
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const v = this.form.value;
    this.etablissementService
      .creerAvecAdmin({
        etablissement: { nom: v.nomEtablissement },
        premierAdmin: {
          nom: v.adminNom,
          prenom: v.adminPrenom,
          login: v.adminLogin,
          motDePasse: v.adminMotDePasse,
          email: v.adminEmail || null,
          telephone: v.adminTelephone || null,
        },
      })
      .subscribe({
        next: () => this.router.navigate(['/plateforme/etablissements']),
        error: (err) => {
          this.enregistrement = false;
          this.erreur = err?.message || "Échec de l'inscription de l'établissement.";
        },
      });
  }
}
