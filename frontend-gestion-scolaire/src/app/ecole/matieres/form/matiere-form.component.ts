import { Component, OnInit } from '@angular/core';

import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  MatiereService,
  SalleService,
  MatiereNiveauService,
  MatiereNiveauDto,
  NiveauService,
  NiveauDto,
  FiliereService,
  FiliereDto,
  ParametrageEvaluationService,
  ParametrageEvaluationDto,
  TypeEvaluation,
} from '@core';
import { Observable } from 'rxjs';
import Swal from 'sweetalert2';

/** Barème/coefficient par défaut d'un type d'évaluation pour le niveau de la ligne parente - cf. NOT-02. */
interface LigneParametrageEvaluation {
  id: string | null;
  typeEvaluation: TypeEvaluation;
  bareme: number;
  coefficient: number;
}

interface LigneCoefficient {
  matiereNiveauId: string | null;
  niveauId: string;
  filiereId: string | null;
  coefficient: number;
  volumeHoraireHebdo: number;
  parametragesEvaluation: LigneParametrageEvaluation[];
}

@Component({
  selector: 'app-matiere-form',
  standalone: true,
  imports: [ReactiveFormsModule, FormsModule, RouterLink],
  templateUrl: './matiere-form.component.html',
})
export class MatiereFormComponent implements OnInit {
  form!: UntypedFormGroup;
  typesSalle: string[] = [];
  modeEdition = false;
  matiereId: string | null = null;
  enregistrement = false;
  erreur = '';

  niveaux: NiveauDto[] = [];
  filieres: FiliereDto[] = [];
  coefficients: LigneCoefficient[] = [];

