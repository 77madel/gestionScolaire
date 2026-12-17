import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import {
  EmplacementImageVitrine,
  EtablissementDto,
  EtablissementService,
  PhotoAccueilVitrineDto,
  VitrinePubliqueService,
  VitrineService,
} from '@core';
import Swal from 'sweetalert2';

interface EmplacementPhoto {
  code: EmplacementImageVitrine;
  libelle: string;
  aide: string;
  champ: keyof EtablissementDto;
}

/**
 * Réglages de l'établissement courant pour le site vitrine, affichés en deux onglets :
 * section "textes" (textes, couleurs, horaires, réseaux) ou "photos" (diaporama + illustrations).
 */
@Component({
  selector: 'app-vitrine-config',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './vitrine-config.component.html',
  styleUrls: ['../vitrine-admin.scss'],
})
export class VitrineConfigComponent implements OnInit {
  @Input() section: 'textes' | 'photos' = 'textes';
  /** Émis après enregistrement, pour que l'en-tête de page affiche le bon statut (en ligne / désactivé). */
  @Output() etablissementModifie = new EventEmitter<EtablissementDto>();

  /** Couleurs du site quand l'établissement n'en a pas choisi (cf. vitrine-publique.component.scss). */
  static readonly COULEUR_PRIMAIRE_DEFAUT = '#1b3f8b';
  static readonly COULEUR_ACCENT_DEFAUT = '#ff7a00';

  readonly photos: EmplacementPhoto[] = [
    { code: 'a-propos-1', libelle: 'Pourquoi nous choisir — photo 1', aide: 'Photo principale de la section.', champ: 'vitrineImageAPropos1' },
    { code: 'a-propos-2', libelle: 'Pourquoi nous choisir — photo 2', aide: 'Petite photo superposée.', champ: 'vitrineImageAPropos2' },
    { code: 'cta', libelle: 'Photo « Inscrivez-vous »', aide: "Photo de l'appel à l'inscription, en bas de page.", champ: 'vitrineImageCta' },
  ];

  form!: UntypedFormGroup;
  etablissement: EtablissementDto | null = null;

  chargement = false;
  enregistrement = false;
  erreur = '';
  succes = false;
  /** Emplacement dont la photo est en cours d'envoi. */
  envoiPhoto: EmplacementImageVitrine | null = null;

  /** Diaporama du bandeau d'accueil (cf. VitrineController /photos-accueil). */
  static readonly MAX_PHOTOS_ACCUEIL = 8;
  photosAccueil: PhotoAccueilVitrineDto[] = [];
  /** Nombre de photos du diaporama restant à envoyer (envoi multiple, une par une). */
  envoisAccueilRestants = 0;

