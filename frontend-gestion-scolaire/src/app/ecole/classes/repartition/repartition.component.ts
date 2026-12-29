import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import {
  AnneeScolaireDto, AnneeScolaireService, AuthService, Etendue, FORMULAIRE, FiliereDto, FiliereService, Fratries, NiveauDto, NiveauService, RepartitionDto, RepartitionEleveDto, Role, StatutAnneeScolaire,
  VieClassesService, bilan, confirmer, executer,
} from '@core';

/** Propose une répartition équilibrée d'un niveau ; chacun peut être déplacé à la main avant d'appliquer. */
@Component({
  selector: 'app-repartition',
  imports: [FORMULAIRE, RouterLink],
  templateUrl: './repartition.component.html',
  styleUrls: ['../../_ui-ecole.scss'],
})
export class RepartitionComponent implements OnInit {
  annees: AnneeScolaireDto[] = [];
  niveaux: NiveauDto[] = [];
  filieres: FiliereDto[] = [];
  anneeId = '';
  niveauId = '';
  filiereId = '';
  etendue: Etendue = 'MINIMUM';
  fratries: Fratries = 'INDIFFERENT';
  proposition: RepartitionDto | null = null;
  seulementChanges = true;
  occupe = false;
  readonly direction: boolean;

  constructor(private service: VieClassesService, private anneesService: AnneeScolaireService, private niveauxService: NiveauService, private filieresService: FiliereService, private route: ActivatedRoute, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    executer(forkJoin([this.anneesService.findAll(), this.niveauxService.findAll(), this.filieresService.findAll()]), ([annees, niveaux, filieres]) => {
      this.annees = annees;
      this.niveaux = niveaux.sort((a, b) => a.ordre - b.ordre);
      this.filieres = filieres;
      const demandes = this.route.snapshot.queryParamMap;
      this.anneeId = annees.find((a) => a.id === demandes.get('annee'))?.id ?? (annees.find((a) => a.statut === StatutAnneeScolaire.ACTIVE) ?? annees[0])?.id ?? '';
      this.niveauId = niveaux.find((n) => n.id === demandes.get('niveau'))?.id ?? '';
      if (this.niveauId) this.proposer();
    });
  }

  get mouvements(): RepartitionEleveDto[] {
    return (this.proposition?.eleves ?? []).filter((e) => e.classeActuelle !== e.classeProposee);
  }

  /** Une classe qui dépassait déjà ne bloque pas si elle ne reçoit personne. */
  get depassee(): boolean {
    return !!this.proposition?.classes.some((c) => this.mouvements.some((e) => e.classeProposee === c.classeId) && this.bilanDe(c.classeId, 'classeProposee').total > c.maximum);
  }

  get visibles(): RepartitionEleveDto[] {
    return this.seulementChanges && this.mouvements.length ? this.mouvements : (this.proposition?.eleves ?? []);
  }

  bilanDe(classeId: string, quand: 'classeActuelle' | 'classeProposee'): ReturnType<typeof bilan> {
    return bilan((this.proposition?.eleves ?? []).filter((e) => e[quand] === classeId));
  }

  nom(classeId: string): string {
    return this.proposition?.classes.find((c) => c.classeId === classeId)?.nom ?? '-';
  }

  details(e: RepartitionEleveDto): string {
    return [e.fille ? 'Fille' : 'Garçon', e.redoublant && 'redouble', e.moyenne !== null && `moyenne ${e.moyenne}`, e.fratrie > 0 && 'a un frère ou une sœur dans ce niveau'].filter(Boolean).join(', ');
  }

  proposer(): void {
    this.occupe = true;
    executer(this.service.proposer(this.anneeId, this.niveauId, this.filiereId || null, this.etendue, this.fratries), (p) => {
      this.occupe = false;
      this.proposition = p;
      this.seulementChanges = true;
    }, () => (this.occupe = false));
  }

  appliquer(): void {
    const mouvements = this.mouvements.map((e) => ({ inscriptionId: e.inscriptionId, classeId: e.classeProposee })), depasser = this.depassee;
    executer(
      confirmer(`Changer ${mouvements.length} élève(s) de classe ?`, 'Appliquer', (depasser ? 'Une classe dépassera son maximum. ' : '') + 'Les familles sont prévenues.').pipe(switchMap(() => this.service.repartir(mouvements, depasser))),
      (r) => {
        Swal.fire({ icon: 'success', title: `${r.changements} élève(s) changés de classe`, timer: 1800, showConfirmButton: false });
        this.proposition = null;
      }
    );
  }
}
