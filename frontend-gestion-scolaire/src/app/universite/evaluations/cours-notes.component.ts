import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { AuthService, Role } from '@core';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { executer } from '../confirmation';
import { SurveillancesComponent } from '../examens/surveillances.component';
import { AnneeDto } from '../scolarite.model';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { CoursNotesDto, STATUTS_CONTROLE } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';
import { SecondesCorrectionsComponent } from './secondes-corrections.component';
import { NotesLocalesService } from './notes-locales.service';

/** Cours de l'enseignant connecté ; pour le personnel, avancement de la saisie d'un semestre (EF-EVA-11). */
@Component({
  selector: 'app-cours-notes',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, SurveillancesComponent, SecondesCorrectionsComponent],
  templateUrl: './cours-notes.component.html',
  styleUrls: ['../universite.scss'],
})
export class CoursNotesComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  semestre = 1;
  cours: CoursNotesDto[] | null = null;
  retardsSeuls = false;
  chargement = false;
  erreur = '';
  readonly enseignant: boolean;
  readonly statuts = STATUTS_CONTROLE;

  constructor(private service: EvaluationsService, private universite: UniversiteService, readonly locales: NotesLocalesService, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    if (this.enseignant) {
      this.charger();
      // Prépare les écrans suivants : ils s'ouvriront même si la connexion tombe.
      Promise.all([import('./cours-detail.component'), import('./feuille-notes.component')]).catch(() => undefined);
      return;
    }
    this.universite.formations().subscribe({
      next: (formations) => {
        this.formations = formations.filter((f) => !f.archivee);
        this.formationId = this.formations[0]?.id ?? '';
        this.charger();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get semestres(): number[] {
    return Array.from({ length: this.formations.find((f) => f.id === this.formationId)?.nombreSemestres ?? 0 }, (_, i) => i + 1);
  }

  get affiches(): CoursNotesDto[] {
    return (this.cours ?? []).filter((c) => !this.retardsSeuls || c.enRetard);
  }

  get retards(): number {
    return this.cours?.filter((c) => c.enRetard).length ?? 0;
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.charger();
  }

  changerFormation(): void {
    this.semestre = 1;
    this.charger();
  }

  charger(): void {
    if (!this.enseignant && (!this.annee || !this.formationId)) return;
    this.chargement = true;
    this.erreur = '';
    (this.enseignant ? this.locales.avecCopie('cours', this.service.mesCours()) : this.service.avancement(this.annee!.id, this.formationId, this.semestre))
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (c) => (this.cours = c), error: (e: Error) => (this.erreur = e.message) });
  }

  relancer(c: CoursNotesDto): void {
    executer(this.service.relancer(c.anneeId, c.ecId), (n) =>
      Swal.fire({ icon: 'success', title: n > 1 ? `${n} enseignants prévenus` : 'Enseignant prévenu', timer: 1500, showConfirmButton: false }));
  }
}
