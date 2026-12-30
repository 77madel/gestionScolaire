import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize } from 'rxjs';
import { AuthService, DroitsEcoleService, BulletinResumeDto, BulletinsEcoleService, ClasseBulletinsDto, LigneBulletinDto, Role, STATUTS_BULLETIN, confirmer, demanderTexte, executer } from '@core';
import Swal from 'sweetalert2';
import { AppreciationsBulletinsComponent } from './appreciations-bulletins.component';
import { ConseilBulletinsComponent } from './conseil-bulletins.component';
import { EnvoisBulletinsComponent } from './envois-bulletins.component';

type Onglet = 'bulletins' | 'appreciations' | 'conseil' | 'envois';

/** Les bulletins d'une classe pour une période : calculer, relire, compléter, publier et remettre. */
@Component({
  selector: 'app-bulletins-classe',
  imports: [DecimalPipe, RouterLink, FeatherModule, AppreciationsBulletinsComponent, ConseilBulletinsComponent, EnvoisBulletinsComponent],
  templateUrl: './bulletins-classe.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class BulletinsClasseComponent implements OnInit {
  readonly statuts = STATUTS_BULLETIN;
  readonly direction: boolean;
  /** Peut préparer les bulletins : le droit compte, pas le nom du rôle. */
  readonly pedagogie: boolean;
  classeId = '';
  periodeId = '';
  onglet: Onglet = 'bulletins';
  donnees: ClasseBulletinsDto | null = null;
  toutVoir = false;
  detail = '';
  lignes: LigneBulletinDto[] | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: BulletinsEcoleService, private route: ActivatedRoute, auth: AuthService, droits: DroitsEcoleService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
    this.pedagogie = this.direction || droits.ouvert('NOTES_GERER');
  }

  ngOnInit(): void {
    this.classeId = this.route.snapshot.paramMap.get('classeId') as string;
    this.periodeId = this.route.snapshot.paramMap.get('periodeId') as string;
    this.charger();
  }

  charger(): void {
    this.erreur = '';
    this.service.classe(this.classeId, this.periodeId).subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  ouvrir(onglet: Onglet): void {
    this.onglet = onglet;
    if (onglet === 'bulletins') this.charger();
  }

  get onglets(): { cle: Onglet; libelle: string }[] {
    const d = this.donnees as ClasseBulletinsDto;
    return [
      { cle: 'bulletins' as const, libelle: 'Bulletins', visible: true },
      { cle: 'appreciations' as const, libelle: 'Appréciations', visible: d.matieres.length > 0 && d.bulletins.length > 0 },
      { cle: 'conseil' as const, libelle: 'Conseil de classe', visible: d.conseil && d.bulletins.length > 0 },
      { cle: 'envois' as const, libelle: 'Envoi aux parents', visible: this.direction && d.bulletins.some((b) => b.statut === 'PUBLIE') },
    ].filter((o) => o.visible);
  }

  compter(statut: BulletinResumeDto['statut']): number {
    return this.donnees?.bulletins.filter((b) => b.statut === statut).length ?? 0;
  }

  get aPublier(): BulletinResumeDto[] {
    return this.donnees?.bulletins.filter((b) => b.statut === 'BROUILLON' || b.statut === 'CONTROLE') ?? [];
  }

  // --- Actions ---

  calculer(): void {
    const faire = (): void => this.lancer(this.service.calculer(this.classeId, this.periodeId), (r) => `${r.nombre} bulletin${r.nombre > 1 ? 's calculés' : ' calculé'}`);
    if (this.compter('CONTROLE')) confirmer('Refaire le calcul ?', 'Calculer', 'Les bulletins contrôlés seront à contrôler de nouveau. Les appréciations sont gardées.').subscribe(faire);
    else faire();
  }

  controler(): void {
    confirmer('Avez-vous relu les notes et les appréciations ?', 'Oui, tout est bon', 'Les enseignants ne pourront plus changer leurs appréciations.').subscribe(() =>
      this.lancer(this.service.controler(this.classeId, this.periodeId), (r) => `${r.nombre} bulletin${r.nombre > 1 ? 's contrôlés' : ' contrôlé'}`)
    );
  }

  /** Sans élève : toute la classe. */
  publier(b?: BulletinResumeDto): void {
    const d = this.donnees as ClasseBulletinsDto, eleves = b ? [b.eleveId] : [];
    const titre = b ? `Publier le bulletin de ${b.eleve} ?` : `Publier les bulletins de la classe ${d.classe} ?`;
    const faire = (motif: string | null): void =>
      this.lancer(this.service.publier({ classeId: this.classeId, periodeId: this.periodeId, eleves, motif }), (r) => `${r.publies} bulletin${r.publies > 1 ? 's publiés' : ' publié'}`, (r) =>
        [r.retenus ? `${r.retenus} attend${r.retenus > 1 ? 'ent' : ''} un paiement.` : '', r.sansResponsable ? `${r.sansResponsable} à remettre sur papier : aucun responsable à prévenir.` : ''].filter(Boolean).join(' ')
      );
    if (d.anomalies.some((a) => a.bloquante) || (b ? [b] : this.aPublier).some((x) => x.matieresSansNote)) {
      demanderTexte('Des matières n’ont pas de note. Pourquoi publier quand même ?', 'Publier', 255, 'Professeur absent ce trimestre').subscribe(faire);
    } else {
      confirmer(titre, 'Publier', 'Les parents seront prévenus. Un bulletin publié ne change plus : une erreur se corrige par une nouvelle version.').subscribe(() => faire(null));
    }
  }

  corriger(b: BulletinResumeDto): void {
    confirmer(`Préparer un bulletin corrigé pour ${b.eleve} ?`, 'Préparer', 'Corrigez d’abord la note. L’ancien bulletin reste valable jusqu’à la publication du nouveau.').subscribe(() =>
      this.lancer(this.service.nouvelleVersion(b.id), () => 'Bulletin corrigé à publier')
    );
  }

  supprimer(b: BulletinResumeDto): void {
    confirmer(`Supprimer ce projet de bulletin de ${b.eleve} ?`, 'Supprimer', 'Les appréciations écrites dessus seront perdues.').subscribe(() => this.lancer(this.service.supprimer(b.id), () => 'Projet supprimé'));
  }

  imprimer(b?: BulletinResumeDto): void {
    this.occupe = true;
    const fini = (): void => { this.occupe = false; };
    if (b) this.service.montrer(b.id, b.eleve, fini);
    else this.service.montrerLaClasse(this.classeId, this.periodeId, this.donnees?.classe ?? '', fini);
  }

  voir(b: BulletinResumeDto): void {
    this.detail = this.detail === b.id ? '' : b.id;
    this.lignes = null;
    if (this.detail) executer(this.service.lignes(b.id), (l) => { if (this.detail === b.id) this.lignes = l; });
  }

  private lancer<T>(action: Observable<T>, titre: (r: T) => string, texte: (r: T) => string = () => ''): void {
    this.occupe = true;
    executer(action.pipe(finalize(() => (this.occupe = false))), (r) => {
      this.detail = '';
      this.charger();
      const suite = texte(r);
      Swal.fire({ icon: 'success', title: titre(r), text: suite, timer: suite ? undefined : 1800, showConfirmButton: !!suite });
    });
  }
}
