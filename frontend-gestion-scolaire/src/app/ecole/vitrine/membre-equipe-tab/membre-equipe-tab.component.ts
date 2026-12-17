import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { environment } from '../../../../environments/environment';
import { MembreEquipeVitrineDto, VitrineService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-membre-equipe-tab',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './membre-equipe-tab.component.html',
  styleUrls: ['../vitrine-admin.scss'],
})
export class MembreEquipeTabComponent implements OnInit {
  equipe: MembreEquipeVitrineDto[] = [];
  chargement = true;
  erreur = '';

  form!: UntypedFormGroup;
  editionId: string | null = null;
  formulaireOuvert = false;
  enregistrement = false;
  fichierPhoto: File | null = null;

  constructor(private fb: UntypedFormBuilder, private vitrineService: VitrineService) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      fonction: ['', Validators.required],
      ordre: [1, [Validators.required, Validators.min(1)]],
    });
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.vitrineService.findAllEquipe().subscribe({
      next: (m) => {
        this.equipe = m.sort((a, b) => a.ordre - b.ordre);
        this.chargement = false;
      },
      error: () => {
        this.erreur = "Impossible de charger l'équipe de direction.";
        this.chargement = false;
      },
    });
  }

  nouveau(): void {
    this.editionId = null;
    this.fichierPhoto = null;
    this.form.reset({ nom: '', fonction: '', ordre: this.equipe.length + 1 });
    this.formulaireOuvert = true;
  }

  modifier(m: MembreEquipeVitrineDto): void {
    this.editionId = m.id;
    this.fichierPhoto = null;
    this.form.patchValue(m);
    this.formulaireOuvert = true;
  }

  annuler(): void {
    this.formulaireOuvert = false;
    this.editionId = null;
  }

  surFichierSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.fichierPhoto = input.files?.[0] ?? null;
  }

  /** Image servie sans authentification (contenu marketing, jamais sensible) - cf. VitrinePubliqueController. */
  photoUrl(m: MembreEquipeVitrineDto): string {
    return `${environment.apiUrl}/public/vitrine/equipe/${m.id}/photo`;
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';
    const operation = this.editionId
      ? this.vitrineService.updateMembreEquipe(this.editionId, this.form.value)
      : this.vitrineService.createMembreEquipe(this.form.value);

    operation.subscribe({
      next: (m) => {
        if (this.fichierPhoto) {
          this.vitrineService.uploaderPhotoMembreEquipe(m.id, this.fichierPhoto).subscribe({
            next: () => this.terminerEnregistrement(),
            error: () => {
              this.terminerEnregistrement();
              Swal.fire({ icon: 'warning', title: 'Photo non envoyée', text: "L'enregistrement a réussi mais la photo n'a pas pu être envoyée." });
            },
          });
        } else {
          this.terminerEnregistrement();
        }
      },
      error: () => {
        this.enregistrement = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: "Échec de l'enregistrement." });
      },
    });
  }

  private terminerEnregistrement(): void {
    this.enregistrement = false;
    this.formulaireOuvert = false;
    this.charger();
  }

  supprimer(m: MembreEquipeVitrineDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer ${m.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.vitrineService.deleteMembreEquipe(m.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
