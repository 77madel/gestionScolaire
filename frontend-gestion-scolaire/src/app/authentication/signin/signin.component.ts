import { Component, OnInit } from '@angular/core';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { UntypedFormBuilder, UntypedFormGroup, Validators, FormsModule, ReactiveFormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { AuthService } from '@core';
import { destinationParDefautPourRole } from '../../core/utils/role-redirect.util';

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
          // il est dirigé directement vers son propre espace de consultation. Même mapping que
          // RoleGuard, qui rattrape de toute façon un returnUrl pointant vers un espace non autorisé.
          const role = this.authService.sessionValue?.role;
          const destinationParDefaut = role ? destinationParDefautPourRole(role) : '/dashboard/main';
          this.router.navigate([this.returnUrl || destinationParDefaut]);
        },
        error: (err) => {
          this.loading = false;
          this.submitted = false;
          // Distingue un compte temporairement verrouillé (cf. TentativeConnexionListener) d'un
          // simple mauvais mot de passe - le message du backend porte déjà la bonne distinction.
          this.error = err?.message || 'Identifiant ou mot de passe incorrect.';
        },
      });
  }
}
