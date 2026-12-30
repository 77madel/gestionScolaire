import { Component, OnInit } from '@angular/core';

import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AnneeScolaireService, ClasseService, NiveauService, NiveauDto, EnseignantService, EnseignantDto, FiliereService, FiliereDto, ProfilService, SalleDto, SalleService, VACATIONS } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-classe-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './classe-form.component.html',
})
export class ClasseFormComponent implements OnInit {
  form!: UntypedFormGroup;
  modeEdition = false;
  classeId: string | null = null;
  enregistrement = false;
  erreur = '';
  niveaux: NiveauDto[] = [];
  niveauxCharges = false;
  enseignants: EnseignantDto[] = [];
  filieres: FiliereDto[] = [];
  salles: SalleDto[] = [];
  readonly vacations = VACATIONS;
  private anneeScolaireId = '';
  /**
   * Une classe appartient à l'année scolaire active : sans année active, l'enregistrement partait
   * avec un anneeScolaireId vide et le serveur répondait "anneeScolaireId : must not be null".
   */
  anneeActiveManquante = false;

  /** La filière (série, parcours) ne concerne que les établissements universitaires. */
  get afficherFiliere(): boolean {
    return this.profilService.profil()?.profil === 'UNIVERSITE';
  }

  constructor(
    private fb: UntypedFormBuilder,
    private classeService: ClasseService,
    private niveauService: NiveauService,
    private enseignantService: EnseignantService,
    private filiereService: FiliereService,
    private anneeScolaireService: AnneeScolaireService,
    private salleService: SalleService,
    private route: ActivatedRoute,
    private router: Router,
    readonly profilService: ProfilService
  ) {}

  ngOnInit(): void {
    this.profilService.charger().subscribe();
    this.form = this.fb.group({
      nom: ['', Validators.required],
      niveauId: ['', Validators.required],
      effectifMax: [40, [Validators.required, Validators.min(1)]],
      professeurPrincipalId: [''],
      filiereId: [''],
      vacation: ['JOURNEE'],
      salleId: [''],
    });

    this.niveauService.findAll().subscribe({
      next: (n) => {
        this.niveaux = n;
        this.niveauxCharges = true;
      },
      error: () => (this.erreur = 'Impossible de charger les niveaux.'),
    });
    this.enseignantService.findAll({ size: 200 }).subscribe({ next: (p) => (this.enseignants = p.content) });
    this.salleService.findAll().subscribe({ next: (s) => (this.salles = s), error: () => undefined });
    this.filiereService.findAll().subscribe({ next: (f) => (this.filieres = f) });
    this.anneeScolaireService.findActive().subscribe({
      next: (a) => {
        if (!this.modeEdition) this.anneeScolaireId = a.id;
        this.anneeActiveManquante = false;
      },
      error: () => (this.anneeActiveManquante = !this.modeEdition),
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.classeId = id;
      this.classeService.findById(id).subscribe({
        next: (classe) => {
          this.anneeScolaireId = classe.anneeScolaireId;
          this.form.patchValue({
            nom: classe.nom,
            niveauId: classe.niveauId,
            effectifMax: classe.effectifMax,
            professeurPrincipalId: classe.professeurPrincipalId ?? '',
            filiereId: classe.filiereId ?? '',
            vacation: classe.vacation,
            salleId: classe.salleId ?? '',
          });
        },
        error: () => (this.erreur = 'Impossible de charger la classe.'),
      });
    }
  }

  enregistrer(): void {
    if (!this.anneeScolaireId) {
      this.erreur = this.anneeActiveManquante
        ? "Aucune année scolaire active : activez une année dans « Années scolaires » avant de créer une classe."
        : "L'année scolaire est encore en cours de chargement, réessayez dans un instant.";
      return;
    }
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const payload = {
      ...this.form.value,
      professeurPrincipalId: this.form.value.professeurPrincipalId || null,
      filiereId: this.afficherFiliere ? this.form.value.filiereId || null : null,
      salleId: this.form.value.salleId || null,
      anneeScolaireId: this.anneeScolaireId,
    };

    const operation = this.modeEdition
      ? this.classeService.update(this.classeId as string, payload)
      : this.classeService.create(payload);

    operation.subscribe({
      next: () => {
        Swal.fire({ icon: 'success', title: 'Classe enregistrée', timer: 1500, showConfirmButton: false });
        this.router.navigate(['/ecole/classes']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
