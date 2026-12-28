import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { ChiffreCleVitrineDto, ProfilService, VitrineService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-chiffre-cle-tab',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './chiffre-cle-tab.component.html',
  styleUrls: ['../vitrine-admin.scss'],
})
export class ChiffreCleTabComponent implements OnInit {
  chiffresCles: ChiffreCleVitrineDto[] = [];
  chargement = true;
  erreur = '';

  form!: UntypedFormGroup;
  editionId: string | null = null;
  formulaireOuvert = false;
  enregistrement = false;

  constructor(
    private fb: UntypedFormBuilder,
    private vitrineService: VitrineService,
    readonly profilService: ProfilService
  ) {}

  ngOnInit(): void {
    this.profilService.charger().subscribe();
    this.form = this.fb.group({
      libelle: ['', Validators.required],
      valeur: [0, [Validators.required, Validators.min(0)]],
      suffixe: [''],
      icone: [''],
      ordre: [1, [Validators.required, Validators.min(1)]],
    });
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.vitrineService.findAllChiffresCles().subscribe({
      next: (c) => {
        this.chiffresCles = c.sort((a, b) => a.ordre - b.ordre);
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les chiffres clés.';
        this.chargement = false;
      },
    });
  }

  nouveau(): void {
    this.editionId = null;
    this.form.reset({ libelle: '', valeur: 0, suffixe: '', icone: '', ordre: this.chiffresCles.length + 1 });
    this.formulaireOuvert = true;
  }

  modifier(c: ChiffreCleVitrineDto): void {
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
      ? this.vitrineService.updateChiffreCle(this.editionId, this.form.value)
      : this.vitrineService.createChiffreCle(this.form.value);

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

  supprimer(c: ChiffreCleVitrineDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer "${c.libelle}" ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.vitrineService.deleteChiffreCle(c.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
