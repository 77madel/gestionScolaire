import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { environment } from '../../../../environments/environment';
import { LibellePipe, TemoignageVitrineDto, VitrineService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-temoignage-tab',
  standalone: true,
  imports: [LibellePipe, CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './temoignage-tab.component.html',
  styleUrls: ['../vitrine-admin.scss'],
})
export class TemoignageTabComponent implements OnInit {
  temoignages: TemoignageVitrineDto[] = [];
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
      promotion: [''],
      citation: ['', Validators.required],
      ordre: [1, [Validators.required, Validators.min(1)]],
    });
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.vitrineService.findAllTemoignages().subscribe({
      next: (t) => {
        this.temoignages = t.sort((a, b) => a.ordre - b.ordre);
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les témoignages.';
        this.chargement = false;
      },
    });
  }

  nouveau(): void {
    this.editionId = null;
    this.fichierPhoto = null;
    this.form.reset({ nom: '', promotion: '', citation: '', ordre: this.temoignages.length + 1 });
    this.formulaireOuvert = true;
  }

  modifier(t: TemoignageVitrineDto): void {
    this.editionId = t.id;
    this.fichierPhoto = null;
    this.form.patchValue(t);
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

  photoUrl(t: TemoignageVitrineDto): string {
    return `${environment.apiUrl}/public/vitrine/temoignages/${t.id}/photo`;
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
      ? this.vitrineService.updateTemoignage(this.editionId, this.form.value)
      : this.vitrineService.createTemoignage(this.form.value);

    operation.subscribe({
      next: (t) => {
        if (this.fichierPhoto) {
          this.vitrineService.uploaderPhotoTemoignage(t.id, this.fichierPhoto).subscribe({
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

  supprimer(t: TemoignageVitrineDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer le témoignage de ${t.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.vitrineService.deleteTemoignage(t.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
