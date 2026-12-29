import { NgTemplateOutlet } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import {
  AnneeScolaireService, ClasseDto, ClasseService, EleveDto, EleveService, FORMULAIRE, InscriptionService, ORIGINES_INSCRIPTION, OrigineInscription, TYPES_INSCRIPTION, SiDroitEcoleDirective, TypeInscription, naissance,
} from '@core';
import { FichesGardeesComponent } from '../sans-internet/fiches-gardees.component';

/** Inscrire un élève déjà enregistré dans une classe de l'année en cours. */
@Component({
  selector: 'app-inscription-form',
  imports: [FichesGardeesComponent, SiDroitEcoleDirective, FORMULAIRE, NgTemplateOutlet, RouterLink],
  templateUrl: './inscription-form.component.html',
  styleUrls: ['../../_ui-ecole.scss', './inscription-form.component.scss'],
})
export class InscriptionFormComponent implements OnInit, OnDestroy {
  classes: ClasseDto[] = [];
  classeId = '';
  type = TypeInscription.NOUVELLE;
  origine: OrigineInscription = 'FAMILLE';
  ecoleOrigine = '';
  enregistrement = false;
  erreur = '';

  recherche = '';
  resultats: EleveDto[] | null = null;
  photos: Record<string, string> = {};
  eleve: EleveDto | null = null;
  rechercheEnCours = false;
  readonly types = Object.entries(TYPES_INSCRIPTION);
  readonly origines = Object.entries(ORIGINES_INSCRIPTION);
  readonly naissance = naissance;

  constructor(
    private annees: AnneeScolaireService,
    private classesService: ClasseService,
    private eleves: EleveService,
    private inscriptions: InscriptionService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 100 }))).subscribe({
      next: (p) => (this.classes = p.content),
      error: () => (this.erreur = "Aucune année scolaire n'est ouverte : ouvrez-la d'abord."),
    });
    const connu = this.route.snapshot.queryParamMap.get('eleve');
    if (connu) this.eleves.findById(connu).subscribe({ next: (e) => this.choisir(e), error: () => undefined });
  }

  ngOnDestroy(): void {
    Object.values(this.photos).forEach((u) => URL.revokeObjectURL(u));
  }

  chercher(): void {
    if (!this.recherche.trim()) return;
    this.rechercheEnCours = true;
    this.eleves
      .findAll({ q: this.recherche.trim(), size: 10 })
      .pipe(finalize(() => (this.rechercheEnCours = false)))
      .subscribe({
        next: (p) => {
          this.resultats = p.content;
          p.content.forEach((e) => this.chargerPhoto(e));
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  /** Un élève qui a déjà été inscrit revient avec tout son dossier : c'est une réinscription. */
  choisir(eleve: EleveDto): void {
    this.eleve = eleve;
    this.resultats = null;
    this.chargerPhoto(eleve);
    this.inscriptions.historiqueEleve(eleve.id, { size: 1 }).subscribe({
      next: (h) => (this.type = h.totalElements ? TypeInscription.REINSCRIPTION : TypeInscription.NOUVELLE),
      error: () => undefined,
    });
  }

  enregistrer(): void {
    if (!this.eleve) return;
    this.enregistrement = true;
    this.erreur = '';
    this.inscriptions
      .inscrire(this.eleve.id, this.classeId, this.type, {
        origine: this.type === TypeInscription.REDOUBLEMENT ? 'REDOUBLANT' : this.origine,
        etablissementOrigine: this.origine === 'TRANSFERT' ? this.ecoleOrigine.trim() || null : null,
      })
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({ next: (i) => this.router.navigate(['/ecole/inscriptions/fiche', i.id]), error: (e: Error) => (this.erreur = e.message) });
  }

  private chargerPhoto(e: EleveDto): void {
    if (e.photo && !this.photos[e.id]) this.eleves.obtenirPhoto(e.id).subscribe({ next: (b) => (this.photos[e.id] = URL.createObjectURL(b)), error: () => undefined });
  }
}
