import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, FormsModule, ReactiveFormsModule, UntypedFormBuilder, UntypedFormGroup, ValidationErrors, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { forkJoin } from 'rxjs';
import {
  AbsenceDto,
  AbsenceService,
  AnneeScolaireService,
  AuthService,
  CanalNotification,
  ClasseDto,
  ClasseService,
  CreneauEdtDto,
  CreneauEdtService,
  EnseignantDto,
  EnseignantService,
  ExportService,
  JourSemaine,
  MatiereDto,
  MatiereService,
  NotificationService,
  ParametresGenerationEdt,
  SalleDto,
  SalleService,
  SiDroitEcoleDirective,
  TypeAbsence,
  TypeNotification,
} from '@core';
import Swal from 'sweetalert2';

/** L'heure de fin doit être postérieure à l'heure de début, par cohérence avec la contrainte SQL ck_creneau_heures. */
function heuresCoherentesValidator(group: AbstractControl): ValidationErrors | null {
  const heureDebut = group.get('heureDebut')?.value;
  const heureFin = group.get('heureFin')?.value;
  if (heureDebut && heureFin && heureFin <= heureDebut) {
    return { heuresIncoherentes: true };
  }
  return null;
}

/** Mêmes bornes que ParametresGenerationEdtDto côté serveur (CreneauEdtServiceImpl.validerParametres). */
function parametresGenerationCoherentsValidator(group: AbstractControl): ValidationErrors | null {
  const debutMatin = group.get('heureDebutMatin')?.value;
  const finMatin = group.get('heureFinMatin')?.value;
  if (debutMatin && finMatin && finMatin <= debutMatin) {
    return { matinIncoherent: true };
  }
  const debutApresMidi = group.get('heureDebutApresMidi')?.value;
  const finApresMidi = group.get('heureFinApresMidi')?.value;
  if (debutApresMidi && finApresMidi && finApresMidi <= debutApresMidi) {
    return { apresMidiIncoherent: true };
  }
  return null;
}

const JOURS_ORDONNES: JourSemaine[] = [
  JourSemaine.LUNDI,
  JourSemaine.MARDI,
  JourSemaine.MERCREDI,
  JourSemaine.JEUDI,
  JourSemaine.VENDREDI,
  JourSemaine.SAMEDI,
];

@Component({
  selector: 'app-emploi-du-temps',
  standalone: true,
  imports: [SiDroitEcoleDirective, CommonModule, FormsModule, ReactiveFormsModule, RouterLink, FeatherModule],
  templateUrl: './emploi-du-temps.component.html',
  styleUrls: ['./emploi-du-temps.component.scss'],
})
export class EmploiDuTempsComponent implements OnInit {
  readonly jours = JOURS_ORDONNES;

  vue: 'classe' | 'enseignant' | 'salle' = 'classe';
  classes: ClasseDto[] = [];
  enseignants: EnseignantDto[] = [];
  matieres: MatiereDto[] = [];
  salles: SalleDto[] = [];

  classeId = '';
  enseignantId = '';
  salleId = '';
  private anneeScolaireId = '';

  creneaux: CreneauEdtDto[] = [];
  chargementFiltres = true;
  chargementCreneaux = false;
  erreur = '';

  afficherFormulaire = false;
  formulaire!: UntypedFormGroup;
  enregistrement = false;
  erreurFormulaire = '';

  afficherFormulaireGeneration = false;
  formulaireGeneration!: UntypedFormGroup;
  generationEnCours = false;
  erreurGeneration = '';

  readonly TypeAbsence = TypeAbsence;
  modifications: AbsenceDto[] = [];
  chargementModifications = false;

  constructor(
    private fb: UntypedFormBuilder,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private enseignantService: EnseignantService,
    private salleService: SalleService,
    private creneauEdtService: CreneauEdtService,
    private absenceService: AbsenceService,
    private notificationService: NotificationService,
    private authService: AuthService,
    private exportService: ExportService
  ) {}

