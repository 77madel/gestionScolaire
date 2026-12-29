import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AuthService,
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  DecisionFinAnneeService,
  DecisionFinAnneeDto,
  EtablissementDto,
  EtablissementService,
  NiveauService,
  NiveauDto,
  PeriodeDto,
  PeriodeService,
  EleveService,
  EleveDto,
  TypeDecision,
} from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-decision-fin-annee-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './decision-fin-annee-list.component.html',
  styleUrls: ['./decision-fin-annee-list.component.scss'],
})
export class DecisionFinAnneeListComponent implements OnInit {
  readonly TypeDecision = TypeDecision;

  decisions: DecisionFinAnneeDto[] = [];
  niveaux: NiveauDto[] = [];
  elevesParId: Record<string, EleveDto> = {};
  niveauChoisiParDecision: Record<string, string> = {};
  /** Choix du conseil ; vide tant qu'un cas à examiner n'est pas tranché. */
  choixParDecision: Record<string, TypeDecision | ''> = {};

  private anneeScolaireId = '';
  anneeLibelle = '';
  chargement = true;
  erreur = '';
  validationEnCours: string | null = null;

  // Proposer une nouvelle décision (élève par élève)
  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  propositionEnCours = false;

  // --- Réglages de la proposition automatique (INS-09) ---
  etablissement: EtablissementDto | null = null;
  periodes: PeriodeDto[] = [];
  periodeFinaleId = '';
  seuilPassage: number | null = null;
  seuilExamenConseil: number | null = null;
  reglagesEnregistrement = false;
  reglagesErreur = '';

  // --- Campagne de fin d'année (proposition en masse pour une classe) ---
  classes: ClasseDto[] = [];
  classeCampagneId = '';
  campagneEnCours = false;

  constructor(
    private authService: AuthService,
    private anneeScolaireService: AnneeScolaireService,
    private decisionFinAnneeService: DecisionFinAnneeService,
    private niveauService: NiveauService,
    private eleveService: EleveService,
    private periodeService: PeriodeService,
    private etablissementService: EtablissementService,
    private classeService: ClasseService
  ) {}

