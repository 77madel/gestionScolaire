import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import {
  AbstractControl,
  ReactiveFormsModule,
  UntypedFormBuilder,
  UntypedFormGroup,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { AuthService } from '@core';

function motsDePasseIdentiquesValidator(control: AbstractControl): ValidationErrors | null {
  const motDePasse = control.get('nouveauMotDePasse')?.value;
  const confirmation = control.get('confirmation')?.value;
  return motDePasse === confirmation ? null : { motsDePasseDifferents: true };
}

@Component({
  selector: 'app-reset',
  templateUrl: './reset.component.html',
  styleUrls: ['./reset.component.scss'],
  imports: [CommonModule, RouterLink, ReactiveFormsModule, FeatherModule],
})
export class ResetComponent implements OnInit {
  form!: UntypedFormGroup;
  token: string | null = null;
  /** Lien d'activation reçu à la création du compte (étape 7) : même page, autre texte. */
  activation = false;
  envoiEnCours = false;
  reussite = false;
  erreur = '';

  constructor(
    private formBuilder: UntypedFormBuilder,
    private route: ActivatedRoute,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    this.token = this.route.snapshot.queryParams['token'] || null;
    this.activation = this.route.snapshot.queryParams['activation'] === '1';
    this.form = this.formBuilder.group(
      {
        nouveauMotDePasse: ['', [Validators.required, Validators.minLength(8)]],
        confirmation: ['', Validators.required],
      },
      { validators: motsDePasseIdentiquesValidator }
    );
  }

  onSubmit(): void {
    if (!this.token || this.form.invalid) {
      return;
    }
    this.envoiEnCours = true;
    this.erreur = '';
    this.authService.reinitialiserMotDePasse(this.token, this.form.value.nouveauMotDePasse).subscribe({
      next: () => {
        this.envoiEnCours = false;
        this.reussite = true;
      },
      error: (err) => {
        this.envoiEnCours = false;
        this.erreur = err?.message || 'Ce lien est invalide ou a expiré.';
      },
    });
  }
}
