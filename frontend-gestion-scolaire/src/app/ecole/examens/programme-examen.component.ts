import { DatePipe } from '@angular/common';
import { Component, Input, OnInit, output } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { Observable, forkJoin } from 'rxjs';
import { ChoixSessionDto, EpreuveDto, EpreuveSaisieDto, ExamensEcoleService, FORMULAIRE, MatiereDto, MatiereService, ProgrammeDto, SalleDto, SalleService, SessionExamenDto, confirmer, executer } from '@core';
import Swal from 'sweetalert2';

type Panneau = '' | 'auto' | 'epreuve' | 'salles' | 'surveillants';

/** Épreuves, salles et surveillants d'un examen organisé par l'école, jusqu'à l'annonce aux familles. */
@Component({
  selector: 'app-programme-examen',
  imports: [DatePipe, FORMULAIRE, FeatherModule],
  templateUrl: './programme-examen.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class ProgrammeExamenComponent implements OnInit {
  @Input({ required: true }) session!: SessionExamenDto;
  @Input({ required: true }) choix!: ChoixSessionDto;
  readonly annonce = output<void>();
  programme: ProgrammeDto | null = null;
  matieres: MatiereDto[] = [];
  salles: SalleDto[] = [];
  panneau: Panneau = '';
  premierJour = '';
  plages = [{ debut: '08:00', fin: '10:00' }, { debut: '10:30', fin: '12:30' }];
  sallesChoisies: string[] = [];
  melanger = true;
  parSalle = 1;
  epreuveId: string | null = null;
  e: EpreuveSaisieDto = this.vierge();
  /** Classes concernées : « niveau » ou « niveau|filière ». Vide : toutes. */
  pour = '';
  occupe = false;

  constructor(private service: ExamensEcoleService, private matieresService: MatiereService, private sallesService: SalleService) {}

  ngOnInit(): void {
    this.premierJour = this.session.dateDebut ?? '';
    executer(forkJoin([this.service.programme(this.session.id), this.matieresService.findAll(), this.sallesService.findAll()]), ([p, m, s]) => {
      this.programme = p;
      this.matieres = m.sort((a, b) => a.libelle.localeCompare(b.libelle));
      this.salles = s.sort((a, b) => a.nom.localeCompare(b.nom, 'fr', { numeric: true }));
    });
  }

  get ouvert(): boolean {
    return !this.session.anonymatLeveLe;
  }

  get jours(): { jour: string; epreuves: EpreuveDto[] }[] {
    const jours = new Map<string, EpreuveDto[]>();
    this.programme?.epreuves.forEach((e) => jours.set(e.jour, [...(jours.get(e.jour) ?? []), e]));
    return [...jours].map(([jour, epreuves]) => ({ jour, epreuves }));
  }

  get groupes(): { cle: string; libelle: string }[] {
    const g = new Map<string, string>();
    for (const c of this.choix.classes.filter((x) => this.session.classes.includes(x.id))) {
      g.set(c.niveauId, c.niveau);
      if (c.filiereId) g.set(`${c.niveauId}|${c.filiereId}`, `${c.niveau}, ${c.filiere}`);
    }
    return [...g].map(([cle, libelle]) => ({ cle, libelle }));
  }

  get placesChoisies(): number {
    return this.salles.filter((s) => this.sallesChoisies.includes(s.id)).reduce((n, s) => n + s.capacite, 0);
  }

  private vierge(): EpreuveSaisieDto {
    return { matiereId: '', niveauId: null, filiereId: null, jour: this.session?.dateDebut ?? '', heureDebut: '08:00', heureFin: '10:00', coefficient: 1, bareme: 20, correcteurId: null };
  }

  private lancer(action: Observable<ProgrammeDto>, titre: string, ensuite: () => void = () => undefined): void {
    this.occupe = true;
    executer(action, (p) => {
      this.occupe = false;
      this.programme = p;
      this.panneau = '';
      Swal.fire({ icon: 'success', title: titre, timer: 1300, showConfirmButton: false });
      ensuite();
    }, () => (this.occupe = false));
  }

  proposer(): void {
    this.lancer(this.service.proposerEpreuves(this.session.id, this.premierJour, this.plages), 'Épreuves ajoutées');
  }

  ecrire(e: EpreuveDto | null): void {
    this.epreuveId = e?.id ?? null;
    this.e = e ? { matiereId: e.matiereId, niveauId: e.niveauId, filiereId: e.filiereId, jour: e.jour, heureDebut: e.heureDebut.slice(0, 5), heureFin: e.heureFin.slice(0, 5), coefficient: e.coefficient, bareme: e.bareme, correcteurId: e.correcteurId } : this.vierge();
    this.pour = [this.e.niveauId, this.e.filiereId].filter(Boolean).join('|');
    this.panneau = 'epreuve';
  }

  enregistrer(): void {
    const [niveauId, filiereId] = this.pour.split('|');
    this.lancer(this.service.enregistrerEpreuve(this.session.id, this.epreuveId, { ...this.e, niveauId: niveauId || null, filiereId: filiereId || null, correcteurId: this.e.correcteurId || null }), 'Épreuve enregistrée');
  }

  supprimer(e: EpreuveDto): void {
    confirmer(`Supprimer l'épreuve de ${e.matiere} ?`, 'Supprimer').subscribe(() => this.lancer(this.service.supprimerEpreuve(this.session.id, e.id), 'Épreuve supprimée'));
  }

  cocher(id: string, oui: boolean): void {
    this.sallesChoisies = oui ? [...this.sallesChoisies, id] : this.sallesChoisies.filter((x) => x !== id);
  }

  placer(): void {
    this.lancer(this.service.placer(this.session.id, this.sallesChoisies, this.melanger), 'Élèves placés');
  }

  surveiller(): void {
    this.lancer(this.service.proposerSurveillants(this.session.id, this.parSalle), 'Surveillants proposés');
  }

  /** L'ordre des surveillants d'une salle ne compte pas : on ajoute ou on retire. */
  changerSurveillant(e: EpreuveDto, salleId: string, enseignantId: string, ajoute: boolean): void {
    if (!enseignantId) return;
    const actuels = e.salles.flatMap((s) => s.surveillants).map((s) => ({ salleId: s.salleId, enseignantId: s.enseignantId }));
    const suite = ajoute ? [...actuels, { salleId, enseignantId }] : actuels.filter((s) => s.salleId !== salleId || s.enseignantId !== enseignantId);
    this.lancer(this.service.choisirSurveillants(this.session.id, e.id, suite), 'Surveillants enregistrés');
  }

  libres(e: EpreuveDto): { id: string; nom: string }[] {
    const pris = new Set(e.salles.flatMap((s) => s.surveillants).map((s) => s.enseignantId));
    return this.choix.enseignants.filter((x) => !pris.has(x.id));
  }

  annoncer(): void {
    const p = this.programme as ProgrammeDto;
    confirmer(this.session.publieeLe ? 'Prévenir du programme modifié ?' : 'Annoncer le programme ?', 'Annoncer', `Les familles, les surveillants et les correcteurs sont prévenus dans l'application.${p.manques.length ? ' Il reste encore : ' + p.manques.join(' ') : ''}`).subscribe(() =>
      this.lancer(this.service.annoncer(this.session.id), 'Programme annoncé', () => this.annonce.emit())
    );
  }

  document(chemin: string, nom: string): void {
    this.service.document(chemin, `${nom}, ${this.session.libelle}`);
  }
}
