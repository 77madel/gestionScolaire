import { Component, Input, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { Observable } from 'rxjs';
import { VitrineService } from '@core';
import Swal from 'sweetalert2';

interface ElementTexte {
  id: string;
  titre: string;
  description: string | null;
  ordre: number;
}

type TypeListe = 'formations' | 'atouts';

/**
 * Onglets "Formations" et "Pourquoi nous choisir" : deux listes de même forme
 * (titre + description + ordre), d'où un seul composant paramétré par `type`.
 */
@Component({
  selector: 'app-texte-liste-tab',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, FeatherModule],
  templateUrl: './texte-liste-tab.component.html',
  styleUrls: ['../vitrine-admin.scss'],
})
export class TexteListeTabComponent implements OnInit {
  @Input({ required: true }) type!: TypeListe;

  elements: ElementTexte[] = [];
  chargement = true;
  erreur = '';

  form!: UntypedFormGroup;
  editionId: string | null = null;
  formulaireOuvert = false;
  enregistrement = false;

  constructor(private fb: UntypedFormBuilder, private vitrineService: VitrineService) {}

  get libelles() {
    return this.type === 'formations'
      ? {
          titre: 'Formations',
          aide: 'Les formations mises en avant sur votre site (ex. DUT, Licence, Master), avec une courte description.',
          nouveau: 'Nouvelle formation',
          placeholderTitre: 'Ex. Licence',
          placeholderDescription: "Ex. Nous initions les étudiants à l'approche et à l'échange interdisciplinaire.",
          vide: 'Aucune formation créée : le site affichera vos niveaux et filières.',
        }
      : {
          titre: 'Pourquoi nous choisir ?',
          aide: 'Les points forts de votre établissement, affichés à côté de vos photos.',
          nouveau: 'Nouveau point fort',
          placeholderTitre: 'Ex. Une expérience universitaire exemplaire',
          placeholderDescription: 'Ex. Nous inculquons une culture de la qualité et de l’engagement…',
          vide: 'Aucun point fort créé.',
        };
  }

  ngOnInit(): void {
    this.form = this.fb.group({
      titre: ['', Validators.required],
      description: [''],
      ordre: [1, [Validators.required, Validators.min(1)]],
    });
    this.charger();
  }

  charger(): void {
    this.chargement = true;
    const requete: Observable<ElementTexte[]> =
      this.type === 'formations' ? this.vitrineService.findAllFormations() : this.vitrineService.findAllAtouts();
    requete.subscribe({
      next: (liste) => {
        this.elements = liste.sort((a, b) => a.ordre - b.ordre);
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger la liste.';
        this.chargement = false;
      },
    });
  }

  nouveau(): void {
    this.editionId = null;
    this.form.reset({ titre: '', description: '', ordre: this.elements.length + 1 });
    this.formulaireOuvert = true;
  }

  modifier(e: ElementTexte): void {
    this.editionId = e.id;
    this.form.patchValue(e);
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
    const valeur = this.form.value;
    let operation: Observable<unknown>;
    if (this.type === 'formations') {
      operation = this.editionId
        ? this.vitrineService.updateFormation(this.editionId, valeur)
        : this.vitrineService.createFormation(valeur);
    } else {
      operation = this.editionId
        ? this.vitrineService.updateAtout(this.editionId, valeur)
        : this.vitrineService.createAtout(valeur);
    }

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

  supprimer(e: ElementTexte): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer "${e.titre}" ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      const suppression =
        this.type === 'formations' ? this.vitrineService.deleteFormation(e.id) : this.vitrineService.deleteAtout(e.id);
      suppression.subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
