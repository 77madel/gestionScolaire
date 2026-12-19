import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import {
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  EcueLmd,
  LIBELLES_DECISION_LMD,
  LigneNoteLmd,
  LmdService,
  NiveauDto,
  NiveauService,
  ParametresLmd,
  ParcoursLmd,
  ProgressionLmd,
  ReleveLmd,
  ResultatEtudiantLmd,
  SemestreLmd,
  SessionExamen,
  UeLmd,
} from '@core';

type Onglet = 'offre' | 'notes' | 'resultats' | 'passage' | 'reglages';

/**
 * Module université (système LMD, étape 8) : offre de formation (parcours, semestres, UE, ECUE),
 * saisie des notes par session, résultats et relevé semestriels, passage de fin d'année, réglages.
 */
@Component({
  selector: 'app-lmd',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './lmd.component.html',
  styleUrls: ['./lmd.component.scss'],
})
export class LmdComponent implements OnInit {
  onglet: Onglet = 'offre';
  erreur = '';
  message = '';
  chargement = true;

  anneeScolaireId = '';
  anneeLibelle = '';
  niveaux: NiveauDto[] = [];
  groupes: ClasseDto[] = [];
  parcours: ParcoursLmd[] = [];
  parcoursId = '';
  offre: SemestreLmd[] = [];

  nouveauParcours = { domaine: '', mention: '', libelle: '', groupeIds: [] as string[] };
  nouveauSemestre = { niveauId: '', numero: 1 };
  nouvelleUe = { semestreId: '', code: '', libelle: '', credits: 6 };
  nouvelEcue = { ueId: '', libelle: '', coefficient: 1 };

  ecueId = '';
  session: SessionExamen = 'NORMALE';
  grille: LigneNoteLmd[] = [];
  enCours = new Set<string>();

  semestreId = '';
  resultats: ResultatEtudiantLmd[] = [];
  releve: ReleveLmd | null = null;

  niveauPassageId = '';
  progression: ProgressionLmd[] = [];
  readonly libellesDecision = LIBELLES_DECISION_LMD;

  parametres: ParametresLmd | null = null;

  constructor(
    private readonly lmd: LmdService,
    private readonly anneeScolaireService: AnneeScolaireService,
    private readonly niveauService: NiveauService,
    private readonly classeService: ClasseService
  ) {}

  ngOnInit(): void {
    forkJoin({
      annee: this.anneeScolaireService.findActive(),
      niveaux: this.niveauService.findAll(),
      parcours: this.lmd.parcours(),
      parametres: this.lmd.parametres(),
    }).subscribe({
      next: ({ annee, niveaux, parcours, parametres }) => {
        this.anneeScolaireId = annee.id;
        this.anneeLibelle = annee.libelle;
        this.niveaux = niveaux.filter((n) => n.cycle === 'UNIVERSITE').sort((a, b) => a.ordre - b.ordre);
        this.parcours = parcours;
        this.parametres = parametres;
        this.nouveauSemestre.niveauId = this.niveaux[0]?.id ?? '';
        this.classeService.findByAnneeScolaire(annee.id, { size: 500 }).subscribe((page) => {
          const ids = new Set(this.niveaux.map((n) => n.id));
          this.groupes = page.content.filter((c) => ids.has(c.niveauId));
        });
        this.chargement = false;
        if (parcours.length) {
          this.choisirParcours(parcours[0].id);
        }
      },
      error: (err) => {
        this.chargement = false;
        this.erreur = err?.message || "Impossible de charger le module (année universitaire active manquante ?).";
      },
    });
  }

  // ---------------------------------------------------------------- offre

  choisirParcours(id: string): void {
    this.parcoursId = id;
    this.chargerOffre();
  }