  ngOnInit(): void {
    this.formulaire = this.fb.group(
      {
        matiereId: ['', Validators.required],
        enseignantId: ['', Validators.required],
        salleId: ['', Validators.required],
        jourSemaine: [JourSemaine.LUNDI, Validators.required],
        heureDebut: ['08:00', Validators.required],
        heureFin: ['10:00', Validators.required],
      },
      { validators: heuresCoherentesValidator }
    );

    this.formulaireGeneration = this.fb.group(
      {
        jours: [[JourSemaine.LUNDI, JourSemaine.MARDI, JourSemaine.MERCREDI, JourSemaine.JEUDI, JourSemaine.VENDREDI], Validators.required],
        heureDebutMatin: ['08:00', Validators.required],
        heureFinMatin: ['12:00', Validators.required],
        heureDebutApresMidi: ['14:00'],
        heureFinApresMidi: ['17:00'],
        dureeCreneauMinutes: [60, [Validators.required, Validators.min(1)]],
      },
      { validators: parametresGenerationCoherentsValidator }
    );

    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.salleService.findAll().subscribe({ next: (s) => (this.salles = s) });
    this.enseignantService.findAll({ size: 200 }).subscribe({ next: (p) => (this.enseignants = p.content) });

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireId = annee.id;
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
          next: (page) => {
            this.classes = page.content;
            this.chargementFiltres = false;
          },
        });
      },
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargementFiltres = false;
      },
    });
  }

  changerVue(vue: 'classe' | 'enseignant' | 'salle'): void {
    this.vue = vue;
    this.classeId = '';
    this.enseignantId = '';
    this.salleId = '';
    this.creneaux = [];
    this.modifications = [];
    this.afficherFormulaire = false;
    this.afficherFormulaireGeneration = false;
  }

  charger(): void {
    this.afficherFormulaire = false;
    if (this.vue === 'classe' && this.classeId) {
      this.chargementCreneaux = true;
      this.creneauEdtService.findByClasse(this.classeId, this.anneeScolaireId).subscribe({
        next: (c) => {
          this.creneaux = c;
          this.chargementCreneaux = false;
        },
        error: () => {
          this.erreur = "Impossible de charger l'emploi du temps.";
          this.chargementCreneaux = false;
        },
      });
      this.chargerModifications();
    } else if (this.vue === 'enseignant' && this.enseignantId) {
      this.chargementCreneaux = true;
      this.creneauEdtService.findByEnseignant(this.enseignantId, this.anneeScolaireId).subscribe({
        next: (c) => {
          this.creneaux = c;
          this.chargementCreneaux = false;
        },
        error: () => {
          this.erreur = "Impossible de charger l'emploi du temps.";
          this.chargementCreneaux = false;
        },
      });
    } else if (this.vue === 'salle' && this.salleId) {
      this.chargementCreneaux = true;
      this.creneauEdtService.findBySalle(this.salleId, this.anneeScolaireId).subscribe({
        next: (c) => {
          this.creneaux = c;
          this.chargementCreneaux = false;
        },
        error: () => {
          this.erreur = "Impossible de charger l'emploi du temps.";
          this.chargementCreneaux = false;
        },
      });
    }
  }

  creneauxDuJour(jour: JourSemaine): CreneauEdtDto[] {
    return this.creneaux
      .filter((c) => c.jourSemaine === jour)
      .sort((a, b) => a.heureDebut.localeCompare(b.heureDebut));
  }

  libelleJour(jour: JourSemaine): string {
    return jour.charAt(0) + jour.slice(1).toLowerCase();
  }

  libelleMatiere(id: string): string {
    return this.matieres.find((m) => m.id === id)?.libelle ?? '-';
  }

  libelleEnseignant(id: string): string {
    const e = this.enseignants.find((x) => x.id === id);
    return e ? `${e.nom} ${e.prenom}` : '-';
  }

  libelleSalle(id: string): string {
    return this.salles.find((s) => s.id === id)?.nom ?? '-';
  }

  libelleClasse(id: string): string {
    return this.classes.find((c) => c.id === id)?.nom ?? '-';
  }

  ouvrirFormulaire(): void {
    this.erreurFormulaire = '';
    this.afficherFormulaire = true;
    this.afficherFormulaireGeneration = false;
  }

  ouvrirFormulaireGeneration(): void {
    this.erreurGeneration = '';
    this.afficherFormulaireGeneration = true;
    this.afficherFormulaire = false;
  }

  jourSelectionne(jour: JourSemaine): boolean {
    return (this.formulaireGeneration.value.jours as JourSemaine[]).includes(jour);
  }

  basculerJour(jour: JourSemaine): void {
    const jours: JourSemaine[] = this.formulaireGeneration.value.jours ?? [];
    const prochain = jours.includes(jour) ? jours.filter((j) => j !== jour) : [...jours, jour];
    this.formulaireGeneration.patchValue({ jours: prochain });
  }

  genererEdt(): void {
    if (!this.classeId) return;
    if (this.formulaireGeneration.invalid || !this.formulaireGeneration.value.jours?.length) {
      this.formulaireGeneration.markAllAsTouched();
      this.erreurGeneration = !this.formulaireGeneration.value.jours?.length
        ? 'Sélectionnez au moins un jour.'
        : "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }

    const v = this.formulaireGeneration.value;
    const parametres: ParametresGenerationEdt = {
      jours: v.jours,
      heureDebutMatin: v.heureDebutMatin,
      heureFinMatin: v.heureFinMatin,
      heureDebutApresMidi: v.heureDebutApresMidi || null,
      heureFinApresMidi: v.heureFinApresMidi || null,
      dureeCreneauMinutes: Number(v.dureeCreneauMinutes),
    };

    this.generationEnCours = true;
    this.erreurGeneration = '';

    this.creneauEdtService.genererPourClasse(this.classeId, this.anneeScolaireId, parametres).subscribe({
      next: (resultat) => {
        this.generationEnCours = false;
        this.afficherFormulaireGeneration = false;
        this.charger();

        const avertissementsHtml = resultat.avertissements.length
          ? `<ul class="text-start small">${resultat.avertissements.map((a) => `<li>${a}</li>`).join('')}</ul>`
          : '';

        Swal.fire({
          icon: resultat.avertissements.length ? 'warning' : 'success',
          title: 'Génération terminée',
          html: `${resultat.creneauxCrees.length} créneau(x) créé(s).${avertissementsHtml}`,
        });
      },
      error: (err) => {
        this.generationEnCours = false;
        this.erreurGeneration = err?.message || 'Échec de la génération.';
      },
    });
  }

  ajouterCreneau(): void {
    if (this.vue !== 'classe' || !this.classeId) {
      this.erreurFormulaire = "Passez en vue 'Par classe' pour ajouter un créneau.";
      return;
    }
    if (this.formulaire.invalid) {
      this.formulaire.markAllAsTouched();
      this.erreurFormulaire = "Veuillez corriger les champs invalides avant d'enregistrer.";
      return;
    }
    this.enregistrement = true;
    this.erreurFormulaire = '';

    const payload = {
      ...this.formulaire.value,
      classeId: this.classeId,
      anneeScolaireId: this.anneeScolaireId,
      heureDebut: `${this.formulaire.value.heureDebut}:00`,
      heureFin: `${this.formulaire.value.heureFin}:00`,
    };

    this.creneauEdtService.create(payload).subscribe({
      next: () => {
        this.enregistrement = false;
        this.afficherFormulaire = false;
        this.charger();
      },
      error: (err) => {
        this.enregistrement = false;
        this.erreurFormulaire = err?.message || "Échec de la création (conflit possible).";
      },
    });
  }

  supprimer(creneau: CreneauEdtDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer ce créneau ?',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.creneauEdtService.delete(creneau.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  /** Exporte l'emploi du temps affiché (classe/enseignant/salle) en PDF - cf. EDT-07. */
  exporterEdt(): void {
    if (this.vue === 'classe' && this.classeId) {
      this.exportService.exporterEdtClasse(this.classeId, this.anneeScolaireId, `edt-${this.libelleClasse(this.classeId)}.pdf`);
    } else if (this.vue === 'enseignant' && this.enseignantId) {
      this.exportService.exporterEdtEnseignant(this.enseignantId, this.anneeScolaireId, `edt-${this.libelleEnseignant(this.enseignantId)}.pdf`);
    } else if (this.vue === 'salle' && this.salleId) {
      this.exportService.exporterEdtSalle(this.salleId, this.anneeScolaireId, `edt-${this.libelleSalle(this.salleId)}.pdf`);
    }
  }

  // ---------- Modifications ponctuelles (absence enseignant / remplacement / déplacement) - cf. EDT-06 ----------

  private chargerModifications(): void {
    if (!this.classeId) return;
    this.chargementModifications = true;
    const debut = new Date().toISOString().substring(0, 10);
    const dansSoixanteJours = new Date(Date.now() + 60 * 24 * 60 * 60 * 1000).toISOString().substring(0, 10);
    this.absenceService.findModificationsPonctuellesClasse(this.classeId, debut, dansSoixanteJours).subscribe({
      next: (m) => {
        this.modifications = m;
        this.chargementModifications = false;
      },
      error: () => {
        this.chargementModifications = false;
      },
    });
  }

  libelleTypeModification(type: TypeAbsence): string {
    switch (type) {
      case TypeAbsence.ABSENCE_ENSEIGNANT: return 'Absence enseignant';
      case TypeAbsence.REMPLACEMENT: return 'Remplacement';
      case TypeAbsence.DEPLACEMENT: return 'Déplacement';
      default: return String(type);
    }
  }

  declarerAbsenceEnseignant(creneau: CreneauEdtDto): void {
    const utilisateurId = this.authService.sessionValue?.userId;
    if (!utilisateurId) return;

    Swal.fire({
      title: `Déclarer l'absence de ${this.libelleEnseignant(creneau.enseignantId)}`,
      html: `
        <div class="text-start">
          <label class="form-label">Date du cours concerné *</label>
          <input id="swal-date" type="date" class="form-control mb-2">
          <label class="form-label">Motif (optionnel)</label>
          <input id="swal-motif" type="text" class="form-control" placeholder="Ex. maladie, formation...">
        </div>`,
      showCancelButton: true,
      confirmButtonText: 'Déclarer',
      cancelButtonText: 'Annuler',
      preConfirm: () => {
        const date = (document.getElementById('swal-date') as HTMLInputElement)?.value;
        const motif = (document.getElementById('swal-motif') as HTMLInputElement)?.value;
        if (!date) {
          Swal.showValidationMessage('La date est obligatoire.');
          return false;
        }
        return { date, motif };
      },
    }).then((result) => {
      if (!result.isConfirmed || !result.value) return;
      this.absenceService.declarerAbsenceEnseignant({
        enseignantId: creneau.enseignantId,
        creneauId: creneau.id,
        date: result.value.date,
        motif: result.value.motif || undefined,
        saisiParId: utilisateurId,
      }).subscribe({
        next: () => {
          this.chargerModifications();
          Swal.fire({ icon: 'success', title: 'Absence déclarée', timer: 1200, showConfirmButton: false });
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'opération a échoué." }),
      });
    });
  }

  deplacerCours(creneau: CreneauEdtDto): void {
    const utilisateurId = this.authService.sessionValue?.userId;
    if (!utilisateurId) return;

    Swal.fire({
      title: `Déplacer le cours de ${this.libelleMatiere(creneau.matiereId)}`,
      html: `
        <div class="text-start">
          <label class="form-label">Date d'origine du cours *</label>
          <input id="swal-date-origine" type="date" class="form-control mb-2">
          <label class="form-label">Nouvelle date *</label>
          <input id="swal-nouvelle-date" type="date" class="form-control mb-2">
          <label class="form-label">Nouvelle heure début *</label>
          <input id="swal-nouvelle-heure-debut" type="time" class="form-control mb-2">
          <label class="form-label">Nouvelle heure fin *</label>
          <input id="swal-nouvelle-heure-fin" type="time" class="form-control mb-2">
          <label class="form-label">Nouvelle salle *</label>
          <select id="swal-nouvelle-salle" class="form-select mb-2">
            <option value="" disabled selected>Choisir une salle</option>
            ${this.salles.map((s) => `<option value="${s.id}">${s.nom}</option>`).join('')}
          </select>
          <label class="form-label">Motif (optionnel)</label>
          <input id="swal-motif" type="text" class="form-control" placeholder="Ex. salle indisponible...">
        </div>`,
      showCancelButton: true,
      confirmButtonText: 'Déplacer',
      cancelButtonText: 'Annuler',
      preConfirm: () => {
        const dateOrigine = (document.getElementById('swal-date-origine') as HTMLInputElement)?.value;
        const nouvelleDate = (document.getElementById('swal-nouvelle-date') as HTMLInputElement)?.value;
        const nouvelHeureDebut = (document.getElementById('swal-nouvelle-heure-debut') as HTMLInputElement)?.value;
        const nouvelHeureFin = (document.getElementById('swal-nouvelle-heure-fin') as HTMLInputElement)?.value;
        const nouvelleSalleId = (document.getElementById('swal-nouvelle-salle') as HTMLSelectElement)?.value;
        const motif = (document.getElementById('swal-motif') as HTMLInputElement)?.value;
        if (!dateOrigine || !nouvelleDate || !nouvelHeureDebut || !nouvelHeureFin || !nouvelleSalleId) {
          Swal.showValidationMessage('Tous les champs marqués * sont obligatoires.');
          return false;
        }
        return { dateOrigine, nouvelleDate, nouvelHeureDebut, nouvelHeureFin, nouvelleSalleId, motif };
      },
    }).then((result) => {
      if (!result.isConfirmed || !result.value) return;
      const v = result.value;
      this.absenceService.deplacerCours({
        creneauId: creneau.id,
        date: v.dateOrigine,
        nouvelleDate: v.nouvelleDate,
        nouvelHeureDebut: `${v.nouvelHeureDebut}:00`,
        nouvelHeureFin: `${v.nouvelHeureFin}:00`,
        nouvelleSalleId: v.nouvelleSalleId,
        motif: v.motif || undefined,
        saisiParId: utilisateurId,
      }).subscribe({
        next: () => {
          this.chargerModifications();
          Swal.fire({ icon: 'success', title: 'Cours déplacé', timer: 1200, showConfirmButton: false });
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'opération a échoué (conflit possible)." }),
      });
    });
  }

  affecterRemplacant(modification: AbsenceDto): void {
    const autresEnseignants = this.enseignants.filter((e) => e.id !== modification.enseignantId);

    Swal.fire({
      title: 'Affecter un enseignant remplaçant',
      html: `
        <div class="text-start">
          <label class="form-label">Remplaçant *</label>
          <select id="swal-remplacant" class="form-select">
            <option value="" disabled selected>Choisir un enseignant</option>
            ${autresEnseignants.map((e) => `<option value="${e.id}">${e.nom} ${e.prenom}</option>`).join('')}
          </select>
        </div>`,
      showCancelButton: true,
      confirmButtonText: 'Affecter',
      cancelButtonText: 'Annuler',
      preConfirm: () => {
        const enseignantRemplacantId = (document.getElementById('swal-remplacant') as HTMLSelectElement)?.value;
        if (!enseignantRemplacantId) {
          Swal.showValidationMessage('Veuillez choisir un remplaçant.');
          return false;
        }
        return enseignantRemplacantId;
      },
    }).then((result) => {
      if (!result.isConfirmed || !result.value) return;
      this.absenceService.affecterRemplacant(modification.id, result.value).subscribe({
        next: () => {
          this.chargerModifications();
          Swal.fire({ icon: 'success', title: 'Remplaçant affecté', timer: 1200, showConfirmButton: false });
        },
        error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'opération a échoué (conflit possible)." }),
      });
    });
  }

  notifierParents(modification: AbsenceDto): void {
    if (!this.classeId) return;
    this.absenceService.findDestinatairesClasse(this.classeId).subscribe({
      next: (destinataires) => {
        if (!destinataires.length) {
          Swal.fire({ icon: 'info', title: 'Aucun destinataire', text: "Aucun tuteur avec compte de connexion n'est rattaché à cette classe." });
          return;
        }
        const contenu = this.contenuNotification(modification);
        forkJoin(
          destinataires.map((d) =>
            this.notificationService.envoyer(d.utilisateurId, TypeNotification.MODIFICATION_EDT, CanalNotification.EMAIL, contenu)
          )
        ).subscribe({
          next: () => Swal.fire({ icon: 'success', title: `${destinataires.length} tuteur(s) notifié(s)`, timer: 1500, showConfirmButton: false }),
          error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: "L'envoi d'au moins une notification a échoué." }),
        });
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de récupérer les destinataires.' }),
    });
  }

  libelleTypeAbrege(type: TypeAbsence): string {
    switch (type) {
      case TypeAbsence.ABSENCE_ENSEIGNANT: return 'rouge';
      case TypeAbsence.REMPLACEMENT: return 'orange';
      case TypeAbsence.DEPLACEMENT: return 'bleu';
      default: return 'gris';
    }
  }

  private contenuNotification(modification: AbsenceDto): string {
    const classe = this.libelleClasse(this.classeId);
    switch (modification.type) {
      case TypeAbsence.ABSENCE_ENSEIGNANT:
        return `Le cours du ${modification.date} pour la classe ${classe} est annulé (enseignant absent)` +
          (modification.motif ? ` : ${modification.motif}.` : '.');
      case TypeAbsence.REMPLACEMENT:
        return `Le cours du ${modification.date} pour la classe ${classe} sera assuré par un remplaçant` +
          (modification.motif ? ` (${modification.motif}).` : '.');
      case TypeAbsence.DEPLACEMENT:
        return `Le cours du ${modification.date} pour la classe ${classe} est déplacé au ${modification.nouvelleDate} ` +
          `de ${modification.nouvelHeureDebut?.substring(0, 5)} à ${modification.nouvelHeureFin?.substring(0, 5)}` +
          (modification.motif ? ` (${modification.motif}).` : '.');
      default:
        return `Modification de l'emploi du temps pour la classe ${classe}.`;
    }
  }
}
