import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import {
  AnneeScolaireService,
  ClasseService,
  ClasseDto,
  EleveService,
  EleveDto,
  InscriptionService,
  TypeInscription,
} from '@core';

@Component({
  selector: 'app-inscription-form',
  standalone: true,
  imports: [CommonModule, FormsModule, ReactiveFormsModule, RouterLink],
  templateUrl: './inscription-form.component.html',
})
export class InscriptionFormComponent implements OnInit {
  form!: UntypedFormGroup;
  classes: ClasseDto[] = [];
  enregistrement = false;
  erreur = '';
  readonly TypeInscription = TypeInscription;

  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  eleveSelectionne: EleveDto | null = null;
  rechercheEnCours = false;

  constructor(
    private fb: UntypedFormBuilder,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private eleveService: EleveService,
    private inscriptionService: InscriptionService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      classeId: ['', Validators.required],
      type: [TypeInscription.NOUVELLE, Validators.required],
    });

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
          next: (page) => (this.classes = page.content),
        });
      },
      error: () => (this.erreur = "Aucune année scolaire active n'est configurée côté serveur."),
    });
  }

  rechercherEleve(): void {
    if (!this.rechercheEleve.trim()) {
      this.resultatsEleves = [];
      return;
    }
    this.rechercheEnCours = true;
    this.eleveService.findAll({ q: this.rechercheEleve, size: 10 }).subscribe({
      next: (page) => {
        this.resultatsEleves = page.content;
        this.rechercheEnCours = false;
      },
      error: () => (this.rechercheEnCours = false),
    });
  }

  selectionnerEleve(eleve: EleveDto): void {
    this.eleveSelectionne = eleve;
    this.resultatsEleves = [];
    this.rechercheEleve = '';
  }

  changerEleve(): void {
    this.eleveSelectionne = null;
  }

  enregistrer(): void {
    if (!this.eleveSelectionne) {
      this.erreur = 'Veuillez sélectionner un élève.';
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    this.inscriptionService
      .inscrire(this.eleveSelectionne.id, this.form.value.classeId, this.form.value.type)
      .subscribe({
        next: () => this.router.navigate(['/ecole/inscriptions']),
        error: (err) => {
          this.enregistrement = false;
          this.erreur = err?.message || "Échec de l'inscription.";
        },
      });
  }
}