  chargerOffre(): void {
    if (!this.parcoursId) {
      this.offre = [];
      return;
    }
    this.lmd.offre(this.parcoursId).subscribe({
      next: (offre) => {
        this.offre = offre;
        if (!offre.some((s) => s.id === this.nouvelleUe.semestreId)) this.nouvelleUe.semestreId = offre[0]?.id ?? '';
        if (!this.ues.some((u) => u.id === this.nouvelEcue.ueId)) this.nouvelEcue.ueId = this.ues[0]?.id ?? '';
        if (!this.ecues.some((e) => e.id === this.ecueId)) this.ecueId = this.ecues[0]?.id ?? '';
        if (!offre.some((s) => s.id === this.semestreId)) this.semestreId = offre[0]?.id ?? '';
        if (!this.niveauxDuParcours.some((n) => n.id === this.niveauPassageId)) {
          this.niveauPassageId = this.niveauxDuParcours[0]?.id ?? '';
        }
      },
      error: (err) => this.afficherErreur(err),
    });
  }

  get parcoursCourant(): ParcoursLmd | undefined {
    return this.parcours.find((p) => p.id === this.parcoursId);
  }

  get ues(): (UeLmd & { semestre: string })[] {
    return this.offre.flatMap((s) => s.ues.map((u) => ({ ...u, semestre: s.code })));
  }

  get ecues(): (EcueLmd & { ue: string; semestre: string })[] {
    return this.offre.flatMap((s) =>
      s.ues.flatMap((u) => u.ecues.map((e) => ({ ...e, ue: u.code, semestre: s.code })))
    );
  }

  get niveauxDuParcours(): NiveauDto[] {
    const ids = new Set(this.offre.map((s) => s.niveauId));
    return this.niveaux.filter((n) => ids.has(n.id));
  }

  creditsDuNiveau(niveauId: string): number {
    return this.offre.filter((s) => s.niveauId === niveauId).reduce((t, s) => t + s.creditsTotal, 0);
  }

  basculerGroupe(id: string, coche: boolean): void {
    const ids = new Set(this.nouveauParcours.groupeIds);
    coche ? ids.add(id) : ids.delete(id);
    this.nouveauParcours.groupeIds = [...ids];
  }

  creerParcours(): void {
    this.lmd.creerParcours(this.nouveauParcours).subscribe({
      next: (p) => {
        this.parcours = [...this.parcours, p];
        this.nouveauParcours = { domaine: '', mention: '', libelle: '', groupeIds: [] };
        this.choisirParcours(p.id);
        this.succes('Parcours créé.');
      },
      error: (err) => this.afficherErreur(err),
    });
  }

  supprimerParcours(): void {
    if (!this.parcoursId) return;
    this.lmd.supprimerParcours(this.parcoursId).subscribe({
      next: () => {
        this.parcours = this.parcours.filter((p) => p.id !== this.parcoursId);
        this.parcoursId = this.parcours[0]?.id ?? '';
        this.chargerOffre();
        this.succes('Parcours supprimé.');
      },
      error: (err) => this.afficherErreur(err),
    });
  }

  creerSemestre(): void {
    this.lmd
      .creerSemestre({ parcoursId: this.parcoursId, niveauId: this.nouveauSemestre.niveauId, numero: Number(this.nouveauSemestre.numero) })
      .subscribe({ next: () => this.apresOffre('Semestre ajouté.'), error: (err) => this.afficherErreur(err) });
  }

  creerUe(): void {
    this.lmd
      .creerUe({ ...this.nouvelleUe, credits: Number(this.nouvelleUe.credits) })
      .subscribe({
        next: () => {
          this.nouvelleUe = { ...this.nouvelleUe, code: '', libelle: '' };
          this.apresOffre('UE ajoutée.');
        },
        error: (err) => this.afficherErreur(err),
      });
  }

  creerEcue(): void {
    this.lmd
      .creerEcue({ ...this.nouvelEcue, coefficient: Number(this.nouvelEcue.coefficient) })
      .subscribe({
        next: () => {
          this.nouvelEcue = { ...this.nouvelEcue, libelle: '' };
          this.apresOffre('ECUE ajouté.');
        },
        error: (err) => this.afficherErreur(err),
      });
  }

