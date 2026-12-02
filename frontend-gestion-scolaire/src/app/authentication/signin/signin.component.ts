import { Component, OnInit } from '@angular/core';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { UntypedFormBuilder, UntypedFormGroup, Validators, FormsModule, ReactiveFormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { AuthService, Role } from '@core';

@Component({
    selector: 'app-signin',
    templateUrl: './signin.component.html',
    styleUrls: ['./signin.component.scss'],
    imports: [
        FormsModule,
        ReactiveFormsModule,
        FeatherModule,
        RouterLink,
    ]
})
export class SigninComponent implements OnInit {
  loginForm!: UntypedFormGroup;
  submitted = false;
  loading = false;
  returnUrl!: string;
  error = '';
  hide = true;

  constructor(
    private formBuilder: UntypedFormBuilder,
    private router: Router,
    private route: ActivatedRoute,
    private authService: AuthService
  ) { }

  ngOnInit() {
    this.loginForm = this.formBuilder.group({
      username: ['', Validators.required],
      password: ['', Validators.required],
      remember: [''],
    });
    this.returnUrl = this.route.snapshot.queryParams['returnUrl'] || '';
  }

  get f() {
    return this.loginForm.controls;
  }

  onSubmit() {
    this.submitted = true;
    this.error = '';

    if (this.loginForm.invalid) {
      this.error = 'Identifiant et mot de passe requis.';
      return;
    }

    this.loading = true;
    this.authService
      .login(this.f['username'].value, this.f['password'].value)
      .subscribe({
        next: () => {
          this.loading = false;
          // Un compte ÉLÈVE/PARENT/ENSEIGNANT n'a pas accès au dashboard d'administration (cf. COM-03) :
          // il est dirigé directement vers son propre espace de consultation.
          const role = this.authService.sessionValue?.role;
          let destinationParDefaut = '/dashboard/main';
          if (role === Role.ELEVE || role === Role.PARENT) destinationParDefaut = '/espace-eleve/emploi-du-temps';
          else if (role === Role.ENSEIGNANT) destinationParDefaut = '/espace-enseignant/tableau-de-bord';
          // Rôle plateforme (hors établissement) : pas de tableau de bord, uniquement établissements/sauvegardes.
          else if (role === Role.SUPER_ADMIN) destinationParDefaut = '/plateforme/etablissements';
          this.router.navigate([this.returnUrl || destinationParDefaut]);
        },
        error: () => {
          this.loading = false;
          this.submitted = false;
          this.error = 'Identifiant ou mot de passe incorrect.';
        },
      });
  }
}
