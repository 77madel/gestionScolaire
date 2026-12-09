import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { AuthService } from '@core';

@Component({
  selector: 'app-forgot',
  templateUrl: './forgot.component.html',
  styleUrls: ['./forgot.component.scss'],
  imports: [CommonModule, RouterLink, ReactiveFormsModule, FeatherModule],
})
export class ForgotComponent {
  form: UntypedFormGroup;
  envoiEnCours = false;
  envoye = false;
  erreur = '';

  constructor(private formBuilder: UntypedFormBuilder, private authService: AuthService) {
    this.form = this.formBuilder.group({
      identifiant: ['', Validators.required],
    });
  }

  onSubmit(): void {
    if (this.form.invalid) {
      return;
    }
    this.envoiEnCours = true;
    this.erreur = '';
    this.authService.demanderReinitialisation(this.form.value.identifiant).subscribe({
      next: () => {
        this.envoiEnCours = false;
        // Message générique affiché dans tous les cas (compte existant ou non) - cf.
        // AuthController.demanderReinitialisation, jamais de distinction côté API.
        this.envoye = true;
      },
      error: () => {
        this.envoiEnCours = false;
        this.erreur = 'Une erreur est survenue, veuillez réessayer plus tard.';
      },
    });
  }
}
