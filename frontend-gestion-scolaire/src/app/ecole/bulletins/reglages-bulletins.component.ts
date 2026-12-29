import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import {
  BulletinsEcoleService, EtablissementDto, EtablissementService, FORMULAIRE, MaquetteBulletinConfig, PositionChampMaquette, PositionTableauMaquette, ReglagesBulletinDto, executer, montrerDocument,
} from '@core';
import Swal from 'sweetalert2';
import { OngletsBulletinsComponent } from './onglets-bulletins.component';

type Champ = Exclude<keyof MaquetteBulletinConfig, 'tableMatieres'>;

const CHAMPS: { cle: Champ; libelle: string; taille: number }[] = [
  { cle: 'eleveNomPrenom', libelle: "Nom et prénom de l'élève", taille: 10 }, { cle: 'eleveMatricule', libelle: 'Matricule', taille: 10 }, { cle: 'classe', libelle: 'Classe', taille: 10 },
  { cle: 'periode', libelle: 'Période', taille: 10 }, { cle: 'moyenneGenerale', libelle: 'Moyenne générale', taille: 12 }, { cle: 'rang', libelle: 'Rang', taille: 10 },
  { cle: 'tauxAssiduite', libelle: "Taux d'assiduité", taille: 10 }, { cle: 'noteConduite', libelle: 'Note de conduite', taille: 10 }, { cle: 'decisionConseil', libelle: 'Mention', taille: 10 },
  { cle: 'appreciationGenerale', libelle: 'Avis du conseil', taille: 9 },
];
const COLONNES: { cle: keyof PositionTableauMaquette; libelle: string }[] = [
  { cle: 'x', libelle: 'Matière (X)' }, { cle: 'yDepart', libelle: 'Première ligne (Y)' }, { cle: 'hauteurLigne', libelle: 'Hauteur de ligne' }, { cle: 'colMoyenneX', libelle: 'Moyenne (X)' },
  { cle: 'colCoefficientX', libelle: 'Coefficient (X)' }, { cle: 'colAppreciationX', libelle: 'Appréciation (X)' },
];

/** Chaque école règle son calcul, ses mentions, la remise aux parents et, si elle en a une, sa maquette. */
@Component({
  selector: 'app-reglages-bulletins',
  imports: [FORMULAIRE, RouterLink, OngletsBulletinsComponent],
  templateUrl: './reglages-bulletins.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class ReglagesBulletinsComponent implements OnInit {
  readonly champs = CHAMPS;
  readonly colonnes = COLONNES;
  ecole: EtablissementDto | null = null;
  reglages: ReglagesBulletinDto | null = null;
  positions: Record<Champ, PositionChampMaquette & { actif: boolean }> = {} as Record<Champ, PositionChampMaquette & { actif: boolean }>;
  tableau: PositionTableauMaquette = { x: 60, yDepart: 600, hauteurLigne: 16, colMoyenneX: 300, colCoefficientX: 360, colAppreciationX: 400 };
  tableauActif = false;
  occupe = false;
  erreur = '';

  constructor(private service: BulletinsEcoleService, private etablissements: EtablissementService) {}

  ngOnInit(): void {
    forkJoin([this.etablissements.getConfiguration(), this.service.reglages()]).subscribe({
      next: ([ecole, reglages]) => {
        this.recevoir(ecole);
        this.reglages = reglages;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  private recevoir(ecole: EtablissementDto): void {
    let m: MaquetteBulletinConfig = {};
    try {
      m = JSON.parse(ecole.bulletinMaquettePositions || '{}') as MaquetteBulletinConfig;
    } catch {
      // Positions illisibles : on repart des valeurs de départ.
    }
    for (const c of CHAMPS) this.positions[c.cle] = { x: 0, y: 0, taille: c.taille, ...m[c.cle], actif: !!m[c.cle] };
    this.tableauActif = !!m.tableMatieres;
    if (m.tableMatieres) this.tableau = { ...m.tableMatieres };
    this.ecole = ecole;
  }

  private get maquette(): string {
    const m: MaquetteBulletinConfig = {};
    for (const c of CHAMPS) {
      const { actif, ...position } = this.positions[c.cle];
      if (actif) m[c.cle] = position;
    }
    if (this.tableauActif) m.tableMatieres = this.tableau;
    return JSON.stringify(m);
  }

  enregistrer(): void {
    const ecole = this.ecole as EtablissementDto;
    this.occupe = true;
    executer(
      forkJoin([this.etablissements.update(ecole.id, { ...ecole, bulletinMaquettePositions: this.maquette }), this.service.regler(this.reglages as ReglagesBulletinDto)]).pipe(finalize(() => (this.occupe = false))),
      ([e, r]) => {
        this.recevoir(e);
        this.reglages = r;
        Swal.fire({ icon: 'success', title: 'Réglages enregistrés', text: 'Refaites le calcul des classes déjà calculées. Les bulletins publiés ne changent pas.' });
      }
    );
  }

  deposer(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0], ecole = this.ecole as EtablissementDto;
    champ.value = '';
    if (!fichier) return;
    this.occupe = true;
    executer(this.etablissements.uploaderMaquetteBulletin(ecole.id, fichier).pipe(finalize(() => (this.occupe = false))), (e) => (ecole.bulletinMaquettePdf = e.bulletinMaquettePdf));
  }

  voir(): void {
    executer(this.etablissements.obtenirMaquetteBulletin((this.ecole as EtablissementDto).id), (b) => montrerDocument(b, 'maquette.pdf'));
  }
}
