import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import Swal from 'sweetalert2';
import {
  AffectationEnseignantDto,
  AffectationEnseignantService,
  AnneeScolaireService,
  AuthService,
  BAREME_MAX_PAR_CYCLE,
  BAREME_MAX_PAR_DEFAUT,
  NiveauService,
  ClasseService,
  ClasseDto,
  PeriodeService,
  PeriodeDto,
  MatiereService,
  MatiereDto,
  EnseignantService,
  EnseignantDto,
  EvaluationService,
  ParametrageEvaluationDto,
  ParametrageEvaluationService,
  Role,
  TypeEvaluation,
} from '@core';

@Component({
  selector: 'app-evaluation-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './evaluation-form.component.html',
})
export class EvaluationFormComponent implements OnInit {
  form!: UntypedFormGroup;
  classes: ClasseDto[] = [];
  periodes: PeriodeDto[] = [];
  /** Vrai une fois les périodes de l'année active chargées : distingue "aucune période" du chargement. */
  periodesChargees = false;
  erreurPeriodes = '';
  matieres: MatiereDto[] = [];
  enseignants: EnseignantDto[] = [];
  enregistrement = false;
  erreur = '';
  readonly TypeEvaluation = TypeEvaluation;

  /** Enseignant connecté : ses classes/matières sont restreintes à ses affectations réelles - cf. NOT-01. */
  estEnseignant = false;
  enseignantConnecte: EnseignantDto | null = null;
  private affectations: AffectationEnseignantDto[] = [];
  classesDisponibles: ClasseDto[] = [];
  matieresDisponibles: MatiereDto[] = [];

  /** Barème/coefficient configurés par niveau/matière, utilisés pour pré-remplir le formulaire - cf. NOT-02. */
  private parametrages: ParametrageEvaluationDto[] = [];

  /** Note la plus haute de chaque niveau : celle du niveau, sinon celle de son cycle. */
  private baremeParNiveau = new Map<string, number>();
  baremeMax = BAREME_MAX_PAR_DEFAUT;

  get periodeSelectionnee(): PeriodeDto | null {
    return this.periodes.find((p) => p.id === this.form?.value.periodeId) ?? null;
  }

  /** La date de l'évaluation doit être comprise dans les dates de la période choisie. */
  private dateDansPeriodeValidator = (group: AbstractControl): ValidationErrors | null => {
    const periode = this.periodeSelectionnee;
    const date = group.get('date')?.value;
    if (!periode || !date) return null;
    if (date < periode.dateDebut || date > periode.dateFin) {
      return { dateHorsPeriode: true };
    }
    return null;
  };

