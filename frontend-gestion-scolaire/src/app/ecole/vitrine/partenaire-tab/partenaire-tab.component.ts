import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { environment } from '../../../../environments/environment';
import { PartenaireVitrineDto, VitrineService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-partenaire-tab',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './partenaire-tab.component.html',
  styleUrls: ['../vitrine-admin.scss'],
})
export class PartenaireTabComponent implements OnInit {
  partenaires: PartenaireVitrineDto[] = [];
  chargement = true;
  erreur = '';

  form!: UntypedFormGroup;
  editionId: string | null = null;
  formulaireOuvert = false;
  enregistrement = false;
  fichierLogo: File | null = null;

  constructor(private fb: UntypedFormBuilder, private vitrineService: VitrineService) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      lienSiteWeb: [''],
      ordre: [1, [Validators.required, Validators.min(1)]],
    });
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.vitrineService.findAllPartenaires().subscribe({
      next: (p) => {
        this.partenaires = p.sort((a, b) => a.ordre - b.ordre);
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les partenaires.';
        this.chargement = false;
      },
    });
  }

  nouveau(): void {
    this.editionId = null;
    this.fichierLogo = null;
    this.form.reset({ nom: '', lienSiteWeb: '', ordre: this.partenaires.length + 1 });
    this.formulaireOuvert = true;
  }

  modifier(p: PartenaireVitrineDto): void {
    this.editionId = p.id;
    this.fichierLogo = null;
    this.form.patchValue(p);
    this.formulaireOuvert = true;
  }

  annuler(): void {
    this.formulaireOuvert = false;
    this.editionId = null;
  }

  surFichierSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.fichierLogo = input.files?.[0] ?? null;
  }

  logoUrl(p: PartenaireVitrineDto): string {
    return `${environment.apiUrl}/public/vitrine/partenaires/${p.id}/logo`;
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
      ? this.vitrineService.updatePartenaire(this.editionId, this.form.value)
      : this.vitrineService.createPartenaire(this.form.value);

    operation.subscribe({
      next: (p) => {
        if (this.fichierLogo) {
          this.vitrineService.uploaderLogoPartenaire(p.id, this.fichierLogo).subscribe({
            next: () => this.terminerEnregistrement(),
            error: () => {
              this.terminerEnregistrement();
              Swal.fire({ icon: 'warning', title: 'Logo non envoyé', text: "L'enregistrement a réussi mais le logo n'a pas pu être envoyé." });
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

  supprimer(p: PartenaireVitrineDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer ${p.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.vitrineService.deletePartenaire(p.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
