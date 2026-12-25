import { Component, Input, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { EtablissementDto, EtablissementService } from '@core';

/**
 * Paramétrage visuel de la carte élève (logo, couleurs, titre du bandeau, pied de page,
 * affichage de la photo et du QR code) : propre à l'établissement courant.
 */
@Component({
  selector: 'app-carte-eleve-parametrage',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './carte-eleve-parametrage.component.html',
  styleUrls: ['./carte-eleve-parametrage.component.scss'],
})
export class CarteEleveParametrageComponent implements OnInit, OnDestroy {
  /** Libellés et aperçu d'une carte d'étudiant, au lieu d'une carte d'élève. */
  @Input() etudiant = false;
  form!: UntypedFormGroup;
  etablissement: EtablissementDto | null = null;

  chargement = false;
  enregistrement = false;
  erreur = '';
  succes = false;

  // --- Logo de l'établissement ---
  logoPreviewUrl: string | null = null;
  logoSelectionne: File | null = null;
  logoEnCours = false;
  logoErreur = '';
  logoSucces = false;

  constructor(
    private fb: UntypedFormBuilder,
    private etablissementService: EtablissementService,
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      carteCouleurPrimaire: ['#0B2545', Validators.required],
      carteCouleurSecondaire: ['#C9A227', Validators.required],
      carteTitre: ["Carte officielle d'identité scolaire", [Validators.required, Validators.maxLength(80)]],
      cartePiedDePage: ['ASSIDUITÉ • RESPECT • DISCIPLINE • EXCELLENCE', [Validators.required, Validators.maxLength(120)]],
      carteAfficherPhoto: [true],
      carteAfficherQrCode: [true],
    });

    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.etablissementService.getConfiguration().subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.form.patchValue(etab);
        this.chargement = false;
        if (etab.logo) {
          this.etablissementService.obtenirLogo(etab.id).subscribe({
            next: (blob) => (this.logoPreviewUrl = URL.createObjectURL(blob)),
            error: () => {},
          });
        }
      },
      error: () => {
        this.erreur = "Impossible de charger la configuration de l'établissement.";
        this.chargement = false;
      },
    });
  }

  ngOnDestroy(): void {
    if (this.logoPreviewUrl) URL.revokeObjectURL(this.logoPreviewUrl);
  }

  /** Aperçu live : fusionne l'établissement chargé avec les valeurs en cours de saisie. */
  get apercu(): EtablissementDto | null {
    if (!this.etablissement) return null;
    return { ...this.etablissement, ...this.form.value };
  }

  // ---------- Logo de l'établissement ----------

  onLogoSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    const fichier = input.files?.[0] ?? null;
    this.logoErreur = '';
    this.logoSelectionne = fichier;
    if (fichier) {
      if (this.logoPreviewUrl) URL.revokeObjectURL(this.logoPreviewUrl);
      this.logoPreviewUrl = URL.createObjectURL(fichier);
    }
  }

  televerserLogo(): void {
    if (!this.etablissement || !this.logoSelectionne) return;
    this.logoEnCours = true;
    this.logoErreur = '';
    this.logoSucces = false;
    this.etablissementService.uploaderLogo(this.etablissement.id, this.logoSelectionne).subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.logoEnCours = false;
        this.logoSelectionne = null;
        this.logoSucces = true;
      },
      error: (err) => {
        this.logoEnCours = false;
        this.logoErreur = err?.message || "Échec de l'envoi du logo.";
      },
    });
  }

  enregistrer(): void {
    if (!this.etablissement || this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';
    this.succes = false;

    const dto: EtablissementDto = { ...this.etablissement, ...this.form.value };
    this.etablissementService.update(this.etablissement.id, dto).subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.enregistrement = false;
        this.succes = true;
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement du paramétrage.";
      },
    });
  }

  reinitialiser(): void {
    this.form.patchValue({
      carteCouleurPrimaire: '#0B2545',
      carteCouleurSecondaire: '#C9A227',
      carteTitre: "Carte officielle d'identité scolaire",
      cartePiedDePage: 'ASSIDUITÉ • RESPECT • DISCIPLINE • EXCELLENCE',
      carteAfficherPhoto: true,
      carteAfficherQrCode: true,
    });
  }
}