  constructor(
    private fb: UntypedFormBuilder,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private periodeService: PeriodeService,
    private matiereService: MatiereService,
    private enseignantService: EnseignantService,
    private affectationEnseignantService: AffectationEnseignantService,
    private evaluationService: EvaluationService,
    private parametrageEvaluationService: ParametrageEvaluationService,
    private authService: AuthService,
    private router: Router,
    private niveauService: NiveauService
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group(
      {
        classeId: ['', Validators.required],
        matiereId: ['', Validators.required],
        enseignantId: ['', Validators.required],
        periodeId: ['', Validators.required],
        typeEvaluation: [TypeEvaluation.DEVOIR, Validators.required],
        libelle: ['', Validators.maxLength(100)],
        date: [new Date().toISOString().substring(0, 10), Validators.required],
        bareme: [BAREME_MAX_PAR_DEFAUT, [Validators.required, Validators.min(1), Validators.max(BAREME_MAX_PAR_DEFAUT)]],
        coefficient: [1, [Validators.required, Validators.min(0.5)]],
      },
      { validators: this.dateDansPeriodeValidator }
    );

    const session = this.authService.sessionValue;
    this.estEnseignant = session?.role === Role.ENSEIGNANT;

    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.niveauService.findAll().subscribe({
      next: (niveaux) => {
        this.baremeParNiveau = new Map(niveaux.filter((n) => n.id && n.cycle).map((n) => [n.id, n.bareme ?? BAREME_MAX_PAR_CYCLE[n.cycle]]));
        this.appliquerBaremeMax();
      },
    });

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.periodeService.findByAnneeScolaire(annee.id).subscribe({
          next: (p) => {
            this.periodes = p;
            this.periodesChargees = true;
          },
          error: () => {
            this.erreurPeriodes = 'Impossible de charger les périodes de l\'année scolaire active.';
            this.periodesChargees = true;
          },
        });

        if (this.estEnseignant && session) {
          this.enseignantService.findParUtilisateur(session.userId).subscribe({
            next: (enseignant) => {
              this.enseignantConnecte = enseignant;
              this.form.patchValue({ enseignantId: enseignant.id });
              this.affectationEnseignantService.findByEnseignant(enseignant.id, annee.id).subscribe({
                next: (affectations) => {
                  this.affectations = affectations;
                  this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
                    next: (page) => {
                      const classeIds = new Set(affectations.map((a) => a.classeId));
                      this.classesDisponibles = page.content.filter((c) => classeIds.has(c.id));
                    },
                  });
                },
              });
            },
            error: () => (this.erreur = "Aucun profil enseignant n'est lié à votre compte."),
          });
        } else {
          this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
            next: (page) => {
              this.classes = page.content;
              this.classesDisponibles = page.content;
            },
          });
          this.enseignantService.findAll({ size: 200 }).subscribe({ next: (p) => (this.enseignants = p.content) });
        }
      },
      error: () => (this.erreur = "Aucune année scolaire active n'est configurée côté serveur."),
    });
  }

  /** Les matières proposées pour un enseignant dépendent de la classe choisie (il n'enseigne pas forcément toutes ses matières dans toutes ses classes). */
  changerClasse(): void {
    this.form.patchValue({ matiereId: '' });
    this.parametrages = [];
    this.appliquerBaremeMax();
    if (!this.estEnseignant) {
      this.matieresDisponibles = this.matieres;
      return;
    }
    const classeId = this.form.value.classeId;
    const matiereIds = new Set(this.affectations.filter((a) => a.classeId === classeId).map((a) => a.matiereId));
    this.matieresDisponibles = this.matieres.filter((m) => matiereIds.has(m.id));
  }

  /** Borne le barème à la note maximale du cycle de la classe choisie. */
  appliquerBaremeMax(): void {
    const niveauId = this.classesDisponibles.find((c) => c.id === this.form.value.classeId)?.niveauId;
    this.baremeMax = (niveauId && this.baremeParNiveau.get(niveauId)) || BAREME_MAX_PAR_DEFAUT;
    const bareme = this.form.get('bareme');
    bareme?.setValidators([Validators.required, Validators.min(1), Validators.max(this.baremeMax)]);
    if (Number(bareme?.value) > this.baremeMax) {
      bareme?.setValue(this.baremeMax);
    }
    bareme?.updateValueAndValidity();
  }

  /** Charge le barème/coefficient paramétrés pour le niveau de la classe choisie et la matière sélectionnée - cf. NOT-02. */
  changerMatiere(): void {
    const classeId = this.form.value.classeId;
    const matiereId = this.form.value.matiereId;
    const niveauId = this.classesDisponibles.find((c) => c.id === classeId)?.niveauId;
    if (!niveauId || !matiereId) {
      this.parametrages = [];
      return;
    }
    this.parametrageEvaluationService.findByNiveauEtMatiere(niveauId, matiereId).subscribe({
      next: (parametrages) => {
        this.parametrages = parametrages;
        this.appliquerParametrageParDefaut();
      },
      error: () => (this.parametrages = []),
    });
  }

  /**
   * Pré-remplit barème/coefficient à partir du paramétrage niveau/matière (cf. NOT-02) si défini pour ce type,
   * sinon suggère un coefficient usuel (composition/examen comptent plus qu'un devoir). Reste modifiable au cas par cas.
   */
  appliquerParametrageParDefaut(): void {
    const type = this.form.value.typeEvaluation as TypeEvaluation;
    const parametrage = this.parametrages.find((p) => p.typeEvaluation === type);
    if (parametrage) {
      this.form.patchValue({ bareme: parametrage.bareme, coefficient: parametrage.coefficient });
      return;
    }
    const suggestions: Record<TypeEvaluation, number> = {
      [TypeEvaluation.DEVOIR]: 1,
      [TypeEvaluation.INTERROGATION]: 1,
      [TypeEvaluation.COMPOSITION]: 2,
      [TypeEvaluation.EXAMEN]: 3,
    };
    this.form.patchValue({ bareme: this.baremeMax, coefficient: suggestions[type] });
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    this.evaluationService.create(this.form.value).subscribe({
      next: () => {
        Swal.fire({ icon: 'success', title: 'Évaluation créée', timer: 1500, showConfirmButton: false });
        this.router.navigate(['/ecole/evaluations']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
