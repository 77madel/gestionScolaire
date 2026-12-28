import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { EtablissementService, LIBELLES_PROFIL, PROFILS } from '@core';
import Swal from 'sweetalert2';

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
  readonly profils = PROFILS;
  readonly libellesProfil = LIBELLES_PROFIL;

  constructor(
    private fb: UntypedFormBuilder,
    private etablissementService: EtablissementService,
    private router: Router
  ) {
    this.form = this.fb.group({
      nomEtablissement: ['', Validators.required],
      // Choix obligatoire : il détermine les niveaux, règles de calcul et modules de l'établissement.
      profil: [null, Validators.required],
      adminNom: ['', Validators.required],
      adminPrenom: ['', Validators.required],
      adminLogin: ['', Validators.required],
      // L'e-mail est le seul canal d'envoi des identifiants générés automatiquement - obligatoire.
      adminEmail: ['', [Validators.required, Validators.email]],
      adminTelephone: [''],
    });
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const v = this.form.value;
    this.etablissementService
      .creerAvecAdmin({
        etablissement: { nom: v.nomEtablissement },
        profil: v.profil,
        premierAdmin: {
          nom: v.adminNom,
          prenom: v.adminPrenom,
          login: v.adminLogin,
          email: v.adminEmail,
          telephone: v.adminTelephone || null,
        },
      })
      .subscribe({
        next: () => {
          Swal.fire({
            icon: 'success',
            title: 'Établissement créé',
            text: `Un e-mail contenant les identifiants de connexion a été envoyé à ${v.adminEmail}.`,
            timer: 4000,
          });
          this.router.navigate(['/plateforme/etablissements']);
        },
        error: (err) => {
          this.enregistrement = false;
          this.erreur = err?.message || "Échec de l'inscription de l'établissement.";
        },
      });
  }
}