  ngOnInit(): void {
    this.niveauService.findAll().subscribe({ next: (n) => (this.niveaux = n.sort((a, b) => a.ordre - b.ordre)) });

    this.etablissementService.getConfiguration().subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.seuilPassage = etab.seuilPassage;
        this.seuilExamenConseil = etab.seuilExamenConseil;
      },
    });

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireId = annee.id;
        this.anneeLibelle = annee.libelle;
        this.charger();

        this.periodeService.findByAnneeScolaire(annee.id).subscribe({
          next: (periodes) => {
            this.periodes = periodes;
            this.periodeFinaleId = periodes.find((p) => p.periodeFinale)?.id ?? '';
          },
        });
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
          next: (page) => (this.classes = page.content),
        });
      },
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargement = false;
      },
    });
  }

  // ---------- Réglages de la proposition automatique ----------

  enregistrerPeriodeFinale(): void {
    if (!this.periodeFinaleId) return;
    this.reglagesEnregistrement = true;
    this.reglagesErreur = '';
    this.periodeService.marquerFinale(this.periodeFinaleId).subscribe({
      next: () => {
        this.reglagesEnregistrement = false;
        this.periodes = this.periodes.map((p) => ({ ...p, periodeFinale: p.id === this.periodeFinaleId }));
        Swal.fire({ icon: 'success', title: 'Période finale définie', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.reglagesEnregistrement = false;
        this.reglagesErreur = err?.message || "Échec de l'enregistrement de la période finale.";
      },
    });
  }

  enregistrerSeuilPassage(): void {
    if (!this.etablissement || this.seuilPassage === null || this.seuilExamenConseil === null) return;
    if (this.seuilExamenConseil < 0 || this.seuilPassage > 20 || this.seuilExamenConseil > this.seuilPassage) {
      this.reglagesErreur = 'Les seuils vont de 0 à 20, et le seuil du conseil ne dépasse pas le seuil de passage.';
      return;
    }
    this.reglagesEnregistrement = true;
    this.reglagesErreur = '';
    const dto = { ...this.etablissement, seuilPassage: this.seuilPassage, seuilExamenConseil: this.seuilExamenConseil };
    this.etablissementService.update(this.etablissement.id, dto).subscribe({
      next: (etab) => {
        this.etablissement = etab;
        this.reglagesEnregistrement = false;
        Swal.fire({ icon: 'success', title: 'Seuils enregistrés', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.reglagesEnregistrement = false;
        this.reglagesErreur = err?.message || "Échec de l'enregistrement des seuils.";
      },
    });
  }

  // ---------- Campagne de fin d'année (proposition en masse) ----------

  genererPourClasse(): void {
    if (!this.classeCampagneId) return;
    const classe = this.classes.find((c) => c.id === this.classeCampagneId);

    Swal.fire({
      icon: 'warning',
      title: `Générer les propositions pour la classe ${classe?.nom ?? ''} ?`,
      text: 'Une proposition automatique sera créée pour chaque élève validé qui n\'en a pas encore.',
      showCancelButton: true,
      confirmButtonText: 'Générer',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.campagneEnCours = true;
      this.decisionFinAnneeService.proposerPourClasse(this.classeCampagneId, this.anneeScolaireId).subscribe({
        next: (decisions) => {
          this.campagneEnCours = false;
          this.charger();
          Swal.fire({
            icon: 'success',
            title: 'Propositions générées',
            text: `${decisions.length} proposition(s) créée(s).`,
          });
        },
        error: (err) => {
          this.campagneEnCours = false;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La génération a échoué.' });
        },
      });
    });
  }

  charger(): void {
    this.chargement = true;
    this.decisionFinAnneeService.findEnAttente(this.anneeScolaireId, { size: 100 }).subscribe({
      next: (page) => {
        this.decisions = page.content;
        this.chargerElevesManquants();
        // La proposition automatique (INS-09) pré-sélectionne le niveau suggéré ; l'administration peut l'ajuster.
        this.decisions.forEach((d) => {
          if (d.niveauProposeId) this.niveauChoisiParDecision[d.id] = d.niveauProposeId;
          this.choixParDecision[d.id] = d.aExaminer ? '' : d.typeDecision;
        });
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les décisions en attente.';
        this.chargement = false;
      },
    });
  }

  private chargerElevesManquants(): void {
    const ids = [...new Set(this.decisions.map((d) => d.eleveId))].filter((id) => !this.elevesParId[id]);
    ids.forEach((id) => {
      this.eleveService.findById(id).subscribe({ next: (eleve) => (this.elevesParId[id] = eleve) });
    });
  }

  nomEleve(eleveId: string): string {
    const eleve = this.elevesParId[eleveId];
    return eleve ? `${eleve.prenom} ${eleve.nom} (${eleve.matricule})` : '...';
  }

  initiales(eleve: EleveDto | null): string {
    if (!eleve) return '…';
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  initialesEleveId(eleveId: string): string {
    return this.initiales(this.elevesParId[eleveId] ?? null);
  }

  libelleNiveau(niveauId: string | null): string {
    if (!niveauId) return '-';
    return this.niveaux.find((n) => n.id === niveauId)?.libelle ?? '-';
  }

  libelleType(type: TypeDecision): string {
    switch (type) {
      case TypeDecision.PASSAGE: return 'Passage';
      case TypeDecision.REDOUBLEMENT: return 'Redoublement';
      case TypeDecision.SORTIE: return 'Sortie';
      default: return type;
    }
  }

  necessiteNiveau(decision: DecisionFinAnneeDto): boolean {
    return this.choixParDecision[decision.id] !== TypeDecision.SORTIE;
  }

  /** Le niveau suit le choix : le même pour un redoublement, le suivant pour un passage. */
  choisir(decision: DecisionFinAnneeDto, choix: TypeDecision): void {
    this.choixParDecision[decision.id] = choix;
    const propose = this.niveaux.findIndex((n) => n.id === decision.niveauProposeId);
    const actuel = decision.typeDecision === TypeDecision.PASSAGE ? propose - 1 : propose;
    this.niveauChoisiParDecision[decision.id] = this.niveaux[choix === TypeDecision.PASSAGE ? actuel + 1 : actuel]?.id ?? '';
  }

  /** Un passage depuis le dernier niveau de l'école est une sortie. */
  dernierNiveau(decision: DecisionFinAnneeDto): boolean {
    return this.choixParDecision[decision.id] === TypeDecision.PASSAGE && !this.niveauChoisiParDecision[decision.id];
  }

  valider(decision: DecisionFinAnneeDto): void {
    const utilisateurId = this.authService.sessionValue?.userId;
    if (!utilisateurId) {
      Swal.fire({ icon: 'warning', title: 'Session expirée', text: 'Veuillez vous reconnecter.' });
      return;
    }

    const choix = this.choixParDecision[decision.id];
    if (!choix) {
      Swal.fire({ icon: 'warning', title: 'Cas à examiner', text: 'Choisissez le passage ou le redoublement.' });
      return;
    }
    const niveauChoisi = this.niveauChoisiParDecision[decision.id];
    if (this.necessiteNiveau(decision) && !niveauChoisi && !this.dernierNiveau(decision)) {
      Swal.fire({ icon: 'warning', title: 'Niveau manquant', text: 'Veuillez choisir le niveau avant de valider ce passage/redoublement.' });
      return;
    }

    const libelleAction = choix === TypeDecision.SORTIE || this.dernierNiveau(decision)
      ? 'la sortie de cet élève'
      : `le ${this.libelleType(choix).toLowerCase()} de cet élève vers ${this.libelleNiveau(niveauChoisi)}`;

    Swal.fire({
      icon: 'warning',
      title: `Confirmer ${libelleAction} ?`,
      text: 'Cette action est définitive.',
      showCancelButton: true,
      confirmButtonText: 'Confirmer',
      cancelButtonText: 'Annuler',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.validationEnCours = decision.id;
      this.decisionFinAnneeService.valider(decision.id, utilisateurId, niveauChoisi || undefined, choix === TypeDecision.SORTIE ? undefined : choix).subscribe({
        next: () => {
          this.validationEnCours = null;
          this.charger();
          Swal.fire({ icon: 'success', title: 'Décision validée', timer: 1500, showConfirmButton: false });
        },
        error: (err) => {
          this.validationEnCours = null;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La validation a échoué.' });
        },
      });
    });
  }

  rechercherEleve(): void {
    if (!this.rechercheEleve.trim()) {
      this.resultatsEleves = [];
      return;
    }
    this.eleveService.findAll({ q: this.rechercheEleve, size: 10 }).subscribe({
      next: (page) => (this.resultatsEleves = page.content),
    });
  }

  proposerPour(eleve: EleveDto): void {
    this.propositionEnCours = true;
    this.decisionFinAnneeService.proposer(eleve.id, this.anneeScolaireId).subscribe({
      next: () => {
        this.propositionEnCours = false;
        this.rechercheEleve = '';
        this.resultatsEleves = [];
        this.charger();
        Swal.fire({ icon: 'success', title: 'Proposition créée', timer: 1500, showConfirmButton: false });
      },
      error: (err) => {
        this.propositionEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || 'La proposition a échoué.' });
      },
    });
  }
}