  supprimer(type: 'semestre' | 'ue' | 'ecue', id: string): void {
    const appel =
      type === 'semestre' ? this.lmd.supprimerSemestre(id) : type === 'ue' ? this.lmd.supprimerUe(id) : this.lmd.supprimerEcue(id);
    appel.subscribe({ next: () => this.apresOffre('Supprimé.'), error: (err) => this.afficherErreur(err) });
  }

  private apresOffre(message: string): void {
    this.succes(message);
    this.chargerOffre();
  }

  // ---------------------------------------------------------------- notes

  chargerGrille(): void {
    if (!this.ecueId) return;
    this.lmd.grille(this.ecueId, this.anneeScolaireId, this.session).subscribe({
      next: (lignes) => (this.grille = lignes),
      error: (err) => this.afficherErreur(err),
    });
  }

  enregistrerNote(ligne: LigneNoteLmd, saisie: string | number | null): void {
    const texte = saisie === null || saisie === undefined ? '' : String(saisie).replace(',', '.').trim();
    if (texte === '') return;
    const valeur = Number(texte);
    if (Number.isNaN(valeur) || valeur < 0 || valeur > 20) {
      this.erreur = 'Une note se saisit sur 20 (entre 0 et 20).';
      return;
    }
    this.enCours.add(ligne.eleveId);
    this.lmd
      .saisirNote({ ecueId: this.ecueId, eleveId: ligne.eleveId, anneeScolaireId: this.anneeScolaireId, session: this.session, valeur })
      .subscribe({
        next: (maj) => {
          ligne.valeur = maj.valeur;
          this.enCours.delete(ligne.eleveId);
          this.erreur = '';
        },
        error: (err) => {
          this.enCours.delete(ligne.eleveId);
          this.afficherErreur(err);
        },
      });
  }

  // ---------------------------------------------------------------- résultats et relevé

  chargerResultats(): void {
    this.releve = null;
    if (!this.semestreId) return;
    this.lmd.resultats(this.semestreId, this.anneeScolaireId).subscribe({
      next: (r) => (this.resultats = r),
      error: (err) => this.afficherErreur(err),
    });
  }

  ouvrirReleve(eleveId: string): void {
    this.lmd.releve(this.semestreId, this.anneeScolaireId, eleveId).subscribe({
      next: (r) => (this.releve = r),
      error: (err) => this.afficherErreur(err),
    });
  }

  imprimer(): void {
    window.print();
  }

  // ---------------------------------------------------------------- passage

  chargerProgression(): void {
    if (!this.parcoursId || !this.niveauPassageId) return;
    this.lmd.progression(this.parcoursId, this.niveauPassageId, this.anneeScolaireId).subscribe({
      next: (p) => (this.progression = p),
      error: (err) => this.afficherErreur(err),
    });
  }

  // ---------------------------------------------------------------- réglages

  enregistrerParametres(): void {
    if (!this.parametres) return;
    const p = this.parametres;
    this.lmd
      .enregistrerParametres({ ...p, seuilValidation: Number(p.seuilValidation), detteCreditsMax: Number(p.detteCreditsMax) })
      .subscribe({
        next: (maj) => {
          this.parametres = maj;
          this.succes('Réglages enregistrés.');
        },
        error: (err) => this.afficherErreur(err),
      });
  }

  // ---------------------------------------------------------------- navigation

  ouvrir(onglet: Onglet): void {
    this.onglet = onglet;
    this.erreur = '';
    this.message = '';
    if (onglet === 'notes') this.chargerGrille();
    if (onglet === 'resultats') this.chargerResultats();
    if (onglet === 'passage') this.chargerProgression();
  }

  private succes(message: string): void {
    this.erreur = '';
    this.message = message;
  }

  private afficherErreur(err: unknown): void {
    this.message = '';
    this.erreur = (err as { message?: string })?.message || 'Opération impossible.';
  }
}
