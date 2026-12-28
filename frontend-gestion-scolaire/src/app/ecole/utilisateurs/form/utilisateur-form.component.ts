import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { UtilisateurService, UtilisateurDto, Role, SiModuleDirective } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-utilisateur-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, SiModuleDirective],
  templateUrl: './utilisateur-form.component.html',
})
export class UtilisateurFormComponent implements OnInit {
  form!: UntypedFormGroup;
  enregistrement = false;
  chargement = false;
  erreur = '';
  readonly Role = Role;

  /** Mode édition - active quand la route contient un :id (cf. route "editer/:id"). */
  estModification = false;
  private utilisateurId: string | null = null;
  private utilisateurOriginal?: UtilisateurDto;

  constructor(
    private fb: UntypedFormBuilder,
    private utilisateurService: UtilisateurService,
    private router: Router,
    private route: ActivatedRoute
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

    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.estModification = true;
      this.utilisateurId = id;
      this.form.get('login')?.clearValidators();
      this.form.get('login')?.updateValueAndValidity();
      this.chargement = true;
      this.utilisateurService.findById(id).subscribe({
        next: (utilisateur) => {
          this.utilisateurOriginal = utilisateur;
          this.form.patchValue({
            nom: utilisateur.nom,
            prenom: utilisateur.prenom,
            login: utilisateur.login,
            email: utilisateur.email ?? '',
            telephone: utilisateur.telephone ?? '',
            role: utilisateur.role,
          });
          this.chargement = false;
        },
        error: () => {
          this.erreur = "Impossible de charger les informations de cet utilisateur.";
          this.chargement = false;
        },
      });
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
        email: valeurs.email,
        telephone: valeurs.telephone,
        photo: this.utilisateurOriginal.photo,
        role: valeurs.role,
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
