import { Component, OnDestroy, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { EleveService, StatutDossier, StatutScolarite, TuteurDto, TuteurService } from '@core';
import { Observable, catchError, forkJoin, of } from 'rxjs';
import Swal from 'sweetalert2';

/** Une date de naissance ne peut pas être dans le futur. */
function dateNaissancePasDansLeFuturValidator(control: AbstractControl): ValidationErrors | null {
  if (!control.value) return null;
  return control.value > new Date().toISOString().substring(0, 10) ? { dateFuture: true } : null;
}

@Component({
  selector: 'app-eleve-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './eleve-form.component.html',
  styleUrls: ['./eleve-form.component.scss'],
})
export class EleveFormComponent implements OnInit, OnDestroy {
  form!: UntypedFormGroup;
  modeEdition = false;
  eleveId: string | null = null;
  matricule = '';
  dateInscriptionInitiale = '';
  enregistrement = false;
  erreur = '';
  readonly aujourdHui = new Date().toISOString().substring(0, 10);

  readonly StatutScolarite = StatutScolarite;
  readonly StatutDossier = StatutDossier;

  // --- Photo d'identité ---
  photoPreviewUrl: string | null = null;
  photoSelectionnee: File | null = null;
  photoEnCours = false;
  photoErreur = '';

  // --- Tuteurs / contacts ---
  // En mode édition, persistés immédiatement via l'API. En création, gardés en mémoire
  // (l'élève n'a pas encore d'id) et enregistrés juste après la création de la fiche.
  tuteurs: TuteurDto[] = [];
  tuteursEnAttente: Partial<TuteurDto>[] = [];
  tuteurForm!: UntypedFormGroup;
  tuteurEnEdition: TuteurDto | null = null;
  tuteurIndexEnEdition: number | null = null;
  tuteurEnregistrement = false;
  tuteurErreur = '';

  constructor(
    private fb: UntypedFormBuilder,
    private eleveService: EleveService,
    private tuteurService: TuteurService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  get tuteursAffiches(): Partial<TuteurDto>[] {
    return this.modeEdition ? this.tuteurs : this.tuteursEnAttente;
  }

  /** Vrai si l'élève modifié a déjà un compte de connexion. */
  aDejaUnCompte = false;

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      prenom: ['', Validators.required],
      dateNaissance: ['', [Validators.required, dateNaissancePasDansLeFuturValidator]],
      lieuNaissance: [''],
      sexe: ['M', Validators.required],
      adresse: [''],
      email: ['', Validators.email],
      statutScolarite: [StatutScolarite.EN_ATTENTE_DECISION, Validators.required],
      statutDossier: [StatutDossier.EN_ATTENTE, Validators.required],
    });

    this.tuteurForm = this.fb.group({
      nom: ['', Validators.required],
      prenom: ['', Validators.required],
      lienParente: ['', Validators.required],
      telephone: ['', Validators.required],
      email: [''],
      adresse: [''],
      tuteurPrincipal: [false],
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.eleveId = id;
      this.eleveService.findById(id).subscribe({
        next: (eleve) => {
          this.matricule = eleve.matricule;
          this.dateInscriptionInitiale = eleve.dateInscriptionInitiale;
          this.aDejaUnCompte = !!eleve.utilisateurId;
          this.form.patchValue({
            nom: eleve.nom,
            prenom: eleve.prenom,
            dateNaissance: eleve.dateNaissance,
            lieuNaissance: eleve.lieuNaissance,
            sexe: eleve.sexe,
            adresse: eleve.adresse,
            email: eleve.email ?? '',
            statutScolarite: eleve.statutScolarite,
            statutDossier: eleve.statutDossier,
          });
          if (eleve.photo) {
            this.eleveService.obtenirPhoto(id).subscribe({
              next: (blob) => (this.photoPreviewUrl = URL.createObjectURL(blob)),
              error: () => {},
            });
          }
        },
        error: () => (this.erreur = "Impossible de charger le dossier de l'élève."),
      });
      this.chargerTuteurs();
    }
  }

  ngOnDestroy(): void {
    if (this.photoPreviewUrl) URL.revokeObjectURL(this.photoPreviewUrl);
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.erreur = '';

    if (!this.modeEdition) {
      const { nom, prenom, dateNaissance } = this.form.value;
      this.eleveService.detecterDoublons(nom, prenom, dateNaissance).subscribe({
        next: (doublons) => {
          if (doublons.length) {
            Swal.fire({
              icon: 'warning',
              title: 'Doublon potentiel détecté',
              html:
                `Un ou plusieurs élèves similaires existent déjà :<br>` +
                doublons
                  .map((d) => `${d.prenom} ${d.nom} (${d.matricule})`)
                  .join('<br>'),
              showCancelButton: true,
              confirmButtonText: 'Créer quand même',
              cancelButtonText: 'Annuler',
            }).then((result) => {
              if (result.isConfirmed) this.poursuivreEnregistrement();
            });
          } else {
            this.poursuivreEnregistrement();
          }
        },
        error: () => this.poursuivreEnregistrement(),
      });
      return;
    }

    this.poursuivreEnregistrement();
  }

  private poursuivreEnregistrement(): void {
    this.enregistrement = true;
    this.erreur = '';

    const payload = {
      ...this.form.value,
      matricule: this.modeEdition ? this.matricule : undefined,
      dateInscriptionInitiale: this.modeEdition
        ? this.dateInscriptionInitiale
        : new Date().toISOString().substring(0, 10),
      utilisateurId: null,
      email: this.form.value.email?.trim() || null,
    };

    const operation = this.modeEdition
      ? this.eleveService.update(this.eleveId as string, payload)
      : this.eleveService.create(payload);

    operation.subscribe({
      next: (eleve) => {
        if (this.modeEdition) {
          this.enregistrement = false;
          this.router.navigate(['/ecole/eleves']);
          return;
        }
        this.finaliserCreation(eleve.id);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Erreur lors de l'enregistrement.";
      },
    });
  }

  /** Après la création de l'élève : enregistre les tuteurs saisis et la photo sélectionnée en une fois. */
  private finaliserCreation(nouveauId: string): void {
    const taches: Observable<unknown>[] = [];

    this.tuteursEnAttente.forEach((t) => {
      taches.push(this.tuteurService.create({ ...t, eleveId: nouveauId }).pipe(catchError(() => of(null))));
    });
    if (this.photoSelectionnee) {
      taches.push(this.eleveService.uploaderPhoto(nouveauId, this.photoSelectionnee).pipe(catchError(() => of(null))));
    }

    const terminer = () => {
      this.enregistrement = false;
      Swal.fire({ icon: 'success', title: 'Élève créé avec succès', timer: 1500, showConfirmButton: false });
      this.router.navigate(['/ecole/eleves']);
    };

    if (!taches.length) {
      terminer();
      return;
    }
    forkJoin(taches).subscribe(() => terminer());
  }

  // ---------- Photo d'identité ----------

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
    if (!this.eleveId || !this.photoSelectionnee) return;
    this.photoEnCours = true;
    this.photoErreur = '';
    this.eleveService.uploaderPhoto(this.eleveId, this.photoSelectionnee).subscribe({
      next: () => {
        this.photoEnCours = false;
        this.photoSelectionnee = null;
      },
      error: (err) => {
        this.photoEnCours = false;
        this.photoErreur = err?.message || "Erreur lors de l'envoi de la photo.";
      },
    });
  }

  // ---------- Tuteurs / contacts ----------

  chargerTuteurs(): void {
    if (!this.eleveId) return;
    this.tuteurService.findByEleve(this.eleveId).subscribe({
      next: (tuteurs) => (this.tuteurs = tuteurs),
      error: () => {},
    });
  }

  modifierTuteur(t: TuteurDto): void {
    this.tuteurEnEdition = t;
    this.tuteurErreur = '';
    this.tuteurForm.patchValue(t);
  }

  modifierTuteurEnAttente(index: number): void {
    this.tuteurIndexEnEdition = index;
    this.tuteurErreur = '';
    this.tuteurForm.patchValue(this.tuteursEnAttente[index]);
  }

  annulerEditionTuteur(): void {
    this.tuteurEnEdition = null;
    this.tuteurIndexEnEdition = null;
    this.tuteurErreur = '';
    this.tuteurForm.reset({ tuteurPrincipal: false });
  }

  enregistrerTuteur(): void {
    if (this.tuteurForm.invalid) {
      this.tuteurForm.markAllAsTouched();
      this.tuteurErreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.tuteurErreur = '';

    if (!this.modeEdition) {
      // L'élève n'existe pas encore : le tuteur est gardé en mémoire et enregistré avec la fiche.
      const valeur = { ...this.tuteurForm.value };
      if (this.tuteurIndexEnEdition !== null) {
        this.tuteursEnAttente[this.tuteurIndexEnEdition] = valeur;
      } else {
        this.tuteursEnAttente.push(valeur);
      }
      this.tuteurIndexEnEdition = null;
      this.tuteurForm.reset({ tuteurPrincipal: false });
      return;
    }

    this.tuteurEnregistrement = true;
    const payload = { ...this.tuteurForm.value, eleveId: this.eleveId };
    const operation = this.tuteurEnEdition
      ? this.tuteurService.update(this.tuteurEnEdition.id, payload)
      : this.tuteurService.create(payload);

    operation.subscribe({
      next: () => {
        this.tuteurEnregistrement = false;
        this.tuteurEnEdition = null;
        this.tuteurForm.reset({ tuteurPrincipal: false });
        this.chargerTuteurs();
        Swal.fire({ icon: 'success', title: 'Tuteur enregistré', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.tuteurEnregistrement = false;
        this.tuteurErreur = err?.message || "Erreur lors de l'enregistrement du tuteur.";
      },
    });
  }

  supprimerTuteurEnAttente(index: number): void {
    this.tuteursEnAttente.splice(index, 1);
    if (this.tuteurIndexEnEdition === index) this.annulerEditionTuteur();
  }

  supprimerTuteur(t: TuteurDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer ${t.prenom} ${t.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.tuteurService.delete(t.id).subscribe({
        next: () => this.chargerTuteurs(),
        error: () =>
          Swal.fire({
            icon: 'error',
            title: 'Erreur',
            text: 'Impossible de supprimer ce tuteur.',
          }),
      });
    });
  }
}
