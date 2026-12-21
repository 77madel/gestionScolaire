import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AffectationEnseignantDto,
  AffectationEnseignantService,
  AnneeScolaireService,
  AuthService,
  ClasseService,
  ClasseDto,
  PeriodeService,
  PeriodeDto,
  MatiereService,
  MatiereDto,
  EvaluationService,
  EvaluationDto,
  EnseignantService,
  InscriptionService,
  EleveService,
  EleveDto,
  NoteService,
  NoteDto,
  Role,
  TypeEvaluation,
} from '@core';
import Swal from 'sweetalert2';

interface LigneSaisie {
  eleveId: string;
  eleve: EleveDto | null;
  noteId: string | null;
  valeur: number | null;
  enregistrement: boolean;
}

@Component({
  selector: 'app-note-saisie',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './note-saisie.component.html',
  styleUrls: ['./note-saisie.component.scss'],
})
export class NoteSaisieComponent implements OnInit {
  classes: ClasseDto[] = [];
  periodes: PeriodeDto[] = [];
  /** Vrai une fois les périodes de l'année active chargées : distingue "aucune période" du chargement. */
  periodesChargees = false;
  erreurPeriodes = '';
  matieres: MatiereDto[] = [];
  evaluations: EvaluationDto[] = [];

  classeId = '';
  periodeId = '';
  evaluationId = '';
  evaluationSelectionnee: EvaluationDto | null = null;

  lignes: LigneSaisie[] = [];
  chargementFiltres = true;
  chargementGrille = false;
  erreur = '';
  messageSucces = '';

  /** Enseignant connecté : classes et évaluations restreintes à ses affectations réelles - cf. NOT-01. */
  estEnseignant = false;
  private enseignantId = '';

