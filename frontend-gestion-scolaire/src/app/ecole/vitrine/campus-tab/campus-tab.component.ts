import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { CampusDto, VitrineService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-campus-tab',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './campus-tab.component.html',
  styleUrls: ['../vitrine-admin.scss'],
})
export class CampusTabComponent implements OnInit {
  campus: CampusDto[] = [];
  chargement = true;
  erreur = '';

  form!: UntypedFormGroup;
  editionId: string | null = null;
  formulaireOuvert = false;
  enregistrement = false;

  constructor(private fb: UntypedFormBuilder, private vitrineService: VitrineService) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      nom: ['', Validators.required],
      adresse: [''],
      telephone: [''],
      lienGoogleMaps: [''],
      ordre: [1, [Validators.required, Validators.min(1)]],
    });
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.vitrineService.findAllCampus().subscribe({
      next: (c) => {
        this.campus = c.sort((a, b) => a.ordre - b.ordre);
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les campus.';
        this.chargement = false;
      },
    });
  }

  nouveau(): void {
    this.editionId = null;
    this.form.reset({ nom: '', adresse: '', telephone: '', lienGoogleMaps: '', ordre: this.campus.length + 1 });
    this.formulaireOuvert = true;
  }

  modifier(c: CampusDto): void {
    this.editionId = c.id;
    this.form.patchValue(c);
    this.formulaireOuvert = true;
  }

  annuler(): void {
    this.formulaireOuvert = false;
    this.editionId = null;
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
      ? this.vitrineService.updateCampus(this.editionId, this.form.value)
      : this.vitrineService.createCampus(this.form.value);

    operation.subscribe({
      next: () => {
        this.enregistrement = false;
        this.formulaireOuvert = false;
        this.charger();
      },
      error: () => {
        this.enregistrement = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: "Échec de l'enregistrement." });
      },
    });
  }

  supprimer(c: CampusDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer le campus ${c.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.vitrineService.deleteCampus(c.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