  constructor(
    private fb: UntypedFormBuilder,
    private etablissementService: EtablissementService,
    private vitrineService: VitrineService,
    private vitrinePubliqueService: VitrinePubliqueService,
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      heroAccroche: [''],
      heroTitre: [''],
      slogan: [''],
      aPropos: [''],
      couleurPrimaire: [VitrineConfigComponent.COULEUR_PRIMAIRE_DEFAUT],
      couleurAccent: [VitrineConfigComponent.COULEUR_ACCENT_DEFAUT],
      horaires: [''],
      facebook: [''],
      linkedin: [''],
      x: [''],
      instagram: [''],
      whatsapp: [''],
      active: [true],
    });

    this.charger();
    if (this.section === 'photos') {
      this.vitrineService.findAllPhotosAccueil().subscribe({
        next: (photos) => (this.photosAccueil = photos),
        error: () => (this.photosAccueil = []),
      });
    }
  }

  /** Aperçu en direct des couleurs choisies. */
  get couleurPrimaire(): string {
    return this.form?.value.couleurPrimaire || VitrineConfigComponent.COULEUR_PRIMAIRE_DEFAUT;
  }

  get couleurAccent(): string {
    return this.form?.value.couleurAccent || VitrineConfigComponent.COULEUR_ACCENT_DEFAUT;
  }

  // --- Diaporama d'accueil ---

  get maxPhotosAccueil(): number {
    return VitrineConfigComponent.MAX_PHOTOS_ACCUEIL;
  }

  urlPhotoAccueil(photo: PhotoAccueilVitrineDto): string {
    return this.vitrinePubliqueService.urlPhotoAccueil(photo);
  }

  ajouterPhotosAccueil(evenement: Event): void {
    const input = evenement.target as HTMLInputElement;
    const place = this.maxPhotosAccueil - this.photosAccueil.length;
    const fichiers = Array.from(input.files ?? []).slice(0, Math.max(place, 0));
    input.value = '';
    if (!fichiers.length) return;
    this.envoisAccueilRestants = fichiers.length;
    this.envoyerPhotoAccueil(fichiers, 0);
  }

  /** Envoi séquentiel : l'ordre du diaporama suit l'ordre de sélection des fichiers. */
  private envoyerPhotoAccueil(fichiers: File[], index: number): void {
    if (index >= fichiers.length) {
      this.envoisAccueilRestants = 0;
      return;
    }
    this.vitrineService.ajouterPhotoAccueil(fichiers[index]).subscribe({
      next: (photo) => {
        this.photosAccueil = [...this.photosAccueil, photo];
        this.envoisAccueilRestants = fichiers.length - index - 1;
        this.envoyerPhotoAccueil(fichiers, index + 1);
      },
      error: (err) => {
        this.envoisAccueilRestants = 0;
        Swal.fire({
          icon: 'error',
          title: 'Photo refusée',
          text: `${fichiers[index].name} : ${err?.error?.message || err?.message || "l'envoi a échoué."}`,
        });
      },
    });
  }

  deplacerPhotoAccueil(index: number, sens: -1 | 1): void {
    const cible = index + sens;
    if (cible < 0 || cible >= this.photosAccueil.length) return;
    const avant = this.photosAccueil;
    const liste = [...avant];
    [liste[index], liste[cible]] = [liste[cible], liste[index]];
    this.photosAccueil = liste; // affichage immédiat, annulé si le serveur refuse
    this.vitrineService.reordonnerPhotosAccueil(liste.map((p) => p.id)).subscribe({
      error: () => {
        this.photosAccueil = avant;
        Swal.fire({ icon: 'error', title: 'Erreur', text: "Impossible de modifier l'ordre des photos." });
      },
    });
  }

  supprimerPhotoAccueil(photo: PhotoAccueilVitrineDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Retirer cette photo ?',
      text: "Elle ne s'affichera plus dans le diaporama d'accueil.",
      showCancelButton: true,
      confirmButtonText: 'Retirer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#dc3545',
    }).then((r) => {
      if (!r.isConfirmed) return;
      this.vitrineService.deletePhotoAccueil(photo.id).subscribe({
        next: () => (this.photosAccueil = this.photosAccueil.filter((p) => p.id !== photo.id)),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de retirer la photo.' }),
      });
    });
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    this.etablissementService.getConfiguration().subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.form.patchValue({
          heroAccroche: etab.vitrineHeroAccroche,
          heroTitre: etab.vitrineHeroTitre,
          slogan: etab.vitrineSlogan,
          aPropos: etab.vitrineAPropos,
          couleurPrimaire: etab.vitrineCouleurPrimaire || VitrineConfigComponent.COULEUR_PRIMAIRE_DEFAUT,
          couleurAccent: etab.vitrineCouleurAccent || VitrineConfigComponent.COULEUR_ACCENT_DEFAUT,
          horaires: etab.vitrineHoraires,
          facebook: etab.vitrineFacebook,
          linkedin: etab.vitrineLinkedin,
          x: etab.vitrineX,
          instagram: etab.vitrineInstagram,
          whatsapp: etab.vitrineWhatsapp,
          active: etab.vitrineActive,
        });
        this.chargement = false;
      },
      error: () => {
        this.erreur = "Impossible de charger la configuration de l'établissement.";
        this.chargement = false;
      },
    });
  }

  cheminPhoto(p: EmplacementPhoto): string | null {
    return (this.etablissement?.[p.champ] as string | null) ?? null;
  }

  /** Aperçu servi par l'endpoint public : il n'est disponible que si la vitrine est active. */
  urlPhoto(p: EmplacementPhoto): string {
    const chemin = this.cheminPhoto(p);
    return this.etablissement && chemin ? this.vitrinePubliqueService.urlImage(this.etablissement.id, p.code, chemin) : '';
  }

  choisirPhoto(p: EmplacementPhoto, evenement: Event): void {
    const input = evenement.target as HTMLInputElement;
    const fichier = input.files?.[0];
    input.value = '';
    if (!fichier || !this.etablissement) return;

    this.envoiPhoto = p.code;
    this.vitrineService.uploaderImage(p.code, fichier).subscribe({
      next: ({ chemin }) => {
        this.envoiPhoto = null;
        if (this.etablissement) {
          this.etablissement = { ...this.etablissement, [p.champ]: chemin };
        }
      },
      error: (err) => {
        this.envoiPhoto = null;
        Swal.fire({ icon: 'error', title: 'Photo refusée', text: err?.error?.message || err?.message || "L'envoi de la photo a échoué." });
      },
    });
  }

  retirerPhoto(p: EmplacementPhoto): void {
    this.vitrineService.supprimerImage(p.code).subscribe({
      next: () => {
        if (this.etablissement) {
          this.etablissement = { ...this.etablissement, [p.champ]: null };
        }
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de retirer la photo.' }),
    });
  }

  reinitialiserCouleurs(): void {
    this.form.patchValue({
      couleurPrimaire: VitrineConfigComponent.COULEUR_PRIMAIRE_DEFAUT,
      couleurAccent: VitrineConfigComponent.COULEUR_ACCENT_DEFAUT,
    });
  }

  enregistrer(): void {
    if (!this.etablissement) return;
    this.enregistrement = true;
    this.erreur = '';
    this.succes = false;

    this.etablissementService.mettreAJourVitrine(this.etablissement.id, this.form.value).subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.enregistrement = false;
        this.succes = true;
        this.form.markAsPristine();
        this.etablissementModifie.emit(etab);
        setTimeout(() => (this.succes = false), 3500);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.error?.message || err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
