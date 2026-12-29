import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { FORMULAIRE } from '../formulaire';
import { decaler } from '../bornes-dates';
import { GroupeDto, TypeGroupe } from '../scolarite.model';
import { EcPlanningDto, SeanceDto, SeanceSaisieDto, SemestrePlanningDto, VerificationDto, heure } from './planning.model';
import { PlanningService } from './planning.service';
import { datesRepetees, jourSemaine } from './semaine';

/** Ajoute une séance, une fois ou chaque semaine, ou en change une. Le serveur est interrogé avant d'enregistrer. */
@Component({
  selector: 'app-formulaire-seance',
  imports: [DatePipe, FORMULAIRE, RouterLink],
  templateUrl: './formulaire-seance.component.html',
  styleUrls: ['../universite.scss'],
})
export class FormulaireSeanceComponent implements OnInit {
  @Input({ required: true }) anneeId = '';
  @Input({ required: true }) donnees!: SemestrePlanningDto;
  /** Séance à changer ; absente pour un ajout. */
  @Input() seance: SeanceDto | null = null;
  /** Applique le changement au reste de la série. */
  @Input() suivantes = false;
  @Input() depart: { date: string; heure: string } | null = null;
  @Output() readonly enregistree = new EventEmitter<number>();
  @Output() readonly annuler = new EventEmitter<void>();
  @Output() readonly enseignantChoisi = new EventEmitter<string>();

  ecId = '';
  type: TypeGroupe = 'CM';
  groupeIds = new Set<string>();
  enseignantId = '';
  salleId = '';
  date = '';
  debut = '08:00';
  fin = '10:00';
  repeter = false;
  jusquAu = '';
  remplacement = '';
  enregistrement = false;
  erreur = '';
  verification: VerificationDto | null = null;
  /** Le changement d'une série n'est vérifié qu'à l'enregistrement : la confirmation vient alors du refus. */
  aConfirmer = false;

  constructor(private service: PlanningService) {}

  ngOnInit(): void {
    const s = this.seance;
    if (s) {
      this.ecId = s.ecId;
      this.type = s.type;
      this.groupeIds = new Set(s.groupes.map((g) => g.id));
      this.enseignantId = s.enseignantId;
      this.salleId = s.salleId;
      this.date = s.debut.slice(0, 10);
      this.debut = heure(s.debut);
      this.fin = heure(s.fin);
      this.remplacement = s.remplacement ?? '';
    } else if (this.depart) {
      this.date = this.depart.date;
      this.debut = this.depart.heure;
      this.fin = `${String(Math.min(22, +this.debut.slice(0, 2) + 2)).padStart(2, '0')}:00`;
    }
    this.jusquAu = this.donnees.periode?.fin ?? '';
  }

  get ec(): EcPlanningDto | undefined {
    return this.donnees.ecs.find((e) => e.id === this.ecId);
  }

  /** Types prévus par la maquette pour ce cours, et qui ont des groupes. */
  get types(): TypeGroupe[] {
    const ec = this.ec;
    const heures = { CM: ec?.heuresCm, TD: ec?.heuresTd, TP: ec?.heuresTp };
    return (['CM', 'TD', 'TP'] as TypeGroupe[]).filter((t) => !!heures[t] || t === this.seance?.type);
  }

  get groupes(): GroupeDto[] {
    return this.donnees.groupes.filter((g) => g.type === this.type);
  }

  get enseignantsAffectes(): { id: string; nom: string }[] {
    const ids = new Set(this.donnees.affectations.filter((a) => a.ecId === this.ecId && this.groupeIds.has(a.groupeId)).map((a) => a.enseignantId));
    return this.donnees.enseignants.filter((e) => ids.has(e.id));
  }

  get autresEnseignants(): { id: string; nom: string }[] {
    const affectes = this.enseignantsAffectes;
    return this.donnees.enseignants.filter((e) => !affectes.includes(e));
  }