  constructor(
    private fb: UntypedFormBuilder,
    private matiereService: MatiereService,
    private matiereNiveauService: MatiereNiveauService,
    private niveauService: NiveauService,
    private filiereService: FiliereService,
    private parametrageEvaluationService: ParametrageEvaluationService,
    private salleService: SalleService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      libelle: ['', Validators.required],
      code: [''],
      typeSalle: [''],
    });
    this.salleService.findAll().subscribe({ next: (s) => this.proposerTypes(s.map((x) => x.typeEquipement)), error: () => undefined });

    this.niveauService.findAll().subscribe({ next: (n) => (this.niveaux = n) });
    this.filiereService.findAll().subscribe({ next: (f) => (this.filieres = f) });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.matiereId = id;
      this.matiereService.findById(id).subscribe({
        next: (matiere) => {
          this.proposerTypes([matiere.typeSalle]);
          this.form.patchValue({ ...matiere, typeSalle: matiere.typeSalle ?? '' });
        },
        error: () => (this.erreur = 'Impossible de charger la matière.'),
      });
      this.matiereNiveauService.findByMatiere(id).subscribe({
        next: (lignes) => {
          this.coefficients = lignes.map((l) => ({
            matiereNiveauId: l.id,
            niveauId: l.niveauId,
            filiereId: l.filiereId ?? null,
            coefficient: l.coefficient,
            volumeHoraireHebdo: l.volumeHoraireHebdo,
            parametragesEvaluation: this.parametragesParDefaut(),
          }));
          this.coefficients.forEach((ligne) => this.chargerParametragesEvaluation(ligne, id));
        },
      });
    }
  }

  private proposerTypes(types: (string | null)[]): void {
    this.typesSalle = [...new Set([...this.typesSalle, ...types.filter((t): t is string => !!t)])].sort((a, b) => a.localeCompare(b, 'fr'));
  }

  private parametragesParDefaut(): LigneParametrageEvaluation[] {
    return [
      { id: null, typeEvaluation: TypeEvaluation.DEVOIR, bareme: 20, coefficient: 1 },
      { id: null, typeEvaluation: TypeEvaluation.COMPOSITION, bareme: 20, coefficient: 2 },
      { id: null, typeEvaluation: TypeEvaluation.EXAMEN, bareme: 20, coefficient: 3 },
    ];
  }

  private chargerParametragesEvaluation(ligne: LigneCoefficient, matiereId: string): void {
    this.parametrageEvaluationService.findByNiveauEtMatiere(ligne.niveauId, matiereId).subscribe({
      next: (existants) => {
        ligne.parametragesEvaluation = this.parametragesParDefaut().map((defaut) => {
          const trouve = existants.find((e) => e.typeEvaluation === defaut.typeEvaluation);
          return trouve ? { id: trouve.id, typeEvaluation: trouve.typeEvaluation, bareme: trouve.bareme, coefficient: trouve.coefficient } : defaut;
        });
      },
    });
  }

  libelleTypeEvaluation(type: TypeEvaluation): string {
    switch (type) {
      case TypeEvaluation.DEVOIR: return 'Devoir';
      case TypeEvaluation.COMPOSITION: return 'Composition';
      case TypeEvaluation.EXAMEN: return 'Examen';
      default: return type;
    }
  }

  ajouterLigneCoefficient(): void {
    this.coefficients.push({
      matiereNiveauId: null,
      niveauId: this.niveaux[0]?.id ?? '',
      filiereId: null,
      coefficient: 1,
      volumeHoraireHebdo: 1,
      parametragesEvaluation: this.parametragesParDefaut(),
    });
  }

  supprimerLigneCoefficient(ligne: LigneCoefficient): void {
    if (!ligne.matiereNiveauId) {
      this.coefficients = this.coefficients.filter((c) => c !== ligne);
      return;
    }
    Swal.fire({
      icon: 'warning',
      title: 'Retirer ce niveau pour cette matière ?',
      showCancelButton: true,
      confirmButtonText: 'Retirer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.matiereNiveauService.delete(ligne.matiereNiveauId as string).subscribe({
        next: () => (this.coefficients = this.coefficients.filter((c) => c !== ligne)),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  nomNiveau(niveauId: string): string {
    return this.niveaux.find((n) => n.id === niveauId)?.libelle ?? '-';
  }

  nomFiliere(filiereId: string | null): string {
    if (!filiereId) return 'Toutes filières';
    return this.filieres.find((f) => f.id === filiereId)?.libelle ?? '-';
  }

  enregistrer(): void {
    const ligneInvalide = this.coefficients.some(
      (c) =>
        !c.niveauId ||
        !(c.coefficient > 0) ||
        !(c.volumeHoraireHebdo > 0) ||
        c.parametragesEvaluation.some((p) => !(p.bareme > 0) || !(p.coefficient > 0))
    );
    if (this.form.invalid || ligneInvalide) {
      this.form.markAllAsTouched();
      this.erreur = this.form.invalid
        ? "Veuillez corriger les champs invalides avant d'enregistrer."
        : "Chaque ligne doit avoir un niveau sélectionné, un coefficient et un volume horaire supérieurs à 0, ainsi qu'un barème et un coefficient d'évaluation supérieurs à 0 pour chaque type.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const operation = this.modeEdition
      ? this.matiereService.update(this.matiereId as string, this.form.value)
      : this.matiereService.create(this.form.value);

    operation.subscribe({
      next: (matiere) => this.enregistrerCoefficients(matiere.id),
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }

  private enregistrerCoefficients(matiereId: string): void {
    if (!this.coefficients.length) {
      this.enregistrement = false;
      Swal.fire({ icon: 'success', title: 'Matière enregistrée', timer: 1500, showConfirmButton: false });
      this.router.navigate(['/ecole/matieres']);
      return;
    }
    let restantes = this.coefficients.length;
    let echec = false;
    const terminer = () => {
      restantes -= 1;
      if (restantes > 0) return;
      if (echec) {
        this.enregistrement = false;
        this.erreur = 'La matière a été enregistrée, mais un ou plusieurs coefficients ont échoué.';
        return;
      }
      this.enregistrerParametragesEvaluation(matiereId);
    };

    this.coefficients.forEach((ligne) => {
      const payload = {
        matiereId,
        niveauId: ligne.niveauId,
        filiereId: ligne.filiereId || null,
        coefficient: ligne.coefficient,
        volumeHoraireHebdo: ligne.volumeHoraireHebdo,
      };
      const op: Observable<MatiereNiveauDto> = ligne.matiereNiveauId
        ? this.matiereNiveauService.update(ligne.matiereNiveauId, payload)
        : this.matiereNiveauService.create(payload);
      op.subscribe({
        next: (sauvegardee) => {
          ligne.matiereNiveauId = sauvegardee.id;
          terminer();
        },
        error: () => {
          echec = true;
          terminer();
        },
      });
    });
  }

  /** Enregistre le barème/coefficient par type d'évaluation de chaque niveau configuré - cf. NOT-02. */
  private enregistrerParametragesEvaluation(matiereId: string): void {
    const taches: { niveauId: string; ligne: LigneParametrageEvaluation }[] = [];
    this.coefficients.forEach((c) => c.parametragesEvaluation.forEach((p) => taches.push({ niveauId: c.niveauId, ligne: p })));

    if (!taches.length) {
      this.enregistrement = false;
      Swal.fire({ icon: 'success', title: 'Matière enregistrée', timer: 1500, showConfirmButton: false });
      this.router.navigate(['/ecole/matieres']);
      return;
    }

    let restantes = taches.length;
    let echec = false;
    const terminer = () => {
      restantes -= 1;
      if (restantes > 0) return;
      this.enregistrement = false;
      if (echec) {
        this.erreur = "La matière a été enregistrée, mais le paramétrage de certaines évaluations a échoué.";
        return;
      }
      Swal.fire({ icon: 'success', title: 'Matière enregistrée', timer: 1500, showConfirmButton: false });
      this.router.navigate(['/ecole/matieres']);
    };

    taches.forEach(({ niveauId, ligne }) => {
      const payload = {
        niveauId,
        matiereId,
        typeEvaluation: ligne.typeEvaluation,
        bareme: ligne.bareme,
        coefficient: ligne.coefficient,
      };
      const op: Observable<ParametrageEvaluationDto> = ligne.id
        ? this.parametrageEvaluationService.update(ligne.id, payload)
        : this.parametrageEvaluationService.create(payload);
      op.subscribe({
        next: (sauvegardee) => {
          ligne.id = sauvegardee.id;
          terminer();
        },
        error: () => {
          echec = true;
          terminer();
        },
      });
    });
  }
}
