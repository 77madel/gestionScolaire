import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AbsenceEleveDto,
  AbsenceEleveService,
  AnneeScolaireService,
  AuthService,
  MatiereDto,
  MatiereService,
  PeriodeDto,
  PeriodeService,
  ResumeAbsencesDto,
  Role,
  StatutJustification,
  TuteurService,
} from '@core';
import { JustifierAbsenceComponent } from './justifier-absence.component';

/** Espace élève/parent "Journal d'absences" - cf. EspaceEleveAbsenceController côté backend. */
@Component({
  selector: 'app-absences-journal',
  standalone: true,
  imports: [JustifierAbsenceComponent, CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './absences-journal.component.html',
  styleUrls: ['./absences-journal.component.scss'],
})
export class AbsencesJournalComponent implements OnInit {
  readonly StatutJustification = StatutJustification;

  eleveId = '';
  estParent = false;
  aJustifier = '';
  absenceIdSurlignee: string | null = null;

  matiereIdFiltre = '';
  periodeIdFiltre = '';

  matieres: MatiereDto[] = [];
  periodes: PeriodeDto[] = [];

  resume: ResumeAbsencesDto | null = null;
  absences: AbsenceEleveDto[] = [];
  totalParMatiereLignes: { matiere: string; nombre: number }[] = [];

  chargement = true;
  erreur = '';

  constructor(
    private route: ActivatedRoute,
    private absenceEleveService: AbsenceEleveService,
    private matiereService: MatiereService,
    private periodeService: PeriodeService,
    private anneeScolaireService: AnneeScolaireService,
    private authService: AuthService,
    private tuteurService: TuteurService
  ) {}

  ngOnInit(): void {
    const params = this.route.snapshot.queryParamMap;
    this.matiereIdFiltre = params.get('matiereId') ?? '';
    this.absenceIdSurlignee = params.get('absenceId');
    const eleveIdParam = params.get('eleveId');

    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => this.periodeService.findByAnneeScolaire(annee.id).subscribe({ next: (p) => (this.periodes = p) }),
    });

    this.estParent = this.authService.sessionValue?.role === Role.PARENT;
    if (this.estParent) {
      if (eleveIdParam) {
        this.eleveId = eleveIdParam;
        this.charger();
      } else {
        this.tuteurService.moi().subscribe({
          next: (enfants) => {
            if (enfants.length) {
              this.eleveId = enfants[0].eleveId;
              this.charger();
            } else {
              this.chargement = false;
              this.erreur = "Aucun dossier élève n'est rattaché à ce compte.";
            }
          },
          error: () => {
            this.chargement = false;
            this.erreur = 'Impossible de charger vos enfants.';
          },
        });
      }
    } else {
      this.charger();
    }
  }

  changerFiltre(): void {
    this.charger();
  }

  justifiee(): void {
    this.aJustifier = '';
    this.charger();
  }

  private charger(): void {
    this.chargement = true;
    this.erreur = '';

    this.absenceEleveService.resume(this.eleveId || undefined).subscribe({
      next: (r) => {
        this.resume = r;
        this.totalParMatiereLignes = Object.entries(r.totalParMatiere).map(([matiere, nombre]) => ({ matiere, nombre }));
      },
      error: () => {
        this.erreur = 'Impossible de charger le résumé des absences.';
        this.chargement = false;
      },
    });

    this.absenceEleveService
      .findMesAbsences({
        eleveId: this.eleveId || undefined,
        matiereId: this.matiereIdFiltre || undefined,
        periodeId: this.periodeIdFiltre || undefined,
      })
      .subscribe({
        next: (absences) => {
          this.absences = absences;
          this.chargement = false;
          this.defilerVersAbsenceSurlignee();
        },
        error: () => {
          this.erreur = "Impossible de charger le journal d'absences.";
          this.chargement = false;
        },
      });
  }

  trackByAbsenceId(_index: number, absence: AbsenceEleveDto): string {
    return absence.id;
  }

  estJustifiee(absence: AbsenceEleveDto): boolean {
    return absence.statutJustification === StatutJustification.JUSTIFIE;
  }

  estEnAttente(absence: AbsenceEleveDto): boolean {
    return absence.statutJustification === StatutJustification.EN_ATTENTE;
  }

  private defilerVersAbsenceSurlignee(): void {
    if (!this.absenceIdSurlignee) return;
    const id = this.absenceIdSurlignee;
    setTimeout(() => document.getElementById('absence-' + id)?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 150);
  }
}
