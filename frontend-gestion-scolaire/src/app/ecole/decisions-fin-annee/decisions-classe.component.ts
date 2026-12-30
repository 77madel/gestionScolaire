import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import {
  AnneeScolaireService, AuthService, BilanDto, ChoixConseilDto, ClasseDecisionsDto, DECISIONS, DecisionLigneDto, FORMULAIRE, FiliereDto, FiliereService, PROPOSITIONS, PassageEcoleService, RESULTATS_EXAMEN, Role, StatutDecision,
  TypeDecision, aujourdhui, confirmer, executer,
} from '@core';
import Swal from 'sweetalert2';

/** Conseil d'une classe : chaque élève avec ses résultats, la proposition et la décision, une par une ou en lot. */
@Component({
  selector: 'app-decisions-classe',
  imports: [DatePipe, DecimalPipe, FORMULAIRE, RouterLink],
  templateUrl: './decisions-classe.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class DecisionsClasseComponent implements OnInit {
  readonly decisions = DECISIONS;
  readonly propositions = PROPOSITIONS;
  readonly resultats = RESULTATS_EXAMEN;
  readonly jour = aujourdhui();
  readonly direction: boolean;
  private classeId = '';
  private anneeId = '';
  classe: ClasseDecisionsDto | null = null;
  lignes: DecisionLigneDto[] | null = null;
  filieres: FiliereDto[] = [];
  coches = new Set<string>();
  demandeLot = false;
  ouvert = '';
  c: { type: TypeDecision | ''; filiereId: string; motif: string; familleEntendueLe: string; demandeFamille: boolean } = { type: '', filiereId: '', motif: '', familleEntendueLe: '', demandeFamille: false };
  occupe = false;
  erreur = '';

  constructor(private service: PassageEcoleService, private annees: AnneeScolaireService, private filieresService: FiliereService, private route: ActivatedRoute, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    this.classeId = this.route.snapshot.paramMap.get('classeId') as string;
    this.filieresService.findAll().subscribe({ next: (f) => (this.filieres = f), error: () => undefined });
    this.annees.findActive().subscribe({
      next: (a) => {
        this.anneeId = a.id;
        this.charger();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  charger(): void {
    forkJoin([this.service.classes(this.anneeId), this.service.classe(this.classeId)]).subscribe({
      next: ([classes, lignes]) => {
        this.classe = classes.find((c) => c.classeId === this.classeId) ?? null;
        this.lignes = lignes;
        this.coches.clear();
        this.ouvert = '';
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  enAttente(l: DecisionLigneDto): boolean {
    return l.statut === StatutDecision.EN_ATTENTE;
  }

  /** Un cas à examiner se décide toujours à part. */
  enLot(l: DecisionLigneDto): boolean {
    return this.enAttente(l) && l.proposition !== 'CAS_A_EXAMINER';
  }

  get possibles(): DecisionLigneDto[] {
    return this.lignes?.filter((l) => this.enLot(l)) ?? [];
  }

  cocher(id: string, oui: boolean): void {
    if (oui) this.coches.add(id);
    else this.coches.delete(id);
  }

  cocherTout(oui: boolean): void {
    this.possibles.forEach((l) => this.cocher(l.id, oui));
  }

  /** Non admis à l'examen : redoubler demande l'accord de la famille. */
  get nonAdmisCoches(): boolean {
    return this.possibles.some((l) => this.coches.has(l.id) && l.examen && l.type === TypeDecision.REDOUBLEMENT);
  }

  assiduite(l: DecisionLigneDto): string {
    const mots = [
      l.heuresAbsence ? `${String(l.heuresAbsence).replace('.', ',')} h d'absence` : '', l.retards ? `${l.retards} retard${l.retards > 1 ? 's' : ''}` : '', l.incidents ? `${l.incidents} incident${l.incidents > 1 ? 's' : ''}` : '',
      l.conduite !== null ? `conduite ${String(l.conduite).replace('.', ',')}/20` : '',
    ].filter(Boolean);
    return mots.join(', ') || 'Rien à signaler';
  }

  private bilan(b: BilanDto, fait: string): void {
    this.occupe = false;
    this.charger();
    const refus = document.createElement('ul');
    refus.className = 'text-start';
    b.refus.slice(0, 15).forEach((r) => {
      const li = document.createElement('li');
      li.textContent = `${r.eleve} : ${r.raison}`;
      refus.append(li);
    });
    Swal.fire({ icon: b.refus.length ? 'info' : 'success', title: `${b.faits} ${fait}`, html: b.refus.length ? refus : '' });
  }

  proposer(): void {
    this.occupe = true;
    executer(this.service.proposer(this.classeId, this.anneeId), (b) => this.bilan(b, b.faits > 1 ? 'propositions prêtes' : 'proposition prête'), () => (this.occupe = false));
  }

  validerLot(): void {
    const n = this.coches.size;
    confirmer(`Valider ${n} décision${n > 1 ? 's' : ''} comme proposé ?`, 'Valider', 'Le passage devient effectif à la réinscription. Un élève qui quitte l’école voit son compte et sa carte fermés.').subscribe(() => {
      this.occupe = true;
      executer(this.service.validerLot([...this.coches], this.demandeLot), (b) => this.bilan(b, b.faits > 1 ? 'décisions validées' : 'décision validée'), () => (this.occupe = false));
    });
  }

  // --- Une décision ---

  choix(l: DecisionLigneDto): TypeDecision[] {
    const T = TypeDecision, admis = l.resultatExamen === 'ADMIS';
    const types = l.examen ? (admis ? [l.type] : [T.REDOUBLEMENT, T.SORTIE]) : l.type === T.SORTIE ? [T.SORTIE, T.REDOUBLEMENT] : [T.PASSAGE, T.REDOUBLEMENT];
    if (this.filieres.length && !l.examen) types.push(T.REORIENTATION);
    if (this.direction) types.push(T.EXCLUSION);
    return [...new Set(types)];
  }

  get aFiliere(): boolean {
    return this.filieres.length > 0 && (this.c.type === TypeDecision.PASSAGE || this.c.type === TypeDecision.REORIENTATION);
  }

  decider(l: DecisionLigneDto): void {
    this.ouvert = this.ouvert === l.id ? '' : l.id;
    this.c = { type: l.proposition === 'CAS_A_EXAMINER' ? '' : l.type, filiereId: this.filieres.find((f) => f.libelle === l.voeux[0])?.id ?? '', motif: '', familleEntendueLe: '', demandeFamille: false };
  }

  valider(l: DecisionLigneDto): void {
    const c = this.c, exclusion = c.type === TypeDecision.EXCLUSION;
    const dto: ChoixConseilDto = {
      niveauId: null, type: c.type || null, filiereId: this.aFiliere ? c.filiereId || null : null, motif: c.motif || null, familleEntendueLe: exclusion ? c.familleEntendueLe || null : null, demandeFamille: c.demandeFamille,
    };
    const faire = (): void => {
      this.occupe = true;
      executer(this.service.valider(l.id, dto), () => {
        this.occupe = false;
        Swal.fire({ icon: 'success', title: 'Décision validée', timer: 1300, showConfirmButton: false });
        this.charger();
      }, () => (this.occupe = false));
    };
    if (exclusion || c.type === TypeDecision.SORTIE) confirmer(`${l.eleve} quitte l'école ?`, 'Valider', 'Son compte et sa carte seront fermés.').subscribe(faire);
    else faire();
  }

  rouvrir(l: DecisionLigneDto): void {
    confirmer(`Rouvrir la décision de ${l.eleve} ?`, 'Rouvrir', 'Son dossier pour la nouvelle année, s’il n’est pas encore validé, sera supprimé.').subscribe(() => executer(this.service.rouvrir(l.id), () => this.charger()));
  }
}
