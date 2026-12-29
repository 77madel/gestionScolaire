import { DatePipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { FORMULAIRE } from '../formulaire';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { DatesDto, TYPES_EPREUVE } from '../evaluations/evaluations.model';
import { AnneeDto } from '../scolarite.model';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { ExamenDto, ExamensDto, SalleSaisie, proposerSalles } from './examens.model';
import { ExamensService } from './examens.service';

interface Formulaire {
  examen: ExamenDto;
  date: string;
  debut: string;
  fin: string;
  anonyme: boolean;
  salles: SalleSaisie[];
}

/** Heure, salles, surveillants, convocations et documents des examens d'un semestre (EF-EVA-02 à 04). */
@Component({
  selector: 'app-examens',
  imports: [DatePipe, NgTemplateOutlet, FORMULAIRE, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './examens.component.html',
  styleUrls: ['../universite.scss'],
})
export class ExamensComponent implements OnInit {
  annee: AnneeDto | null = null;
  formations: FormationDto[] = [];
  formationId = '';
  semestre = 1;
  donnees: ExamensDto | null = null;
  formulaire: Formulaire | null = null;
  erreurFormulaire = '';
  occupe = false;
  chargement = false;
  erreur = '';
  readonly types = TYPES_EPREUVE;

  constructor(private service: ExamensService, private universite: UniversiteService) {}

  ngOnInit(): void {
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

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.charger();
  }

  changerFormation(): void {
    this.semestre = 1;
    this.charger();
  }

  charger(): void {
    if (!this.annee || !this.formationId) return;
    this.chargement = true;
    this.erreur = '';
    this.formulaire = null;
    this.service.semestre(this.annee.id, this.formationId, this.semestre).pipe(finalize(() => (this.chargement = false))).subscribe({
      next: (d) => (this.donnees = d),
      error: (e: Error) => {
        this.donnees = null;
        this.erreur = e.message;
      },
    });
  }

  nomsSurveillants(ids: string[]): string {
    return ids.map((id) => this.donnees?.surveillants.find((s) => s.id === id)?.nom ?? '').join(', ');
  }

  sessionPubliee(rattrapage: boolean): boolean {
    return !!this.donnees?.examens.some((e) => (e.type === 'RATTRAPAGE') === rattrapage && e.organisation?.publieLe);
  }

  telechargerConvocations(session: number): void {
    if (this.annee) this.service.telechargerConvocations(this.annee.id, this.formationId, this.semestre, session);
  }

  // --- Formulaire ---

  ouvrir(examen: ExamenDto): void {
    const o = examen.organisation;
    this.erreurFormulaire = '';
    this.formulaire = {
      examen,
      date: examen.date,
      debut: o?.debut.slice(11, 16) ?? '08:00',
      fin: o?.fin.slice(11, 16) ?? '10:00',
      anonyme: o?.anonyme ?? true,
      salles: o ? o.salles.map((s) => ({ salleId: s.salleId, places: s.places, surveillants: [...s.surveillants] }))
        : proposerSalles(this.donnees?.salles ?? [], examen.etudiants ?? 0),
    };
  }

  get bornes(): DatesDto {
    const d = this.donnees;
    return (this.formulaire?.examen.type === 'RATTRAPAGE' ? d?.rattrapage : d?.session) ?? { debut: null, fin: null };
  }

  /** Heure et anonymat ne changent plus une fois des notes saisies. */
  get figee(): boolean {
    return !!this.formulaire?.examen.notes && !!this.formulaire.examen.organisation;
  }

  get places(): number {
    return this.formulaire?.salles.reduce((total, s) => total + (s.places || 0), 0) ?? 0;
  }

  get manque(): string {
    const f = this.formulaire;
    if (!f) return '';
    if (f.debut && f.fin && f.debut >= f.fin) return "L'épreuve doit finir après son début.";
    if (!f.salles.length) return 'Ajoutez une salle.';
    if (f.salles.some((s) => !s.salleId)) return 'Choisissez chaque salle.';
    const manquantes = (f.examen.etudiants ?? 0) - this.places;
    return manquantes > 0 ? `Il manque ${manquantes} place${manquantes > 1 ? 's' : ''} : ajoutez une salle.` : '';
  }

  get valide(): boolean {
    const f = this.formulaire;
    return !!f && !!f.date && !!f.debut && f.debut < f.fin && f.salles.length > 0 && f.salles.every((s) => s.salleId && s.places > 0)
      && this.places >= (f.examen.etudiants ?? 0);
  }

  capacite(salleId: string): number {
    return this.donnees?.salles.find((s) => s.id === salleId)?.capacite ?? 0;
  }

  /** Une salle ou un surveillant déjà choisi ailleurs dans le formulaire n'est plus proposé. */
  sallesLibres(actuelle: SalleSaisie | null): { id: string; nom: string; capacite: number }[] {
    return (this.donnees?.salles ?? []).filter((s) => s.id === actuelle?.salleId || !this.formulaire?.salles.some((x) => x.salleId === s.id));
  }

  get surveillantsLibres(): { id: string; nom: string }[] {
    return (this.donnees?.surveillants ?? []).filter((s) => !this.formulaire?.salles.some((x) => x.surveillants.includes(s.id)));
  }

  changerSalle(salle: SalleSaisie, salleId: string): void {
    salle.salleId = salleId;
    salle.places = this.capacite(salleId);
  }

  ajouterSalle(): void {
    const libre = this.sallesLibres(null)[0];
    if (libre) this.formulaire?.salles.push({ salleId: libre.id, places: libre.capacite, surveillants: [] });
  }

  ajouterSurveillant(salle: SalleSaisie, champ: HTMLSelectElement): void {
    if (champ.value) salle.surveillants.push(champ.value);
    champ.value = '';
  }

  enregistrer(): void {
    const f = this.formulaire;
    if (!f || !this.valide) return;
    this.occupe = true;
    this.erreurFormulaire = '';
    this.service.organiser(f.examen.evaluationId, { debut: `${f.date}T${f.debut}`, fin: `${f.date}T${f.fin}`, anonyme: f.anonyme, salles: f.salles })
      .pipe(finalize(() => (this.occupe = false)))
      .subscribe({
        next: (e) => {
          this.remplacer(e);
          this.formulaire = null;
        },
        error: (e: Error) => (this.erreurFormulaire = e.message),
      });
  }

  // --- Convocations ---

  publier(e: ExamenDto): void {
    confirmer(`Envoyer les convocations de « ${e.cours} » ?`, 'Envoyer',
      `${e.etudiants} étudiant${(e.etudiants ?? 0) > 1 ? 's verront' : ' verra'} l'heure, la salle et la place. Les surveillants sont prévenus aussi.`).subscribe(() =>
      executer(this.service.publier(e.evaluationId), (r) => {
        this.remplacer(r);
        Swal.fire({ icon: 'success', title: 'Convocations envoyées', timer: 1500, showConfirmButton: false });
      }));
  }

  retirer(e: ExamenDto): void {
    confirmer(`Retirer l'heure et les salles de « ${e.cours} » ?`, 'Retirer',
      e.organisation?.publieLe ? "Les étudiants seront prévenus que leur convocation est annulée. L'épreuve reste." : "L'épreuve reste.").subscribe(() =>
      executer(this.service.retirer(e.evaluationId), (r) => this.remplacer(r)));
  }

  emargement(e: ExamenDto): void {
    this.service.telechargerEmargement(e.evaluationId, `${e.code}-${e.date}`);
  }

  etiquettes(e: ExamenDto): void {
    this.service.telechargerEtiquettes(e.evaluationId, `${e.code}-${e.date}`);
  }

  private remplacer(examen: ExamenDto): void {
    if (this.donnees) this.donnees.examens = this.donnees.examens.map((e) => (e.evaluationId === examen.evaluationId ? examen : e));
  }
}
