import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AbstractControl, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { MonCompteService, Role, UtilisateurDto } from '@core';
import Swal from 'sweetalert2';

/** Mêmes critères que ChangerMonMotDePasseDto côté backend (8 car. min, majuscule, chiffre, caractère spécial). */
function motDePasseRobusteValidator(control: AbstractControl): ValidationErrors | null {
  const valeur: string = control.value ?? '';
  const robuste =
    valeur.length >= 8 && /[A-Z]/.test(valeur) && /[0-9]/.test(valeur) && /[^A-Za-z0-9]/.test(valeur);
  return robuste ? null : { motDePasseFaible: true };
}

/** Profil de l'utilisateur connecté (tous rôles) : coordonnées + changement de mot de passe. */
@Component({
  selector: 'app-mon-compte',
  standalone: true,
  imports: [CommonModule, RouterLink, ReactiveFormsModule, FeatherModule],
  templateUrl: './mon-compte.component.html',
  styleUrls: ['./mon-compte.component.scss'],
})
export class MonCompteComponent implements OnInit {
  profil: UtilisateurDto | null = null;
  chargement = true;
  erreur = '';
  readonly Role = Role;

  libellesRole: Record<Role, string> = {
    [Role.ADMINISTRATEUR]: 'Administrateur',
    [Role.SECRETARIAT]: 'Secrétariat',
    [Role.RESPONSABLE_PEDAGOGIQUE]: 'Responsable pédagogique',
    [Role.ENSEIGNANT]: 'Enseignant',
    [Role.ELEVE]: 'Élève',
    [Role.PARENT]: 'Parent',
    [Role.SUPER_ADMIN]: 'Super administrateur',
  };

  formProfil!: UntypedFormGroup;
  enregistrementProfil = false;
  erreurProfil = '';

  formMotDePasse!: UntypedFormGroup;
  enregistrementMotDePasse = false;
  erreurMotDePasse = '';

  constructor(
    private fb: UntypedFormBuilder,
    private monCompteService: MonCompteService
  ) {}

  ngOnInit(): void {
    this.formProfil = this.fb.group({
      nom: ['', Validators.required],
      prenom: ['', Validators.required],
      email: [''],
      telephone: [''],
    });

    this.formMotDePasse = this.fb.group({
      ancienMotDePasse: ['', Validators.required],
      nouveauMotDePasse: ['', [Validators.required, motDePasseRobusteValidator]],
      confirmationMotDePasse: ['', Validators.required],
    });

    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.monCompteService.consulter().subscribe({
      next: (profil) => {
        this.profil = profil;
        this.formProfil.patchValue(profil);
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger votre profil.';
        this.chargement = false;
      },
    });
  }

  enregistrerProfil(): void {
    if (this.formProfil.invalid) {
      this.formProfil.markAllAsTouched();
      return;
    }
    this.enregistrementProfil = true;
    this.erreurProfil = '';
    this.monCompteService.modifier(this.formProfil.value).subscribe({
      next: (profil) => {
        this.profil = profil;
        this.enregistrementProfil = false;
        Swal.fire({ icon: 'success', title: 'Profil mis à jour', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.enregistrementProfil = false;
        this.erreurProfil = err?.message || 'Échec de la mise à jour du profil.';
      },
    });
  }

  private get valeurNouveauMotDePasse(): string {
    return this.formMotDePasse?.get('nouveauMotDePasse')?.value ?? '';
  }

  get critereLongueur(): boolean {
    return this.valeurNouveauMotDePasse.length >= 8;
  }

  get critereMajuscule(): boolean {
    return /[A-Z]/.test(this.valeurNouveauMotDePasse);
  }

  get critereChiffre(): boolean {
    return /[0-9]/.test(this.valeurNouveauMotDePasse);
  }

  get critereSpecial(): boolean {
    return /[^A-Za-z0-9]/.test(this.valeurNouveauMotDePasse);
  }

  enregistrerMotDePasse(): void {
    if (this.formMotDePasse.invalid) {
      this.formMotDePasse.markAllAsTouched();
      return;
    }
    const { ancienMotDePasse, nouveauMotDePasse, confirmationMotDePasse } = this.formMotDePasse.value;
    if (nouveauMotDePasse !== confirmationMotDePasse) {
      this.erreurMotDePasse = 'La confirmation ne correspond pas au nouveau mot de passe.';
      return;
    }

    this.enregistrementMotDePasse = true;
    this.erreurMotDePasse = '';
    this.monCompteService.changerMotDePasse({ ancienMotDePasse, nouveauMotDePasse }).subscribe({
      next: () => {
        this.enregistrementMotDePasse = false;
        this.formMotDePasse.reset();
        Swal.fire({ icon: 'success', title: 'Mot de passe modifié', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.enregistrementMotDePasse = false;
        this.erreurMotDePasse = err?.message || 'Échec du changement de mot de passe.';
      },
    });
  }
}
