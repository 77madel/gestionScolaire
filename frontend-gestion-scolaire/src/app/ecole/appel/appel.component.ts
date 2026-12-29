import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { switchMap } from 'rxjs';
import {
  AbsencesEcoleService, AnneeScolaireService, AppelLocal, AppelsDto, AppelsHorsLigneService, AuthService, ClasseDto, ClasseService, CoursAppelDto, EleveAppelDto, MarqueDto, Role, TypeAbsence,
  aujourdhui, cleAppel, confirmer, executer, heure, montrerDocument, resumeAppel,
} from '@core';
import { HorsConnexionService } from '../../core/service/hors-connexion.service';
import Swal from 'sweetalert2';

interface Ligne { eleve: EleveAppelDto; type: TypeAbsence | null; minutes: number | null; motif: string }

/** Appel d'une classe : tous présents au départ, même sans internet. L'enseignant voit ses cours ; la surveillance choisit la classe et le jour. */
@Component({
  selector: 'app-appel',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './appel.component.html',
  styleUrls: ['./appel.component.scss'],
})
export class AppelComponent implements OnInit {
  readonly TypeAbsence = TypeAbsence;
  readonly court = heure;
  readonly resume = resumeAppel;
  readonly max = aujourdhui();
  readonly enseignant: boolean;
  date = aujourdhui();
  classes: ClasseDto[] = [];
  classeId = '';
  appels: AppelsDto | null = null;
  erreur = '';

  cours: CoursAppelDto | null = null;
  lignes: Ligne[] = [];
  modifie = false;
  occupe = false;
  enAttente: AppelLocal[] = [];
  private readonly fin = inject(DestroyRef);

  constructor(private service: AbsencesEcoleService, private locaux: AppelsHorsLigneService, private annees: AnneeScolaireService, private classesService: ClasseService, readonly reseau: HorsConnexionService, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    this.locaux.change$.pipe(takeUntilDestroyed(this.fin)).subscribe(() => { this.enAttente = this.locaux.enAttente; if (!this.cours) this.charger(); });
    this.enAttente = this.locaux.enAttente;
    this.locaux.envoyer();
    if (this.enseignant) this.charger();
    else executer(this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 200 }))), (p) => (this.classes = p.content));
  }

  charger(): void {
    if (!this.date || (!this.enseignant && !this.classeId)) return;
    this.erreur = '';
    const demande = `${this.date}${this.classeId}`;
    this.locaux.duJour(this.date, this.classeId).subscribe({
      next: (a) => { if (demande === `${this.date}${this.classeId}`) this.appels = a; },
      error: (e: Error) => { this.appels = null; this.erreur = e.message; },
    });
  }

  local(c: CoursAppelDto): AppelLocal | null {
    return this.enAttente.find((a) => cleAppel(a.cours) === cleAppel(c)) ?? null;
  }

  /** L'appel se fait pendant ou après le cours, jamais avant le jour. */
  ouvrir(c: CoursAppelDto): void {
    const marques = this.local(c)?.marques ?? c.appel?.marques ?? [];
    const eleves = this.appels?.classes.find((x) => x.classeId === c.classeId)?.eleves ?? [];
    this.lignes = eleves.map((eleve) => {
      const m = marques.find((x) => x.eleveId === eleve.id);
      return { eleve, type: m?.type ?? null, minutes: m?.minutes ?? null, motif: m?.motif ?? '' };
    });
    this.modifie = false;
    this.cours = c;
  }

  marquer(l: Ligne, type: TypeAbsence | null): void {
    l.type = type;
    if (type !== TypeAbsence.RETARD) l.minutes = null;
    if (!type) l.motif = '';
    this.modifie = true;
  }

  get marques(): MarqueDto[] {
    return this.lignes.filter((l) => l.type).map((l) => ({ eleveId: l.eleve.id, type: l.type!, minutes: l.minutes || null, motif: l.motif.trim() || null }));
  }

  enregistrer(): void {
    if (this.marques.some((m) => m.minutes !== null && (!Number.isInteger(m.minutes) || m.minutes < 1 || m.minutes > 240))) {
      Swal.fire({ icon: 'warning', title: 'Minutes de retard', text: 'Écrivez un nombre entier entre 1 et 240, ou laissez vide.' });
      return;
    }
    this.occupe = true;
    executer(this.locaux.enregistrer(this.cours!, this.lignes.map((l) => l.eleve), this.marques), (resultat) => {
      this.fermer();
      if (resultat === 'conflit') return;
      Swal.fire({
        icon: 'success', title: resultat === 'envoye' ? 'Appel enregistré' : 'Appel gardé sur cet appareil', timer: resultat === 'envoye' ? 1500 : undefined, showConfirmButton: resultat !== 'envoye',
        text: resultat === 'envoye' ? '' : 'Il n’y a pas de connexion. L’appel partira tout seul dès qu’elle revient.',
      });
    }, () => (this.occupe = false));
  }

  revenir(): void {
    if (!this.modifie) this.fermer();
    else confirmer('Quitter sans enregistrer ?', 'Quitter', 'Les absents que vous venez de noter seront perdus.').subscribe(() => this.fermer());
  }

  private fermer(): void {
    this.occupe = false;
    this.cours = null;
    this.enAttente = this.locaux.enAttente;
    this.charger();
  }

  nom(a: AppelLocal, eleveId: string): string {
    const e = a.eleves.find((x) => x.id === eleveId);
    return e ? `${e.prenom} ${e.nom}` : 'Élève parti';
  }

  noms(a: AppelLocal, marques: MarqueDto[]): string {
    return marques.map((m) => this.nom(a, m.eleveId) + (m.type === TypeAbsence.RETARD ? ' (retard)' : '')).join(', ') || 'Tous présents';
  }

  trancher(a: AppelLocal, garderLeMien: boolean): void {
    executer(this.locaux.trancher(a, garderLeMien), () => (this.enAttente = this.locaux.enAttente));
  }

  feuilles(): void {
    executer(this.service.feuilles(this.classeId, this.date), (pdf) => montrerDocument(pdf, "Feuilles d'appel.pdf"));
  }
}
