import { Component, OnInit } from '@angular/core';

import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AnneeScolaireService, ClasseDto, ClasseService, ETATS_EFFECTIF, EffectifDto, ExportService, FiliereDto, FiliereService, NiveauDto, NiveauService, SiDroitEcoleDirective, VieClassesService, demanderTexte, executer } from '@core';
import { filter, from, switchMap } from 'rxjs';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-classe-list',
  standalone: true,
  imports: [SiDroitEcoleDirective, RouterLink, FeatherModule],
  templateUrl: './classe-list.component.html',
  styleUrls: ['./classe-list.component.scss'],
})
export class ClasseListComponent implements OnInit {
  classes: ClasseDto[] = [];
  niveaux: NiveauDto[] = [];
  filieres: FiliereDto[] = [];
  readonly etats = ETATS_EFFECTIF;
  effectifs = new Map<string, EffectifDto>();
  chargement = true;
  erreur = '';
  anneeLibelle = '';
  private anneeScolaireId = '';

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private niveauService: NiveauService,
    private filiereService: FiliereService,
    private exportService: ExportService,
    private vieClasses: VieClassesService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.niveauService.findAll().subscribe({ next: (n) => (this.niveaux = n) });
    this.filiereService.findAll().subscribe({ next: (f) => (this.filieres = f) });

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeLibelle = annee.libelle;
        this.anneeScolaireId = annee.id;
        this.charger();
      },
      error: () => {
        this.chargement = false;
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
      },
    });
  }

  charger(): void {
    this.chargement = true;
    this.vieClasses.effectifs(this.anneeScolaireId).subscribe({ next: (e) => (this.effectifs = new Map(e.map((x) => [x.classeId, x]))), error: () => undefined });
    this.classeService.findByAnneeScolaire(this.anneeScolaireId, { size: 100 }).subscribe({
      next: (page) => {
        this.classes = page.content;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger la liste des classes.';
        this.chargement = false;
      },
    });
  }

  libelleNiveau(niveauId: string): string {
    return this.niveaux.find((n) => n.id === niveauId)?.libelle ?? '-';
  }

  libelleFiliere(filiereId: string | null): string {
    if (!filiereId) return '-';
    return this.filieres.find((f) => f.id === filiereId)?.libelle ?? '-';
  }

  /** Édite la liste nominative de cette classe (PDF) - cf. CLS-08. */
  imprimerListe(classe: ClasseDto): void {
    this.exportService.exporterPdf({ classeId: classe.id });
  }

  /** Ouvre une seconde classe au même niveau, puis propose de répartir les élèves. */
  dedoubler(classe: ClasseDto): void {
    executer(
      demanderTexte(`Dédoubler ${classe.nom}`, 'Créer la classe', 30, 'Nom de la nouvelle classe').pipe(
        switchMap((nom) => this.vieClasses.dedoubler(classe.id, { nom, effectifMax: classe.effectifMax, salleId: null })),
        switchMap(() => from(Swal.fire({ icon: 'success', title: 'Classe créée', text: 'Voulez-vous répartir les élèves entre les deux classes ?', showCancelButton: true, confirmButtonText: 'Répartir', cancelButtonText: 'Plus tard' }))),
        filter((r) => { this.charger(); return r.isConfirmed; })
      ),
      () => this.router.navigate(['/ecole/classes/repartition'], { queryParams: { niveau: classe.niveauId } })
    );
  }

  supprimer(classe: ClasseDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer la classe ${classe.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.classeService.delete(classe.id).subscribe({
        next: () => this.charger(),
        error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Suppression impossible', text: e.message }),
      });
    });
  }
}
