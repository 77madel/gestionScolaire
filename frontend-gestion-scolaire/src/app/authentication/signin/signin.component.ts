import { Component, OnInit } from '@angular/core';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { UntypedFormBuilder, UntypedFormGroup, Validators, FormsModule, ReactiveFormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService, EtapeConnexion } from '@core';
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
  /** Second facteur demandé par une université ; null pour la connexion habituelle. */
  etape: EtapeConnexion | null = null;
  /** Un parent peut recevoir un code sur son téléphone : proposé seulement si les SMS sont branchés. */
  parTelephone = false;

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
      code: [''],
    });
    this.returnUrl = this.route.snapshot.queryParams['returnUrl'] || '';
    this.authService.codeParSmsActif().subscribe({ next: (r) => (this.parTelephone = r.actif), error: () => undefined });
    // Sans connexion, personne ne peut se connecter : la session encore ouverte mène à son espace.
    const session = this.authService.sessionValue;
    if (session && !navigator.onLine) this.router.navigate([destinationParDefautPourRole(session.role)]);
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

    if (this.etape && !this.f['code'].value.trim()) {
      this.error = 'Saisissez le code.';
      return;
    }

    this.loading = true;
    this.authService
      .login(this.f['username'].value, this.f['password'].value, this.etape ? this.f['code'].value.trim() : undefined)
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
          const reponse = err?.cause as HttpErrorResponse | undefined;
          if (reponse?.status === 428) {
            this.demanderCode(reponse.error);
            return;
          }
          // Distingue un compte temporairement verrouillé (cf. TentativeConnexionListener) d'un
          // simple mauvais mot de passe - le message du backend porte déjà la bonne distinction.
          this.error = err?.message || 'Identifiant ou mot de passe incorrect.';
        },
      });
  }

  /** Après un code faux, le QR code et les codes de secours déjà affichés restent à l'écran. */
  private demanderCode(etape: EtapeConnexion): void {
    const suite = this.etape?.etape === etape.etape;
    if (suite) this.error = etape.message;
    if (!suite || etape.qr) this.etape = etape;
    this.f['code'].reset('');
  }

  recommencer(): void {
    this.etape = null;
    this.error = '';
    this.f['code'].reset('');
    this.f['password'].reset('');
  }

  get cleLisible(): string {
    return this.etape?.cle?.match(/.{1,4}/g)?.join(' ') ?? '';
  }

  telechargerCodes(): void {
    const texte = `Codes de secours DoniSo du compte ${this.f['username'].value}\r\nChaque code sert une seule fois.\r\n\r\n${this.etape!.codesSecours!.join('\r\n')}\r\n`;
    const url = URL.createObjectURL(new Blob([texte], { type: 'text/plain;charset=utf-8' }));
    const lien = document.createElement('a');
    lien.href = url;
    lien.download = 'codes-de-secours-doniso.txt';
    lien.click();
    URL.revokeObjectURL(url);
  }
}
