import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import {
  AnneeScolaireService,
  CandidatExamenDto,
  ExamenNational,
  ExamenNationalService,
  LIBELLES_EXAMEN,
  ProfilService,
  ResultatExamen,
} from '@core';

/**
 * Saisie des résultats au DEF (9e) et au BAC (Terminale). Seuls les examens des modules actifs
 * du profil sont proposés ; la décision de fin d'année d'une classe d'examen en dépend.
 */
@Component({
  selector: 'app-examens-nationaux',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './examens-nationaux.component.html',
})
export class ExamensNationauxComponent implements OnInit {
  examens: ExamenNational[] = [];
  examen: ExamenNational | null = null;
  candidats: CandidatExamenDto[] = [];
  chargement = true;
  erreur = '';
  enCours = new Set<string>();
  readonly libellesExamen = LIBELLES_EXAMEN;
  private anneeScolaireId = '';

  constructor(
    private readonly examenService: ExamenNationalService,
    private readonly anneeScolaireService: AnneeScolaireService,
    private readonly profilService: ProfilService
  ) {}

  ngOnInit(): void {
    this.profilService.charger().subscribe(() => {
      this.examens = (['DEF', 'BAC'] as ExamenNational[]).filter((e) =>
        this.profilService.moduleActif(e === 'DEF' ? 'EXAMEN_DEF' : 'EXAMEN_BAC')
      );
      this.anneeScolaireService.findActive().subscribe({
        next: (annee) => {
          this.anneeScolaireId = annee.id;
          if (this.examens.length) {
            this.choisir(this.examens[0]);
          } else {
            this.chargement = false;
          }
        },
        error: () => {
          this.chargement = false;
          this.erreur = "Aucune année scolaire active n'est configurée.";
        },
      });
    });
  }

  choisir(examen: ExamenNational): void {
    this.examen = examen;
    this.chargement = true;
    this.erreur = '';
    this.examenService.candidats(examen, this.anneeScolaireId).subscribe({
      next: (candidats) => {
        this.candidats = candidats;
        this.chargement = false;
      },
      error: (err) => {
        this.chargement = false;
        this.erreur = err?.message || 'Impossible de charger les candidats.';
      },
    });
  }

  saisir(candidat: CandidatExamenDto, resultat: ResultatExamen): void {
    if (!this.examen || candidat.resultat === resultat) {
      return;
    }
    this.enCours.add(candidat.eleveId);
    this.examenService.saisirResultat(this.examen, candidat.eleveId, this.anneeScolaireId, resultat).subscribe({
      next: (maj) => {
        candidat.resultat = maj.resultat;
        this.enCours.delete(candidat.eleveId);
      },
      error: (err) => {
        this.enCours.delete(candidat.eleveId);
        this.erreur = err?.message || "Échec de l'enregistrement du résultat.";
      },
    });
  }

  get nombreSaisis(): number {
    return this.candidats.filter((c) => c.resultat).length;
  }
}
