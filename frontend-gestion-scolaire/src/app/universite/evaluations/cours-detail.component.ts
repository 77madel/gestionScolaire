import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { CoursDetailDto, DatesDto, EpreuveDto, EpreuveSaisie, STATUTS_CONTROLE, SessionDto, TYPES_EPREUVE, TypeEpreuve, estControleContinu, virgule } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';
import { NotesLocalesService } from './notes-locales.service';

/** Épreuves d'un cours, puis transmission et verrouillage de ses notes (EF-EVA-01 et 08). */
@Component({
  selector: 'app-cours-detail',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './cours-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class CoursDetailComponent implements OnInit {
  detail: CoursDetailDto | null = null;
  saisie: EpreuveSaisie | null = null;
  envoi = false;
  erreur = '';
  erreurSaisie = '';
  readonly types = TYPES_EPREUVE;
  readonly statuts = STATUTS_CONTROLE;
  readonly virgule = virgule;

  constructor(private service: EvaluationsService, private locales: NotesLocalesService, private route: ActivatedRoute, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(switchMap((p) => {
      const [annee, ec] = [p.get('annee') as string, p.get('ec') as string];
      return this.locales.avecCopie(`cours.${annee}.${ec}`, this.service.cours(annee, ec));
    })).subscribe({
      next: (d) => (this.detail = d),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get sessions(): { numero: number; titre: string; etat: SessionDto; epreuves: EpreuveDto[] }[] {
    const d = this.detail;
    if (!d) return [];
    const session = (numero: number, titre: string, etat: SessionDto) =>
      ({ numero, titre, etat, epreuves: d.epreuves.filter((e) => (e.type === 'RATTRAPAGE') === (numero === 2)) });
    return [session(1, d.poidsControleContinu === 100 ? 'Contrôle continu' : d.poidsControleContinu === 0 ? 'Examen' : 'Contrôle continu et examen', d.session1), ...(d.session1.statut === 'VERROUILLE' ? [session(2, 'Rattrapage', d.session2)] : [])];
  }

  /** Types que ce cours accepte : un EC sans examen n'en propose pas. */
  get typesPossibles(): TypeEpreuve[] {
    const cc = this.detail?.poidsControleContinu ?? 0;
    return (Object.keys(TYPES_EPREUVE) as TypeEpreuve[]).filter((t) =>
      t === 'RATTRAPAGE' ? false : t === 'REMPLACEMENT' ? this.remplacables.length > 0 : estControleContinu(t) ? cc > 0 : cc < 100);
  }

  /** Épreuves passées qui n'ont pas encore de remplacement. */
  get remplacables(): EpreuveDto[] {
    const epreuves = this.detail?.epreuves ?? [];
    return epreuves.filter((e) => e.poids !== null && e.passee && !epreuves.some((x) => x.remplaceId === e.id));
  }

  get dates(): DatesDto | null {
    const d = this.detail;
    if (!d || !this.saisie || this.saisie.type === 'REMPLACEMENT') return null;
    const dates = this.saisie.type === 'EXAMEN' ? d.examens : this.saisie.type === 'RATTRAPAGE' ? d.rattrapages : d.cours1;
    return dates.debut ? dates : null;
  }

  /** Poids encore libre dans le contrôle continu ou l'examen. */
  reste(type: TypeEpreuve): number {
    return 100 - (this.detail?.epreuves ?? []).filter((e) => e.poids !== null && e.id !== this.saisie?.id && estControleContinu(e.type) === estControleContinu(type))
      .reduce((somme, e) => somme + (e.poids ?? 0), 0);
  }

  ouvrir(epreuve?: EpreuveDto): void {
    this.erreurSaisie = '';
    if (epreuve) {
      const { id, type, intitule, date, poids, bareme, remplaceId } = epreuve;
      this.saisie = { id, type, intitule, date, poids, bareme, remplaceId };
      return;
    }
    this.saisie = { type: 'DEVOIR', intitule: '', date: '', poids: null, bareme: 20, remplaceId: null };
    this.changerType(this.typesPossibles[0]);
  }

  ouvrirRattrapage(): void {
    this.erreurSaisie = '';
    this.saisie = { type: 'RATTRAPAGE', intitule: 'Rattrapage', date: '', poids: null, bareme: 20, remplaceId: null };
  }

  changerType(type: TypeEpreuve): void {
    const s = this.saisie;
    if (!s) return;
    const nommeParDefaut = !s.intitule || Object.values(TYPES_EPREUVE).some((t) => s.intitule === t || s.intitule.startsWith(`${t} `));
    s.type = type;
    s.poids = type === 'REMPLACEMENT' ? null : this.reste(type) || null;
    s.remplaceId = type === 'REMPLACEMENT' ? (this.remplacables[0]?.id ?? null) : null;
    if (nommeParDefaut) {
      const rang = (this.detail?.epreuves.filter((e) => e.type === type).length ?? 0) + 1;
      s.intitule = TYPES_EPREUVE[type] + (rang > 1 ? ` ${rang}` : '');
    }
  }

  enregistrer(): void {
    const d = this.detail;
    if (!d || !this.saisie) return;
    this.envoi = true;
    this.erreurSaisie = '';
    this.service.enregistrerEpreuve(d.cours.anneeId, d.cours.ecId, this.saisie).pipe(finalize(() => (this.envoi = false))).subscribe({
      next: (r) => {
        this.detail = r;
        this.saisie = null;
      },
      error: (e: Error) => (this.erreurSaisie = e.message),
    });
  }

  supprimer(e: EpreuveDto): void {
    this.executer(confirmer(`Supprimer « ${e.intitule} » ?`, 'Supprimer').pipe(switchMap(() => this.service.supprimerEpreuve(e.id))));
  }

  // --- Contrôle ---

  transmettre(session: number): void {
    this.controler('transmettre', session, confirmer('Transmettre ces notes ?', 'Transmettre', 'Le responsable pédagogique les contrôle. Vous ne pourrez plus les modifier, sauf s’il vous les renvoie.'));
  }

  verrouiller(session: number): void {
    this.controler('verrouiller', session, confirmer('Verrouiller ces notes ?', 'Verrouiller', 'Ensuite, une note ne change que par une demande de correction acceptée.'));
  }

  renvoyer(session: number, verrouille: boolean): void {
    const c = this.detail?.cours;
    if (!c) return;
    this.executer(demanderTexte(verrouille ? 'Pourquoi rouvrir ces notes ?' : 'Que faut-il corriger ?', verrouille ? 'Rouvrir' : 'Renvoyer', 500)
      .pipe(switchMap((motif) => this.service.controler(c.anneeId, c.ecId, 'renvoyer', session, motif))));
  }

  private controler(action: 'transmettre' | 'verrouiller', session: number, accord: Observable<void>): void {
    const c = this.detail?.cours;
    if (c) this.executer(accord.pipe(switchMap(() => this.service.controler(c.anneeId, c.ecId, action, session))));
  }

  private executer(action: Observable<CoursDetailDto>): void {
    this.saisie = null;
    executer(action, (d) => (this.detail = d));
  }
}
