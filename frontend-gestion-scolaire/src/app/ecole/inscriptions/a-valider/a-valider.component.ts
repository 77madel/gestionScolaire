import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import {
  AnneeScolaireService, AuthService, ClasseDto, ClasseService, CompteursDossiersDto, DossierInscriptionDto, EtapeDossier, InscriptionService, Page, ResultatLotDto, Role, confirmer, executer,
} from '@core';
import { DossierInscriptionComponent } from '../dossier-inscription.component';

/** File « Inscriptions à valider » (INS-15). */
@Component({
  selector: 'app-inscriptions-a-valider',
  imports: [FormsModule, RouterLink, FeatherModule, DossierInscriptionComponent],
  templateUrl: './a-valider.component.html',
  styleUrls: ['../../_ui-ecole.scss'],
})
export class InscriptionsAValiderComponent implements OnInit {
  readonly etapes: { cle: EtapeDossier; libelle: string; vide: string }[] = [
    { cle: 'A_VALIDER', libelle: 'À valider', vide: 'Aucun dossier à valider.' },
    { cle: 'SECRETARIAT', libelle: 'Chez le secrétariat', vide: 'Aucun dossier à compléter ou à corriger.' },
    { cle: 'PROVISOIRES', libelle: 'Accueils provisoires', vide: 'Aucun élève accueilli provisoirement.' },
    { cle: 'REFUSES', libelle: 'Refusés', vide: 'Aucun dossier refusé.' },
  ];
  etape: EtapeDossier = 'A_VALIDER';
  classeId = '';
  classes: ClasseDto[] = [];
  page: Page<DossierInscriptionDto> | null = null;
  numero = 0;
  compteurs: CompteursDossiersDto | null = null;
  choisis = new Set<string>();
  resultat: ResultatLotDto | null = null;
  chargement = true;
  enCours = false;
  erreur = '';
  readonly direction: boolean;

  constructor(private service: InscriptionService, private annees: AnneeScolaireService, private classesService: ClasseService, private route: ActivatedRoute, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
  }

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 100 }))).subscribe({ next: (p) => (this.classes = p.content), error: () => undefined });
    this.route.queryParamMap.subscribe((p) => {
      this.etape = this.etapes.find((e) => e.cle === p.get('etape'))?.cle ?? 'A_VALIDER';
      this.revenir();
    });
  }

  revenir(): void {
    this.numero = 0;
    this.resultat = null;
    this.charger();
  }

  charger(): void {
    this.chargement = !this.page;
    this.erreur = '';
    this.choisis.clear();
    this.service.compteurs().subscribe({ next: (c) => (this.compteurs = c), error: () => undefined });
    const demande = this.etape;
    this.service
      .dossiers(this.etape, this.classeId, this.numero)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({
        next: (p) => {
          if (demande !== this.etape) return;
          // Le dernier dossier d'une page vient d'être traité : on recule.
          if (!p.content.length && this.numero > 0) {
            this.numero--;
            this.charger();
          } else this.page = p;
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  compte(etape: EtapeDossier): number {
    const c = this.compteurs;
    return !c ? 0 : etape === 'A_VALIDER' ? c.aValider : etape === 'SECRETARIAT' ? c.chezLeSecretariat : etape === 'PROVISOIRES' ? c.provisoires : 0;
  }

  cocher(id: string): void {
    if (!this.choisis.delete(id)) this.choisis.add(id);
  }

  toutCocher(): void {
    const tous = this.page?.content.map((d) => d.id) ?? [];
    this.choisis = this.choisis.size === tous.length ? new Set() : new Set(tous);
  }

  validerLot(): void {
    const n = this.choisis.size;
    this.enCours = true;
    executer(
      confirmer(n > 1 ? `Valider ces ${n} dossiers ?` : 'Valider ce dossier ?', 'Valider', "Un dossier incomplet, qui ressemble à un autre élève ou dont la classe est pleine n'est pas validé : il reste ici.").pipe(
        switchMap(() => this.service.validerLot([...this.choisis])),
        finalize(() => (this.enCours = false))
      ),
      (r) => {
        this.resultat = r;
        this.charger();
      }
    );
  }
}
