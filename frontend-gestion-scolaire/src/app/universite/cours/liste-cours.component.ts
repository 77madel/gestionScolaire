import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { AuthService, Role } from '@core';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { AnneeDto } from '../scolarite.model';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { CoursDto } from './cours.model';
import { CoursService } from './cours.service';

/** Cours de l'étudiant ou de l'enseignant connecté ; pour le responsable, ceux d'un semestre et l'avancement de leur cahier de textes. */
@Component({
  selector: 'app-liste-cours',
  imports: [FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './liste-cours.component.html',
  styleUrls: ['../universite.scss'],
})
export class ListeCoursComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  semestre = 1;
  cours: CoursDto[] = [];
  chargement = false;
  erreur = '';
  readonly etudiant: boolean;
  readonly enseignant: boolean;
  readonly direction: boolean;

  constructor(private service: CoursService, private universite: UniversiteService, auth: AuthService) {
    const role = auth.sessionValue?.role;
    this.etudiant = role === Role.ELEVE;
    this.enseignant = role === Role.ENSEIGNANT;
    this.direction = role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    if (this.etudiant || this.enseignant) {
      this.charger();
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

  get personnel(): boolean {
    return !this.etudiant && !this.enseignant;
  }

  get semestres(): number[] {
    return Array.from({ length: this.formations.find((f) => f.id === this.formationId)?.nombreSemestres ?? 0 }, (_, i) => i + 1);
  }

  lien(c: CoursDto): string[] {
    return [this.etudiant ? '/espace-eleve/cours' : '/universite/cours', c.anneeId, c.ecId];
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
    if (this.personnel && (!this.annee || !this.formationId)) return;
    this.chargement = true;
    this.erreur = '';
    (this.etudiant ? this.service.suivis() : this.enseignant ? this.service.enseignes() : this.service.semestre(this.annee!.id, this.formationId, this.semestre))
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (c) => (this.cours = c), error: (e: Error) => (this.erreur = e.message) });
  }
}
