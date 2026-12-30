import { Component, OnInit } from '@angular/core';

import { ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BAREME_MAX_PAR_CYCLE, CYCLES, Cycle, EtablissementService, LIBELLES_CYCLE, NiveauReferentiel, NiveauService, REFERENTIEL_NIVEAUX } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-niveau-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './niveau-form.component.html',
})
export class NiveauFormComponent implements OnInit {
  form!: UntypedFormGroup;
  modeEdition = false;
  niveauId: string | null = null;
  enregistrement = false;
  erreur = '';
  /** Cycles proposés : uniquement ceux du profil de l'établissement. */
  cyclesAutorises: Cycle[] = [];
  readonly libellesCycle = LIBELLES_CYCLE;
  /** Niveaux du référentiel proposés pour les cycles du profil (à la création seulement). */
  referentiel: { cycle: Cycle; niveaux: NiveauReferentiel[] }[] = [];
  /** Exemple du champ libellé, pris dans le premier cycle autorisé. */
  exempleLibelle = 'Ex. 7e année';

  constructor(
    private fb: UntypedFormBuilder,
    private niveauService: NiveauService,
    private etablissementService: EtablissementService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.form = this.fb.group({
      libelle: ['', Validators.required],
      ordre: [1, [Validators.required, Validators.min(1)]],
      cycle: [null, Validators.required],
      bareme: [null],
    });

    this.etablissementService.profil().subscribe({
      next: (profil) => {
        this.cyclesAutorises = CYCLES.filter((c) => profil.cyclesAutorises.includes(c));
        this.referentiel = this.cyclesAutorises.map((cycle) => ({ cycle, niveaux: REFERENTIEL_NIVEAUX[cycle] }));
        const premier = this.referentiel[0]?.niveaux[0];
        if (premier) {
          this.exempleLibelle = `Ex. ${premier.libelle}`;
        }
        // Un seul cycle possible (ex. lycée) : présélectionné.
        if (this.cyclesAutorises.length === 1 && !this.form.value.cycle) {
          this.form.patchValue({ cycle: this.cyclesAutorises[0] });
        }
      },
      error: () => (this.erreur = "Impossible de charger le profil de l'établissement."),
    });

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'nouveau') {
      this.modeEdition = true;
      this.niveauId = id;
      this.niveauService.findById(id).subscribe({
        next: (niveau) => this.form.patchValue(niveau),
        error: () => (this.erreur = 'Impossible de charger le niveau.'),
      });
    }
  }

  get baremeDuCycle(): string {
    const cycle = this.form.value.cycle as Cycle | null;
    return cycle ? `sur ${BAREME_MAX_PAR_CYCLE[cycle]}` : 'sur 10 ou sur 20';
  }

  /** Choix d'un niveau du référentiel : remplit libellé, ordre et cycle (modifiables ensuite). */
  choisirReferentiel(valeur: string): void {
    if (!valeur) {
      return;
    }
    const [cycle, libelle] = valeur.split('|') as [Cycle, string];
    const niveau = REFERENTIEL_NIVEAUX[cycle]?.find((n) => n.libelle === libelle);
    if (niveau) {
      this.form.patchValue({ libelle: niveau.libelle, ordre: niveau.ordre, cycle });
    }
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erreur = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreur = '';

    const operation = this.modeEdition
      ? this.niveauService.update(this.niveauId as string, this.form.value)
      : this.niveauService.create(this.form.value);

    operation.subscribe({
      next: () => {
        Swal.fire({ icon: 'success', title: 'Niveau enregistré', timer: 1500, showConfirmButton: false });
        this.router.navigate(['/ecole/niveaux']);
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreur = err?.message || "Échec de l'enregistrement.";
      },
    });
  }
}
