import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { EMPTY, Observable, catchError, forkJoin, from, of, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import {
  AnneeScolaireDto, ClasseDto, ClasseService, ControleDto, CoursDto, DisponibiliteDto, EdtService, EnMain, FORMULAIRE, GrilleDto, ManqueDto, MatiereDto, MatiereService, NiveauDto, NiveauService, PlageDto, SalleDto,
  SalleService, VersionEdtDto, aujourdhui, chevauche, confirmer, empechement, seancesDe,
} from '@core';
import { GrilleSemaineComponent } from './grille-semaine.component';

/** Compose un projet : placement automatique, puis à la main ; publier le rend visible de tous. */
@Component({
  selector: 'app-edt-preparer',
  imports: [DatePipe, FORMULAIRE, GrilleSemaineComponent],
  templateUrl: './preparer.component.html',
  styleUrls: ['../_ui-ecole.scss'],
  styles: `
    .manques { display: flex; flex-wrap: wrap; gap: 0.5rem; }
    .manque { text-align: left; border: 1px solid var(--ui-border-strong); background: var(--ui-surface); color: var(--ui-text); border-radius: 12px; padding: 0.4rem 0.7rem; font-size: 0.85rem; }
    .manque:not(:disabled) { cursor: grab; }
    .manque:disabled { opacity: 0.6; }
    .manque small { display: block; color: var(--ui-text-muted); }
    .manque--choisi { outline: 2px solid var(--ui-brand); }
  `,
})
export class PreparerComponent implements OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  pret = false;
  occupe = false;
  erreur = '';
  versions: VersionEdtDto[] = [];
  cours: CoursDto[] = [];
  classes: ClasseDto[] = [];
  salles: SalleDto[] = [];
  classeId = '';
  salleId = '';
  publication = false;
  dateEffet = '';
  coursClasse: CoursDto[] = [];
  seances: PlageDto[] = [];
  manquesClasse: ManqueDto[] = [];
  enMain: EnMain | null = null;
  problemes: ControleDto['problemes'] = [];
  private manques: ManqueDto[] = [];
  private niveaux: NiveauDto[] = [];
  private grilles: GrilleDto[] = [];
  private matieres: MatiereDto[] = [];
  private disponibilites: DisponibiliteDto[] = [];
  private readonly dejaLues = new Map<string, DisponibiliteDto[]>();
  private glisse = false;

  constructor(private service: EdtService, private classesService: ClasseService, private niveauxService: NiveauService, private sallesService: SalleService, private matieresService: MatiereService) {}

  /** Une nouvelle fonction à chaque choix : la grille la rappelle pour chaque case. */
  empeche: (plage: PlageDto) => string = () => '';

  ngOnChanges(): void {
    this.pret = false;
    this.erreur = '';
    this.lacher(true);
    this.dejaLues.clear();
    const debut = this.annee.dateDebut, jour = aujourdhui();
    this.dateEffet = jour > debut ? jour : debut;
    forkJoin([
      this.service.versions(this.annee.id), this.classesService.findByAnneeScolaire(this.annee.id, { size: 200 }), this.niveauxService.findAll(), this.sallesService.findAll(), this.service.horaires(),
      this.matieresService.findAll(),
    ]).subscribe({
      next: ([versions, classes, niveaux, salles, grilles, matieres]) => {
        [this.versions, this.niveaux, this.salles, this.grilles, this.matieres] = [versions, niveaux, salles, grilles, matieres];
        const ordre = (c: ClasseDto): number => niveaux.find((n) => n.id === c.niveauId)?.ordre ?? 0;
        this.classes = classes.content.sort((a, b) => ordre(a) - ordre(b) || a.nom.localeCompare(b.nom, 'fr', { numeric: true }));
        if (!this.classes.some((c) => c.id === this.classeId)) this.classeId = this.classes[0]?.id ?? '';
        if (this.projet) this.recharger();
        else this.pret = true;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get projet(): VersionEdtDto | undefined {
    return this.versions.find((v) => v.statut === 'PROJET');
  }

  get enVigueur(): VersionEdtDto | undefined {
    return this.versions.find((v) => v.enVigueur);
  }

  get anciennes(): VersionEdtDto[] {
    return this.versions.filter((v) => v.statut !== 'PROJET');
  }

  get premierJour(): string {
    const jour = aujourdhui();
    return jour > this.annee.dateDebut ? jour : this.annee.dateDebut;
  }

  get graves(): number {
    return this.problemes.filter((p) => p.grave).length;
  }

  get totalManques(): number {
    return this.manques.reduce((s, m) => s + m.prevus - m.places, 0);
  }

  get choisi(): CoursDto | undefined {
    return this.cours.find((c) => c.id === this.enMain?.coursId);
  }

  restants(classeId: string): number {
    return this.manques.filter((m) => m.classeIds.includes(classeId)).reduce((s, m) => s + m.prevus - m.places, 0);
  }

  commencer(origine?: VersionEdtDto): void {
    this.faire(this.service.preparer(this.annee.id, origine?.id), (v) => {
      this.versions = [v, ...this.versions];
      this.recharger();
    });
  }

  supprimerProjet(): void {
    const id = this.projet?.id as string;
    this.faire(confirmer('Abandonner ce projet ?', 'Abandonner', "Les cours placés dans ce projet sont perdus. L'emploi du temps publié ne change pas.").pipe(switchMap(() => this.service.supprimer(id))), () => this.ngOnChanges());
  }

  /** Une classe ou toute l'école, en gardant ce qui est placé ou en recommençant. */
  generer(): void {
    const id = this.projet?.id as string, classe = this.classes.find((c) => c.id === this.classeId);
    const question = from(Swal.fire<string>({
      title: 'Placer automatiquement', input: 'radio', inputValue: 'garder',
      inputOptions: { garder: "Toute l'école, sans toucher aux cours déjà placés", recommencer: "Toute l'école, en recommençant tout", classe: `${classe?.nom} seulement, en recommençant` },
      text: "Le calcul tient compte des disponibilités, des salles et des horaires.", showCancelButton: true, confirmButtonText: 'Placer', cancelButtonText: 'Annuler',
    }));
    this.faire(question.pipe(switchMap((r) => (r.isConfirmed ? this.service.generer(id, r.value === 'classe' ? [this.classeId] : [], r.value !== 'garder') : EMPTY))), (r) => {
      this.recharger();
      Swal.fire(r.places === r.demandes ? { icon: 'success', title: r.demandes ? `${r.places} cours placés` : 'Tout était déjà placé' }
        : { icon: 'info', title: `${r.places} cours placés sur ${r.demandes}`, text: 'La liste « À vérifier » dit ce qui bloque. Vous pouvez placer le reste à la main.' });
    });
  }

  publier(): void {
    const id = this.projet?.id as string, reste = this.totalManques;
    const accord = reste ? confirmer(`Publier sans ${reste} cours ?`, 'Publier quand même', "Ils ne sont pas encore placés. Vous pourrez les ajouter dans une autre version.") : of(undefined);
    this.faire(accord.pipe(switchMap(() => this.service.publier(id, this.dateEffet, reste > 0))), () => {
      this.publication = false;
      Swal.fire({ icon: 'success', title: 'Emploi du temps publié', timer: 1800, showConfirmButton: false });
      this.ngOnChanges();
    });
  }

  changerDeClasse(): void {
    this.lacher(true);
    this.afficher();
  }

  // --- Placer à la main ---

  choisir(m: ManqueDto): void {
    if (this.enMain && !this.enMain.coursId && this.enMain.matiereId === m.matiereId) this.lacher(true);
    else this.prendre({ classeIds: m.classeIds, matiereId: m.matiereId, matiere: m.matiere, enseignantId: m.enseignantId as string, enseignant: m.enseignant as string });
  }

  glisser(e: DragEvent, m: ManqueDto): void {
    e.dataTransfer?.setData('text/plain', m.matiere);
    this.glisse = true;
    setTimeout(() => this.prendre({ classeIds: m.classeIds, matiereId: m.matiereId, matiere: m.matiere, enseignantId: m.enseignantId as string, enseignant: m.enseignant as string }));
  }

  toucher(c: CoursDto, glisse = false): void {
    if (!glisse && this.enMain?.coursId === c.id) return this.lacher(true);
    this.glisse = glisse;
    const ensemble = c.codeRegroupement ? this.cours.filter((x) => x.codeRegroupement === c.codeRegroupement && x.jour === c.jour && x.debut === c.debut) : [c];
    this.prendre({ classeIds: ensemble.map((x) => x.classeId), matiereId: c.matiereId, matiere: c.matiere, enseignantId: c.enseignantId, enseignant: c.enseignant, coursId: c.id });
  }

  /** La fin d'un glissement repose le cours ; un cours choisi au doigt reste en main. */
  lacher(toujours = false): void {
    if (!toujours && !this.glisse) return;
    this.glisse = false;
    this.enMain = null;
    this.empeche = () => '';
  }

  poser(plage: PlageDto): void {
    const e = this.enMain, projet = this.projet;
    if (!e || !projet) return;
    const salleId = this.salleId || this.salleLibre(e, plage);
    if (!salleId) {
      Swal.fire({ icon: 'warning', title: 'Aucune salle libre à cette heure', text: this.salles.length ? 'Choisissez une autre heure.' : "Créez d'abord vos salles." });
      return;
    }
    const cours = { classeId: this.classeId, matiereId: e.matiereId, enseignantId: e.enseignantId, salleId, jour: plage.jour, debut: plage.debut, fin: plage.fin };
    this.lacher(true);
    this.faire(this.service.placer(projet.id, cours, e.coursId), () => this.recharger());
  }

  retirer(c: CoursDto): void {
    const projet = this.projet as VersionEdtDto;
    this.lacher(true);
    this.faire(this.service.retirer(projet.id, c.id), () => this.recharger());
  }

  private prendre(e: EnMain): void {
    this.enMain = e;
    const poser = (d: DisponibiliteDto[]): void => {
      if (this.enMain !== e) return;
      this.disponibilites = d;
      this.empeche = (plage) => empechement(e, plage, this.cours, this.disponibilites);
    };
    poser(this.dejaLues.get(e.enseignantId) ?? []);
    if (!this.dejaLues.has(e.enseignantId)) {
      this.service.disponibilites(e.enseignantId, this.annee.id).subscribe({ next: (d) => { this.dejaLues.set(e.enseignantId, d); poser(d); }, error: () => undefined });
    }
  }

  /** La salle du cours déplacé, celle du type demandé, celle de la classe, puis une salle ordinaire libre. */
  private salleLibre(e: EnMain, plage: PlageDto): string | undefined {
    const type = this.matieres.find((m) => m.id === e.matiereId)?.typeSalle?.toLowerCase();
    const duType = type ? this.salles.filter((s) => s.typeEquipement?.toLowerCase() === type) : [];
    const actuelle = this.choisi?.salleId, classe = this.classes.find((c) => c.id === this.classeId)?.salleId;
    const ordre = [actuelle, ...duType.map((s) => s.id), classe, ...this.salles.filter((s) => !s.typeEquipement).map((s) => s.id), ...(type ? [] : this.salles.map((s) => s.id))];
    const autres = this.cours.filter((c) => c.id !== e.coursId && !(c.enseignantId === e.enseignantId && e.classeIds.includes(c.classeId)) && chevauche(c, plage));
    return ordre.find((id): id is string => !!id && !autres.some((c) => c.salleId === id));
  }

  private recharger(): void {
    const id = this.projet?.id as string;
    forkJoin([this.service.cours(id), this.service.controler(id)]).subscribe({
      next: ([cours, controle]) => {
        this.cours = cours;
        this.manques = controle.manques;
        this.problemes = controle.problemes;
        this.pret = true;
        this.afficher();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  private afficher(): void {
    const classe = this.classes.find((c) => c.id === this.classeId);
    this.coursClasse = this.cours.filter((c) => c.classeId === this.classeId);
    this.manquesClasse = this.manques.filter((m) => m.classeIds.includes(this.classeId));
    this.seances = seancesDe(this.grilles, this.niveaux.find((n) => n.id === classe?.niveauId)?.cycle, classe?.vacation ?? 'JOURNEE');
  }

  private faire<T>(action: Observable<T>, ensuite: (r: T) => void): void {
    this.occupe = true;
    action.pipe(catchError((e: Error) => { Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }); return EMPTY; })).subscribe({ next: ensuite, complete: () => (this.occupe = false) });
  }
}
