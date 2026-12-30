import { Component, OnInit } from '@angular/core';

import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ProfilService, RoleCree, UtilisateurService, UtilisateurDto, Role, SiModuleDirective } from '@core';
import { forkJoin } from 'rxjs';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-utilisateur-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, SiModuleDirective],
  templateUrl: './utilisateur-form.component.html',
})
export class UtilisateurFormComponent implements OnInit {
  form!: UntypedFormGroup;
  enregistrement = false;
  chargement = false;
  erreur = '';
  readonly Role = Role;
  rolesCrees: RoleCree[] = [];
  readonly aujourdHui = new Date().toLocaleDateString('en-CA');

  /** Mode édition - active quand la route contient un :id (cf. route "editer/:id"). */
  estModification = false;
  private utilisateurId: string | null = null;
  private utilisateurOriginal?: UtilisateurDto;

  constructor(
    private fb: UntypedFormBuilder,
    private utilisateurService: UtilisateurService,
    readonly profilService: ProfilService,
    private router: Router,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      prenom: ['', Validators.required],
      login: ['', Validators.required],
      // Les identifiants partent par e-mail ; dans une école, le téléphone peut le remplacer.
      email: ['', [Validators.required, Validators.email]],
      telephone: [''],
      role: [Role.SECRETARIAT, Validators.required],
      finAcces: [''],
    });
    this.profilService.charger().subscribe(() => {
      if (this.profilService.moduleActif('LMD')) return;
      const email = this.form.get('email')!;
      email.setValidators([(c) => (c.value || this.form.get('telephone')!.value ? null : { required: true }), Validators.email]);
      this.form.get('telephone')!.valueChanges.subscribe(() => email.updateValueAndValidity());
      email.updateValueAndValidity();
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.estModification = true;
      this.utilisateurId = id;
      this.form.get('login')?.clearValidators();
      this.form.get('login')?.updateValueAndValidity();
      this.chargement = true;
      forkJoin([this.utilisateurService.findById(id), this.utilisateurService.rolesCrees()]).subscribe({
        next: ([utilisateur, roles]) => {
          this.rolesCrees = roles;
          this.utilisateurOriginal = utilisateur;
          this.form.patchValue({
            nom: utilisateur.nom,
            prenom: utilisateur.prenom,
            login: utilisateur.login,
            email: utilisateur.email ?? '',
            telephone: utilisateur.telephone ?? '',
            role: utilisateur.roleCreeId ?? utilisateur.role,
            finAcces: utilisateur.finAcces ?? '',
          });
          this.chargement = false;
        },
        error: () => {
          this.erreur = "Impossible de charger les informations de cet utilisateur.";
          this.chargement = false;
        },
      });
    } else {
      this.utilisateurService.rolesCrees().subscribe({ next: (roles) => (this.rolesCrees = roles), error: (e: Error) => (this.erreur = e.message) });
    }
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }

    if (this.estModification) {
      this.modifier();
      return;
    }

    this.enregistrement = true;
    this.erreur = '';
    const email = this.form.value.email;
    this.utilisateurService.create({ ...this.form.value, email: email || null, finAcces: this.form.value.finAcces || null, ...this.roleChoisi() }).subscribe({
      next: () => {
        Swal.fire({
          icon: 'success',
          title: 'Compte créé',
          text: email ? `Un e-mail contenant les identifiants de connexion a été envoyé à ${email}.` : `Un code provisoire a été envoyé par SMS au ${this.form.value.telephone}. Il est valable 48 heures.`,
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

  /** La liste mêle les rôles connus et ceux que la direction a créés : un rôle créé se reconnaît à son identifiant. */
  private roleChoisi(): { role: Role; roleCreeId: string | null } {
    const cree = this.rolesCrees.find((r) => r.id === this.form.value.role);
    return cree ? { role: cree.base, roleCreeId: cree.id } : { role: this.form.value.role, roleCreeId: null };
  }

  private modifier(): void {
    if (!this.utilisateurId || !this.utilisateurOriginal) {
      return;
    }
    this.enregistrement = true;
    this.erreur = '';
    const valeurs = this.form.value;
    this.utilisateurService
      .update(this.utilisateurId, {
        nom: valeurs.nom,
        prenom: valeurs.prenom,
        login: this.utilisateurOriginal.login,
        email: valeurs.email || null,
        finAcces: valeurs.finAcces || null,
        telephone: valeurs.telephone,
        photo: this.utilisateurOriginal.photo,
        ...this.roleChoisi(),
        motDePasseAChanger: this.utilisateurOriginal.motDePasseAChanger,
      })
      .subscribe({
        next: () => {
          Swal.fire({ icon: 'success', title: 'Utilisateur modifié', timer: 2500, showConfirmButton: false });
          this.router.navigate(['/ecole/utilisateurs']);
        },
        error: (err) => {
          this.enregistrement = false;
          this.erreur = err?.message || "Échec de la modification de l'utilisateur.";
        },
      });
  }
}
