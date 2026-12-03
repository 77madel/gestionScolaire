import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { UtilisateurService, Role } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-utilisateur-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './utilisateur-form.component.html',
})
export class UtilisateurFormComponent implements OnInit {
  form!: UntypedFormGroup;
  enregistrement = false;
  erreur = '';
  readonly Role = Role;

  constructor(
    private fb: UntypedFormBuilder,
    private utilisateurService: UtilisateurService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      prenom: ['', Validators.required],
      login: ['', Validators.required],
      // L'e-mail est le seul canal d'envoi des identifiants générés automatiquement - obligatoire.
      email: ['', [Validators.required, Validators.email]],
      telephone: [''],
      role: [Role.SECRETARIAT, Validators.required],
    });
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const email = this.form.value.email;
    this.utilisateurService.create(this.form.value).subscribe({
      next: () => {
        Swal.fire({
          icon: 'success',
          title: 'Compte créé',
          text: `Un e-mail contenant les identifiants de connexion a été envoyé à ${email}.`,
          timer: 4000,
        });
        this.router.navigate(['/ecole/utilisateurs']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de la création du compte.";
      },
    });
  }
}
