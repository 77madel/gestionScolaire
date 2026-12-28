import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AbstractControl, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { MonCompteService, ProfilService, Role, UtilisateurDto } from '@core';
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
export class MonCompteComponent implements OnInit, OnDestroy {
  profil: UtilisateurDto | null = null;
  chargement = true;
  erreur = '';
  readonly Role = Role;

  // --- Photo de profil ---
  photoPreviewUrl: string | null = null;
  photoSelectionnee: File | null = null;
  photoEnCours = false;
  photoErreur = '';

  libellesRole: Record<Role, string> = {
    [Role.ADMINISTRATEUR]: 'Administrateur',
    [Role.SECRETARIAT]: 'Secrétariat',
    [Role.RESPONSABLE_PEDAGOGIQUE]: 'Responsable pédagogique',
    [Role.ENSEIGNANT]: 'Enseignant',
    [Role.ELEVE]: 'Élève',
    [Role.PARENT]: 'Parent',
    [Role.BIBLIOTHECAIRE]: 'Bibliothécaire',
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
    private monCompteService: MonCompteService,
    private profilService: ProfilService
  ) {}

  /** Établissement du compte, si c'est une université. */
  get universite(): string | undefined {
    return this.profilService.moduleActif('LMD') ? this.profilService.profil()?.etablissementId : undefined;
  }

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

    this.profilService.charger().subscribe();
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
        if (profil.photo) this.chargerPhoto();
      },
      error: () => {
        this.erreur = 'Impossible de charger votre profil.';
        this.chargement = false;
      },
    });
  }

  ngOnDestroy(): void {
    if (this.photoPreviewUrl) URL.revokeObjectURL(this.photoPreviewUrl);
  }

  private chargerPhoto(): void {
    this.monCompteService.obtenirPhoto().subscribe({
      next: (blob) => (this.photoPreviewUrl = URL.createObjectURL(blob)),
      error: () => (this.photoPreviewUrl = null),
    });
  }

  onPhotoSelectionnee(event: Event): void {
    const input = event.target as HTMLInputElement;
    const fichier = input.files?.[0] ?? null;
    this.photoErreur = '';
    this.photoSelectionnee = fichier;
    if (fichier) {
      if (this.photoPreviewUrl) URL.revokeObjectURL(this.photoPreviewUrl);
      this.photoPreviewUrl = URL.createObjectURL(fichier);
    }
  }

  televerserPhoto(): void {
    if (!this.photoSelectionnee) return;
    this.photoEnCours = true;
    this.photoErreur = '';
    this.monCompteService.uploaderPhoto(this.photoSelectionnee).subscribe({
      next: (profil) => {
        this.profil = profil;
        this.photoSelectionnee = null;
        this.photoEnCours = false;
        Swal.fire({ icon: 'success', title: 'Photo de profil mise à jour', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.photoEnCours = false;
        this.photoErreur = err?.error?.message || "Échec de l'envoi de la photo.";
      },
    });
  }

  enregistrerProfil(): void {
    if (this.formProfil.invalid) {
      this.formProfil.markAllAsTouched();
      this.erreurProfil = "Veuillez corriger les champs invalides avant d'enregistrer.";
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

  /** Une université demande 12 caractères à son personnel ; le serveur applique la même règle. */
  get longueurMinimale(): number {
    const role = this.profil?.role;
    return this.profilService.moduleActif('LMD') && role !== Role.ELEVE && role !== Role.PARENT ? 12 : 8;
  }

  get critereLongueur(): boolean {
    return this.valeurNouveauMotDePasse.length >= this.longueurMinimale;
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
      this.erreurMotDePasse = "Veuillez corriger les champs invalides avant d'enregistrer.";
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