  constructor(
    private route: ActivatedRoute,
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private periodeService: PeriodeService,
    private matiereService: MatiereService,
    private evaluationService: EvaluationService,
    private enseignantService: EnseignantService,
    private affectationEnseignantService: AffectationEnseignantService,
    private inscriptionService: InscriptionService,
    private eleveService: EleveService,
    private noteService: NoteService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });

    const evaluationIdParam = this.route.snapshot.queryParamMap.get('evaluationId');
    const session = this.authService.sessionValue;
    this.estEnseignant = session?.role === Role.ENSEIGNANT;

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
              this.enseignantId = enseignant.id;
              this.affectationEnseignantService.findByEnseignant(enseignant.id, annee.id).subscribe({
                next: (affectations: AffectationEnseignantDto[]) => {
                  const classeIds = new Set(affectations.map((a) => a.classeId));
                  this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
                    next: (page) => {
                      this.classes = page.content.filter((c) => classeIds.has(c.id));
                      this.chargementFiltres = false;
                      if (evaluationIdParam) this.chargerEvaluationDirecte(evaluationIdParam);
                    },
                  });
                },
                error: () => (this.chargementFiltres = false),
              });
            },
            error: () => {
              this.erreur = "Aucun profil enseignant n'est lié à votre compte.";
              this.chargementFiltres = false;
            },
          });
        } else {
          this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({
            next: (page) => {
              this.classes = page.content;
              this.chargementFiltres = false;
              if (evaluationIdParam) this.chargerEvaluationDirecte(evaluationIdParam);
            },
          });
        }
      },
      error: () => {
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
        this.chargementFiltres = false;
      },
    });
  }

  private chargerEvaluationDirecte(evaluationId: string): void {
    this.evaluationService.findById(evaluationId).subscribe({
      next: (evaluation) => {
        this.classeId = evaluation.classeId;
        this.periodeId = evaluation.periodeId;
        this.chargerEvaluations(() => {
          this.evaluationId = evaluation.id;
          this.selectionnerEvaluation();
        });
      },
    });
  }

  changerFiltres(): void {
    this.evaluationId = '';
    this.lignes = [];
    if (this.classeId && this.periodeId) {
      this.chargerEvaluations();
    } else {
      this.evaluations = [];
    }
  }

  private chargerEvaluations(apresChargement?: () => void): void {
    this.evaluationService.findByClasseEtPeriode(this.classeId, this.periodeId).subscribe({
      next: (e) => {
        // Un enseignant ne voit/ne saisit que les évaluations qu'il a lui-même créées - cf. NOT-01.
        this.evaluations = this.estEnseignant ? e.filter((ev) => ev.enseignantId === this.enseignantId) : e;
        if (apresChargement) apresChargement();
      },
    });
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '-';
  }

  libelleType(type: TypeEvaluation): string {
    switch (type) {
      case TypeEvaluation.DEVOIR: return 'Devoir';
      case TypeEvaluation.COMPOSITION: return 'Composition';
      case TypeEvaluation.EXAMEN: return 'Examen';
      default: return type;
    }
  }

  initiales(eleve: EleveDto | null): string {
    return `${eleve?.prenom?.[0] ?? ''}${eleve?.nom?.[0] ?? ''}`.toUpperCase();
  }

  selectionnerEvaluation(): void {
    this.messageSucces = '';
    this.evaluationSelectionnee = this.evaluations.find((e) => e.id === this.evaluationId) ?? null;
    if (!this.evaluationSelectionnee) {
      this.lignes = [];
      return;
    }

    this.chargementGrille = true;
    this.inscriptionService.findByClasse(this.classeId, { size: 200, actifsUniquement: true }).subscribe({
      next: (pageInscriptions) => {
        const eleveIds = pageInscriptions.content.map((i) => i.eleveId);

        this.noteService.findByEvaluation(this.evaluationId).subscribe({
          next: (notes) => {
            this.lignes = eleveIds.map((eleveId) => {
              const note = notes.find((n: NoteDto) => n.eleveId === eleveId);
              return {
                eleveId,
                eleve: null,
                noteId: note?.id ?? null,
                valeur: note?.valeur ?? null,
                enregistrement: false,
              };
            });
            this.chargementGrille = false;
            this.chargerNomsEleves(eleveIds);
          },
          error: () => {
            this.erreur = 'Impossible de charger les notes existantes.';
            this.chargementGrille = false;
          },
        });
      },
      error: () => {
        this.erreur = 'Impossible de charger les élèves de cette classe.';
        this.chargementGrille = false;
      },
    });
  }

  private chargerNomsEleves(eleveIds: string[]): void {
    eleveIds.forEach((id) => {
      this.eleveService.findById(id).subscribe({
        next: (eleve: EleveDto) => {
          const ligne = this.lignes.find((l) => l.eleveId === id);
          if (ligne) ligne.eleve = eleve;
        },
      });
    });
  }

  /** Une note ne peut pas être négative ni dépasser le barème de l'évaluation sélectionnée. */
  valeurInvalide(ligne: LigneSaisie): boolean {
    if (ligne.valeur === null || ligne.valeur === undefined) return false;
    const bareme = this.evaluationSelectionnee?.bareme ?? 20;
    return ligne.valeur < 0 || ligne.valeur > bareme;
  }

  enregistrerLigne(ligne: LigneSaisie): void {
    if (ligne.valeur === null || ligne.valeur === undefined) return;
    if (this.valeurInvalide(ligne)) {
      const bareme = this.evaluationSelectionnee?.bareme ?? 20;
      Swal.fire({ icon: 'warning', title: 'Note invalide', text: `La note doit être comprise entre 0 et ${bareme}.` });
      return;
    }
    const saisiParId = this.authService.sessionValue?.userId;
    if (!saisiParId) {
      Swal.fire({ icon: 'error', title: 'Erreur', text: 'Session expirée, veuillez vous reconnecter.' });
      return;
    }
    ligne.enregistrement = true;
    this.messageSucces = '';

    const operation = ligne.noteId
      ? this.noteService.update(ligne.noteId, this.evaluationId, ligne.eleveId, ligne.valeur, saisiParId)
      : this.noteService.saisir(this.evaluationId, ligne.eleveId, ligne.valeur, saisiParId);

    operation.subscribe({
      next: (note) => {
        ligne.noteId = note.id;
        ligne.enregistrement = false;
        this.messageSucces = `Note enregistrée pour ${ligne.eleve?.prenom} ${ligne.eleve?.nom}.`;
      },
      error: (err) => {
        ligne.enregistrement = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "Échec de l'enregistrement de la note." });
      },
    });
  }
}