  get estRemplacement(): boolean {
    return !!this.enseignantId && !this.enseignantsAffectes.some((e) => e.id === this.enseignantId);
  }

  /** Toute la série reste dans sa semaine ; sinon, les dates vont jusqu'à la fin des cours. */
  get bornes(): { min: string; max: string } {
    if (this.seance && this.suivantes) {
      const jour = this.seance.debut.slice(0, 10);
      return { min: decaler(jour, { jours: 1 - jourSemaine(jour) }), max: decaler(jour, { jours: 7 - jourSemaine(jour) }) };
    }
    return { min: this.donnees.periode?.debut ?? '', max: this.donnees.periode?.fin ?? '' };
  }

  get possibles(): string[] {
    return this.verification?.occurrences.filter((o) => !o.probleme).map((o) => o.date) ?? [];
  }

  get manque(): string {
    if (this.ecId && !this.groupeIds.size) return 'Choisissez au moins un groupe.';
    if (this.debut && this.fin && this.debut >= this.fin) return 'La séance doit finir après son début.';
    return this.repeter && this.jusquAu && this.jusquAu <= this.date ? 'La dernière date doit venir après la première.' : '';
  }

  get valide(): boolean {
    return !!(this.ecId && this.groupeIds.size && this.enseignantId && this.salleId && this.date && this.debut < this.fin
      && (!this.estRemplacement || this.remplacement.trim()) && (!this.repeter || this.jusquAu > this.date));
  }

  changerEc(): void {
    if (!this.types.includes(this.type)) this.type = this.types[0] ?? 'CM';
    this.changerType();
  }

  /** Un groupe seul, ou le seul enseignant affecté, est choisi d'avance. */
  changerType(): void {
    this.groupeIds = new Set(this.groupes.length === 1 ? [this.groupes[0].id] : []);
    this.changerGroupes();
  }

  basculer(groupeId: string): void {
    if (!this.groupeIds.delete(groupeId)) this.groupeIds.add(groupeId);
    this.changerGroupes();
  }

  modifie(): void {
    this.verification = null;
    this.aConfirmer = false;
    this.erreur = '';
  }

  /** Vérifie, puis enregistre aussitôt si rien n'est à signaler. */
  soumettre(): void {
    const dates = this.repeter ? datesRepetees(this.date, this.jusquAu) : [this.date];
    const saisie = this.saisie(dates, false);
    if (this.suivantes) {
      this.enregistrer(dates, false);
      return;
    }
    this.enregistrement = true;
    this.erreur = '';
    this.service
      .verifier(saisie, this.seance?.id ?? null)
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: (v) => {
          this.verification = v;
          if (this.possibles.length === dates.length && !v.avertissements.length) this.enregistrer(dates, false);
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  enregistrer(dates: string[], confirme: boolean): void {
    const saisie = this.saisie(dates, confirme);
    this.enregistrement = true;
    this.erreur = '';
    (this.seance ? this.service.modifier(this.seance.id, saisie, this.suivantes) : this.service.creer(saisie))
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: (seances) => this.enregistree.emit(seances.length),
        error: (e: Error) => {
          this.erreur = e.message;
          this.aConfirmer = this.suivantes && e.message.startsWith('À confirmer');
        },
      });
  }

  private changerGroupes(): void {
    this.modifie();
    const affectes = this.enseignantsAffectes;
    if (affectes.length === 1) this.enseignantId = affectes[0].id;
    this.enseignantChoisi.emit(this.enseignantId);
  }

  private saisie(dates: string[], confirme: boolean): SeanceSaisieDto {
    return {
      anneeId: this.anneeId, ecId: this.ecId, groupeIds: [...this.groupeIds], enseignantId: this.enseignantId, salleId: this.salleId, dates,
      heureDebut: this.debut, heureFin: this.fin, remplacement: this.estRemplacement ? this.remplacement.trim() : null, confirme,
    };
  }
}
